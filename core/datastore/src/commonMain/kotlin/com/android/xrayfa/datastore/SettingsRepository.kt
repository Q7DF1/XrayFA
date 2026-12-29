package com.android.xrayfa.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.xrayfa.common.config.DnsDefaults
import com.android.xrayfa.common.config.XrayLogLevel
import com.android.xrayfa.common.json.decodeStringList
import com.android.xrayfa.common.json.encodeStringList
import com.android.xrayfa.common.repository.ConfigParserSettings
import com.android.xrayfa.common.repository.ConfigParserSettingsProvider
import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.common.routing.PerAppProxyConfig
import com.android.xrayfa.common.routing.PerAppProxyMode
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.RegionRoutingPreset
import com.android.xrayfa.common.routing.Rule
import com.android.xrayfa.common.routing.defaultRouteList
import com.android.xrayfa.common.routing.defaultRoutes
import com.android.xrayfa.common.routing.encodeRules
import com.android.xrayfa.common.routing.resolvePerAppProxyMode
import com.android.xrayfa.common.utils.Logger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * [Rule] lives in `:common` so `:domain` parsers can decode routing JSON without
 * depending on this DataStore module. [com.android.xrayfa.model.RuleObject] stays
 * in `:domain`; map at the parser boundary.
 */
data class SettingsState(
    val showRussiaRoutingRecommendation: Boolean = false,
    val darkMode: Int = 0,
    val ipV6Enable: Boolean = false,
    val socksPort: Int = 10808,
    val httpPort: Int = 10809,
    val lanHttpProxyEnable: Boolean = false,
    val socksUserName: String = "",
    val socksPassword: String = "",
    val socksListen: String = "",
    val developerModeEnabled: Boolean = false,
    val dnsOverHttpsEnabled: Boolean = true,
    val dnsOverHttpsServers: String = DnsDefaults.DEFAULT_DOH_SERVERS,
    val directDnsOverHttpsEnabled: Boolean = false,
    val directDohServers: String = "",
    val udpDnsServers: String = DnsDefaults.DEFAULT_UDP_DNS_SERVERS,
    val directUdpDnsServers: String = "",
    val delayTestUrl: String = DEFAULT_DELAY_TEST_URL,
    val xrayCoreVersion: String = "unknown",
    val version: String = "1.0.0",
    val geoLiteInstall: Boolean = false,
    val liveUpdateNotification: Boolean = true,
    val bootAutoStart: Boolean = false,
    val hexTunEnable: Boolean = true,
    val hideFromRecents: Boolean = false,
    val domainStrategy: Int = DomainStrategy.IP_IF_NON_MATCH.code,
    val routingRules: String = defaultRoutes,
    val routingMode: Int = RoutingMode.ROUTE.code,
    val hwid: String = "",
    val sendHwid: Boolean = true,
    val subscriptionUserAgent: String = "",
    val perAppProxyMode: Int = PerAppProxyMode.ALL.code,
    val allowedPackages: List<String> = emptyList(),
    val bypassPackages: List<String> = emptyList(),
    val agentFunctionsEnabled: Boolean = false,
    val homeScreenWidgetsEnabled: Boolean = false,
    val connectMapEnabled: Boolean = false,
    val connectMapHttpExitEnabled: Boolean = false,
    val connectMapOrigin: ConnectMapOrigin? = null,
    val xrayLogLevel: XrayLogLevel = XrayLogLevel.DEFAULT,
    val xrayDnsLog: Boolean = false,
) {
    fun toPerAppProxyConfig(): PerAppProxyConfig =
        PerAppProxyConfig(
            mode = PerAppProxyMode.fromCode(perAppProxyMode),
            proxyPackages = allowedPackages.toSet(),
            bypassPackages = bypassPackages.toSet(),
        )
}

