package com.android.xrayfa.shared.navigation

import com.android.xrayfa.agent.AgentScreen
import kotlinx.serialization.Serializable

@Serializable
enum class QrScanTarget {
    Node,
    Subscription,
}

@Serializable
sealed interface RootStackConfig {
    @Serializable data object Idle : RootStackConfig
    @Serializable data object Settings : RootStackConfig
    @Serializable data object Subscriptions : RootStackConfig
    @Serializable data class QrScanner(val target: QrScanTarget = QrScanTarget.Node) : RootStackConfig
    @Serializable data object Apps : RootStackConfig
    @Serializable data object AppsSearch : RootStackConfig
    @Serializable data object Logcat : RootStackConfig
    @Serializable data object ConnectMap : RootStackConfig
    @Serializable data object DnsSettings : RootStackConfig
    @Serializable data object RouteSettings : RootStackConfig
    @Serializable data object Search : RootStackConfig
    @Serializable data class NodeEdit(val nodeId: Int) : RootStackConfig
    @Serializable data class JsonConfigEdit(val nodeId: Int = 0, val sourceNodeId: Int = 0) : RootStackConfig
}

data class RootNavigationTarget(
    val tab: RootTab? = null,
    val stack: RootStackConfig = RootStackConfig.Idle,
)

fun AgentScreen.toRootNavigation(): RootNavigationTarget =
    when (this) {
        AgentScreen.Home -> RootNavigationTarget(tab = RootTab.Home, stack = RootStackConfig.Idle)
        AgentScreen.Config -> RootNavigationTarget(tab = RootTab.Config, stack = RootStackConfig.Idle)
        AgentScreen.Subscriptions ->
            RootNavigationTarget(tab = RootTab.Config, stack = RootStackConfig.Subscriptions)
        AgentScreen.Settings -> RootNavigationTarget(stack = RootStackConfig.Settings)
        AgentScreen.Apps -> RootNavigationTarget(stack = RootStackConfig.Apps)
        AgentScreen.RouteSettings -> RootNavigationTarget(stack = RootStackConfig.RouteSettings)
    }
