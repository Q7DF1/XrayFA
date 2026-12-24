package com.android.xrayfa.config

import kotlinx.serialization.json.*
import kotlin.test.*

class JsonVpnConfigTest {
    private val source = """{"outbounds":[{"protocol":"freedom","tag":"main","future":{"keep":true}}],"dns":{"servers":["https://example.org/dns-query"]},"routing":{"rules":[]},"custom":{"keep":42}}"""
    private val transport = JsonVpnTransport(socksPort = 12345)

    @Test fun preservesUserFieldsAndForcesDohDnsChannel() {
        val original = Json.parseToJsonElement(source).jsonObject
        val runtime = Json.parseToJsonElement(JsonVpnConfig.prepare(source, transport)).jsonObject
        val dns = runtime["dns"]!!.jsonObject
        assertEquals(
            listOf("https://dns.google/dns-query", "https://cloudflare-dns.com/dns-query"),
            dns["servers"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals(original["custom"], runtime["custom"])
        assertEquals(original["outbounds"]!!.jsonArray[0], runtime["outbounds"]!!.jsonArray[0])
        assertNotNull(runtime["stats"])
        assertEquals("12345", runtime["inbounds"]!!.jsonArray[0].jsonObject["port"]!!.jsonPrimitive.content)
        val dnsRule = runtime["routing"]!!.jsonObject["rules"]!!.jsonArray[0].jsonObject
        assertEquals("198.18.0.1", dnsRule["ip"]!!.jsonArray[0].jsonPrimitive.content)
    }

    @Test fun addsDoHDefaultsWhenJsonConfigHasNoDnsSettings() {
        val text = """{"outbounds":[{"protocol":"freedom"}]}"""
        val runtime = Json.parseToJsonElement(JsonVpnConfig.prepare(text, transport)).jsonObject
        val dns = runtime["dns"]!!.jsonObject

        assertEquals(
            listOf("https://dns.google/dns-query", "https://cloudflare-dns.com/dns-query"),
            dns["servers"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals(
            listOf("8.8.8.8", "8.8.4.4"),
            dns["hosts"]!!.jsonObject["full:dns.google"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals(
            listOf("1.1.1.1", "1.0.0.1"),
            dns["hosts"]!!.jsonObject["full:cloudflare-dns.com"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
    }

    @Test fun usesCustomDoHServersWhenJsonHasNoDnsSettings() {
        val text = """{"outbounds":[{"protocol":"freedom"}]}"""
        val runtime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(
                text,
                transport.copy(
                    dohServers = listOf("https://dns.quad9.net/dns-query", "https://dns.adguard.com/dns-query"),
                    ipV6Enabled = true,
                ),
            ),
        ).jsonObject
        val dns = runtime["dns"]!!.jsonObject

        assertEquals(
            listOf("https://dns.quad9.net/dns-query", "https://dns.adguard.com/dns-query"),
            dns["servers"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals("UseIP", dns["queryStrategy"]!!.jsonPrimitive.content)
        assertNotNull(dns["hosts"])
        assertNull(dns["hosts"]!!.jsonObject["full:dns.google"])
    }

    @Test fun replacesPlaintextDnsFromImportedJsonWithConfiguredDohServers() {
        val text = """{"outbounds":[{"protocol":"freedom"}],"dns":{"servers":["9.9.9.9","udp://1.1.1.1"]}}"""
        val runtime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(text, transport.copy(dohServers = listOf("https://dns.example/dns-query"))),
        ).jsonObject
        val servers = runtime["dns"]!!.jsonObject["servers"]!!.jsonArray.map { it.jsonPrimitive.content }

        assertEquals(listOf("https://dns.example/dns-query"), servers)
        assertTrue(servers.all { it.startsWith("https://") })
    }

    @Test fun allowsDnsToWaitForXDriveHandshakeInBothDnsModes() {
        val text = """{"outbounds":[{"protocol":"vless","streamSettings":{"network":"xdrive"}}]}"""
        for (doh in listOf(false, true)) {
            val runtime = Json.parseToJsonElement(JsonVpnConfig.prepare(text, transport.copy(dnsOverHttpsEnabled = doh))).jsonObject
            val servers = runtime["dns"]!!.jsonObject["servers"]!!.jsonArray
            assertTrue(servers.isNotEmpty())
            servers.forEach { server ->
                assertEquals(30_000, server.jsonObject["timeoutMs"]!!.jsonPrimitive.int)
                assertTrue(server.jsonObject["address"]!!.jsonPrimitive.content.isNotBlank())
            }
        }
    }

    @Test fun rejectsDuplicateKeysAndDeepOrOversizedDocuments() {
        val dup = assertFailsWith<JsonConfigException> { JsonVpnConfig.inspect("""{"outbounds":[],"outbounds":[{"protocol":"freedom"}]}""") }
        assertEquals(JsonConfigError.DUPLICATE_KEY, dup.reason)
        assertEquals("outbounds", dup.detail)
        val deep = assertFailsWith<JsonConfigException> { JsonVpnConfig.inspect("[".repeat(65) + "0" + "]".repeat(65)) }
        assertEquals(JsonConfigError.TOO_DEEP, deep.reason)
        val large = assertFailsWith<JsonConfigException> { JsonVpnConfig.inspect(" ".repeat(JsonVpnConfig.MAX_BYTES + 1)) }
        assertEquals(JsonConfigError.TOO_LARGE, large.reason)
    }

    @Test fun autoAdoptsSingleMatchedClientInboundAndRequiresChoiceWhenAmbiguous() {
        val single = """{"outbounds":[{"protocol":"freedom"}],"inbounds":[{"tag":"client","protocol":"socks","port":9000}],"routing":{"rules":[{"inboundTag":["client"],"outboundTag":"direct","type":"field"}]}}"""
        val autoRuntime = Json.parseToJsonElement(JsonVpnConfig.prepare(single, transport)).jsonObject
        assertEquals("client", autoRuntime["inbounds"]!!.jsonArray[0].jsonObject["tag"]!!.jsonPrimitive.content)
        assertEquals(Json.parseToJsonElement(single).jsonObject["routing"]!!.jsonObject["rules"]!!.jsonArray[0], autoRuntime["routing"]!!.jsonObject["rules"]!!.jsonArray[1])

        val explicitRuntime = Json.parseToJsonElement(JsonVpnConfig.prepare(single, transport, "client")).jsonObject
        assertEquals("client", explicitRuntime["inbounds"]!!.jsonArray[0].jsonObject["tag"]!!.jsonPrimitive.content)

        val ambiguous = """{"outbounds":[{"protocol":"freedom"}],"inbounds":[{"tag":"socks-in","protocol":"socks","port":9000},{"tag":"http-in","protocol":"http","port":9001}],"routing":{"rules":[{"inboundTag":["socks-in","http-in"],"outboundTag":"direct","type":"field"}]}}"""
        val err = assertFailsWith<JsonConfigException> { JsonVpnConfig.prepare(ambiguous, transport) }
        assertEquals(JsonConfigError.INBOUND_REQUIRED, err.reason)
        assertEquals("socks-in, http-in", err.detail)
    }

    @Test fun ignoresEmptyInboundsAndManagementApiInboundTagRules() {
        val noInbounds = """{"outbounds":[{"protocol":"freedom"}],"routing":{"rules":[{"inboundTag":["api"],"outboundTag":"api","type":"field"}]}}"""
        val runtime1 = Json.parseToJsonElement(JsonVpnConfig.prepare(noInbounds, transport)).jsonObject
        assertEquals("xrayfa-vpn", runtime1["inbounds"]!!.jsonArray[0].jsonObject["tag"]!!.jsonPrimitive.content)

        val withApiInbound = """{"outbounds":[{"protocol":"freedom"}],"inbounds":[{"tag":"api","protocol":"dokodemo-door","port":10085},{"tag":"socks-in","protocol":"socks","port":1080}],"routing":{"rules":[{"inboundTag":["api"],"outboundTag":"api","type":"field"}]}}"""
        val runtime2 = Json.parseToJsonElement(JsonVpnConfig.prepare(withApiInbound, transport)).jsonObject
        val inbounds2 = runtime2["inbounds"]!!.jsonArray.map { it.jsonObject }
        assertEquals("xrayfa-vpn", inbounds2[0]["tag"]!!.jsonPrimitive.content)
        assertTrue(inbounds2.drop(1).any { it["tag"]?.jsonPrimitive?.content == "api" && it["protocol"]?.jsonPrimitive?.content == "dokodemo-door" })
    }

    @Test fun autoAdoptsSingleTaggedOrUntaggedTunInbound() {
        val taggedTun = """{"outbounds":[{"protocol":"freedom"}],"inbounds":[{"tag":"my-tun","protocol":"tun","port":0}]}"""
        val runtime1 = Json.parseToJsonElement(JsonVpnConfig.prepare(taggedTun, transport)).jsonObject
        assertEquals(1, runtime1["inbounds"]!!.jsonArray.size)
        assertEquals("my-tun", runtime1["inbounds"]!!.jsonArray[0].jsonObject["tag"]!!.jsonPrimitive.content)

        val untaggedTun = """{"outbounds":[{"protocol":"freedom"}],"inbounds":[{"protocol":"tun","port":0}]}"""
        val runtime2 = Json.parseToJsonElement(JsonVpnConfig.prepare(untaggedTun, transport)).jsonObject
        assertEquals(1, runtime2["inbounds"]!!.jsonArray.size)
        assertEquals("xrayfa-vpn", runtime2["inbounds"]!!.jsonArray[0].jsonObject["tag"]!!.jsonPrimitive.content)

        val multiTun = """{"outbounds":[{"protocol":"freedom"}],"inbounds":[{"tag":"t1","protocol":"tun"},{"tag":"t2","protocol":"tun"}]}"""
        val multiTunErr = assertFailsWith<JsonConfigException> { JsonVpnConfig.prepare(multiTun, transport) }
        assertEquals(JsonConfigError.CONFLICT, multiTunErr.reason)
        assertEquals("tun", multiTunErr.detail)
    }

    @Test fun reportsMissingOutboundsAndCredentialFreeSyntaxDetails() {
        val missing = assertFailsWith<JsonConfigException> { JsonVpnConfig.inspect("""{"routing":{"rules":[]}}""") }
        assertEquals(JsonConfigError.MISSING_OUTBOUNDS, missing.reason)

        val syntax = assertFailsWith<JsonConfigException> {
            JsonVpnConfig.inspect("{\n  \"secret\": \"my-super-secret-uuid\",\n  \"outbounds\": [\n}")
        }
        assertEquals(JsonConfigError.INVALID_JSON, syntax.reason)
        assertFalse(syntax.detail.orEmpty().contains("my-super-secret-uuid"))
        val syntaxDetail = assertNotNull(syntax.detail)
        assertTrue(Regex("""^\d+:\d+$""").matches(syntaxDetail))

        val unterminated = assertFailsWith<JsonConfigException> {
            JsonVpnConfig.inspect("\uFEFF{\n  \"outbounds\": \"unterminated")
        }
        assertEquals(JsonConfigError.INVALID_JSON, unterminated.reason)
        assertEquals("2:16", unterminated.detail)

        val extFile = assertFailsWith<JsonConfigException> {
            JsonVpnConfig.inspect("""{"outbounds":[{"protocol":"freedom"}],"log":{"access":"/tmp/a.log"}}""")
        }
        assertEquals(JsonConfigError.EXTERNAL_FILE, extFile.reason)
        assertEquals("log.access", extFile.detail)

        val blankListenConflict = assertFailsWith<JsonConfigException> {
            JsonVpnConfig.prepare(
                """{"outbounds":[{"protocol":"freedom"}],"inbounds":[{"protocol":"http","listen":"","port":12345}]}""",
                transport,
            )
        }
        assertEquals(JsonConfigError.CONFLICT, blankListenConflict.reason)
        assertEquals("12345", blankListenConflict.detail)
    }

    @Test fun analyzesDraftsFormatsPrettyAndWrapsOutboundSnippetsOnly() {
        val freedomSnippet = """{"protocol":"freedom","tag":"direct","settings":{"fragment":{"packets":"tlshello"}}}"""
        val analysis = JsonVpnConfig.analyzeDraft(freedomSnippet)
        assertTrue(analysis.parsed)
        assertTrue(analysis.canWrapSingleOutbound)
        assertTrue(analysis.inboundTags.isEmpty())

        val wrapped = JsonVpnConfig.wrapOutboundSnippet(freedomSnippet)
        val wrappedObj = Json.parseToJsonElement(wrapped).jsonObject
        assertEquals("freedom", wrappedObj["outbounds"]!!.jsonArray.single().jsonObject["protocol"]!!.jsonPrimitive.content)
        assertTrue(wrapped.contains("\n  \"outbounds\""))
        assertNotNull(JsonVpnConfig.prepare(wrapped, transport))

        // Outbound array snippet can also be wrapped.
        val arraySnippet = """[{"protocol":"freedom","tag":"f1"},{"protocol":"blackhole","tag":"b1"}]"""
        assertTrue(JsonVpnConfig.analyzeDraft(arraySnippet).canWrapSingleOutbound)
        val wrappedArray = Json.parseToJsonElement(JsonVpnConfig.wrapOutboundSnippet(arraySnippet)).jsonObject
        assertEquals(2, wrappedArray["outbounds"]!!.jsonArray.size)

        // Inbound-shaped snippets (including mixed protocol) must never be offered for outbound wrapping.
        val inboundSnippet = """{"protocol":"socks","listen":"127.0.0.1","port":1080,"tag":"socks-in"}"""
        assertFalse(JsonVpnConfig.analyzeDraft(inboundSnippet).canWrapSingleOutbound)
        assertFailsWith<JsonConfigException> { JsonVpnConfig.wrapOutboundSnippet(inboundSnippet) }
        val mixedSnippet = """{"protocol":"mixed","tag":"in"}"""
        assertFalse(JsonVpnConfig.analyzeDraft(mixedSnippet).canWrapSingleOutbound)
        assertFailsWith<JsonConfigException> { JsonVpnConfig.wrapOutboundSnippet(mixedSnippet) }

        // Invalid syntax mid-edit reports parsed = false so UI preserves selected inboundTag.
        assertFalse(JsonVpnConfig.analyzeDraft("""{"inbounds":[{"tag":"client-in",""").parsed)

        // Lenient draft analysis extracts client inbound tags while excluding management api inbounds.
        val partialFull = """{"inbounds":[{"tag":"api","protocol":"dokodemo-door","port":10085},{"tag":"client-in","protocol":"socks","port":1080}]}"""
        val partialAnalysis = JsonVpnConfig.analyzeDraft(partialFull)
        assertTrue(partialAnalysis.parsed)
        assertEquals(listOf("client-in"), partialAnalysis.inboundTags)
        assertEquals(listOf("client-in"), JsonVpnConfig.inboundTags(partialFull))

        // Explicit selection of api management inbound is rejected.
        val apiSelect = assertFailsWith<JsonConfigException> {
            JsonVpnConfig.prepare(
                """{"outbounds":[{"protocol":"freedom"}],"inbounds":[{"tag":"api","protocol":"dokodemo-door","port":10085}]}""",
                transport,
                "api",
            )
        }
        assertEquals(JsonConfigError.INBOUND_REQUIRED, apiSelect.reason)

        val formatted = JsonVpnConfig.formatPretty("""{"outbounds":[{"protocol":"freedom"}]}""")
        assertTrue(formatted.contains("\n  \"outbounds\""))
    }

    @Test fun avoidsTagCollisionsAndRejectsListeningConflicts() {
        val text = """{"outbounds":[{"protocol":"freedom","tag":"xrayfa-dns"}],"inbounds":[{"protocol":"http","port":12345,"listen":"0.0.0.0"}] }"""
        assertFailsWith<JsonConfigException> { JsonVpnConfig.prepare(text, transport) }
        assertFailsWith<JsonConfigException> { JsonVpnConfig.prepare(text.replace("12345", "\"12000-13000\""), transport) }
        val root = Json.parseToJsonElement(JsonVpnConfig.prepare(source.replace("main", "xrayfa-dns"), transport)).jsonObject
        assertEquals("xrayfa-dns-1", root["outbounds"]!!.jsonArray.last().jsonObject["tag"]!!.jsonPrimitive.content)
    }

    @Test fun nativeTunDoesNotAddSocksAndPreparationIsRepeatable() {
        val t = transport.copy(nativeTun = true)
        assertEquals(JsonVpnConfig.prepare(source, t), JsonVpnConfig.prepare(source, t))
        val root = Json.parseToJsonElement(JsonVpnConfig.prepare(source, t)).jsonObject
        assertEquals("tun", root["inbounds"]!!.jsonArray[0].jsonObject["protocol"]!!.jsonPrimitive.content)
        assertNull(root["api"])
    }

    @Test fun mappingRemovesRemoteTransportAndKeepsSniffing() {
        val text = """{"inbounds":[{"tag":"input","protocol":"vless","listen":"0.0.0.0","port":443,"streamSettings":{"security":"tls"},"sniffing":{"enabled":true}}],"outbounds":[{"protocol":"freedom"}]}"""
        val root = Json.parseToJsonElement(JsonVpnConfig.prepare(text, transport, "input")).jsonObject
        val inbound = root["inbounds"]!!.jsonArray.single().jsonObject
        assertNull(inbound["streamSettings"])
        assertEquals("127.0.0.1", inbound["listen"]!!.jsonPrimitive.content)
        assertEquals(true, inbound["sniffing"]!!.jsonObject["enabled"]!!.jsonPrimitive.boolean)
        assertFailsWith<JsonConfigException> { JsonVpnConfig.inspect("""{"outbounds":[{"protocol":"freedom"}],"stats":null}""") }
        assertFailsWith<JsonConfigException> { JsonVpnConfig.prepare("""{"outbounds":[{"protocol":"freedom"}],"routing":{"rules":[null]}}""", transport) }
    }
}
