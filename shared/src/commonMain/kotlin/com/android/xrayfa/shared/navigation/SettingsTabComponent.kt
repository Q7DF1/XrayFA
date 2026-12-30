package com.android.xrayfa.shared.navigation

import com.android.xrayfa.common.config.XrayLogLevel
import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.Rule
import com.android.xrayfa.datastore.ConnectMapOrigin
import com.android.xrayfa.datastore.SettingsState
import com.arkivanov.decompose.value.Value

data class GeoLiteDownloadState(
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val vpnConnected: Boolean = false,
    val downloadSupported: Boolean = true,
)

data class CityDatabaseState(
    val installed: Boolean = false,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val failed: Boolean = false,
)

interface SettingsComponent {
    fun onInitializeRussiaRoutingRecommendation(language: String)
    fun onResolveRussiaRoutingRecommendation(accept: Boolean)
    val cityDatabase: Value<CityDatabaseState>
    fun onDownloadCityDatabase()
    fun onCancelCityDatabaseDownload()

    val state: Value<SettingsState>
    val geoLiteDownload: Value<GeoLiteDownloadState>

    fun onSetTheme(themeCode: Int)

    fun onSetBootAutoStart(enable: Boolean)

    fun onSetConnectMapOrigin(origin: ConnectMapOrigin?)

    fun onSetConnectMapHttpExitEnabled(enable: Boolean)

    fun onSetConnectMapEnabled(enable: Boolean)

    fun onSetAgentFunctionsEnabled(enable: Boolean)

    fun onSetHomeScreenWidgetsEnabled(enable: Boolean)

    fun onSetHideFromRecents(enable: Boolean)

    fun onSetLanSocksProxyEnable(enable: Boolean)

    fun onSetLanHttpProxyEnable(enable: Boolean)

    fun onSetSendHwid(enable: Boolean)

    fun onSetSubscriptionUserAgent(userAgent: String)

    fun onSetSocksPort(port: Int)

    fun onSetHttpPort(port: Int)

    fun onSetSocksUsername(username: String)

    fun onSetSocksPassword(password: String)

    fun onEnableDeveloperMode()

    fun onExitDeveloperMode()

    fun onSetDnsOverHttpsEnabled(enable: Boolean)

    fun onSetDnsOverHttpsServers(servers: String)

    fun onSetDirectDnsOverHttpsEnabled(enable: Boolean)

    fun onSetDirectDohServers(servers: String)

    fun onSetUdpDnsServers(servers: String)

    fun onSetDirectUdpDnsServers(servers: String)

    fun onSetIpV6Enable(enable: Boolean)

    fun onSetDelayTestUrl(url: String)

    fun onSetRoutingMode(mode: RoutingMode)

    fun onSetDomainStrategy(strategy: DomainStrategy)

    fun onSetRoutingRules(rules: List<Rule>)

    fun onSetXrayLogLevel(level: XrayLogLevel)

    fun onSetXrayDnsLog(enable: Boolean)

    fun onDownloadGeoLite()
    fun onCancelGeoLiteDownload()
}

/** Typealias for tab naming consistency with [HomeTabComponent]. */
typealias SettingsTabComponent = SettingsComponent
