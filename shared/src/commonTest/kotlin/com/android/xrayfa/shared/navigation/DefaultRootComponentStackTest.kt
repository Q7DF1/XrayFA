package com.android.xrayfa.shared.navigation

import com.android.xrayfa.agent.AgentScreen
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.resume
import kotlin.test.Test
import kotlin.test.assertEquals

class DefaultRootComponentStackTest {
    private fun active(component: DefaultRootComponent): RootStackConfig =
        component.stack.value.active.configuration

    private fun configs(component: DefaultRootComponent): List<RootStackConfig> =
        component.stack.value.items.map { it.configuration }

    @Test
    fun startsOnIdle() {
        val root = testRootComponent()
        assertEquals(listOf(RootStackConfig.Idle), configs(root))
    }

    @Test
    fun settingsThenAppsThenBackReturnsToSettings() {
        val root = testRootComponent()
        root.openSettings()
        root.openApps()
        assertEquals(RootStackConfig.Apps, active(root))
        root.navigateBack()
        assertEquals(RootStackConfig.Settings, active(root))
        root.navigateBack()
        assertEquals(RootStackConfig.Idle, active(root))
    }

    @Test
    fun appsSearchKeepsAppListUnderneathAndDoesNotDuplicate() {
        val root = testRootComponent()
        root.openSettings()
        root.openApps()
        root.openAppsSearch()
        root.openAppsSearch()
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.Settings, RootStackConfig.Apps, RootStackConfig.AppsSearch),
            configs(root),
        )
        root.navigateBack()
        assertEquals(RootStackConfig.Apps, active(root))
        root.navigateBack()
        assertEquals(RootStackConfig.Settings, active(root))
    }

    @Test
    fun secondOpenSettingsDoesNotStackTwice() {
        val root = testRootComponent()
        root.openSettings()
        root.openApps()
        root.openSettings()
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.Settings),
            configs(root),
        )
    }

    @Test
    fun navigateBackOnIdleIsNoOp() {
        val root = testRootComponent()
        root.navigateBack()
        assertEquals(listOf(RootStackConfig.Idle), configs(root))
    }

    @Test
    fun nodeEditPopsOnBack() {
        val root = testRootComponent()
        root.openNodeEdit(0)
        assertEquals(RootStackConfig.NodeEdit(0), active(root))
        root.navigateBack()
        assertEquals(RootStackConfig.Idle, active(root))
    }

    @Test
    fun qrOnSubscriptionsDoesNotClearSubscriptions() {
        val root = testRootComponent()
        root.openSubscriptions()
        root.openQrScanner(QrScanTarget.Subscription)
        assertEquals(
            listOf(
                RootStackConfig.Idle,
                RootStackConfig.Subscriptions,
                RootStackConfig.QrScanner(QrScanTarget.Subscription),
            ),
            configs(root),
        )
        assertEquals(RootTab.Config, root.pages.value.items[root.pages.value.selectedIndex].configuration)
    }

    @Test
    fun subscriptionQrFromNonSubscriptionsOrPriorNodeScannerPreservesSubscriptions() {
        val root = testRootComponent()
        // Opening Subscription QR directly from Idle synthesizes Subscriptions underneath.
        root.openQrScanner(QrScanTarget.Subscription)
        assertEquals(
            listOf(
                RootStackConfig.Idle,
                RootStackConfig.Subscriptions,
                RootStackConfig.QrScanner(QrScanTarget.Subscription),
            ),
            configs(root),
        )

        // Prior Node scanner on stack followed by Subscriptions -> Subscription QR must NOT drop Subscriptions.
        root.openQrScanner(QrScanTarget.Node)
        root.openSubscriptions()
        root.openQrScanner(QrScanTarget.Subscription)
        assertEquals(
            listOf(
                RootStackConfig.Idle,
                RootStackConfig.Subscriptions,
                RootStackConfig.QrScanner(QrScanTarget.Subscription),
            ),
            configs(root),
        )
    }

    @Test
    fun nodeQrScannerClearsSubscriptionsAndSettingsStack() {
        val root = testRootComponent()
        root.openSubscriptions()
        root.openQrScanner(QrScanTarget.Node)
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.QrScanner(QrScanTarget.Node)),
            configs(root),
        )

        root.openSettings()
        root.openQrScanner(QrScanTarget.Node)
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.QrScanner(QrScanTarget.Node)),
            configs(root),
        )
        assertEquals(RootTab.Config, root.pages.value.items[root.pages.value.selectedIndex].configuration)
    }

    @Test
    fun qrScanResultRoutesToSubscriptionOrConfigAndIgnoresStaleAndCrossModeCallbacks() {
        val fakeConfig = FakeConfigComponent()
        val fakeSub = FakeSubscriptionComponent()
        val root = DefaultRootComponent(
            componentContext = DefaultComponentContext(
                lifecycle = LifecycleRegistry().also { it.resume() },
            ),
            homeComponentFactory = { FakeHomeComponent() },
            configComponentFactory = { fakeConfig },
            settingsComponentFactory = { FakeSettingsComponent() },
            subscriptionComponentFactory = { fakeSub },
        )

        root.openSubscriptions()
        root.openQrScanner(QrScanTarget.Subscription)
        // Cross-mode callback (Node) while active scanner is Subscription must be ignored.
        root.onQrScanResult(QrScanTarget.Node, "vless://00000000-0000-0000-0000-000000000001@example.com:443#Node")
        assertEquals(emptyList(), fakeConfig.importedQrLinks)
        assertEquals(RootStackConfig.QrScanner(QrScanTarget.Subscription), active(root))

        root.onQrScanResult(QrScanTarget.Subscription, "https://sub.example.com/api#Demo")
        assertEquals(listOf("https://sub.example.com/api#Demo"), fakeSub.scannedQrResults)
        assertEquals(listOf(RootStackConfig.Idle, RootStackConfig.Subscriptions), configs(root))

        // Late/stale callback after QrScanner is already popped must not pop Subscriptions or re-deliver.
        root.onQrScanResult(QrScanTarget.Subscription, "https://sub.example.com/stale")
        assertEquals(listOf("https://sub.example.com/api#Demo"), fakeSub.scannedQrResults)
        assertEquals(listOf(RootStackConfig.Idle, RootStackConfig.Subscriptions), configs(root))

        // Switching live Subscription scanner to Node scanner ignores late Subscription callback.
        root.openQrScanner(QrScanTarget.Subscription)
        root.openQrScanner(QrScanTarget.Node)
        root.onQrScanResult(QrScanTarget.Subscription, "https://sub.example.com/race")
        assertEquals(listOf("https://sub.example.com/api#Demo"), fakeSub.scannedQrResults)
        assertEquals(RootStackConfig.QrScanner(QrScanTarget.Node), active(root))

        root.onQrScanResult(QrScanTarget.Node, "vless://00000000-0000-0000-0000-000000000001@example.com:443#Node")
        assertEquals(
            listOf("vless://00000000-0000-0000-0000-000000000001@example.com:443#Node"),
            fakeConfig.importedQrLinks,
        )
        assertEquals(listOf(RootStackConfig.Idle), configs(root))
    }

    @Test
    fun selectTabClearsStack() {
        val root = testRootComponent()
        root.openSettings()
        root.selectTab(RootTab.Home)
        assertEquals(listOf(RootStackConfig.Idle), configs(root))
    }

    @Test
    fun appsOpenedOutsideSettingsOwnsTheStack() {
        val root = testRootComponent()
        root.openSubscriptions()
        root.openApps()
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.Apps),
            configs(root),
        )
    }

    @Test
    fun routeSettingsOpenedOverNodeEditOwnsTheStack() {
        val root = testRootComponent()
        root.openNodeEdit(3)
        root.openRouteSettings()
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.RouteSettings),
            configs(root),
        )
    }

    @Test
    fun agentAppsShortcutPushesOnIdle() {
        val root = testRootComponent()
        root.openAgentScreen(AgentScreen.Apps)
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.Apps),
            configs(root),
        )
    }

    @Test
    fun nodeEditOfDifferentIdsStacksWhileSameIdStaysOnce() {
        val root = testRootComponent()
        root.openNodeEdit(5)
        root.openNodeEdit(5)
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.NodeEdit(5)),
            configs(root),
        )
        root.openNodeEdit(7)
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.NodeEdit(5), RootStackConfig.NodeEdit(7)),
            configs(root),
        )
        root.navigateBack()
        assertEquals(RootStackConfig.NodeEdit(5), active(root))
    }

    @Test
    fun qrScannerBackReturnsToSubscriptions() {
        val root = testRootComponent()
        root.openSubscriptions()
        root.openQrScanner(QrScanTarget.Subscription)
        root.navigateBack()
        assertEquals(RootStackConfig.Subscriptions, active(root))
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.Subscriptions),
            configs(root),
        )
    }

    @Test
    fun pageSelectedWhileStackIsOpenKeepsTheStack() {
        val root = testRootComponent()
        root.openSettings()
        val selectedBefore = root.pages.value.selectedIndex
        root.onPageSelected(RootTab.Config.ordinal)
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.Settings),
            configs(root),
        )
        assertEquals(selectedBefore, root.pages.value.selectedIndex)
    }

    @Test
    fun openSearchPushesOnIdleAndSelectsConfigTab() {
        val root = testRootComponent()
        root.openSearch()
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.Search),
            configs(root),
        )
        assertEquals(
            RootTab.Config,
            root.pages.value.items[root.pages.value.selectedIndex].configuration,
        )
    }

    @Test
    fun searchPopsOnBack() {
        val root = testRootComponent()
        root.openSearch()
        root.navigateBack()
        assertEquals(RootStackConfig.Idle, active(root))
    }

    @Test
    fun secondOpenSearchDoesNotStackTwice() {
        val root = testRootComponent()
        root.openSearch()
        root.openSearch()
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.Search),
            configs(root),
        )
    }

    @Test
    fun selectTabClearsSearch() {
        val root = testRootComponent()
        root.openSearch()
        root.selectTab(RootTab.Home)
        assertEquals(listOf(RootStackConfig.Idle), configs(root))
    }
    @Test
    fun connectMapReturnsToSettingsAndDoesNotDuplicate() {
        val root = testRootComponent()
        root.openSettings()
        root.openConnectMap()
        root.openConnectMap()
        assertEquals(
            listOf(RootStackConfig.Idle, RootStackConfig.Settings, RootStackConfig.ConnectMap),
            configs(root),
        )
        root.navigateBack()
        assertEquals(RootStackConfig.Settings, active(root))
        root.navigateBack()
        assertEquals(RootStackConfig.Idle, active(root))
    }

    @Test
    fun connectMapOpenedOutsideSettingsOwnsTheStack() {
        val root = testRootComponent()
        root.openNodeEdit(3)
        root.openConnectMap()
        assertEquals(listOf(RootStackConfig.Idle, RootStackConfig.ConnectMap), configs(root))
        root.navigateBack()
        assertEquals(RootStackConfig.Idle, active(root))
    }

    @Test
    fun connectMapAndQrScannerDestinationsCanBeRestored() {
        val json = kotlinx.serialization.json.Json
        val encoded = json.encodeToString(RootStackConfig.serializer(), RootStackConfig.ConnectMap)
        assertEquals(RootStackConfig.ConnectMap, json.decodeFromString(RootStackConfig.serializer(), encoded))

        val subScanner = RootStackConfig.QrScanner(QrScanTarget.Subscription)
        val encodedScanner = json.encodeToString(RootStackConfig.serializer(), subScanner)
        assertEquals(subScanner, json.decodeFromString(RootStackConfig.serializer(), encodedScanner))

        val forkJson = RootStackConfig.JsonConfigEdit(nodeId = 0, sourceNodeId = 7)
        val encodedFork = json.encodeToString(RootStackConfig.serializer(), forkJson)
        assertEquals(forkJson, json.decodeFromString(RootStackConfig.serializer(), encodedFork))
    }

    @Test
    fun jsonConfigForkKeepsDistinctSourceNodeDestinationAndPopsCleanly() {
        val root = testRootComponent()
        root.openNodeEdit(7)
        root.openJsonConfigEdit(nodeId = 0, sourceNodeId = 7)
        root.openJsonConfigEdit(nodeId = 0, sourceNodeId = 7)
        root.openJsonConfigEdit(nodeId = 0, sourceNodeId = 8)
        assertEquals(
            listOf(
                RootStackConfig.Idle,
                RootStackConfig.NodeEdit(7),
                RootStackConfig.JsonConfigEdit(nodeId = 0, sourceNodeId = 7),
                RootStackConfig.JsonConfigEdit(nodeId = 0, sourceNodeId = 8),
            ),
            configs(root),
        )
        root.navigateBack()
        assertEquals(RootStackConfig.JsonConfigEdit(nodeId = 0, sourceNodeId = 7), active(root))
        root.navigateBack()
        assertEquals(RootStackConfig.NodeEdit(7), active(root))
    }

}