object SettingsKeys {
    val RUSSIA_ROUTING_RECOMMENDATION = intPreferencesKey("russia_routing_recommendation")
    val DARK_MODE = intPreferencesKey("dark_mode")
    val IPV6_ENABLE = booleanPreferencesKey("ipv6_enable")
    val SOCKS_PORT = intPreferencesKey("socks_port")
    val HTTP_PORT = intPreferencesKey("http_port")
    val LAN_HTTP_PROXY_ENABLE = booleanPreferencesKey("lan_http_proxy_enable")
    val SOCKS_USERNAME = stringPreferencesKey("socks_username")
    val SOCKS_PASSWORD = stringPreferencesKey("socks_password")
    val SOCKS_LISTEN = stringPreferencesKey("socks_listen")
    val DEVELOPER_MODE_ENABLED = booleanPreferencesKey("developer_mode_enabled")
    val DNS_OVER_HTTPS_ENABLED = booleanPreferencesKey("dns_over_https_enabled")
    val DNS_OVER_HTTPS_SERVERS = stringPreferencesKey("dns_over_https_servers")
    val DIRECT_DNS_OVER_HTTPS_ENABLED = booleanPreferencesKey("direct_dns_over_https_enabled")
    val DIRECT_DOH_SERVERS = stringPreferencesKey("direct_doh_servers")
    val UDP_DNS_SERVERS = stringPreferencesKey("udp_dns_servers")
    val DIRECT_UDP_DNS_SERVERS = stringPreferencesKey("direct_udp_dns_servers")
    val VERSION = stringPreferencesKey("version")
    val DELAY_TEST_URL = stringPreferencesKey("delay_test_site")
    val ALLOW_PACKAGES = stringPreferencesKey("allow_packages")
    val BYPASS_PACKAGES = stringPreferencesKey("bypass_packages")
    val PER_APP_PROXY_MODE = intPreferencesKey("per_app_proxy_mode")
    val XRAY_CORE_VERSION = stringPreferencesKey("xray_version")
    val GEO_LITE_INSTALL = booleanPreferencesKey("geo_lite_install")
    val LIVE_UPDATE_NOTIFICATION = booleanPreferencesKey("live_update_notification")
    val BOOT_AUTO_START = booleanPreferencesKey("boot_auto_start")
    val HEX_TUN_ENABLE = booleanPreferencesKey("hex_tun_open")
    val HIDE_FROM_RECENTS = booleanPreferencesKey("hide_from_recents")
    val DOMAIN_STRATEGY = intPreferencesKey("DOMAIN_STRATEGY")
    val ROUTING_RULES = stringPreferencesKey("ROUTING_RULES")
    val ROUTING_MODE = intPreferencesKey("routing_mode")
    val HWID = stringPreferencesKey("hwid")
    val SEND_HWID = booleanPreferencesKey("send_hwid")
    val SUBSCRIPTION_USER_AGENT = stringPreferencesKey("subscription_user_agent")
    /** Disk key locked; default missing → false (Agent master switch). */
    val AGENT_FUNCTIONS_ENABLED = booleanPreferencesKey("agent_functions_enabled")
    /** Widgets are opt-in when no preference has been saved. */
    val HOME_SCREEN_WIDGETS_ENABLED = booleanPreferencesKey("home_screen_widgets_enabled")
    val CONNECT_MAP_LATITUDE = doublePreferencesKey("connect_map_latitude")
    val CONNECT_MAP_LONGITUDE = doublePreferencesKey("connect_map_longitude")
    val CONNECT_MAP_HTTP_EXIT_ENABLED = booleanPreferencesKey("connect_map_http_exit_enabled")
    val CONNECT_MAP_ENABLED = booleanPreferencesKey("connect_map_local_enabled")
    val XRAY_LOG_LEVEL = stringPreferencesKey("xray_log_level")
    val XRAY_DNS_LOG = booleanPreferencesKey("xray_dns_log")
}

const val DEFAULT_DELAY_TEST_URL = "https://www.google.com"

