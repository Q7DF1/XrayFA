package com.android.xrayfa.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.android.xrayfa.common.config.XrayLogLevel
import com.android.xrayfa.common.utils.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class XrayLogSettingsTest {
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
    fun diskKeys_andDefaultsAreStable() = runBlocking {
        assertEquals("xray_log_level", SettingsKeys.XRAY_LOG_LEVEL.name)
        assertEquals("xray_dns_log", SettingsKeys.XRAY_DNS_LOG.name)
        val repo = SettingsRepository(MemoryStore(), logger)
        val state = repo.settingsFlow.first()
        assertEquals(XrayLogLevel.WARNING, state.xrayLogLevel)
        assertFalse(state.xrayDnsLog)
    }

    @Test
    fun setXrayLogLevelAndDnsLog_persistAndPropagateToConfigParserSettings() = runBlocking {
        val store = MemoryStore()
        val repo = SettingsRepository(store, logger)

        repo.setXrayLogLevel(XrayLogLevel.DEBUG)
        repo.setXrayDnsLog(true)

        val state = SettingsRepository(store, logger).settingsFlow.first()
        assertEquals(XrayLogLevel.DEBUG, state.xrayLogLevel)
        assertTrue(state.xrayDnsLog)

        val parserSettings = repo.getConfigParserSettings()
        assertEquals(XrayLogLevel.DEBUG, parserSettings.xrayLogLevel)
        assertTrue(parserSettings.xrayDnsLog)
    }
}
