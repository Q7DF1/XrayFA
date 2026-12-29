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
        assertEquals("", SettingsState().directDohServers)
        assertEquals("", SettingsState().directUdpDnsServers)
        assertEquals("direct_doh_servers", SettingsKeys.DIRECT_DOH_SERVERS.name)
        assertEquals("direct_udp_dns_servers", SettingsKeys.DIRECT_UDP_DNS_SERVERS.name)
    }

    @Test
    fun dnsModeAndDirectDnsPersistWithoutDeveloperMode() = runBlocking {
        val store = MemoryStore()
        val repository = SettingsRepository(store, logger)
        assertFalse(repository.settingsFlow.first().developerModeEnabled)
        assertTrue(repository.settingsFlow.first().dnsOverHttpsEnabled)
        assertFalse(repository.settingsFlow.first().directDnsOverHttpsEnabled)

        repository.setDnsOverHttpsEnabled(false)
        repository.setDirectDnsOverHttpsEnabled(true)
        repository.setUdpDnsServers("10.64.0.1, 8.8.8.8")
        repository.setDirectUdpDnsServers("223.5.5.5, LOCALHOST")
        repository.setDirectDohServers("https://dns.alidns.com/dns-query,https://doh.pub/dns-query")

        val saved = SettingsRepository(store, logger).settingsFlow.first()
        assertFalse(saved.dnsOverHttpsEnabled)
        assertTrue(saved.directDnsOverHttpsEnabled)
        assertEquals("10.64.0.1,8.8.8.8", saved.udpDnsServers)
        assertEquals("223.5.5.5,localhost", saved.directUdpDnsServers)
        assertEquals("https://dns.alidns.com/dns-query,https://doh.pub/dns-query", saved.directDohServers)

        // Multi-select preset toggle helper appends, detects, and removes cleanly.
        val addedAli = DnsDefaults.togglePresetInCommaList("", "https://dns.alidns.com/dns-query")
        val addedBoth = DnsDefaults.togglePresetInCommaList(addedAli, "https://doh.pub/dns-query")
        assertEquals("https://dns.alidns.com/dns-query,https://doh.pub/dns-query", addedBoth)
        assertTrue(DnsDefaults.isPresetSelectedInCommaList(addedBoth, "https://dns.alidns.com/dns-query"))
        assertTrue(DnsDefaults.isPresetSelectedInCommaList(addedBoth, "https://doh.pub/dns-query"))
        val removedAli = DnsDefaults.togglePresetInCommaList(addedBoth, "https://dns.alidns.com/dns-query")
        assertEquals("https://doh.pub/dns-query", removedAli)

        // Blank clears Direct DNS back to disabled.
        repository.setDirectDohServers("   ")
        repository.setDirectUdpDnsServers("")
        val cleared = SettingsRepository(store, logger).settingsFlow.first()
        assertEquals("", cleared.directDohServers)
        assertEquals("", cleared.directUdpDnsServers)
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
