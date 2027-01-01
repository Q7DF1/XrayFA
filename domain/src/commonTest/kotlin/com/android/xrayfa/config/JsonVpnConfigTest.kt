package com.android.xrayfa.config

import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.Rule
import com.android.xrayfa.common.routing.encodeRules
import com.android.xrayfa.model.JSON_CONFIG_PREFIX
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.jsonConfigIdentifier
import com.android.xrayfa.model.jsonFollowAppDns
import com.android.xrayfa.model.jsonFollowAppRouting
import com.android.xrayfa.model.jsonInboundTag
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

        // Case-insensitive Go JSON field matching must not bypass external file bans.
        for (payload in listOf(
            """{"outbounds":[{"protocol":"vless","streamSettings":{"tlsSettings":{"certificates":[{"CertificateFile":"/etc/hostname"}]}}}]}""",
            """{"outbounds":[{"protocol":"vless","streamSettings":{"tlsSettings":{"certificates":[{"KEYFILE":"/etc/shadow"}]}}}]}""",
            """{"outbounds":[{"protocol":"freedom"}],"Log":{"Error":"/tmp/pwned.log"}}""",
            """{"outbounds":[{"protocol":"freedom"}],"log":{"ACCESS":"/tmp/pwned.log"}}""",
        )) {
            val err = assertFailsWith<JsonConfigException> { JsonVpnConfig.inspect(payload) }
            assertEquals(JsonConfigError.EXTERNAL_FILE, err.reason)
        }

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

    @Test fun followAppRoutingReordersPrimaryPreservesCustomOutboundsAndReactsToSettings() {
        // Outbounds intentionally put "direct" (with custom fragment) at index 0 and "proxy" at index 1.
        val config = """{
            "outbounds": [
                {"protocol": "freedom", "tag": "direct", "settings": {"fragment": {"packets": "tlshello"}}},
                {"protocol": "vless", "tag": "proxy"}
            ],
            "routing": {"rules": [{"type": "field", "outboundTag": "direct", "domain": ["geosite:all"]}]}
        }"""
        val routeTransport = transport.copy(
            appRouting = JsonAppRouting(
                routingMode = RoutingMode.ROUTE.code,
                routingRules = encodeRules(
                    listOf(
                        Rule(domain = listOf("geosite:cn"), outboundTag = "direct"),
                        Rule(domain = listOf("geosite:category-ads-all"), outboundTag = "block"),
                    ),
                ),
                domainStrategy = DomainStrategy.IP_ON_DEMAND.code,
            ),
        )
        val routeRuntime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(config, routeTransport, followAppRouting = true),
        ).jsonObject
        // Synthesized VPN inbound must enable sniffing so domain/geosite routing rules match on TUN/SOCKS.
        val sniffing = routeRuntime["inbounds"]!!.jsonArray[0].jsonObject["sniffing"]!!.jsonObject
        assertEquals(true, sniffing["enabled"]?.jsonPrimitive?.boolean)
        assertEquals(
            listOf("http", "tls", "quic"),
            sniffing["destOverride"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals(false, sniffing["routeOnly"]?.jsonPrimitive?.boolean)
        val outbounds = routeRuntime["outbounds"]!!.jsonArray.map { it.jsonObject }
        // Primary proxy outbound is moved to index 0 so Route-mode fallback never leaks to direct.
        assertEquals("proxy", outbounds[0]["tag"]?.jsonPrimitive?.content)
        // Custom direct outbound with fragment is preserved untouched.
        val directOutbound = outbounds.single { it["tag"]?.jsonPrimitive?.content == "direct" }
        assertEquals("tlshello", directOutbound["settings"]!!.jsonObject["fragment"]!!.jsonObject["packets"]!!.jsonPrimitive.content)
        // Missing "block" outbound is auto-appended as blackhole.
        assertEquals("blackhole", outbounds.single { it["tag"]?.jsonPrimitive?.content == "block" }["protocol"]?.jsonPrimitive?.content)

        val routing = routeRuntime["routing"]!!.jsonObject
        assertEquals("IPOnDemand", routing["domainStrategy"]?.jsonPrimitive?.content)
        val rules = routing["rules"]!!.jsonArray.map { it.jsonObject }
        assertEquals("198.18.0.1", rules[0]["ip"]!!.jsonArray[0].jsonPrimitive.content)
        assertTrue(rules.any { it["outboundTag"]?.jsonPrimitive?.content == "direct" && it["domain"]?.jsonArray?.get(0)?.jsonPrimitive?.content == "geosite:cn" })
        assertTrue(rules.none { it["domain"]?.jsonArray?.get(0)?.jsonPrimitive?.content == "geosite:all" })

        // Switching to Global mode dynamically replaces rules with global catch-all.
        val globalRuntime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(
                config,
                transport.copy(appRouting = JsonAppRouting(routingMode = RoutingMode.GLOBAL.code)),
                followAppRouting = true,
            ),
        ).jsonObject
        val globalRules = globalRuntime["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
        assertTrue(globalRules.any { it["port"]?.jsonPrimitive?.content == "0-65535" && it["outboundTag"]?.jsonPrimitive?.content == "proxy" })
    }

    @Test fun followAppRoutingRewritesProxyTagForCustomOrUntaggedOutboundAndHandlesHttpUdp() {
        // Non-proxy tag at index 1 behind direct -> promoted to index 0 and proxy rules rewritten to "my-vless".
        val customTagged = """{
            "outbounds": [
                {"protocol": "freedom", "tag": "direct"},
                {"protocol": "vless", "tag": "my-vless"}
            ]
        }"""
        val globalTransport = transport.copy(appRouting = JsonAppRouting(routingMode = RoutingMode.GLOBAL.code))
        val runtime1 = Json.parseToJsonElement(
            JsonVpnConfig.prepare(customTagged, globalTransport, followAppRouting = true),
        ).jsonObject
        assertEquals("my-vless", runtime1["outbounds"]!!.jsonArray[0].jsonObject["tag"]?.jsonPrimitive?.content)
        val rules1 = runtime1["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
        assertTrue(rules1.any { it["outboundTag"]?.jsonPrimitive?.content == "my-vless" && it["port"]?.jsonPrimitive?.content == "0-65535" })

        // Untagged HTTP outbound gets a generated proxy tag and UDP Direct (TCP-only proxy) rule.
        val untaggedHttp = """{"outbounds": [{"protocol": "http"}]}"""
        val runtime2 = Json.parseToJsonElement(
            JsonVpnConfig.prepare(untaggedHttp, globalTransport, followAppRouting = true),
        ).jsonObject
        assertEquals("proxy", runtime2["outbounds"]!!.jsonArray[0].jsonObject["tag"]?.jsonPrimitive?.content)
        val rules2 = runtime2["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
        assertTrue(rules2.any { it["network"]?.jsonPrimitive?.content == "udp" && it["outboundTag"]?.jsonPrimitive?.content == "direct" })
    }

    @Test fun followAppRoutingFailsClosedOnUnknownCustomRuleTagsAndResolvesPortConflict() {
        val simple = """{"outbounds": [{"protocol": "vless", "tag": "proxy"}]}"""
        val unknownTagTransport = transport.copy(
            appRouting = JsonAppRouting(
                routingMode = RoutingMode.ROUTE.code,
                routingRules = encodeRules(listOf(Rule(domain = listOf("example.com"), outboundTag = "missing-warp"))),
            ),
        )
        val err1 = assertFailsWith<JsonConfigException> {
            JsonVpnConfig.prepare(simple, unknownTagTransport, followAppRouting = true)
        }
        assertEquals(JsonConfigError.INVALID_CONFIG, err1.reason)
        assertEquals("missing-warp", err1.detail)

        val balancerTransport = transport.copy(
            appRouting = JsonAppRouting(
                routingMode = RoutingMode.ROUTE.code,
                routingRules = encodeRules(listOf(Rule(domain = listOf("example.com"), balancerTag = "my-balancer"))),
            ),
        )
        val err2 = assertFailsWith<JsonConfigException> {
            JsonVpnConfig.prepare(simple, balancerTransport, followAppRouting = true)
        }
        assertEquals(JsonConfigError.INVALID_CONFIG, err2.reason)
        assertEquals("my-balancer", err2.detail)

        // Imported config with two inbounds (one colliding with socksPort) + ambiguous rules succeeds when followAppRouting = true.
        val multiInbound = """{
            "inbounds": [
                {"tag": "socks-in", "protocol": "socks", "listen": "127.0.0.1", "port": 12345},
                {"tag": "http-in", "protocol": "http", "listen": "127.0.0.1", "port": 12346}
            ],
            "outbounds": [{"protocol": "vless", "tag": "proxy"}],
            "routing": {"rules": [{"type": "field", "inboundTag": ["socks-in", "http-in"], "outboundTag": "proxy"}]}
        }"""
        val runtime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(multiInbound, transport, followAppRouting = true),
        ).jsonObject
        assertEquals("socks-in", runtime["inbounds"]!!.jsonArray[0].jsonObject["tag"]?.jsonPrimitive?.content)
        assertTrue(JsonVpnConfig.analyzeDraft(multiInbound).hasRouting)
        assertFalse(JsonVpnConfig.analyzeDraft(simple).hasRouting)
    }

    @Test fun jsonConfigIdentifierRoundTripsInboundTagAndFollowAppRoutingSafely() {
        val id1 = jsonConfigIdentifier("abc", "client /1", followAppRouting = true)
        assertEquals("json-config://abc?inbound=client+%2F1&routing=app", id1)
        val node1 = Node(protocolPrefix = JSON_CONFIG_PREFIX, address = "", port = 0, subscriptionId = -1, url = id1)
        assertEquals("client /1", node1.jsonInboundTag)
        assertTrue(node1.jsonFollowAppRouting)

        val id2 = jsonConfigIdentifier("abc", null, followAppRouting = true)
        assertEquals("json-config://abc?routing=app", id2)
        val node2 = node1.copy(url = id2)
        assertNull(node2.jsonInboundTag)
        assertTrue(node2.jsonFollowAppRouting)

        // Managed XDRIVE never opts into jsonFollowAppRouting.
        val xdrive = node1.copy(url = "json-config://xdrive-123?routing=app")
        assertFalse(xdrive.jsonFollowAppRouting)

        // Ordinary share link never leaks jsonInboundTag or jsonFollowAppRouting.
        val vless = Node(protocolPrefix = "vless", address = "a", port = 443, subscriptionId = -1, url = "vless://id@a:443?inbound=foo&routing=app")
        assertNull(vless.jsonInboundTag)
        assertFalse(vless.jsonFollowAppRouting)

        // Malformed percent encoding degrades to null without throwing.
        val badEscape = node1.copy(url = "json-config://abc?inbound=%ZZ&routing=app#frag")
        assertNull(badEscape.jsonInboundTag)
        assertTrue(badEscape.jsonFollowAppRouting)

        // Legacy URL without dns param defaults jsonFollowAppDns = true; explicit dns=custom sets false.
        val legacy = node1.copy(url = "json-config://legacy")
        assertFalse(legacy.jsonFollowAppRouting)
        assertTrue(legacy.jsonFollowAppDns)

        val customDnsId = jsonConfigIdentifier("abc", "in1", followAppRouting = true, followAppDns = false)
        assertEquals("json-config://abc?inbound=in1&routing=app&dns=custom", customDnsId)
        val customDnsNode = node1.copy(url = customDnsId)
        assertEquals("in1", customDnsNode.jsonInboundTag)
        assertTrue(customDnsNode.jsonFollowAppRouting)
        assertFalse(customDnsNode.jsonFollowAppDns)

        // Managed XDRIVE always forces jsonFollowAppDns = true.
        val xdriveDns = node1.copy(url = "json-config://xdrive-123?dns=custom")
        assertTrue(xdriveDns.jsonFollowAppDns)
    }

    @Test fun followAppDnsPreservesCustomDnsServersWhenDisabledAndFallsBackWhenMissingOrXDrive() {
        val customDnsConfig = """{
            "outbounds": [{"protocol": "vless", "tag": "proxy"}],
            "dns": {
                "hosts": {"example.internal": "10.0.0.1"},
                "servers": [
                    {"address": "223.5.5.5", "domains": ["geosite:cn"]},
                    "https://1.1.1.1/dns-query"
                ]
            }
        }"""
        val analysis = JsonVpnConfig.analyzeDraft(customDnsConfig)
        assertTrue(analysis.hasDnsServers)
        assertFalse(analysis.hasRouting)

        // followAppDns = false keeps custom dns.servers and custom dns.hosts intact.
        val customRuntime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(customDnsConfig, transport, followAppDns = false),
        ).jsonObject
        val customDns = customRuntime["dns"]!!.jsonObject
        assertEquals(2, customDns["servers"]!!.jsonArray.size)
        assertEquals("223.5.5.5", customDns["servers"]!!.jsonArray[0].jsonObject["address"]?.jsonPrimitive?.content)
        assertEquals("10.0.0.1", customDns["hosts"]!!.jsonObject["example.internal"]?.jsonPrimitive?.content)
        assertNull(customDns["hosts"]!!.jsonObject["full:dns.google"])
        assertEquals("UseIPv4", customDns["queryStrategy"]?.jsonPrimitive?.content)

        // When JSON omits dns.servers (or servers is empty), followAppDns = false still falls back to app DNS.
        val noDns = """{"outbounds": [{"protocol": "freedom"}], "dns": {"servers": []}}"""
        assertFalse(JsonVpnConfig.analyzeDraft(noDns).hasDnsServers)
        val fallbackRuntime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(noDns, transport, followAppDns = false),
        ).jsonObject
        assertEquals(
            listOf("https://dns.google/dns-query", "https://cloudflare-dns.com/dns-query"),
            fallbackRuntime["dns"]!!.jsonObject["servers"]!!.jsonArray.map { it.jsonPrimitive.content },
        )

        // XDRIVE always uses app DNS with 30s timeout even if followAppDns = false.
        val xdriveWithDns = """{"outbounds":[{"protocol":"vless","streamSettings":{"network":"xdrive"}}],"dns":{"servers":["9.9.9.9"]}}"""
        val xdriveRuntime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(xdriveWithDns, transport, followAppDns = false),
        ).jsonObject
        assertTrue(xdriveRuntime["dns"]!!.jsonObject["servers"]!!.jsonArray.all { it.jsonObject["timeoutMs"]?.jsonPrimitive?.int == 30_000 })

        // Non-array dns.servers and non-object dns.hosts fail inspect().
        assertFailsWith<JsonConfigException> {
            JsonVpnConfig.inspect("""{"outbounds":[{"protocol":"freedom"}],"dns":{"servers":"8.8.8.8"}}""")
        }
        assertFailsWith<JsonConfigException> {
            JsonVpnConfig.inspect("""{"outbounds":[{"protocol":"freedom"}],"dns":{"hosts":["bad"]}}""")
        }

        // followAppDns = false preserves explicit queryStrategy; followAppDns = true overrides incompatible UseIPv6.
        val ipv6Dns = """{"outbounds":[{"protocol":"freedom"}],"dns":{"servers":["223.5.5.5"],"queryStrategy":"UseIPv6"}}"""
        val keptStrategy = Json.parseToJsonElement(
            JsonVpnConfig.prepare(ipv6Dns, transport.copy(ipV6Enabled = false), followAppDns = false),
        ).jsonObject["dns"]!!.jsonObject["queryStrategy"]?.jsonPrimitive?.content
        assertEquals("UseIPv6", keptStrategy)
        val overriddenStrategy = Json.parseToJsonElement(
            JsonVpnConfig.prepare(ipv6Dns, transport.copy(ipV6Enabled = false), followAppDns = true),
        ).jsonObject["dns"]!!.jsonObject["queryStrategy"]?.jsonPrimitive?.content
        assertEquals("UseIPv4", overriddenStrategy)

        // UDP DNS mode (DoH disabled) applies configured UDP servers when followAppDns = true.
        val udpRuntime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(
                customDnsConfig,
                transport.copy(dnsOverHttpsEnabled = false, udpDnsServers = listOf("9.9.9.9")),
                followAppDns = true,
            ),
        ).jsonObject
        assertEquals(listOf("9.9.9.9"), udpRuntime["dns"]!!.jsonObject["servers"]!!.jsonArray.map { it.jsonPrimitive.content })

        // Case-insensitive XDRIVE detection in analyzeDraft and prepare.
        val upperXDrive = """{"outbounds":[{"protocol":"vless","streamSettings":{"network":"XDRIVE"}}],"dns":{"servers":["8.8.8.8"]}}"""
        assertTrue(JsonVpnConfig.analyzeDraft(upperXDrive).usesXDrive)
        val upperXDriveRuntime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(upperXDrive, transport, followAppDns = false),
        ).jsonObject
        assertTrue(upperXDriveRuntime["dns"]!!.jsonObject["servers"]!!.jsonArray.all { it.jsonObject["timeoutMs"]?.jsonPrimitive?.int == 30_000 })
    }

    @Test fun followAppRoutingIgnoresDiscardedRuleTagWhenCollidingSocksOrTunExistsAndPreservesExplicitSniffing() {
        // Discarded routing.rules references only "http-in", while "socks-in" collides with socksPort.
        val collidingWithSingleRule = """{
            "inbounds": [
                {"tag": "socks-in", "protocol": "socks", "listen": "127.0.0.1", "port": 12345},
                {"tag": "http-in", "protocol": "http", "listen": "127.0.0.1", "port": 12346}
            ],
            "outbounds": [{"protocol": "vless", "tag": "proxy"}],
            "routing": {"rules": [{"type": "field", "inboundTag": ["http-in"], "outboundTag": "proxy"}]}
        }"""
        val runtime1 = Json.parseToJsonElement(
            JsonVpnConfig.prepare(collidingWithSingleRule, transport, followAppRouting = true),
        ).jsonObject
        assertEquals("socks-in", runtime1["inbounds"]!!.jsonArray[0].jsonObject["tag"]?.jsonPrimitive?.content)

        // Same for an existing tun inbound when discarded routing.rules references a different inbound.
        val tunWithSingleRule = """{
            "inbounds": [
                {"tag": "tun-in", "protocol": "tun", "port": 0, "sniffing": {"enabled": false}},
                {"tag": "http-in", "protocol": "http", "listen": "127.0.0.1", "port": 12346}
            ],
            "outbounds": [{"protocol": "vless"}],
            "routing": {"rules": [{"type": "field", "inboundTag": ["http-in"], "outboundTag": "direct"}]}
        }"""
        val runtime2 = Json.parseToJsonElement(
            JsonVpnConfig.prepare(tunWithSingleRule, transport, followAppRouting = true),
        ).jsonObject
        val adoptedInbound = runtime2["inbounds"]!!.jsonArray[0].jsonObject
        assertEquals("tun-in", adoptedInbound["tag"]?.jsonPrimitive?.content)
        // Explicit sniffing object on adopted inbound is preserved verbatim.
        assertEquals(false, adoptedInbound["sniffing"]!!.jsonObject["enabled"]?.jsonPrimitive?.boolean)

        // Inbound already named "proxy" forces unique tag "proxy-1" on untagged primary outbound.
        val inboundNamedProxy = """{
            "inbounds": [{"tag": "proxy", "protocol": "socks", "listen": "127.0.0.1", "port": 12345}],
            "outbounds": [{"protocol": "vless"}]
        }"""
        val runtime3 = Json.parseToJsonElement(
            JsonVpnConfig.prepare(inboundNamedProxy, transport, followAppRouting = true),
        ).jsonObject
        assertEquals("proxy-1", runtime3["outbounds"]!!.jsonArray[0].jsonObject["tag"]?.jsonPrimitive?.content)
    }

    @Test fun prepareAutomaticallyFlattensLegacySingleEndpointVnextServersAndVlessVmessMux() {
        val legacyAll = """{
            "outbounds": [
                {
                    "tag": "vless-old",
                    "protocol": "vless",
                    "settings": {
                        "vnext": [{
                            "address": "example.com",
                            "port": 443,
                            "users": [{"id": "00000000-0000-0000-0000-000000000001", "encryption": "none", "flow": "", "level": 0, "security": "auto"}]
                        }]
                    },
                    "streamSettings": {"network": "raw", "security": "tls"},
                    "mux": {"enabled": true, "concurrency": -1, "xudpConcurrency": 16, "xudpProxyUDP443": "allow"}
                },
                {
                    "tag": "vmess-old",
                    "protocol": "vmess",
                    "settings": {
                        "vnext": [{
                            "address": "example.com",
                            "port": 443,
                            "users": [{"id": "00000000-0000-0000-0000-000000000001", "security": "auto", "level": 8}]
                        }]
                    },
                    "mux": {"enabled": true, "concurrency": 4, "xudpConcurrency": 0}
                },
                {
                    "tag": "trojan-old",
                    "protocol": "trojan",
                    "settings": {"servers": [{"address": "example.com", "port": 443, "password": "secret"}]},
                    "streamSettings": {"network": "raw", "security": "tls"},
                    "mux": {"enabled": true, "concurrency": 8}
                },
                {
                    "tag": "ss-old",
                    "protocol": "shadowsocks",
                    "settings": {"servers": [{"address": "example.com", "port": 8388, "method": "aes-256-gcm", "password": "secret"}]}
                },
                {
                    "tag": "socks-old",
                    "protocol": "socks",
                    "settings": {"servers": [{"address": "example.com", "port": 1080, "users": [{"user": "u", "pass": "p"}]}]}
                },
                {
                    "tag": "http-old",
                    "protocol": "http",
                    "settings": {"servers": [{"address": "example.com", "port": 8080, "users": [{"user": "u", "pass": "p"}]}]}
                },
                {
                    "tag": "multi-vnext",
                    "protocol": "vless",
                    "settings": {
                        "vnext": [
                            {"address": "a.example", "port": 443, "users": [{"id": "00000000-0000-0000-0000-000000000001", "encryption": "none"}]},
                            {"address": "b.example", "port": 443, "users": [{"id": "00000000-0000-0000-0000-000000000001", "encryption": "none"}]}
                        ]
                    }
                }
            ]
        }"""
        val runtime = Json.parseToJsonElement(JsonVpnConfig.prepare(legacyAll, transport)).jsonObject
        val byTag = runtime["outbounds"]!!.jsonArray.associate { it.jsonObject["tag"]!!.jsonPrimitive.content to it.jsonObject }

        val vless = byTag["vless-old"]!!
        assertNull(vless["mux"])
        val vlessSettings = vless["settings"]!!.jsonObject
        assertNull(vlessSettings["vnext"])
        assertNull(vlessSettings["security"])
        assertEquals("example.com", vlessSettings["address"]!!.jsonPrimitive.content)
        assertEquals(443, vlessSettings["port"]!!.jsonPrimitive.int)
        assertEquals("00000000-0000-0000-0000-000000000001", vlessSettings["id"]!!.jsonPrimitive.content)
        val vlessMux = vlessSettings["multiplex"]!!.jsonObject
        assertEquals(0, vlessMux["maxInnerConns"]!!.jsonPrimitive.int)
        assertEquals(16, vlessMux["xudpMaxInnerConns"]!!.jsonPrimitive.int)
        assertEquals("allow", vlessMux["xudpProxyUDP443"]!!.jsonPrimitive.content)

        val vmess = byTag["vmess-old"]!!
        assertNull(vmess["mux"])
        val vmessSettings = vmess["settings"]!!.jsonObject
        assertNull(vmessSettings["vnext"])
        assertEquals("auto", vmessSettings["security"]!!.jsonPrimitive.content)
        assertEquals(4, vmessSettings["multiplex"]!!.jsonObject["maxInnerConns"]!!.jsonPrimitive.int)
        assertEquals(0, vmessSettings["multiplex"]!!.jsonObject["xudpMaxInnerConns"]!!.jsonPrimitive.int)
        assertEquals("reject", vmessSettings["multiplex"]!!.jsonObject["xudpProxyUDP443"]!!.jsonPrimitive.content)

        val trojan = byTag["trojan-old"]!!
        assertNull(trojan["mux"])
        assertNull(trojan["settings"]!!.jsonObject["servers"])
        assertNull(trojan["settings"]!!.jsonObject["multiplex"])
        assertEquals("secret", trojan["settings"]!!.jsonObject["password"]!!.jsonPrimitive.content)

        val ss = byTag["ss-old"]!!
        assertNull(ss["settings"]!!.jsonObject["servers"])
        assertEquals("aes-256-gcm", ss["settings"]!!.jsonObject["method"]!!.jsonPrimitive.content)

        val socks = byTag["socks-old"]!!
        assertNull(socks["settings"]!!.jsonObject["servers"])
        assertEquals("u", socks["settings"]!!.jsonObject["user"]!!.jsonPrimitive.content)
        assertEquals("p", socks["settings"]!!.jsonObject["pass"]!!.jsonPrimitive.content)

        val http = byTag["http-old"]!!
        assertNull(http["settings"]!!.jsonObject["servers"])
        assertEquals("u", http["settings"]!!.jsonObject["user"]!!.jsonPrimitive.content)
        assertEquals("p", http["settings"]!!.jsonObject["pass"]!!.jsonPrimitive.content)

        // Multi-endpoint vnext is left untouched so Xray-core surfaces its explicit migration error.
        assertEquals(2, byTag["multi-vnext"]!!["settings"]!!.jsonObject["vnext"]!!.jsonArray.size)
    }

    @Test fun defaultsDisableFallbackIfMatchAndRoutesDnsInboundBeforeGeoipPrivate() {
        val baseConfig = """{
            "outbounds": [
                {"protocol": "freedom", "tag": "direct"},
                {"protocol": "vless", "tag": "wg-exit"}
            ]
        }"""
        val globalUdpTransport = transport.copy(
            dnsOverHttpsEnabled = false,
            udpDnsServers = listOf("10.64.0.1"),
            appRouting = JsonAppRouting(routingMode = RoutingMode.GLOBAL.code),
        )
        val runtime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(baseConfig, globalUdpTransport, followAppRouting = true, followAppDns = true),
        ).jsonObject
        val dns = runtime["dns"]!!.jsonObject
        assertEquals(true, dns["disableFallbackIfMatch"]?.jsonPrimitive?.boolean)
        assertEquals("dns_inbound", dns["tag"]?.jsonPrimitive?.content)
        assertEquals(listOf("10.64.0.1"), dns["servers"]!!.jsonArray.map { it.jsonPrimitive.content })

        val rules = runtime["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
        val dnsUpstreamIdx = rules.indexOfFirst {
            it["inboundTag"]?.jsonArray?.map { t -> t.jsonPrimitive.content } == listOf("dns_inbound") &&
                it["outboundTag"]?.jsonPrimitive?.content == "wg-exit"
        }
        val privateDirectIdx = rules.indexOfFirst {
            it["ip"]?.jsonArray?.map { ip -> ip.jsonPrimitive.content } == listOf("geoip:private") &&
                it["outboundTag"]?.jsonPrimitive?.content == "direct"
        }
        assertTrue(dnsUpstreamIdx in 1 until privateDirectIdx)

        // Custom split DNS also defaults disableFallbackIfMatch = true when omitted.
        val splitDns = """{
            "outbounds": [{"protocol": "vless", "tag": "proxy"}],
            "dns": {
                "servers": [
                    {"address": "10.64.0.1", "domains": ["geosite:geolocation-!cn"]},
                    "udp+local://223.5.5.5"
                ]
            }
        }"""
        val splitRuntime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(splitDns, globalUdpTransport, followAppRouting = true, followAppDns = false),
        ).jsonObject
        assertEquals(true, splitRuntime["dns"]!!.jsonObject["disableFallbackIfMatch"]?.jsonPrimitive?.boolean)
        assertEquals("dns_inbound", splitRuntime["dns"]!!.jsonObject["tag"]?.jsonPrimitive?.content)

        // Explicit disableFallbackIfMatch: false is preserved verbatim.
        val explicitFalse = """{
            "outbounds": [{"protocol": "vless", "tag": "proxy"}],
            "dns": {"servers": ["8.8.8.8"], "disableFallbackIfMatch": false}
        }"""
        val explicitFalseRuntime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(explicitFalse, transport, followAppRouting = false, followAppDns = false),
        ).jsonObject
        assertEquals(false, explicitFalseRuntime["dns"]!!.jsonObject["disableFallbackIfMatch"]?.jsonPrimitive?.boolean)

        // Xray-core rejects disableFallbackIfMatch when dns.script is configured; skip default injection.
        val scriptedDns = """{
            "outbounds": [{"protocol": "vless", "tag": "proxy"}],
            "dns": {
                "script": "function lookup(ctx) return {ip={'1.1.1.1'}} end",
                "servers": ["8.8.8.8"]
            }
        }"""
        val scriptedRuntime = Json.parseToJsonElement(
            JsonVpnConfig.prepare(scriptedDns, transport, followAppRouting = false, followAppDns = false),
        ).jsonObject
        assertNull(scriptedRuntime["dns"]!!.jsonObject["disableFallbackIfMatch"])

        // Custom dns.tag colliding with VPN inbound tag must not hijack VPN inbound traffic.
        val collidingDnsTag = """{
            "inbounds": [{"tag": "vpn-in", "protocol": "socks", "listen": "127.0.0.1", "port": 12345}],
            "outbounds": [{"protocol": "vless", "tag": "proxy"}],
            "dns": {"tag": "vpn-in", "servers": ["8.8.8.8"]}
        }"""
        val collidingCustom = Json.parseToJsonElement(
            JsonVpnConfig.prepare(collidingDnsTag, transport, followAppRouting = true, followAppDns = false),
        ).jsonObject
        val collidingRules = collidingCustom["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
        assertTrue(
            collidingRules.none {
                it["inboundTag"]?.jsonArray?.map { t -> t.jsonPrimitive.content } == listOf("vpn-in") &&
                    it["port"] == null &&
                    it["outboundTag"]?.jsonPrimitive?.content == "proxy"
            },
        )
    }
}
