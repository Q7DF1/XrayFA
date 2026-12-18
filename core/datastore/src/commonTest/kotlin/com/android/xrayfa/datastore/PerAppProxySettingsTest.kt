package com.android.xrayfa.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.android.xrayfa.common.json.encodeStringList
import com.android.xrayfa.common.routing.PerAppProxyMode
import com.android.xrayfa.common.utils.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class PerAppProxySettingsTest {
    private class MemoryStore(initial: Preferences = emptyPreferences()) : DataStore<Preferences> {
        private val state = MutableStateFlow(initial)
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            transform(state.value).also { state.value = it }
    }

    private val logger = object : Logger {
        override fun i(tag: String, message: String) = Unit
        override fun e(tag: String, message: String, throwable: Throwable?) = Unit
    }

    @Test
    fun diskKeys_areStable() {
        assertEquals("allow_packages", SettingsKeys.ALLOW_PACKAGES.name)
        assertEquals("bypass_packages", SettingsKeys.BYPASS_PACKAGES.name)
        assertEquals("per_app_proxy_mode", SettingsKeys.PER_APP_PROXY_MODE.name)
    }

    @Test
    fun freshStore_defaultsToAllWithEmptySets() = runBlocking {
        val repo = SettingsRepository(MemoryStore(), logger)
        val config = repo.getPerAppProxyConfig()
        assertEquals(PerAppProxyMode.ALL, config.mode)
        assertEquals(emptySet(), config.proxyPackages)
        assertEquals(emptySet(), config.bypassPackages)

        val state = repo.settingsFlow.first()
        assertEquals(PerAppProxyMode.ALL.code, state.perAppProxyMode)
        assertEquals(emptyList(), state.allowedPackages)
        assertEquals(emptyList(), state.bypassPackages)
    }

    @Test
    fun legacyAllowPackages_migratesToProxySelectedAndDoesNotTeleportOnClear() = runBlocking {
        val legacyPrefs = mutablePreferencesOf(
            SettingsKeys.ALLOW_PACKAGES to encodeStringList(listOf("com.example.a")),
        )
        val repo = SettingsRepository(MemoryStore(legacyPrefs), logger)

        val migrated = repo.getPerAppProxyConfig()
        assertEquals(PerAppProxyMode.PROXY_SELECTED, migrated.mode)
        assertEquals(setOf("com.example.a"), migrated.proxyPackages)

        // Removing the last package must materialize PROXY_SELECTED rather than teleporting to ALL.
        repo.setPackageSelected(PerAppProxyMode.PROXY_SELECTED, "com.example.a", false)
        val afterRemove = repo.getPerAppProxyConfig()
        assertEquals(PerAppProxyMode.PROXY_SELECTED, afterRemove.mode)
        assertEquals(emptySet(), afterRemove.proxyPackages)
    }

    @Test
    fun legacyAllowPackages_clearAllMaterializesMode() = runBlocking {
        val legacyPrefs = mutablePreferencesOf(
            SettingsKeys.ALLOW_PACKAGES to encodeStringList(listOf("com.example.a", "com.example.b")),
        )
        val repo = SettingsRepository(MemoryStore(legacyPrefs), logger)
        repo.clearPackagesForMode(PerAppProxyMode.PROXY_SELECTED)

        val afterClear = repo.getPerAppProxyConfig()
        assertEquals(PerAppProxyMode.PROXY_SELECTED, afterClear.mode)
        assertEquals(emptySet(), afterClear.proxyPackages)
    }

    @Test
    fun switchingModes_preservesIndependentPackageLists() = runBlocking {
        val repo = SettingsRepository(MemoryStore(), logger)
        repo.setPerAppProxyMode(PerAppProxyMode.PROXY_SELECTED)
        repo.setPackageSelected(PerAppProxyMode.PROXY_SELECTED, "com.proxy.one", true)
        repo.setPackageSelected(PerAppProxyMode.PROXY_SELECTED, "com.proxy.one", true)

        repo.setPerAppProxyMode(PerAppProxyMode.BYPASS_SELECTED)
        repo.setPackageSelected(PerAppProxyMode.BYPASS_SELECTED, "com.bank.local", true)

        val bypassState = repo.getPerAppProxyConfig()
        assertEquals(PerAppProxyMode.BYPASS_SELECTED, bypassState.mode)
        assertEquals(setOf("com.proxy.one"), bypassState.proxyPackages)
        assertEquals(setOf("com.bank.local"), bypassState.bypassPackages)

        repo.setPerAppProxyMode(PerAppProxyMode.ALL)
        // ALL mutations are no-ops.
        repo.setPackageSelected(PerAppProxyMode.ALL, "com.ignored", true)
        val allState = repo.getPerAppProxyConfig()
        assertEquals(PerAppProxyMode.ALL, allState.mode)
        assertEquals(setOf("com.proxy.one"), allState.proxyPackages)
        assertEquals(setOf("com.bank.local"), allState.bypassPackages)
    }

    @Test
    fun corruptedJson_recoversToEmptySetInsteadOfThrowing() = runBlocking {
        val broken = mutablePreferencesOf(
            SettingsKeys.ALLOW_PACKAGES to "{not valid json",
            SettingsKeys.BYPASS_PACKAGES to "broken",
            SettingsKeys.PER_APP_PROXY_MODE to PerAppProxyMode.BYPASS_SELECTED.code,
        )
        val repo = SettingsRepository(MemoryStore(broken), logger)
        val config = repo.getPerAppProxyConfig()
        assertEquals(PerAppProxyMode.BYPASS_SELECTED, config.mode)
        assertEquals(emptySet(), config.proxyPackages)
        assertEquals(emptySet(), config.bypassPackages)
    }
}
