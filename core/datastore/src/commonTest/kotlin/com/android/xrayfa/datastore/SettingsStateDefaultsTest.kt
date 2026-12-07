package com.android.xrayfa.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.android.xrayfa.common.config.DnsDefaults
import com.android.xrayfa.common.utils.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class SettingsStateDefaultsTest {
    private class MemoryStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            transform(state.value).also { state.value = it }
    }

    private val logger = object : Logger {
        override fun i(tag: String, message: String) = Unit
        override fun e(tag: String, message: String, throwable: Throwable?) = Unit
    }

    @Test
    fun localConnectMapRequiresFreshOptIn() {
        assertFalse(SettingsState().connectMapEnabled)
        assertEquals("connect_map_local_enabled", SettingsKeys.CONNECT_MAP_ENABLED.name)
    }


    @Test
    fun agentFunctionsEnabled_defaultsFalse() {
        assertFalse(SettingsState().agentFunctionsEnabled)
    }

    @Test
    fun agentFunctionsEnabled_diskKeyIsStable() {
        assertEquals("agent_functions_enabled", SettingsKeys.AGENT_FUNCTIONS_ENABLED.name)
    }

    @Test
    fun dnsOverHttpsServers_defaultToEncryptedProvidersAndUseStableDiskKey() {
        assertEquals(DnsDefaults.DEFAULT_DOH_SERVERS, SettingsState().dnsOverHttpsServers)
        assertEquals("dns_over_https_servers", SettingsKeys.DNS_OVER_HTTPS_SERVERS.name)
    }

    @Test
    fun liveUpdateNotification_defaultsTrueAndPersistsOptOut() = runBlocking {
        val store = MemoryStore()
        val repository = SettingsRepository(store, logger)
        assertTrue(SettingsState().liveUpdateNotification)
        assertEquals("live_update_notification", SettingsKeys.LIVE_UPDATE_NOTIFICATION.name)
        assertTrue(repository.settingsFlow.first().liveUpdateNotification)

        repository.setLiveUpdateNotification(false)
        assertFalse(SettingsRepository(store, logger).settingsFlow.first().liveUpdateNotification)
    }
}