class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val logger: Logger,
) : ConfigParserSettingsProvider {

    companion object {
        private const val TAG = "SettingsRepository"
        private const val RECOMMENDATION_PENDING = 1
        private const val RECOMMENDATION_COMPLETED = 2
    }

    val settingsFlow = dataStore.data.map { prefs ->
        val perAppConfig = prefs.toPerAppProxyConfig()
        SettingsState(
            showRussiaRoutingRecommendation =
                prefs[SettingsKeys.RUSSIA_ROUTING_RECOMMENDATION] == RECOMMENDATION_PENDING && !prefs.hasRoutingChoice(),
            darkMode = prefs[SettingsKeys.DARK_MODE] ?: 0,
            ipV6Enable = prefs[SettingsKeys.IPV6_ENABLE] == true,
            socksPort = prefs[SettingsKeys.SOCKS_PORT] ?: 10808,
            httpPort = prefs[SettingsKeys.HTTP_PORT] ?: 10809,
            lanHttpProxyEnable = prefs[SettingsKeys.LAN_HTTP_PROXY_ENABLE] == true,
            socksUserName = prefs[SettingsKeys.SOCKS_USERNAME] ?: "",
            socksPassword = prefs[SettingsKeys.SOCKS_PASSWORD] ?: "",
            socksListen = prefs[SettingsKeys.SOCKS_LISTEN] ?: "127.0.0.1",
            developerModeEnabled = prefs[SettingsKeys.DEVELOPER_MODE_ENABLED] == true,
            dnsOverHttpsEnabled = prefs[SettingsKeys.DNS_OVER_HTTPS_ENABLED] ?: true,
            dnsOverHttpsServers = DnsDefaults.parseDohServers(
                prefs[SettingsKeys.DNS_OVER_HTTPS_SERVERS] ?: DnsDefaults.DEFAULT_DOH_SERVERS,
            ).joinToString(","),
            directDnsOverHttpsEnabled = prefs[SettingsKeys.DIRECT_DNS_OVER_HTTPS_ENABLED] ?: false,
            directDohServers = DnsDefaults.parseDirectDohServers(
                prefs[SettingsKeys.DIRECT_DOH_SERVERS],
            ).joinToString(","),
            udpDnsServers = DnsDefaults.parseUdpDnsServers(
                prefs[SettingsKeys.UDP_DNS_SERVERS] ?: DnsDefaults.DEFAULT_UDP_DNS_SERVERS,
            ).joinToString(","),
            directUdpDnsServers = DnsDefaults.parseDirectUdpDnsServers(
                prefs[SettingsKeys.DIRECT_UDP_DNS_SERVERS],
            ).joinToString(","),
            delayTestUrl = prefs[SettingsKeys.DELAY_TEST_URL] ?: DEFAULT_DELAY_TEST_URL,
            version = prefs[SettingsKeys.VERSION] ?: "1.0.0",
            xrayCoreVersion = prefs[SettingsKeys.XRAY_CORE_VERSION] ?: "unknown",
            geoLiteInstall = prefs[SettingsKeys.GEO_LITE_INSTALL] == true,
            liveUpdateNotification = prefs[SettingsKeys.LIVE_UPDATE_NOTIFICATION] ?: true,
            bootAutoStart = prefs[SettingsKeys.BOOT_AUTO_START] == true,
            hexTunEnable = prefs[SettingsKeys.HEX_TUN_ENABLE] ?: true,
            hideFromRecents = prefs[SettingsKeys.HIDE_FROM_RECENTS] == true,
            domainStrategy = prefs[SettingsKeys.DOMAIN_STRATEGY] ?: DomainStrategy.IP_IF_NON_MATCH.code,
            routingRules = prefs[SettingsKeys.ROUTING_RULES] ?: defaultRoutes,
            routingMode = prefs[SettingsKeys.ROUTING_MODE] ?: RoutingMode.ROUTE.code,
            hwid = prefs[SettingsKeys.HWID] ?: "",
            sendHwid = prefs[SettingsKeys.SEND_HWID] ?: true,
            subscriptionUserAgent = prefs[SettingsKeys.SUBSCRIPTION_USER_AGENT] ?: "",
            perAppProxyMode = perAppConfig.mode.code,
            allowedPackages = perAppConfig.proxyPackages.toList(),
            bypassPackages = perAppConfig.bypassPackages.toList(),
            agentFunctionsEnabled = prefs[SettingsKeys.AGENT_FUNCTIONS_ENABLED] == true,
            homeScreenWidgetsEnabled = prefs[SettingsKeys.HOME_SCREEN_WIDGETS_ENABLED] ?: false,
            connectMapEnabled = prefs[SettingsKeys.CONNECT_MAP_ENABLED] ?: false,
            connectMapHttpExitEnabled = prefs[SettingsKeys.CONNECT_MAP_HTTP_EXIT_ENABLED] ?: false,
            connectMapOrigin = ConnectMapOrigin.fromCoordinates(
                prefs[SettingsKeys.CONNECT_MAP_LATITUDE], prefs[SettingsKeys.CONNECT_MAP_LONGITUDE],
            ),
            xrayLogLevel = XrayLogLevel.fromWireValue(prefs[SettingsKeys.XRAY_LOG_LEVEL]),
            xrayDnsLog = prefs[SettingsKeys.XRAY_DNS_LOG] == true,
        )
    }

    val perAppProxyConfigFlow: Flow<PerAppProxyConfig> =
        dataStore.data.map { prefs -> prefs.toPerAppProxyConfig() }.distinctUntilChanged()

    private fun Preferences.toPerAppProxyConfig(): PerAppProxyConfig {
        val proxyPackages = decodePackageSet(this[SettingsKeys.ALLOW_PACKAGES], "allow_packages")
        val bypassPackages = decodePackageSet(this[SettingsKeys.BYPASS_PACKAGES], "bypass_packages")
        val mode = resolvePerAppProxyMode(
            savedModeCode = this[SettingsKeys.PER_APP_PROXY_MODE],
            legacyAllowedPackages = proxyPackages,
        )
        return PerAppProxyConfig(
            mode = mode,
            proxyPackages = proxyPackages,
            bypassPackages = bypassPackages,
        )
    }

    private fun decodePackageSet(raw: String?, keyName: String): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching {
            decodeStringList(raw)
                .asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        }.getOrElse { error ->
            logger.e(TAG, "Failed to decode $keyName, resetting to empty set", error)
            emptySet()
        }
    }

    private fun packageKeyFor(mode: PerAppProxyMode): Preferences.Key<String>? =
        when (mode) {
            PerAppProxyMode.ALL -> null
            PerAppProxyMode.PROXY_SELECTED -> SettingsKeys.ALLOW_PACKAGES
            PerAppProxyMode.BYPASS_SELECTED -> SettingsKeys.BYPASS_PACKAGES
        }

    suspend fun setRoutingMode(mode: RoutingMode) {
        dataStore.edit {
            it[SettingsKeys.ROUTING_MODE] = mode.code
            it[SettingsKeys.RUSSIA_ROUTING_RECOMMENDATION] = RECOMMENDATION_COMPLETED
        }
    }

    suspend fun setDarkMode(darkMode: Theme) {
        dataStore.edit {
            it[SettingsKeys.DARK_MODE] = darkMode.code
        }
    }

    suspend fun setDomainStrategy(domainStrategy: DomainStrategy) {
        dataStore.edit {
            it[SettingsKeys.DOMAIN_STRATEGY] = domainStrategy.code
        }
    }

    /** Absence is evaluated once; pending consent survives process recreation. */
    suspend fun initializeRussiaRoutingRecommendation(language: String) {
        dataStore.edit { prefs ->
            if (prefs[SettingsKeys.RUSSIA_ROUTING_RECOMMENDATION] != null) return@edit
            val untouched = !prefs.hasRoutingChoice()
            prefs[SettingsKeys.RUSSIA_ROUTING_RECOMMENDATION] =
                if (language.substringBefore('-').substringBefore('_').equals("ru", ignoreCase = true) && untouched) {
                    RECOMMENDATION_PENDING
                } else {
                    RECOMMENDATION_COMPLETED
                }
        }
    }

    /** Returns true only when consent actually changed the persisted routes. */
    suspend fun resolveRussiaRoutingRecommendation(accept: Boolean): Boolean {
        var routingChanged = false
        dataStore.edit { prefs ->
            if (prefs[SettingsKeys.RUSSIA_ROUTING_RECOMMENDATION] != RECOMMENDATION_PENDING) return@edit
            // Never overwrite a routing choice made since the recommendation was initialized.
            if (accept && !prefs.hasRoutingChoice()) {
                prefs[SettingsKeys.ROUTING_RULES] = encodeRules(
                    RegionRoutingPreset.RUSSIA.setEnabled(defaultRouteList, true),
                )
                routingChanged = true
            }
            prefs[SettingsKeys.RUSSIA_ROUTING_RECOMMENDATION] = RECOMMENDATION_COMPLETED
        }
        return routingChanged
    }

    private fun Preferences.hasRoutingChoice(): Boolean =
        this[SettingsKeys.ROUTING_RULES] != null || this[SettingsKeys.ROUTING_MODE] != null

    suspend fun setRoutingRules(rules: List<Rule>) {
        val rulesString = encodeRules(rules)
        dataStore.edit {
            it[SettingsKeys.ROUTING_RULES] = rulesString
            it[SettingsKeys.RUSSIA_ROUTING_RECOMMENDATION] = RECOMMENDATION_COMPLETED
        }
    }

    suspend fun setIpV6Enable(enable: Boolean) {
        dataStore.edit {
            it[SettingsKeys.IPV6_ENABLE] = enable
        }
    }

    suspend fun setSocksPort(port: Int) {
        dataStore.edit {
            it[SettingsKeys.SOCKS_PORT] = port
        }
    }

    suspend fun setHttpPort(port: Int) {
        dataStore.edit {
            it[SettingsKeys.HTTP_PORT] = port
        }
    }

    suspend fun setLanHttpProxyEnable(enable: Boolean) {
        dataStore.edit {
            it[SettingsKeys.LAN_HTTP_PROXY_ENABLE] = enable
        }
    }

    suspend fun setDnsOverHttpsServers(servers: String) {
        dataStore.edit {
            it[SettingsKeys.DNS_OVER_HTTPS_SERVERS] = DnsDefaults.parseDohServers(servers).joinToString(",")
        }
    }

    suspend fun setDirectDohServers(servers: String) {
        dataStore.edit {
            it[SettingsKeys.DIRECT_DOH_SERVERS] = DnsDefaults.parseDirectDohServers(servers).joinToString(",")
        }
    }

    suspend fun setDirectDnsOverHttpsEnabled(enable: Boolean) {
        dataStore.edit { prefs ->
            prefs[SettingsKeys.DIRECT_DNS_OVER_HTTPS_ENABLED] = enable
        }
    }

    suspend fun setDeveloperModeEnabled(enable: Boolean) {
        dataStore.edit { prefs ->
            prefs[SettingsKeys.DEVELOPER_MODE_ENABLED] = enable
        }
    }

    suspend fun setDnsOverHttpsEnabled(enable: Boolean) {
        dataStore.edit { prefs ->
            prefs[SettingsKeys.DNS_OVER_HTTPS_ENABLED] = enable
        }
    }

    suspend fun setUdpDnsServers(servers: String) {
        dataStore.edit { prefs ->
            prefs[SettingsKeys.UDP_DNS_SERVERS] = DnsDefaults.parseUdpDnsServers(servers).joinToString(",")
        }
    }

    suspend fun setDirectUdpDnsServers(servers: String) {
        dataStore.edit { prefs ->
            prefs[SettingsKeys.DIRECT_UDP_DNS_SERVERS] = DnsDefaults.parseDirectUdpDnsServers(servers).joinToString(",")
        }
    }

    suspend fun setXrayCoreVersion(version: String) {
        dataStore.edit {
            it[SettingsKeys.XRAY_CORE_VERSION] = version
        }
    }

    suspend fun setDelayTestUrl(url: String) {
        dataStore.edit {
            it[SettingsKeys.DELAY_TEST_URL] = url
        }
    }

    suspend fun setPerAppProxyMode(mode: PerAppProxyMode) {
        dataStore.edit {
            it[SettingsKeys.PER_APP_PROXY_MODE] = mode.code
        }
    }

    suspend fun setPackagesForMode(mode: PerAppProxyMode, packages: Collection<String>) {
        val key = packageKeyFor(mode) ?: return
        val normalized = packages.asSequence().map { it.trim() }.filter { it.isNotEmpty() }.distinct().toList()
        dataStore.edit { prefs ->
            // Materialize mode when upgrading from legacy store so clearing a list does not flip to ALL.
            if (prefs[SettingsKeys.PER_APP_PROXY_MODE] == null) {
                prefs[SettingsKeys.PER_APP_PROXY_MODE] = mode.code
            }
            prefs[key] = encodeStringList(normalized)
        }
    }

    suspend fun clearPackagesForMode(mode: PerAppProxyMode) {
        setPackagesForMode(mode, emptyList())
    }

    suspend fun setPackageSelected(mode: PerAppProxyMode, packageName: String, selected: Boolean) {
        val key = packageKeyFor(mode) ?: return
        val normalizedPkg = packageName.trim()
        if (normalizedPkg.isEmpty()) return
        dataStore.edit { prefs ->
            if (prefs[SettingsKeys.PER_APP_PROXY_MODE] == null) {
                prefs[SettingsKeys.PER_APP_PROXY_MODE] = mode.code
            }
            val current = decodePackageSet(prefs[key], key.name).toMutableList()
            if (selected) {
                if (normalizedPkg !in current) current.add(normalizedPkg)
            } else {
                current.removeAll { it == normalizedPkg }
            }
            logger.i(TAG, "setPackageSelected(${mode.name}, selected=$selected): size=${current.size}")
            prefs[key] = encodeStringList(current)
        }
    }

    suspend fun getPerAppProxyConfig(): PerAppProxyConfig = perAppProxyConfigFlow.first()

    suspend fun setGeoLiteInstall(installed: Boolean) {
        dataStore.edit {
            it[SettingsKeys.GEO_LITE_INSTALL] = installed
        }
    }

    suspend fun setLiveUpdateNotification(enable: Boolean) {
        dataStore.edit {
            it[SettingsKeys.LIVE_UPDATE_NOTIFICATION] = enable
        }
    }

    suspend fun setBootAutoStart(enable: Boolean) {
        dataStore.edit {
            it[SettingsKeys.BOOT_AUTO_START] = enable
        }
    }

    suspend fun setHexTunState(enable: Boolean) {
        dataStore.edit {
            it[SettingsKeys.HEX_TUN_ENABLE] = enable
        }
    }

    suspend fun setHideFromRecentsState(enable: Boolean) {
        dataStore.edit {
            it[SettingsKeys.HIDE_FROM_RECENTS] = enable
        }
    }

    suspend fun setSocksUsername(username: String) {
        dataStore.edit {
            it[SettingsKeys.SOCKS_USERNAME] = username
        }
    }

    suspend fun setSocksPassword(password: String) {
        dataStore.edit {
            it[SettingsKeys.SOCKS_PASSWORD] = password
        }
    }

    suspend fun setSocksListen(address: String) {
        dataStore.edit {
            it[SettingsKeys.SOCKS_LISTEN] = address
        }
    }

    suspend fun setSendHwid(enable: Boolean) {
        dataStore.edit {
            it[SettingsKeys.SEND_HWID] = enable
        }
    }

    suspend fun setHomeScreenWidgetsEnabled(enable: Boolean) {
        dataStore.edit { it[SettingsKeys.HOME_SCREEN_WIDGETS_ENABLED] = enable }
    }

    suspend fun setConnectMapOrigin(origin: ConnectMapOrigin?) {
        dataStore.edit { prefs ->
            if (origin == null) {
                prefs.remove(SettingsKeys.CONNECT_MAP_LATITUDE)
                prefs.remove(SettingsKeys.CONNECT_MAP_LONGITUDE)
            } else {
                prefs[SettingsKeys.CONNECT_MAP_LATITUDE] = origin.latitude
                prefs[SettingsKeys.CONNECT_MAP_LONGITUDE] = origin.longitude
            }
        }
    }

    suspend fun setConnectMapHttpExitEnabled(enable: Boolean, cityDatabaseInstalled: Boolean) {
        dataStore.edit {
            it[SettingsKeys.CONNECT_MAP_HTTP_EXIT_ENABLED] = enable
            if (!enable && !cityDatabaseInstalled) it[SettingsKeys.CONNECT_MAP_ENABLED] = false
        }
    }

    suspend fun setConnectMapEnabled(
        enable: Boolean,
        cityDatabaseInstalled: Boolean,
        httpExitSupported: Boolean,
    ) {
        dataStore.edit {
            it[SettingsKeys.CONNECT_MAP_ENABLED] = enable && (
                cityDatabaseInstalled || httpExitSupported && it[SettingsKeys.CONNECT_MAP_HTTP_EXIT_ENABLED] == true
            )
        }
    }

    suspend fun disableConnectMapIfUnavailable(cityDatabaseInstalled: Boolean, httpExitSupported: Boolean) {
        dataStore.edit {
            if (!cityDatabaseInstalled && !(httpExitSupported && it[SettingsKeys.CONNECT_MAP_HTTP_EXIT_ENABLED] == true)) {
                it[SettingsKeys.CONNECT_MAP_ENABLED] = false
            }
        }
    }

    suspend fun setAgentFunctionsEnabled(enable: Boolean) {
        dataStore.edit {
            it[SettingsKeys.AGENT_FUNCTIONS_ENABLED] = enable
        }
    }

    suspend fun setSubscriptionUserAgent(userAgent: String) {
        val sanitized = userAgent.replace("\r", "").replace("\n", "").trim()
        dataStore.edit {
            it[SettingsKeys.SUBSCRIPTION_USER_AGENT] = sanitized
        }
    }

    suspend fun setXrayLogLevel(level: XrayLogLevel) {
        dataStore.edit {
            it[SettingsKeys.XRAY_LOG_LEVEL] = level.wireValue
        }
    }

    suspend fun setXrayDnsLog(enable: Boolean) {
        dataStore.edit {
            it[SettingsKeys.XRAY_DNS_LOG] = enable
        }
    }

    override suspend fun getConfigParserSettings(): ConfigParserSettings {
        val settings = settingsFlow.first()
        return ConfigParserSettings(
            socksListen = settings.socksListen,
            socksPort = settings.socksPort,
            socksUserName = settings.socksUserName,
            socksPassword = settings.socksPassword,
            lanHttpProxyEnable = settings.lanHttpProxyEnable,
            httpPort = settings.httpPort,
            ipV6Enable = settings.ipV6Enable,
            domainStrategy = settings.domainStrategy,
            routingRules = settings.routingRules,
            routingMode = settings.routingMode,
            geoLiteInstall = settings.geoLiteInstall,
            dnsOverHttpsEnabled = settings.dnsOverHttpsEnabled,
            dnsOverHttpsServers = settings.dnsOverHttpsServers,
            directDnsOverHttpsEnabled = settings.directDnsOverHttpsEnabled,
            directDohServers = settings.directDohServers,
            udpDnsServers = settings.udpDnsServers,
            directUdpDnsServers = settings.directUdpDnsServers,
            xrayLogLevel = settings.xrayLogLevel,
            xrayDnsLog = settings.xrayDnsLog,
        )
    }
}
