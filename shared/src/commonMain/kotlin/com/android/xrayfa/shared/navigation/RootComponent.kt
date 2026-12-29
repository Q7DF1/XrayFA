package com.android.xrayfa.shared.navigation

import com.android.xrayfa.agent.AgentScreen
import com.arkivanov.decompose.router.pages.ChildPages
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.value.Value
import com.arkivanov.essenty.backhandler.BackHandlerOwner

interface RootComponent : BackHandlerOwner {
    val pages: Value<ChildPages<RootTab, Child>>

    val stack: Value<ChildStack<RootStackConfig, StackChild>>

    val settingsComponent: SettingsComponent

    fun selectTab(index: Int)

    fun selectTab(tab: RootTab) {
        selectTab(tab.ordinal)
    }

    /** Pager swipe/sync. Must not clear the stack (unlike [selectTab] from the bottom nav). */
    fun onPageSelected(index: Int)

    fun openSettings()

    fun openSubscriptions()

    fun openQrScanner(target: QrScanTarget = QrScanTarget.Node)

    fun onQrScanResult(target: QrScanTarget, rawText: String)

    fun openAppsSearch()

    fun openApps()

    fun openLogcat()

    fun openConnectMap()

    fun openDnsSettings()

    fun openRouteSettings()

    fun openNodeEdit(nodeId: Int)
    fun openJsonConfigEdit(nodeId: Int = 0, sourceNodeId: Int = 0)

    fun openSearch()

    fun navigateBack()

    fun openAgentScreen(screen: AgentScreen)

    sealed class Child {
        class Config(val component: ConfigComponent) : Child()

        class Home(val component: HomeComponent) : Child()
    }

    sealed class StackChild {
        data object Idle : StackChild()
        data object Settings : StackChild()
        class Subscriptions(val component: SubscriptionComponent) : StackChild()
        class QrScanner(val target: QrScanTarget) : StackChild()
        data object Apps : StackChild()
        data object AppsSearch : StackChild()
        data object Logcat : StackChild()
        data object ConnectMap : StackChild()
        data object DnsSettings : StackChild()
        data object RouteSettings : StackChild()
        data object Search : StackChild()
        class NodeEdit(val nodeId: Int) : StackChild()
        class JsonConfigEdit(val nodeId: Int, val sourceNodeId: Int = 0) : StackChild()
    }
}
