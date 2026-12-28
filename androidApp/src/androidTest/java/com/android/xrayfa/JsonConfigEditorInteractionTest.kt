package com.android.xrayfa

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.core.XrayBaseService
import com.android.xrayfa.core.XrayBaseServiceManager
import com.android.xrayfa.core.XrayCoreManager
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.model.JSON_CONFIG_PREFIX
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.isJsonConfig
import com.android.xrayfa.model.jsonConfigIdentifier
import com.android.xrayfa.model.jsonFollowAppDns
import com.android.xrayfa.model.jsonFollowAppRouting
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.shared.navigation.ConfigComponent
import com.android.xrayfa.shared.navigation.defaultConfigComponentFactory
import com.android.xrayfa.shared.ui.config.JsonConfigEditScreen
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.destroy
import com.arkivanov.essenty.lifecycle.resume
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.mp.KoinPlatform

/** Run with APPLICATION_ID=com.android.xrayfa.nodetest to verify JSON editor UI & real Xray-core runtime. */
@RunWith(AndroidJUnit4::class)
class JsonConfigEditorInteractionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val repository get() = KoinPlatform.getKoin().get<NodeRepository>()
    private val settings get() = KoinPlatform.getKoin().get<SettingsRepository>()
    private val serviceManager get() = KoinPlatform.getKoin().get<XrayBaseServiceManager>()
    private val coreManager get() = KoinPlatform.getKoin().get<XrayCoreManager>()

    @Before
    fun requireIsolatedPackage() {
        assumeTrue(context.packageName == "com.android.xrayfa.nodetest")
    }

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).use { fd ->
            ParcelFileDescriptor.AutoCloseInputStream(fd).readBytes()
        }
    }

    private fun waitUntil(description: String, timeoutMs: Long = 20_000L, predicate: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (predicate()) return
            SystemClock.sleep(100)
        }
        fail(description)
    }

    private fun saveButton() = compose.onNode(
        hasContentDescription("Save", ignoreCase = true) or
            hasContentDescription("保存") or
            hasContentDescription("儲存") or
            hasContentDescription("Сохранить") or
            hasContentDescription("저장"),
    )

    @Test
    fun switchesTrackJsonSectionsAndPersistSelections() {
        val lifecycle = LifecycleRegistry()
        lateinit var component: ConfigComponent
        var savedCount = 0
        compose.runOnUiThread {
            lifecycle.resume()
            component = defaultConfigComponentFactory()(DefaultComponentContext(lifecycle))
        }
        val remark = "json-toggle-test-${System.nanoTime()}"
        try {
            compose.setContent {
                MaterialTheme {
                    JsonConfigEditScreen(
                        id = 0,
                        component = component,
                        onBack = {},
                        onSaved = { savedCount++ },
                    )
                }
            }
            compose.waitForIdle()
            val nameField = compose.onAllNodes(hasSetTextAction())[0]
            val contentField = compose.onAllNodes(hasSetTextAction())[1]
            val routingToggle = compose.onAllNodes(isToggleable())[0]
            val dnsToggle = compose.onAllNodes(isToggleable())[1]

            nameField.performTextReplacement(remark)

            // 1. Outbounds only -> both switches locked ON and disabled.
            contentField.performTextReplacement(ONLY_OUTBOUNDS_JSON)
            compose.waitUntil(5_000) {
                runCatching {
                    routingToggle.assertIsOn().assertIsNotEnabled()
                    dnsToggle.assertIsOn().assertIsNotEnabled()
                }.isSuccess
            }

            // 2. Add custom dns.servers -> DNS unlocks and defaults OFF; routing remains locked ON.
            contentField.performTextReplacement(CUSTOM_DNS_ONLY_JSON)
            compose.waitUntil(5_000) {
                runCatching {
                    routingToggle.assertIsOn().assertIsNotEnabled()
                    dnsToggle.assertIsOff().assertIsEnabled()
                }.isSuccess
            }

            // 3. Switch to custom routing only -> routing unlocks & defaults OFF; DNS re-locks ON.
            contentField.performTextReplacement(CUSTOM_ROUTING_ONLY_JSON)
            compose.waitUntil(5_000) {
                runCatching {
                    routingToggle.assertIsOff().assertIsEnabled()
                    dnsToggle.assertIsOn().assertIsNotEnabled()
                }.isSuccess
            }

            // 4. Switch to custom routing + custom dns.servers -> both unlock and default OFF.
            contentField.performTextReplacement(CUSTOM_BOTH_JSON)
            compose.waitUntil(5_000) {
                runCatching {
                    routingToggle.assertIsOff().assertIsEnabled()
                    dnsToggle.assertIsOff().assertIsEnabled()
                }.isSuccess
            }

            // 5. Manually enable Follow app routing override while keeping custom DNS OFF, then save.
            routingToggle.performScrollTo().performClick()
            compose.waitUntil(5_000) {
                runCatching {
                    routingToggle.assertIsOn().assertIsEnabled()
                    dnsToggle.assertIsOff().assertIsEnabled()
                }.isSuccess
            }
            saveButton().performClick()
            compose.waitUntil(10_000) { savedCount == 1 }

            runBlocking {
                val saved = repository.allNodes.first().single { it.remark == remark }
                try {
                    assertTrue(saved.jsonFollowAppRouting)
                    assertFalse(saved.jsonFollowAppDns)
                } finally {
                    repository.deleteLink(saved)
                }
            }
        } finally {
            compose.runOnUiThread { lifecycle.destroy() }
        }
    }

    @Test
    fun wrapStandaloneOutboundAndForkOrdinaryNodeWorkEndToEnd() {
        val lifecycle = LifecycleRegistry()
        lateinit var component: ConfigComponent
        var savedCount = 0
        compose.runOnUiThread {
            lifecycle.resume()
            component = defaultConfigComponentFactory()(DefaultComponentContext(lifecycle))
        }
        val ordinaryRemark = "fork-source-${System.nanoTime()}"
        val sourceId = runBlocking {
            repository.addNode(
                Node(
                    protocolPrefix = "vless",
                    address = "example.com",
                    port = 443,
                    subscriptionId = -1,
                    remark = ordinaryRemark,
                    url = "vless://00000000-0000-0000-0000-000000000001@example.com:443?security=tls&sni=example.com#$ordinaryRemark",
                ),
            )
            repository.allNodes.first().single { it.remark == ordinaryRemark }.id
        }
        try {
            compose.setContent {
                MaterialTheme {
                    JsonConfigEditScreen(
                        id = 0,
                        sourceNodeId = sourceId,
                        component = component,
                        onBack = {},
                        onSaved = { savedCount++ },
                    )
                }
            }
            val routingToggle = compose.onAllNodes(isToggleable())[0]
            val dnsToggle = compose.onAllNodes(isToggleable())[1]
            // Forked node omits static routing & dns -> both switches locked ON.
            compose.waitUntil(5_000) {
                runCatching {
                    routingToggle.assertIsOn().assertIsNotEnabled()
                    dnsToggle.assertIsOn().assertIsNotEnabled()
                }.isSuccess
            }
            saveButton().performClick()
            compose.waitUntil(10_000) { savedCount == 1 }

            runBlocking {
                val forked = repository.allNodes.first().single { it.remark == "$ordinaryRemark (JSON)" }
                try {
                    assertTrue(forked.isJsonConfig)
                    assertTrue(forked.jsonFollowAppRouting)
                    assertTrue(forked.jsonFollowAppDns)
                    val parsed = Json.parseToJsonElement(forked.jsonData!!).jsonObject
                    assertNull(parsed["routing"])
                    assertNull(parsed["dns"])
                } finally {
                    repository.deleteLink(forked)
                }
            }
        } finally {
            runBlocking { repository.deleteLinkById(sourceId) }
            compose.runOnUiThread { lifecycle.destroy() }
        }
    }

    @Test
    fun managedXDriveHidesSwitchesAndCopyInRawEditor() {
        val lifecycle = LifecycleRegistry()
        lateinit var component: ConfigComponent
        compose.runOnUiThread {
            lifecycle.resume()
            component = defaultConfigComponentFactory()(DefaultComponentContext(lifecycle))
        }
        val xdriveId = runBlocking {
            val remark = "xdrive-hidden-${System.nanoTime()}"
            repository.addNode(
                Node(
                    protocolPrefix = JSON_CONFIG_PREFIX,
                    address = "",
                    port = 0,
                    subscriptionId = -1,
                    remark = remark,
                    url = jsonConfigIdentifier("xdrive-test-raw", null),
                    jsonData = """{"outbounds":[{"protocol":"vless","streamSettings":{"network":"xdrive"}}],"dns":{"servers":["8.8.8.8"]},"routing":{"rules":[]}}""",
                ),
            )
            repository.allNodes.first().single { it.remark == remark }.id
        }
        try {
            compose.setContent {
                MaterialTheme {
                    JsonConfigEditScreen(
                        id = xdriveId,
                        component = component,
                        onBack = {},
                    )
                }
            }
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasSetTextAction())[0].fetchSemanticsNode().let { true }
            }
            compose.waitForIdle()
            // Managed XDRIVE must hide both follow-app switches.
            assertEquals(0, compose.onAllNodes(isToggleable()).fetchSemanticsNodes().size)
        } finally {
            runBlocking { repository.deleteLinkById(xdriveId) }
            compose.runOnUiThread { lifecycle.destroy() }
        }
    }

    @Test
    fun realXrayCoreStartsWithAllFourModesLiveSettingsRestartAndNativeTun() = runBlocking {
        shell("appops set ${context.packageName} ACTIVATE_VPN allow")
        val originalSettings = settings.settingsFlow.first()
        settings.setRoutingMode(RoutingMode.ROUTE)
        settings.setHexTunState(true)

        val scenarios = listOf(
            Triple("case-a-follow-both", ONLY_OUTBOUNDS_JSON, jsonConfigIdentifier("test-a", null, followAppRouting = true, followAppDns = true)),
            Triple("case-b-app-route-custom-dns", CUSTOM_DNS_ONLY_JSON, jsonConfigIdentifier("test-b", null, followAppRouting = true, followAppDns = false)),
            Triple("case-c-custom-route-app-dns", CUSTOM_ROUTING_ONLY_JSON, jsonConfigIdentifier("test-c", null, followAppRouting = false, followAppDns = true)),
            Triple("case-d-custom-both", CUSTOM_BOTH_JSON, jsonConfigIdentifier("test-d", null, followAppRouting = false, followAppDns = false)),
        )

        try {
            for ((label, jsonText, identifier) in scenarios) {
                if (XrayBaseService.statusFlow.value) {
                    serviceManager.stopXrayBaseService()
                    waitUntil("VPN must stop before $label") { !XrayBaseService.statusFlow.value }
                }
                repository.deleteAllNodes()
                repository.addNode(
                    Node(
                        protocolPrefix = JSON_CONFIG_PREFIX,
                        address = "",
                        port = 0,
                        subscriptionId = -1,
                        selected = true,
                        remark = label,
                        url = identifier,
                        jsonData = jsonText,
                    ),
                )
                assertTrue("startXrayBaseService failed for $label", serviceManager.startXrayBaseService())
                waitUntil("Real Xray-core must enter running state for $label") { XrayBaseService.statusFlow.value }
                val finalJson = requireNotNull(coreManager.lastDebugRuntimeConfig) { "Missing debug runtime config for $label" }
                val root = Json.parseToJsonElement(finalJson).jsonObject

                val inbound0 = root["inbounds"]!!.jsonArray[0].jsonObject
                assertEquals("socks", inbound0["protocol"]?.jsonPrimitive?.content)
                assertEquals(true, inbound0["sniffing"]!!.jsonObject["enabled"]?.jsonPrimitive?.boolean)

                when (label) {
                    "case-a-follow-both" -> {
                        val rules = root["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
                        assertTrue(rules.any { it["domain"]?.jsonArray?.any { d -> d.jsonPrimitive.content == "geosite:cn" } == true })
                        val servers = root["dns"]!!.jsonObject["servers"]!!.jsonArray.map { it.jsonPrimitive.content }
                        assertTrue(servers.all { it.startsWith("https://") })

                        // Case E: Live Settings switch Route -> Global restarts active JSON VPN and swaps routing rules.
                        settings.setRoutingMode(RoutingMode.GLOBAL)
                        val previousJson = finalJson
                        serviceManager.restartXrayBaseServiceIfNeed()
                        waitUntil("Live settings restart must switch runtime config to Global mode") {
                            val updated = coreManager.lastDebugRuntimeConfig
                            updated != null && updated != previousJson && XrayBaseService.statusFlow.value
                        }
                        val globalRoot = Json.parseToJsonElement(requireNotNull(coreManager.lastDebugRuntimeConfig)).jsonObject
                        val globalDns = globalRoot["dns"]!!.jsonObject
                        assertEquals(true, globalDns["disableFallbackIfMatch"]?.jsonPrimitive?.boolean)
                        assertEquals("dns_inbound", globalDns["tag"]?.jsonPrimitive?.content)
                        val globalRules = globalRoot["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
                        assertTrue(globalRules.any { it["port"]?.jsonPrimitive?.content == "0-65535" && it["outboundTag"]?.jsonPrimitive?.content == "proxy" })
                        val dnsUpstreamIdx = globalRules.indexOfFirst {
                            it["inboundTag"]?.jsonArray?.map { t -> t.jsonPrimitive.content } == listOf("dns_inbound") &&
                                it["outboundTag"]?.jsonPrimitive?.content == "proxy"
                        }
                        val privateDirectIdx = globalRules.indexOfFirst {
                            it["ip"]?.jsonArray?.map { ip -> ip.jsonPrimitive.content } == listOf("geoip:private") &&
                                it["outboundTag"]?.jsonPrimitive?.content == "direct"
                        }
                        assertTrue("dns_inbound must route to proxy before geoip:private -> direct", dnsUpstreamIdx in 1 until privateDirectIdx)
                        settings.setRoutingMode(RoutingMode.ROUTE)
                    }
                    "case-b-app-route-custom-dns" -> {
                        val rules = root["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
                        assertTrue(rules.any { it["domain"]?.jsonArray?.any { d -> d.jsonPrimitive.content == "geosite:cn" } == true })
                        val dns = root["dns"]!!.jsonObject
                        assertEquals(true, dns["disableFallbackIfMatch"]?.jsonPrimitive?.boolean)
                        val servers = dns["servers"]!!.jsonArray
                        assertEquals("223.5.5.5", servers[0].jsonObject["address"]?.jsonPrimitive?.content)
                        assertEquals("127.0.0.1", dns["hosts"]!!.jsonObject["test.local"]?.jsonPrimitive?.content)
                    }
                    "case-c-custom-route-app-dns" -> {
                        val routing = root["routing"]!!.jsonObject
                        assertEquals("AsIs", routing["domainStrategy"]?.jsonPrimitive?.content)
                        val rules = routing["rules"]!!.jsonArray.map { it.jsonObject }
                        assertEquals(2, rules.size)
                        val servers = root["dns"]!!.jsonObject["servers"]!!.jsonArray.map { it.jsonPrimitive.content }
                        assertTrue(servers.all { it.startsWith("https://") })
                    }
                    "case-d-custom-both" -> {
                        val routing = root["routing"]!!.jsonObject
                        assertEquals("AsIs", routing["domainStrategy"]?.jsonPrimitive?.content)
                        val rules = routing["rules"]!!.jsonArray.map { it.jsonObject }
                        assertEquals(2, rules.size)
                        val servers = root["dns"]!!.jsonObject["servers"]!!.jsonArray.map { it.jsonPrimitive.content }
                        assertEquals(listOf("https://223.5.5.5/dns-query", "https://1.1.1.1/dns-query"), servers)
                    }
                }

                serviceManager.stopXrayBaseService()
                waitUntil("VPN must stop cleanly after $label") { !XrayBaseService.statusFlow.value }
            }

            // Case F: Native TUN mode (hexTunEnable = false) starts cleanly with tun inbound + sniffing.
            settings.setHexTunState(false)
            repository.deleteAllNodes()
            repository.addNode(
                Node(
                    protocolPrefix = JSON_CONFIG_PREFIX,
                    address = "",
                    port = 0,
                    subscriptionId = -1,
                    selected = true,
                    remark = "case-f-native-tun",
                    url = jsonConfigIdentifier("test-f", null, followAppRouting = true, followAppDns = true),
                    jsonData = ONLY_OUTBOUNDS_JSON,
                ),
            )
            assertTrue("startXrayBaseService failed for native TUN", serviceManager.startXrayBaseService())
            waitUntil("Real Xray-core must enter running state in native TUN mode") { XrayBaseService.statusFlow.value }
            val tunRoot = Json.parseToJsonElement(requireNotNull(coreManager.lastDebugRuntimeConfig)).jsonObject
            val tunInbound = tunRoot["inbounds"]!!.jsonArray[0].jsonObject
            assertEquals("tun", tunInbound["protocol"]?.jsonPrimitive?.content)
            assertEquals(true, tunInbound["sniffing"]!!.jsonObject["enabled"]?.jsonPrimitive?.boolean)
        } finally {
            serviceManager.stopXrayBaseService()
            waitUntil("VPN must stop in finally") { !XrayBaseService.statusFlow.value }
            repository.deleteAllNodes()
            settings.setRoutingMode(RoutingMode.fromCode(originalSettings.routingMode))
            settings.setHexTunState(originalSettings.hexTunEnable)
        }
    }

    private companion object {
        const val ONLY_OUTBOUNDS_JSON = """{"outbounds":[{"protocol":"freedom","tag":"proxy"},{"protocol":"freedom","tag":"direct"},{"protocol":"blackhole","tag":"block"}]}"""
        const val CUSTOM_DNS_ONLY_JSON = """{"outbounds":[{"protocol":"freedom","tag":"proxy"},{"protocol":"freedom","tag":"direct"},{"protocol":"blackhole","tag":"block"}],"dns":{"hosts":{"test.local":"127.0.0.1"},"servers":[{"address":"223.5.5.5","domains":["geosite:cn"]},"https://1.1.1.1/dns-query"]}}"""
        const val CUSTOM_ROUTING_ONLY_JSON = """{"outbounds":[{"protocol":"freedom","tag":"proxy"},{"protocol":"freedom","tag":"direct"},{"protocol":"blackhole","tag":"block"}],"routing":{"domainStrategy":"AsIs","rules":[{"type":"field","domain":["geosite:cn"],"outboundTag":"direct"}]}}"""
        const val CUSTOM_BOTH_JSON = """{"outbounds":[{"protocol":"freedom","tag":"proxy"},{"protocol":"freedom","tag":"direct","settings":{"fragment":{"packets":"tlshello","length":"100-200","interval":"10-20"}}},{"protocol":"blackhole","tag":"block"}],"dns":{"servers":["https://223.5.5.5/dns-query","https://1.1.1.1/dns-query"]},"routing":{"domainStrategy":"AsIs","rules":[{"type":"field","domain":["geosite:cn"],"outboundTag":"direct"}]}}"""
    }
}
