package com.android.xrayfa.shared.navigation

import com.android.xrayfa.agent.AgentScreen
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.childContext
import com.arkivanov.decompose.router.pages.ChildPages
import com.arkivanov.decompose.router.pages.Pages
import com.arkivanov.decompose.router.pages.PagesNavigation
import com.arkivanov.decompose.router.pages.childPages
import com.arkivanov.decompose.router.pages.select
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.router.stack.navigate
import com.arkivanov.decompose.router.stack.replaceAll
import com.arkivanov.decompose.value.Value

class DefaultRootComponent(
    componentContext: ComponentContext,
    private val homeComponentFactory: HomeComponentFactory = defaultHomeComponentFactory(),
    private val configComponentFactory: ConfigComponentFactory = defaultConfigComponentFactory(),
    private val settingsComponentFactory: SettingsComponentFactory = defaultSettingsComponentFactory(),
    private val subscriptionComponentFactory: SubscriptionComponentFactory = defaultSubscriptionComponentFactory(),
) : RootComponent,
    ComponentContext by componentContext {
    private val navigation = PagesNavigation<RootTab>()
    private val stackNavigation = StackNavigation<RootStackConfig>()

    override val settingsComponent: SettingsComponent =
        settingsComponentFactory(childContext("settings"))

    override val pages: Value<ChildPages<RootTab, RootComponent.Child>> =
        childPages(
            source = navigation,
            serializer = RootTab.serializer(),
            initialPages = {
                Pages(
                    items = listOf(RootTab.Config, RootTab.Home),
                    selectedIndex = RootTab.Home.ordinal,
                )
            },
        ) { tab, childContext ->
            when (tab) {
                RootTab.Config ->
                    RootComponent.Child.Config(
                        configComponentFactory(childContext),
                    )
                RootTab.Home ->
                    RootComponent.Child.Home(
                        homeComponentFactory(childContext),
                    )
            }
        }

    override val stack =
        childStack(
            source = stackNavigation,
            serializer = RootStackConfig.serializer(),
            initialStack = { listOf(RootStackConfig.Idle) },
            handleBackButton = false,
            childFactory = { config, childContext ->
                when (config) {
                    RootStackConfig.Idle -> RootComponent.StackChild.Idle
                    RootStackConfig.Settings -> RootComponent.StackChild.Settings
                    RootStackConfig.Subscriptions ->
                        RootComponent.StackChild.Subscriptions(subscriptionComponentFactory(childContext))
                    is RootStackConfig.QrScanner -> RootComponent.StackChild.QrScanner(config.target)
                    RootStackConfig.Apps -> RootComponent.StackChild.Apps
                    RootStackConfig.AppsSearch -> RootComponent.StackChild.AppsSearch
                    RootStackConfig.Logcat -> RootComponent.StackChild.Logcat
                    RootStackConfig.ConnectMap -> RootComponent.StackChild.ConnectMap
                    RootStackConfig.DnsSettings -> RootComponent.StackChild.DnsSettings
                    RootStackConfig.RouteSettings -> RootComponent.StackChild.RouteSettings
                    RootStackConfig.Search -> RootComponent.StackChild.Search
                    is RootStackConfig.NodeEdit -> RootComponent.StackChild.NodeEdit(config.nodeId)
                    is RootStackConfig.JsonConfigEdit ->
                        RootComponent.StackChild.JsonConfigEdit(config.nodeId, config.sourceNodeId)
                }
            },
        )

    private fun sameDestination(a: RootStackConfig, b: RootStackConfig): Boolean =
        when {
            a is RootStackConfig.NodeEdit && b is RootStackConfig.NodeEdit -> a.nodeId == b.nodeId
            a is RootStackConfig.NodeEdit || b is RootStackConfig.NodeEdit -> false
            a is RootStackConfig.QrScanner && b is RootStackConfig.QrScanner -> true
            else -> a == b
        }

    /**
     * Brings [config] to the top, dropping it (and everything above it) from its old slot,
     * then pushes it. `Idle` stays at the bottom.
     */
    private fun bringOrPush(config: RootStackConfig) {
        stackNavigation.navigate { current ->
            val base = if (current.firstOrNull() is RootStackConfig.Idle) current else listOf(RootStackConfig.Idle) + current
            val existingIndex = base.indexOfFirst { sameDestination(it, config) }
            if (existingIndex >= 0) {
                base.take(existingIndex + 1)
            } else {
                base + config
            }
        }
    }

    /**
     * Settings-only destinations: sit on top of Settings when the user came from there,
     * otherwise they own the stack so a shortcut does not bury them under
     * Subscriptions / node edit.
     */
    private fun pushOnSettingsOrIdle(config: RootStackConfig) {
        if (stack.value.active.configuration is RootStackConfig.Settings) {
            bringOrPush(config)
        } else {
            stackNavigation.replaceAll(RootStackConfig.Idle, config)
        }
    }

    private fun clearStack() {
        stackNavigation.replaceAll(RootStackConfig.Idle)
    }

    private fun isSubscriptionsActive(): Boolean =
        stack.value.active.configuration is RootStackConfig.Subscriptions

    override fun selectTab(index: Int) {
        clearStack()
        navigation.select(index = index)
    }

    override fun onPageSelected(index: Int) {
        if (stack.value.active.configuration !is RootStackConfig.Idle) return
        navigation.select(index = index)
    }

    override fun openSettings() = bringOrPush(RootStackConfig.Settings)
    override fun openSubscriptions() {
        bringOrPush(RootStackConfig.Subscriptions)
        navigation.select(index = RootTab.Config.ordinal)
    }

    override fun openQrScanner(target: QrScanTarget) {
        when (target) {
            QrScanTarget.Node -> {
                navigation.select(index = RootTab.Config.ordinal)
                stackNavigation.replaceAll(
                    RootStackConfig.Idle,
                    RootStackConfig.QrScanner(QrScanTarget.Node),
                )
            }
            QrScanTarget.Subscription -> {
                val activeConfig = stack.value.active.configuration
                val backTopConfig = stack.value.backStack.lastOrNull()?.configuration
                if (
                    activeConfig is RootStackConfig.QrScanner &&
                    activeConfig.target == QrScanTarget.Subscription &&
                    backTopConfig is RootStackConfig.Subscriptions
                ) {
                    // Already scanning in Subscription mode atop Subscriptions.
                } else if (isSubscriptionsActive()) {
                    stackNavigation.navigate { current ->
                        val base =
                            if (current.firstOrNull() is RootStackConfig.Idle) {
                                current
                            } else {
                                listOf(RootStackConfig.Idle) + current
                            }
                        base.filterNot { it is RootStackConfig.QrScanner } +
                            RootStackConfig.QrScanner(QrScanTarget.Subscription)
                    }
                } else {
                    stackNavigation.replaceAll(
                        RootStackConfig.Idle,
                        RootStackConfig.Subscriptions,
                        RootStackConfig.QrScanner(QrScanTarget.Subscription),
                    )
                }
            }
        }
    }

    override fun onQrScanResult(target: QrScanTarget, rawText: String) {
        val active = stack.value.active.configuration as? RootStackConfig.QrScanner ?: return
        if (active.target != target) return
        navigateBack()
        when (target) {
            QrScanTarget.Subscription -> {
                val subscriptionComponent =
                    (stack.value.active.instance as? RootComponent.StackChild.Subscriptions)?.component
                        ?: stack.value.backStack
                            .lastOrNull { it.instance is RootComponent.StackChild.Subscriptions }
                            ?.let { (it.instance as? RootComponent.StackChild.Subscriptions)?.component }
                subscriptionComponent?.onQrScanResult(rawText)
            }
            QrScanTarget.Node -> {
                val configComponent =
                    pages.value.items.firstNotNullOfOrNull {
                        (it.instance as? RootComponent.Child.Config)?.component
                    }
                configComponent?.onImportFromQr(rawText)
            }
        }
    }

    override fun openAppsSearch() = bringOrPush(RootStackConfig.AppsSearch)
    override fun openApps() = pushOnSettingsOrIdle(RootStackConfig.Apps)
    override fun openLogcat() = pushOnSettingsOrIdle(RootStackConfig.Logcat)
    override fun openConnectMap() {
        if (stack.value.active.configuration is RootStackConfig.ConnectMap) return
        pushOnSettingsOrIdle(RootStackConfig.ConnectMap)
    }
    override fun openDnsSettings() {
        if (stack.value.active.configuration is RootStackConfig.DnsSettings) return
        pushOnSettingsOrIdle(RootStackConfig.DnsSettings)
    }
    override fun openRouteSettings() = pushOnSettingsOrIdle(RootStackConfig.RouteSettings)
    override fun openNodeEdit(nodeId: Int) = bringOrPush(RootStackConfig.NodeEdit(nodeId))
    override fun openJsonConfigEdit(nodeId: Int, sourceNodeId: Int) =
        bringOrPush(RootStackConfig.JsonConfigEdit(nodeId, sourceNodeId))
    override fun openSearch() {
        bringOrPush(RootStackConfig.Search)
        navigation.select(index = RootTab.Config.ordinal)
    }

    override fun navigateBack() {
        stackNavigation.navigate { current ->
            if (current.size <= 1) current else current.dropLast(1)
        }
    }

    override fun openAgentScreen(screen: AgentScreen) {
        val target = screen.toRootNavigation()
        when (val dest = target.stack) {
            RootStackConfig.Idle -> target.tab?.let { selectTab(it) }
            RootStackConfig.Subscriptions -> openSubscriptions()
            RootStackConfig.Settings -> openSettings()
            RootStackConfig.Apps -> openApps()
            RootStackConfig.AppsSearch -> openAppsSearch()
            RootStackConfig.ConnectMap -> openConnectMap()
            RootStackConfig.DnsSettings -> openDnsSettings()
            RootStackConfig.RouteSettings -> openRouteSettings()
            is RootStackConfig.QrScanner -> openQrScanner(dest.target)
            RootStackConfig.Logcat -> openLogcat()
            RootStackConfig.Search -> openSearch()
            is RootStackConfig.NodeEdit -> openNodeEdit(dest.nodeId)
            is RootStackConfig.JsonConfigEdit -> openJsonConfigEdit(dest.nodeId, dest.sourceNodeId)
        }
    }
}
