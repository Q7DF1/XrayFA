@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import com.android.xrayfa.common.utils.Base64Compat
import com.android.xrayfa.config.XDriveForm
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import platform.posix.mkdtemp
import platform.posix.rmdir
import platform.posix.unlink
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class JsonImportTest {
    @Test
    fun socksPreservesSingleInboundRoutingIdentity() = runBlocking {
        val parser = NodeParser()
        val text = """{"inbounds":[{"tag":"client","protocol":"mixed","port":9000}],"outbounds":[{"protocol":"freedom","tag":"direct"}],"routing":{"rules":[{"type":"field","inboundTag":["client","dns-module"],"outboundTag":"direct"}]}}"""
        val source = json.parseToJsonElement(text).jsonObject
        val config = nodeSocksConfig(
            nodeRecord(parser.parse(text), 1), parser.outbound(text), LogLevel.INFO,
            CliRouting.ROUTE.generatedRouting(),
        )
        assertEquals(source["routing"], config["routing"])
        assertEquals(source["outbounds"], config["outbounds"])
        val inbound = config.getValue("inbounds").jsonArray.single().jsonObject
        assertEquals(JsonPrimitive("client"), inbound["tag"])
        assertEquals(JsonPrimitive("socks"), inbound["protocol"])
        assertEquals(JsonPrimitive("127.0.0.1"), inbound["listen"])
        assertEquals(JsonPrimitive(10808), inbound["port"])
    }

    @Test
    fun socksDoesNotActivateUnmatchedInboundRules() = runBlocking {
        val parser = NodeParser()
        for (inbounds in listOf("", "\"inbounds\":[{\"protocol\":\"socks\"}],")) {
            val text = """{$inbounds"outbounds":[{"protocol":"freedom"}],"routing":{"rules":[{"type":"field","inboundTag":["socks","socks-1"],"outboundTag":"direct"}]}}"""
            val config = nodeSocksConfig(nodeRecord(parser.parse(text), 1), parser.outbound(text), LogLevel.INFO)
            assertEquals(JsonPrimitive("socks-1-1"), config.getValue("inbounds").jsonArray.single().jsonObject["tag"])
            assertEquals(json.parseToJsonElement(text).jsonObject["routing"], config["routing"])
        }
    }

    @Test
    fun multipleInboundsWithRoutingReportAmbiguity() {
        val error = assertFailsWith<CliError> {
            inspectCliJson("""{"inbounds":[{"tag":"a","protocol":"socks"},{"tag":"b","protocol":"http"}],"outbounds":[{"protocol":"freedom"}],"routing":{"rules":[{"inboundTag":["a"]}]}}""")
        }
        assertEquals(ExitCode.CONFIGURATION, error.exitCode)
        assertTrue(error.message.orEmpty().contains("multiple inbounds"))
    }

    @Test
    fun tunRejectsImportedPoliciesAndChainsRatherThanDiscardingThem() = runBlocking {
        val parser = NodeParser()
        for (text in listOf(
            """{"outbounds":[{"protocol":"freedom"},{"protocol":"blackhole"}]}""",
            """{"outbounds":[{"protocol":"freedom"}],"routing":{}}""",
            """{"outbounds":[{"protocol":"freedom"}],"dns":{"servers":["192.0.2.53"]}}""",
            """{"outbounds":[{"protocol":"freedom"}],"policy":{}}""",
        )) {
            val record = nodeRecord(parser.parse(text), 1)
            val outbound = parser.outbound(text)
            assertEquals(ExitCode.CONFIGURATION,
                assertFailsWith<CliError> { nodeTunOutbound(record, outbound) }.exitCode)
            // Explicit SOCKS composition still retains the user's complete JSON policy.
            val config = nodeSocksConfig(record, outbound, LogLevel.INFO)
            val original = json.parseToJsonElement(text).jsonObject
            for (key in listOf("outbounds", "routing", "dns", "policy"))
                assertEquals(original[key], config[key])
        }
        val single = """{"outbounds":[{"protocol":"freedom","mux":{"enabled":true,"concurrency":8}}]}"""
        val record = nodeRecord(parser.parse(single), 1)
        val outbound = parser.outbound(single)
        assertEquals(outbound, nodeTunOutbound(record, outbound))
    }

    @Test
    fun routeCountdownIsIgnoredButRoutingChangesRemainSignificant() {
        fun route(seconds: Int, gateway: String = "fe80::2", metric: Int = 100) = buildJsonObject {
            put("raw", "default via $gateway dev eth0 proto ra metric $metric expires ${seconds}sec pref medium")
            put("gateway", gateway)
            put("metric", metric)
            put("expires", seconds)
        }
        assertEquals(normalizedNetwork(route(1800)), normalizedNetwork(route(1799)))
        assertNotEquals(normalizedNetwork(route(1800)), normalizedNetwork(route(1799, gateway = "fe80::3")))
        assertNotEquals(normalizedNetwork(route(1800)), normalizedNetwork(route(1799, metric = 101)))
    }

    @Test
    fun tunAlsoExposesLoopbackSocksAndPinsUnderlay() {
        val outbound = json.parseToJsonElement("""{"protocol":"vless","settings":{}}""").jsonObject
        val plan = NetworkPlan("eth0", "xfa_1_2", JsonObject(emptyMap()), emptyList())
        val config = runtimeFinalConfig(outbound, LogLevel.INFO, plan, routing = null)
        val inbounds = config.getValue("inbounds").jsonArray.map { it.jsonObject }
        assertEquals(2, inbounds.size)
        val tun = inbounds.single { it["protocol"] == JsonPrimitive("tun") }
        assertEquals(JsonPrimitive("eth0"), tun.getValue("settings").jsonObject["autoOutboundsInterface"])
        val socks = inbounds.single { it["protocol"] == JsonPrimitive("socks") }
        assertEquals(JsonPrimitive("127.0.0.1"), socks["listen"])
        assertEquals(JsonPrimitive(10808), socks["port"])
        assertEquals(JsonPrimitive(true), socks.getValue("settings").jsonObject["udp"])
    }

    @Test
    fun xdriveUsesSharedValidationAndPreservesStorage() = runBlocking {
        val source = XDriveForm(id = "00000000-0000-4000-8000-000000000001",
            address = "127.0.0.1", port = 443, encryption = "mlkem768x25519plus.native.1rtt.${"A".repeat(43)}", security = "none",
            service = "local", remoteFolder = "/tmp/synthetic-xdrive").build().toString()
        val parser = NodeParser()
        val node = parser.parse(source)
        val record = nodeRecord(node, 1)
        val outbound = parser.outbound(source)
        assertEquals("json-config", node.protocolPrefix)
        assertEquals(record, ValidatedNode.from(record, outbound).record)
        val config = nodeSocksConfig(record, outbound, LogLevel.INFO)
        assertEquals(json.parseToJsonElement(source).jsonObject["outbounds"], config["outbounds"])
        assertEquals(JsonPrimitive(10808), config["inbounds"]!!.jsonArray.single().jsonObject["port"])
        val secrets = secretValues(config)
        assertTrue("/tmp/synthetic-xdrive" in secrets)
        assertFalse(redact("/tmp/synthetic-xdrive", secrets).contains("synthetic-xdrive"))
    }

    @Test
    fun malformedAmbiguousAndExternalInputsAreRejected() {
        for (input in listOf(
            """{"outbounds":[{"protocol":"freedom"}],"outbounds":[]}""",
            """{"outbounds":[{"protocol":"freedom"}],"api":{}}""",
            """{"outbounds":[{"protocol":"vless","streamSettings":{"network":"xdrive","xdriveSettings":{}}}]}""",
            """{"outbounds":[{"protocol":"vless","StreamSettings":{"Network":"xdrive","xdriveSettings":{}}}]}""",
            """{"outbounds":[{"protocol":"freedom"}],"log":{"error":"/tmp/operator.log"}}""",
            """{"outbounds":[{"protocol":"freedom"}],"log":{"Error":"/tmp/operator.log"}}""",
            """{"outbounds":[{"protocol":"vless","streamSettings":{"tlsSettings":{"certificates":[{"CertificateFile":"/etc/hostname"}]}}}]}""",
            """{"outbounds":[{"protocol":"freedom"}],"dns":{"script":"/tmp/evil.lua"}}""",
            """{"outbounds":[{"protocol":"freedom"}],"dns":{"Script":"/tmp/evil.lua"}}""",
        )) assertFails { inspectCliJson(input) }
    }

    @Test
    fun tunRejectsLocalXDriveStorageBackend() = runBlocking {
        val source = XDriveForm(
            id = "00000000-0000-4000-8000-000000000001",
            address = "127.0.0.1",
            port = 443,
            encryption = "mlkem768x25519plus.native.1rtt.${"A".repeat(43)}",
            security = "none",
            service = "local",
            remoteFolder = "/tmp/synthetic-xdrive",
        ).build().toString()
        val parser = NodeParser()
        val record = nodeRecord(parser.parse(source), 1)
        val outbound = parser.outbound(source)
        val err = assertFailsWith<CliError> { nodeTunOutbound(record, outbound) }
        assertEquals(ExitCode.CONFIGURATION, err.exitCode)
        assertTrue(err.message.contains("local", ignoreCase = true))
    }

    @Test
    fun importedJsonPreservesSniffingAndGuardsHttpPortWithInboundTag() = runBlocking {
        val parser = NodeParser()
        val withSniffing = """{"inbounds":[{"tag":"in0","protocol":"socks","port":9000,"sniffing":{"enabled":true,"routeOnly":true,"destOverride":["http","tls"]}}],"outbounds":[{"protocol":"freedom","tag":"direct"}]}"""
        val record = nodeRecord(parser.parse(withSniffing), 1)
        val outbound = parser.outbound(withSniffing)
        val config = nodeSocksConfig(record, outbound, LogLevel.INFO, socksPort = 10820, httpPort = 10821)
        val inbounds = config.getValue("inbounds").jsonArray.map { it.jsonObject }
        assertEquals(2, inbounds.size)
        assertEquals(JsonPrimitive(10820), inbounds[0]["port"])
        assertEquals(JsonPrimitive(true), inbounds[0].getValue("sniffing").jsonObject["enabled"])
        assertEquals(JsonPrimitive(10821), inbounds[1]["port"])
        assertEquals(JsonPrimitive(true), inbounds[1].getValue("sniffing").jsonObject["enabled"])

        val withInboundRule = """{"inbounds":[{"tag":"client","protocol":"socks","port":9000}],"outbounds":[{"protocol":"freedom","tag":"direct"}],"routing":{"rules":[{"type":"field","inboundTag":["client"],"outboundTag":"direct"}]}}"""
        val err = assertFailsWith<CliError> {
            nodeSocksConfig(
                nodeRecord(parser.parse(withInboundRule), 2),
                parser.outbound(withInboundRule),
                LogLevel.INFO,
                httpPort = 10821,
            )
        }
        assertEquals(ExitCode.CONFIGURATION, err.exitCode)
    }

    @Test
    fun bootstrapOutboundSkipsFreedomWithoutSettingsKey() = memScoped {
        val template = "/tmp/xrayfa-json-test-XXXXXX".cstr.getPointer(this)
        val root = mkdtemp(template)?.toKString() ?: error("mkdtemp failed")
        val freedom = json.parseToJsonElement("""{"protocol":"freedom","mux":{"enabled":true,"concurrency":8}}""").jsonObject
        val log = LogSession(1, LogLevel.ERROR, directory = root)
        try {
            assertEquals(freedom, bootstrapOutbound(freedom, log))
        } finally {
            log.close()
            unlink("$root/xrayfa.log")
            unlink("$root/xrayfa.log.lock")
            rmdir(root)
        }
    }

    @Test
    fun parserSupportsHysteria2MportUrlSafeVmessSsrUppercaseSchemeAndOptInStripInsecure() = runBlocking {
        val parser = NodeParser()
        val sampleAuth = "synthetic-token-1"
        val hy2 = "hysteria2://$sampleAuth@example.com:443?sni=example.com&mport=20000-20010#hy2hop"
        val hy2Out = parser.outbound(hy2)
        assertEquals(JsonPrimitive("hysteria"), hy2Out["protocol"])
        val udpMasks = hy2Out.getValue("streamSettings").jsonObject
            .getValue("finalMask").jsonObject.getValue("udp").jsonArray
        assertTrue(udpMasks.any { it.jsonObject["type"] == JsonPrimitive("udphop") })

        // URL-safe Base64 containing both '-' and '_' without padding in vmess://
        val rawVmessJson =
            """{"v":"2","ps":"test>>>???","add":"example.com","port":"443","id":"00000000-0000-4000-8000-000000000001","aid":"0","net":"ws","type":"none","host":"example.com","path":"/ws","tls":"tls"}"""
        val urlSafePayload =
            Base64Compat.encode(rawVmessJson.encodeToByteArray())
                .replace('+', '-')
                .replace('/', '_')
                .trimEnd('=')
        assertTrue('-' in urlSafePayload && '_' in urlSafePayload)
        val vmessNode = parser.parse("vmess://$urlSafePayload")
        assertEquals("example.com", vmessNode.address)

        // Uppercase schemes must normalize protocolPrefix to lowercase so nodes.json stays valid.
        val upperVless = "VLESS://00000000-0000-4000-8000-000000000001@example.com:443?security=tls&sni=example.com#upper"
        val upperRecord = nodeRecord(parser.parse(upperVless), 1)
        assertEquals(JsonPrimitive("vless"), upperRecord["protocol"])
        val ssCred = Base64Compat.encode("aes-256-gcm:$sampleAuth".encodeToByteArray())
        val upperSs = "SS://$ssCred@example.com:8388#upper-ss"
        val upperSsRecord = nodeRecord(parser.parse(upperSs), 2)
        assertEquals(JsonPrimitive("ss"), upperSsRecord["protocol"])
        NodeStoreCodec.validate(
            buildJsonObject {
                put("schemaVersion", 1)
                put("nextId", 3)
                put("nodes", JsonArray(listOf(upperRecord, upperSsRecord)))
            },
        )
        ValidatedNode.from(upperRecord, parser.outbound(upperVless))
        ValidatedNode.from(upperSsRecord, parser.outbound(upperSs))

        // ssr:// produces clean static CONFIGURATION error without echoing payload.
        val ssrSecret = "secret-ssr-fragment"
        val ssrErr = assertFailsWith<CliError> { parser.parse("ssr://$ssrSecret") }
        assertEquals(ExitCode.CONFIGURATION, ssrErr.exitCode)
        assertTrue(ssrErr.message.contains("ssr"))
        assertFalse(ssrErr.message.contains(ssrSecret))

        // allowInsecure=1 stays rejected by default, accepted only with explicit stripInsecure=true.
        val insecureTrojan = "trojan://$sampleAuth@example.com:443?security=tls&sni=example.com&allowInsecure=1#t"
        assertEquals(ExitCode.CONFIGURATION, assertFailsWith<CliError> { parser.parse(insecureTrojan) }.exitCode)
        val stripped = parser.parse(insecureTrojan, stripInsecure = true)
        assertFalse(stripped.url.contains("allowInsecure"))
    }
}
