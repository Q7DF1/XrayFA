package com.android.xrayfa

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.xrayfa.common.routing.BuiltInRoutePreset
import com.android.xrayfa.common.routing.RouteRuleEntry
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.Rule
import com.android.xrayfa.common.routing.buildRouteRuleEntries
import com.android.xrayfa.common.routing.decodeRules
import com.android.xrayfa.common.routing.defaultRouteList
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.shared.navigation.SettingsComponent
import com.android.xrayfa.shared.navigation.defaultSettingsComponentFactory
import com.android.xrayfa.shared.ui.settings.RouteSettingsUiLabels
import com.android.xrayfa.shared.ui.settings.SharedRouteSettingsScreen
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.destroy
import com.arkivanov.essenty.lifecycle.resume
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule as JUnitRule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.mp.KoinPlatform

/** Run with -PAPPLICATION_ID=com.android.xrayfa.nodetest to verify unified preset+custom drag reordering. */
@RunWith(AndroidJUnit4::class)
class RouteSettingsInteractionTest {
    @get:JUnitRule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val settings get() = KoinPlatform.getKoin().get<SettingsRepository>()

    @Before
    fun requireIsolatedPackage() {
        assumeTrue(context.packageName == "com.android.xrayfa.nodetest")
    }

    @Test
    fun unifiedPresetAndCustomRulesCanBeDragReorderedAndPersisted() {
        val originalSettings = runBlocking { settings.settingsFlow.first() }
        val customRule = Rule(domain = listOf("full:alpha.example"), outboundTag = "proxy", ruleTag = "Rule Alpha")
        runBlocking {
            settings.setRoutingMode(RoutingMode.ROUTE)
            // Initial active order: Telegram -> China -> Block Ads -> Rule Alpha (followed by disabled Russia)
            settings.setRoutingRules(defaultRouteList + listOf(customRule))
        }

        val lifecycle = LifecycleRegistry()
        lateinit var component: SettingsComponent
        compose.runOnUiThread {
            lifecycle.resume()
            component = defaultSettingsComponentFactory()(DefaultComponentContext(lifecycle))
        }
        val labels = RouteSettingsUiLabels()
        try {
            compose.setContent {
                MaterialTheme {
                    SharedRouteSettingsScreen(component = component, labels = labels)
                }
            }
            compose.waitUntil(5_000) {
                component.state.value.routingRules.contains("Rule Alpha")
            }
            compose.waitForIdle()

            // Scroll past the entire unified Routing Rules card so Rule Alpha sits well above the FAB.
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(labels.routingRulesDragHint))
            compose.waitForIdle()

            // Target the unmerged left drag handles (ListItem merges descendants into the full row).
            val customHandle = compose.onNodeWithContentDescription(
                "${labels.dragToReorderLabel}: Rule Alpha",
                useUnmergedTree = true,
            )
            val chinaHandle = compose.onNodeWithContentDescription(
                "${labels.dragToReorderLabel}: ${labels.bypassChinaLabel}",
                useUnmergedTree = true,
            )
            val customBounds = customHandle.fetchSemanticsNode().boundsInRoot
            val chinaBounds = chinaHandle.fetchSemanticsNode().boundsInRoot
            val dragDeltaY = (chinaBounds.top - customBounds.center.y) - 40f

            customHandle.performTouchInput {
                down(center)
                val steps = 8
                repeat(steps) {
                    moveBy(Offset(0f, dragDeltaY / steps), delayMillis = 30)
                }
                up()
            }
            compose.waitForIdle()

            val finalActive = runBlocking {
                // Allow DataStore write coroutine to flush.
                kotlinx.coroutines.delay(500)
                buildRouteRuleEntries(decodeRules(settings.settingsFlow.first().routingRules))
                    .filter { it.enabled }
            }
            val alphaIdx = finalActive.indexOfFirst { it is RouteRuleEntry.Custom && it.rule.ruleTag == "Rule Alpha" }
            val chinaIdx = finalActive.indexOfFirst { it is RouteRuleEntry.Preset && it.preset == BuiltInRoutePreset.BYPASS_CHINA }
            assertTrue(
                "Expected Rule Alpha before Bypass Mainland China (customBounds=$customBounds, chinaBounds=$chinaBounds, dragDeltaY=$dragDeltaY, finalActive=$finalActive)",
                alphaIdx in 0 until chinaIdx,
            )

            // Regression: a taller row below a shorter first row must still be able to drag into slot 0.
            runBlocking {
                settings.setRoutingRules(
                    com.android.xrayfa.common.routing.addCustomRouteRule(defaultRouteList, customRule),
                )
            }
            compose.waitUntil(5_000) {
                val active = buildRouteRuleEntries(decodeRules(component.state.value.routingRules)).filter { it.enabled }
                active.firstOrNull() is RouteRuleEntry.Custom
            }
            compose.waitForIdle()
            val tallTelegramHandle = compose.onNodeWithContentDescription(
                "${labels.dragToReorderLabel}: ${labels.proxyTelegramGoogleLabel}",
                useUnmergedTree = true,
            )
            val shortTopHandle = compose.onNodeWithContentDescription(
                "${labels.dragToReorderLabel}: Rule Alpha",
                useUnmergedTree = true,
            )
            val tallBounds = tallTelegramHandle.fetchSemanticsNode().boundsInRoot
            val topBounds = shortTopHandle.fetchSemanticsNode().boundsInRoot
            val tallDragDeltaY = topBounds.top - tallBounds.center.y
            tallTelegramHandle.performTouchInput {
                down(center)
                repeat(8) { moveBy(Offset(0f, tallDragDeltaY / 8f), delayMillis = 25) }
                up()
            }
            compose.waitForIdle()
            val afterTallDrag = runBlocking {
                kotlinx.coroutines.delay(500)
                buildRouteRuleEntries(decodeRules(settings.settingsFlow.first().routingRules)).filter { it.enabled }
            }
            assertTrue(
                "Expected taller Proxy Telegram & Google to move to index 0 above shorter Rule Alpha, got $afterTallDrag",
                (afterTallDrag.firstOrNull() as? RouteRuleEntry.Preset)?.preset == BuiltInRoutePreset.PROXY_TELEGRAM_GOOGLE,
            )
        } finally {
            compose.runOnUiThread { lifecycle.destroy() }
            runBlocking {
                settings.setRoutingMode(RoutingMode.fromCode(originalSettings.routingMode))
                settings.setRoutingRules(decodeRules(originalSettings.routingRules))
            }
        }
    }

    @Test
    fun customRuleCanBeToggledOnOffAndDeletedFromEditorSheet() {
        val originalSettings = runBlocking { settings.settingsFlow.first() }
        val customRule = Rule(domain = listOf("full:toggle.example"), outboundTag = "direct", ruleTag = "Rule Toggle")
        runBlocking {
            settings.setRoutingMode(RoutingMode.ROUTE)
            settings.setRoutingRules(
                com.android.xrayfa.common.routing.addCustomRouteRule(defaultRouteList, customRule),
            )
        }

        val lifecycle = LifecycleRegistry()
        lateinit var component: SettingsComponent
        compose.runOnUiThread {
            lifecycle.resume()
            component = defaultSettingsComponentFactory()(DefaultComponentContext(lifecycle))
        }
        val labels = RouteSettingsUiLabels()
        try {
            compose.setContent {
                MaterialTheme {
                    SharedRouteSettingsScreen(component = component, labels = labels)
                }
            }
            compose.waitUntil(5_000) {
                component.state.value.routingRules.contains("Rule Toggle")
            }
            compose.waitForIdle()
            compose.onNode(hasScrollAction()).performScrollToNode(hasText("Rule Toggle"))
            compose.waitForIdle()

            // Toggle custom rule OFF via its switch.
            compose.onNodeWithContentDescription("Rule Toggle", useUnmergedTree = true).performClick()
            compose.waitForIdle()
            val afterDisable = runBlocking {
                kotlinx.coroutines.delay(500)
                buildRouteRuleEntries(decodeRules(settings.settingsFlow.first().routingRules))
            }
            val disabledEntry = afterDisable.firstOrNull() as? RouteRuleEntry.Custom
            assertTrue(
                "Expected Rule Toggle to remain at index 0 with enabled=false, got $afterDisable",
                disabledEntry?.rule?.ruleTag == "Rule Toggle" && !disabledEntry.enabled,
            )

            // Toggle custom rule back ON.
            compose.onNodeWithContentDescription("Rule Toggle", useUnmergedTree = true).performClick()
            compose.waitForIdle()
            val afterEnable = runBlocking {
                kotlinx.coroutines.delay(500)
                buildRouteRuleEntries(decodeRules(settings.settingsFlow.first().routingRules))
            }
            val enabledEntry = afterEnable.firstOrNull() as? RouteRuleEntry.Custom
            assertTrue(
                "Expected Rule Toggle to remain at index 0 with enabled=true, got $afterEnable",
                enabledEntry?.rule?.ruleTag == "Rule Toggle" && enabledEntry.enabled,
            )

            // Tap row to open edit bottom sheet and delete the custom rule.
            compose.onNodeWithText("Rule Toggle").performClick()
            compose.waitForIdle()
            compose.onNodeWithText(labels.deleteLabel).performClick()
            compose.waitForIdle()
            val afterDelete = runBlocking {
                kotlinx.coroutines.delay(500)
                buildRouteRuleEntries(decodeRules(settings.settingsFlow.first().routingRules))
            }
            assertTrue(
                "Expected Rule Toggle to be removed, got $afterDelete",
                afterDelete.none { it is RouteRuleEntry.Custom && it.rule.ruleTag == "Rule Toggle" },
            )
        } finally {
            compose.runOnUiThread { lifecycle.destroy() }
            runBlocking {
                settings.setRoutingMode(RoutingMode.fromCode(originalSettings.routingMode))
                settings.setRoutingRules(decodeRules(originalSettings.routingRules))
            }
        }
    }
}
