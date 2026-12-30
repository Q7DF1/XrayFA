package com.android.xrayfa.parser

import com.android.xrayfa.common.core.CoreStartOptions
import com.android.xrayfa.common.routing.BuiltInRoutePreset
import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.common.routing.RegionRoutingPreset
import com.android.xrayfa.common.routing.Rule
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.addCustomRouteRule
import com.android.xrayfa.common.routing.buildRouteRuleEntries
import com.android.xrayfa.common.routing.defaultRouteList
import com.android.xrayfa.common.routing.encodeRules
import com.android.xrayfa.common.routing.flattenRouteRuleEntries
import com.android.xrayfa.common.routing.moveRouteRuleEntry
import com.android.xrayfa.common.routing.toggleCustomRouteRule
import com.android.xrayfa.common.routing.togglePresetRule
import com.android.xrayfa.config.JsonAppRouting
import com.android.xrayfa.config.JsonVpnConfig
import com.android.xrayfa.config.JsonVpnTransport
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AbstractConfigParserGoldenTest {

    private val factory = ParserTestFixtures.factory()
    private val json = Json

    @Test
    fun routeMode_keepsRegionPresetsIndependentAndAfterCustomOverrides() {
        val custom = Rule(domain = listOf("full:example.ru"), outboundTag = "proxy")
        val presets = RegionRoutingPreset.entries.flatMap { it.rules }
        val routing = factory.getParser(ShareLinks.VLESS).getBaseRoutingObject(
            ParserTestFixtures.settings.copy(
                routingMode = RoutingMode.ROUTE.code,
                routingRules = encodeRules(listOf(custom) + presets),
            ),
        ).rules!!
        assertEquals("dns-out", routing.first().outboundTag)
        assertEquals(listOf("dns_inbound"), routing[1].inboundTag)
        assertEquals("proxy", routing[1].outboundTag)
        assertEquals(listOf(custom.toRuleObject()) + presets.map { it.toRuleObject() }, routing.drop(2))
        assertTrue(routing.drop(3).all { it.domain == null || it.ip == null })
    }

    @Test
    fun reorderingRouteRulesDirectlyReordersFinalXrayJsonRules() = runBlocking {
        val customRule = Rule(
            domain = listOf("full:override.example"),
            outboundTag = "direct",
            ruleTag = "Override Direct",
        )
        val beforeRules = defaultRouteList + customRule
        val beforeEntries = buildRouteRuleEntries(beforeRules)
        // Initial active UI order: Proxy Telegram & Google (0), Bypass Mainland China (1), Block Ads (2), Override Direct (3)
        // Move Override Direct (3) to index 0, then move Block Ads (now 3) to index 1.
        val afterEntries = moveRouteRuleEntry(
            moveRouteRuleEntry(beforeEntries, fromIndex = 3, toIndex = 0),
            fromIndex = 3,
            toIndex = 1,
        )
        val afterRules = flattenRouteRuleEntries(beforeRules, afterEntries)

        suspend fun parseRuleTagsFromXrayJson(rules: List<Rule>): List<String?> {
            val customFactory = ParserTestFixtures.factory(
                ParserTestFixtures.settings.copy(
                    routingMode = RoutingMode.ROUTE.code,
                    routingRules = encodeRules(rules),
                ),
            )
            val generated = customFactory.getParser(ShareLinks.VLESS).parse(CoreStartOptions(url = ShareLinks.VLESS))
            val root = json.parseToJsonElement(generated).jsonObject
            return root["routing"]!!.jsonObject["rules"]!!.jsonArray.map {
                it.jsonObject["ruleTag"]?.jsonPrimitive?.content
            }
        }

        val beforeJsonTags = parseRuleTagsFromXrayJson(beforeRules)
        val afterJsonTags = parseRuleTagsFromXrayJson(afterRules)

        // System rules remain fixed at the top of routing.rules in final Xray JSON.
        assertEquals(listOf("DNS Traffic", "DNS Upstream", "API Traffic"), beforeJsonTags.take(3))
        assertEquals(listOf("DNS Traffic", "DNS Upstream", "API Traffic"), afterJsonTags.take(3))

        // User & preset rules appear in the exact UI order inside final Xray JSON.
        assertEquals(
            listOf(
                "Proxy Telegram & Google",
                "Bypass Mainland China",
                "Bypass Mainland China IP",
                "Ad Block",
                "Override Direct",
            ),
            beforeJsonTags.drop(3),
        )
        assertEquals(
            listOf(
                "Override Direct",
                "Ad Block",
                "Proxy Telegram & Google",
                "Bypass Mainland China",
                "Bypass Mainland China IP",
            ),
            afterJsonTags.drop(3),
        )

        // Custom JSON node following app routing reflects the exact same rule order in final JSON.
        val rawJsonNode = """{"outbounds":[{"protocol":"vless","tag":"proxy"}]}"""
        val baseTransport = JsonVpnTransport(
            appRouting = JsonAppRouting(
                routingMode = RoutingMode.ROUTE.code,
                routingRules = encodeRules(afterRules),
                domainStrategy = DomainStrategy.IP_IF_NON_MATCH.code,
            ),
        )
        val preparedJson = json.parseToJsonElement(
            JsonVpnConfig.prepare(rawJsonNode, baseTransport, followAppRouting = true),
        ).jsonObject
        val preparedRuleTags = preparedJson["routing"]!!.jsonObject["rules"]!!.jsonArray.map {
            it.jsonObject["ruleTag"]?.jsonPrimitive?.content
        }
        // Index 0 is VPN DNS intercept (no ruleTag), index 1 is DNS Upstream, followed by exact reordered rules.
        assertEquals(listOf(null, "DNS Upstream"), preparedRuleTags.take(2))
        assertEquals(
            listOf(
                "Override Direct",
                "Ad Block",
                "Proxy Telegram & Google",
                "Bypass Mainland China",
                "Bypass Mainland China IP",
            ),
            preparedRuleTags.drop(2),
        )

        // Drag disabled Bypass Russia to slot 0: must stay omitted from final Xray JSON while disabled,
        // then appear first in final Xray JSON immediately upon toggling ON in place.
        val russiaAtTopDisabled = flattenRouteRuleEntries(
            afterRules,
            moveRouteRuleEntry(afterEntries, fromIndex = 4, toIndex = 0),
        )
        assertEquals(
            listOf(
                "Override Direct",
                "Ad Block",
                "Proxy Telegram & Google",
                "Bypass Mainland China",
                "Bypass Mainland China IP",
            ),
            parseRuleTagsFromXrayJson(russiaAtTopDisabled).drop(3),
        )
        val russiaAtTopEnabled = togglePresetRule(russiaAtTopDisabled, BuiltInRoutePreset.BYPASS_RUSSIA, enabled = true)
        assertEquals(
            listOf(
                "region:ru:domain",
                "region:ru:ip",
                "Override Direct",
                "Ad Block",
                "Proxy Telegram & Google",
                "Bypass Mainland China",
                "Bypass Mainland China IP",
            ),
            parseRuleTagsFromXrayJson(russiaAtTopEnabled).drop(3),
        )
    }

    @Test
    fun routeMode_migratesSavedChinaPresetToIndependentRuntimeRules() {
        val legacy = Rule(
            domain = listOf("geosite:cn", "geosite:geolocation-cn"),
            ip = listOf("geoip:cn"),
            outboundTag = "direct",
            ruleTag = "Bypass Mainland China",
        )
        val custom = legacy.copy(ruleTag = "Custom AND rule", port = "443")
        val parser = factory.getParser(ShareLinks.VLESS)
        val routing = parser.getBaseRoutingObject(ParserTestFixtures.settings.copy(
            routingMode = RoutingMode.ROUTE.code,
            routingRules = encodeRules(listOf(custom, legacy)),
        ))
        val rules = routing.rules!!
        assertEquals(5, rules.size)
        assertEquals("dns-out", rules[0].outboundTag)
        assertEquals(listOf("dns_inbound"), rules[1].inboundTag)
        assertEquals("proxy", rules[1].outboundTag)
        assertEquals(custom.toRuleObject(), rules[2])
        assertEquals(legacy.copy(ip = null).toRuleObject(), rules[3])
        assertEquals(legacy.copy(domain = null, ruleTag = "Bypass Mainland China IP").toRuleObject(), rules[4])
    }

    @Test
    fun routeMode_repairsSavedSplitRulesWithDuplicateTags() {
        val domain = Rule(
            domain = listOf("geosite:cn", "geosite:geolocation-cn"),
            outboundTag = "direct",
            ruleTag = "Bypass Mainland China",
        )
        val ip = domain.copy(domain = null, ip = listOf("geoip:cn"))
        val rules = factory.getParser(ShareLinks.VLESS).getBaseRoutingObject(
            ParserTestFixtures.settings.copy(
                routingMode = RoutingMode.ROUTE.code,
                routingRules = encodeRules(listOf(domain, ip)),
            ),
        ).rules!!
        assertEquals("dns-out", rules.first().outboundTag)
        assertEquals(listOf("dns_inbound"), rules[1].inboundTag)
        assertEquals("proxy", rules[1].outboundTag)
        assertEquals(listOf(domain.toRuleObject(), ip.copy(ruleTag = "Bypass Mainland China IP").toRuleObject()), rules.drop(2))
        val tags = rules.mapNotNull { it.ruleTag }
        assertEquals(tags.size, tags.toSet().size)
    }

    @Test
    fun deviceDnsIsInterceptedBeforeOtherRulesInEveryRoutingMode() {
        val dnsOverride = Rule(
            inboundTag = listOf("tun"),
            port = "53",
            outboundTag = "direct",
        )
        val parser = factory.getParser(ShareLinks.VLESS)
        val globalRules = parser.getBaseRoutingObject(
            ParserTestFixtures.settings.copy(routingMode = RoutingMode.GLOBAL.code),
        ).rules!!
        val routeRules = parser.getBaseRoutingObject(
            ParserTestFixtures.settings.copy(
                routingMode = RoutingMode.ROUTE.code,
                routingRules = encodeRules(listOf(dnsOverride)),
            ),
        ).rules!!
        val tcpOnlyRules = parser.getBaseRoutingObject(
            ParserTestFixtures.settings.copy(routingMode = RoutingMode.GLOBAL.code),
            tcpOnlyProxy = true,
        ).rules!!

        listOf(globalRules, routeRules, tcpOnlyRules).forEach { rules ->
            assertEquals("dns-out", rules.first().outboundTag)
            assertEquals(listOf("tun", "socks"), rules.first().inboundTag)
            assertEquals("53", rules.first().port)
            assertEquals(1, rules.count {
                it.inboundTag == listOf("tun", "socks") && it.port == "53" && it.outboundTag == "dns-out"
            })
        }
    }

    @Test
    fun generatedConfigUsesGoogleAndCloudflareDohWithBootstrapHosts() = runBlocking {
        val root = json.parseToJsonElement(
            factory.getParser(ShareLinks.VLESS).parse(CoreStartOptions(url = ShareLinks.VLESS)),
        ).jsonObject
        val dns = root["dns"]!!.jsonObject
        val servers = dns["servers"]!!.jsonArray.map { it.jsonPrimitive.content }
        val hosts = dns["hosts"]!!.jsonObject

        assertEquals(
            listOf("https://dns.google/dns-query", "https://cloudflare-dns.com/dns-query"),
            servers,
        )
        assertEquals("true", dns["disableFallbackIfMatch"]!!.jsonPrimitive.content)
        assertEquals(listOf("8.8.8.8", "8.8.4.4"), hosts["full:dns.google"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals(listOf("1.1.1.1", "1.0.0.1"), hosts["full:cloudflare-dns.com"]!!.jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun udpDnsUpstreamRoutesThroughProxyBeforePrivateAndCnDirectRules() = runBlocking {
        val globalSettings = ParserTestFixtures.settings.copy(
            dnsOverHttpsEnabled = false,
            udpDnsServers = "10.64.0.1,8.8.8.8",
            routingMode = RoutingMode.GLOBAL.code,
        )
        val globalRoot = json.parseToJsonElement(
            ParserTestFixtures.factory(globalSettings).getParser(ShareLinks.VLESS)
                .parse(CoreStartOptions(url = ShareLinks.VLESS)),
        ).jsonObject
        val dns = globalRoot["dns"]!!.jsonObject
        assertEquals("true", dns["disableFallbackIfMatch"]!!.jsonPrimitive.content)
        assertEquals("dns_inbound", dns["tag"]!!.jsonPrimitive.content)
        assertEquals(listOf("10.64.0.1", "8.8.8.8"), dns["servers"]!!.jsonArray.map { it.jsonPrimitive.content })
        val globalRules = globalRoot["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
        val dnsUpstreamIdx = globalRules.indexOfFirst {
            it["inboundTag"]?.jsonArray?.map { t -> t.jsonPrimitive.content } == listOf("dns_inbound") &&
                it["outboundTag"]?.jsonPrimitive?.content == "proxy"
        }
        val privateDirectIdx = globalRules.indexOfFirst {
            it["ip"]?.jsonArray?.map { ip -> ip.jsonPrimitive.content } == listOf("geoip:private") &&
                it["outboundTag"]?.jsonPrimitive?.content == "direct"
        }
        assertTrue(dnsUpstreamIdx in 1 until privateDirectIdx)

        // TCP-only HTTP proxy keeps UDP direct ahead of DNS Upstream so UDP DNS can still resolve while DoH uses proxy.
        val httpRoot = json.parseToJsonElement(
            ParserTestFixtures.factory(globalSettings).getParser(ShareLinks.HTTP)
                .parse(CoreStartOptions(url = ShareLinks.HTTP)),
        ).jsonObject
        val httpRules = httpRoot["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
        val udpDirectIdx = httpRules.indexOfFirst {
            it["network"]?.jsonPrimitive?.content == "udp" && it["outboundTag"]?.jsonPrimitive?.content == "direct"
        }
        val httpDnsUpstreamIdx = httpRules.indexOfFirst {
            it["inboundTag"]?.jsonArray?.map { t -> t.jsonPrimitive.content } == listOf("dns_inbound") &&
                it["outboundTag"]?.jsonPrimitive?.content == "proxy"
        }
        assertTrue(udpDirectIdx in 1 until httpDnsUpstreamIdx)
    }

    @Test
    fun generatedConfigUsesOnlyUserConfiguredDohServers() = runBlocking {
        val settings = ParserTestFixtures.settings.copy(
            dnsOverHttpsServers = "https://dns.quad9.net/dns-query, https://dns.adguard.com/dns-query",
            ipV6Enable = true,
        )
        val root = json.parseToJsonElement(
            ParserTestFixtures.factory(settings).getParser(ShareLinks.VLESS).parse(CoreStartOptions(url = ShareLinks.VLESS)),
        ).jsonObject
        val dns = root["dns"]!!.jsonObject

        assertEquals(
            listOf("https://dns.quad9.net/dns-query", "https://dns.adguard.com/dns-query"),
            dns["servers"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals("UseIP", dns["queryStrategy"]!!.jsonPrimitive.content)
        assertTrue(dns["servers"]!!.jsonArray.all { it.jsonPrimitive.content.startsWith("https://") })
        assertTrue("full:dns.google" !in dns["hosts"]!!.jsonObject)
        assertTrue("full:cloudflare-dns.com" !in dns["hosts"]!!.jsonObject)
    }

    @Test
    fun vless_parse_matchesFullConfigGolden() = runBlocking {
        val actual = factory.getParser(ShareLinks.VLESS).parse(CoreStartOptions(url = ShareLinks.VLESS))
        ParserTestFixtures.assertJsonEquals(VLESS_FULL_CONFIG_GOLDEN, actual)
    }

    @Test
    fun parse_chainsPreAndNextNodes() = runBlocking {
        val actual = factory.getParser(ShareLinks.VLESS).parse(
            CoreStartOptions(
                url = ShareLinks.VLESS,
                preUrl = ShareLinks.SOCKS,
                nextUrl = ShareLinks.TROJAN,
            ),
        )
        val outbounds = json.parseToJsonElement(actual).jsonObject["outbounds"]!!.jsonArray
        val tags = outbounds.map { it.jsonObject["tag"]!!.jsonPrimitive.content }
        assertEquals(
            listOf("pre-node", "proxy", "next-node", "direct", "dns-out", "api", "block"),
            tags,
        )
        val proxy = outbounds.first { it.jsonObject["tag"]!!.jsonPrimitive.content == "proxy" }
        assertEquals(
            "pre-node",
            proxy.jsonObject["streamSettings"]!!
                .jsonObject["sockopt"]!!
                .jsonObject["dialerProxy"]!!
                .jsonPrimitive.content,
        )
        val next = outbounds.first { it.jsonObject["tag"]!!.jsonPrimitive.content == "next-node" }
        assertEquals(
            "proxy",
            next.jsonObject["streamSettings"]!!
                .jsonObject["sockopt"]!!
                .jsonObject["dialerProxy"]!!
                .jsonPrimitive.content,
        )
        assertEquals("socks", outbounds[0].jsonObject["protocol"]!!.jsonPrimitive.content)
        assertEquals("trojan", outbounds[2].jsonObject["protocol"]!!.jsonPrimitive.content)
    }

    @Test
    fun http_parse_addsTcpOnlyProxyRules() = runBlocking {
        val actual = factory.getParser(ShareLinks.HTTP).parse(CoreStartOptions(url = ShareLinks.HTTP))
        val rules = json.parseToJsonElement(actual).jsonObject["routing"]!!.jsonObject["rules"]!!.jsonArray
        val ruleTags = rules.mapNotNull { it.jsonObject["ruleTag"]?.jsonPrimitive?.content }
        assertTrue(ruleTags.contains("DNS Traffic"))
        assertTrue(!ruleTags.contains("DNS Direct (TCP-only proxy)"))
        assertTrue(!ruleTags.contains("Block QUIC (TCP-only proxy)"))
        assertTrue(ruleTags.contains("UDP Direct (TCP-only proxy)"))
        val udpDirect = rules.first {
            it.jsonObject["ruleTag"]?.jsonPrimitive?.content == "UDP Direct (TCP-only proxy)"
        }.jsonObject
        assertEquals("udp", udpDirect["network"]?.jsonPrimitive?.content)
        assertTrue("port" !in udpDirect)
    }

    @Test
    fun buildEditableJsonTemplate_isImmediatelyPreparableAndSupportsExtraFreedomOutbound() = runBlocking {
        val template = factory.getParser(ShareLinks.VLESS).buildEditableJsonTemplate(
            CoreStartOptions(
                url = ShareLinks.VLESS,
                preUrl = ShareLinks.SOCKS,
            ),
        )
        val root = json.parseToJsonElement(template).jsonObject
        assertNull(root["inbounds"])
        assertNull(root["api"])
        assertNull(root["dns"])
        assertNull(root["routing"])

        val outbounds = root["outbounds"]!!.jsonArray.map { it.jsonObject }
        assertEquals("proxy", outbounds[0]["tag"]?.jsonPrimitive?.content)
        assertEquals("pre-node", outbounds[0]["streamSettings"]!!.jsonObject["sockopt"]!!.jsonObject["dialerProxy"]!!.jsonPrimitive.content)
        assertTrue(outbounds.none { it["tag"]?.jsonPrimitive?.content in setOf("dns-out", "api") })

        // Template must pass JsonVpnConfig.prepare directly in both SOCKS and native TUN modes (custom and app routing).
        val preparedSocks = JsonVpnConfig.prepare(template, JsonVpnTransport(nativeTun = false), followAppRouting = true)
        val preparedTun = JsonVpnConfig.prepare(template, JsonVpnTransport(nativeTun = true), followAppRouting = false)
        assertTrue(preparedSocks.isNotBlank())
        assertTrue(preparedTun.isNotBlank())

        // Appending an extra custom freedom outbound must continue to validate and prepare cleanly.
        val extraFreedom = buildJsonObject {
            put("protocol", "freedom")
            put("tag", "fragment")
        }
        val modified = JsonObject(root + ("outbounds" to JsonArray(outbounds + extraFreedom))).toString()
        val preparedModified = json.parseToJsonElement(
            JsonVpnConfig.prepare(modified, JsonVpnTransport(), followAppRouting = true),
        ).jsonObject
        assertTrue(
            preparedModified["outbounds"]!!.jsonArray.any {
                it.jsonObject["tag"]?.jsonPrimitive?.content == "fragment" &&
                    it.jsonObject["protocol"]?.jsonPrimitive?.content == "freedom"
            },
        )
    }

    @Test
    fun buildEditableJsonTemplate_omitsStaticRoutingAndAddsSockoptOnSocks() = runBlocking {
        val template = factory.getParser(ShareLinks.SOCKS).buildEditableJsonTemplate(
            CoreStartOptions(
                url = ShareLinks.SOCKS,
                preUrl = ShareLinks.HTTP,
                nextUrl = ShareLinks.TROJAN,
                muxSettings = """{"enabled":true,"concurrency":4}""",
            ),
        )
        val root = json.parseToJsonElement(template).jsonObject
        assertNull(root["routing"])
        val outbounds = root["outbounds"]!!.jsonArray.map { it.jsonObject }
        val proxy = outbounds[0]
        assertEquals("proxy", proxy["tag"]?.jsonPrimitive?.content)
        assertEquals("pre-node", proxy["streamSettings"]!!.jsonObject["sockopt"]!!.jsonObject["dialerProxy"]!!.jsonPrimitive.content)
        assertNull(proxy["mux"])
        assertNull(proxy["settings"]!!.jsonObject["multiplex"])
        val next = outbounds.first { it["tag"]?.jsonPrimitive?.content == "next-node" }
        assertEquals("proxy", next["streamSettings"]!!.jsonObject["sockopt"]!!.jsonObject["dialerProxy"]!!.jsonPrimitive.content)
        assertTrue(JsonVpnConfig.prepare(template, JsonVpnTransport(), followAppRouting = true).isNotBlank())

        // VLESS emits native settings.multiplex (never legacy top-level mux) in editable templates.
        val vlessTemplate = factory.getParser(ShareLinks.VLESS).buildEditableJsonTemplate(
            CoreStartOptions(
                url = ShareLinks.VLESS,
                muxSettings = """{"maxInnerConns":4,"xudpMaxInnerConns":16,"xudpProxyUDP443":"reject"}""",
            ),
        )
        val vlessProxy = json.parseToJsonElement(vlessTemplate).jsonObject["outbounds"]!!.jsonArray[0].jsonObject
        assertNull(vlessProxy["mux"])
        assertEquals(4, vlessProxy["settings"]!!.jsonObject["multiplex"]!!.jsonObject["maxInnerConns"]!!.jsonPrimitive.content.toInt())
    }

    @Test
    fun directDohAndUdpDnsSplitDirectDomainsWithSkipFallbackAndBootstrapHosts() = runBlocking {
        val customDirect = Rule(
            domain = listOf("domain:corp.internal"),
            outboundTag = "direct",
            ruleTag = "Corp Direct",
        )
        val rulesJson = encodeRules(defaultRouteList + customDirect)

        // 1. Direct DoH configured: attaches dns_direct server + bootstrap hosts + Direct DNS Upstream rule.
        val dohFactory = ParserTestFixtures.factory(
            ParserTestFixtures.settings.copy(
                routingMode = RoutingMode.ROUTE.code,
                routingRules = rulesJson,
                dnsOverHttpsEnabled = true,
                directDnsOverHttpsEnabled = true,
                directDohServers = "https://dns.alidns.com/dns-query",
            ),
        )
        val dohRoot = json.parseToJsonElement(
            dohFactory.getParser(ShareLinks.VLESS).parse(CoreStartOptions(url = ShareLinks.VLESS)),
        ).jsonObject
        val dohDns = dohRoot["dns"]!!.jsonObject
        assertEquals("true", dohDns["disableFallbackIfMatch"]!!.jsonPrimitive.content)
        val dohHosts = dohDns["hosts"]!!.jsonObject
        assertTrue(dohHosts.containsKey("full:dns.alidns.com"))
        val dohServers = dohDns["servers"]!!.jsonArray
        val directDohServer = dohServers.last().jsonObject
        assertEquals("https://dns.alidns.com/dns-query", directDohServer["address"]!!.jsonPrimitive.content)
        assertEquals("dns_direct", directDohServer["tag"]!!.jsonPrimitive.content)
        assertEquals("true", directDohServer["skipFallback"]!!.jsonPrimitive.content)
        assertEquals(
            listOf("geosite:cn", "geosite:geolocation-cn", "domain:corp.internal", "geosite:private"),
            directDohServer["domains"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
        val dohRules = dohRoot["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
        assertEquals("DNS Traffic", dohRules[0]["ruleTag"]?.jsonPrimitive?.content)
        assertEquals("Direct DNS Upstream", dohRules[1]["ruleTag"]?.jsonPrimitive?.content)
        assertEquals(listOf("dns_direct"), dohRules[1]["inboundTag"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals("direct", dohRules[1]["outboundTag"]!!.jsonPrimitive.content)
        assertEquals("DNS Upstream", dohRules[2]["ruleTag"]?.jsonPrimitive?.content)

        // 2. Mixed mode: Proxy UDP (WireGuard 10.64.0.1) + Direct DoH (multiple servers: AliDNS + DNSPod).
        val mixedFactory = ParserTestFixtures.factory(
            ParserTestFixtures.settings.copy(
                routingMode = RoutingMode.ROUTE.code,
                routingRules = rulesJson,
                dnsOverHttpsEnabled = false,
                udpDnsServers = "10.64.0.1",
                directDnsOverHttpsEnabled = true,
                directDohServers = "https://dns.alidns.com/dns-query,https://doh.pub/dns-query",
            ),
        )
        val mixedRoot = json.parseToJsonElement(
            mixedFactory.getParser(ShareLinks.VLESS).parse(CoreStartOptions(url = ShareLinks.VLESS)),
        ).jsonObject
        val mixedDns = mixedRoot["dns"]!!.jsonObject
        val mixedHosts = mixedDns["hosts"]!!.jsonObject
        assertTrue(mixedHosts.containsKey("full:dns.alidns.com"))
        assertTrue(mixedHosts.containsKey("full:doh.pub"))
        val mixedServers = mixedDns["servers"]!!.jsonArray
        assertEquals("10.64.0.1", mixedServers[0].jsonPrimitive.content)
        assertEquals("https://dns.alidns.com/dns-query", mixedServers[1].jsonObject["address"]!!.jsonPrimitive.content)
        assertEquals("https://doh.pub/dns-query", mixedServers[2].jsonObject["address"]!!.jsonPrimitive.content)
        assertEquals("dns_direct", mixedServers[1].jsonObject["tag"]!!.jsonPrimitive.content)
        assertEquals("dns_direct", mixedServers[2].jsonObject["tag"]!!.jsonPrimitive.content)

        // 3. Proxy DoH + Direct UDP with localhost only: emits server without tag or Direct DNS Upstream rule.
        val localhostFactory = ParserTestFixtures.factory(
            ParserTestFixtures.settings.copy(
                routingMode = RoutingMode.ROUTE.code,
                routingRules = rulesJson,
                dnsOverHttpsEnabled = true,
                directDnsOverHttpsEnabled = false,
                directUdpDnsServers = "localhost",
            ),
        )
        val localhostRoot = json.parseToJsonElement(
            localhostFactory.getParser(ShareLinks.VLESS).parse(CoreStartOptions(url = ShareLinks.VLESS)),
        ).jsonObject
        val localhostServer = localhostRoot["dns"]!!.jsonObject["servers"]!!.jsonArray.last().jsonObject
        assertEquals("localhost", localhostServer["address"]!!.jsonPrimitive.content)
        assertNull(localhostServer["tag"])
        assertEquals("true", localhostServer["skipFallback"]!!.jsonPrimitive.content)
        val localhostRules = localhostRoot["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }
        assertTrue(localhostRules.none { it["ruleTag"]?.jsonPrimitive?.content == "Direct DNS Upstream" })

        // 3. Default blank Direct DNS: emits zero direct DNS servers or rules.
        val blankFactory = ParserTestFixtures.factory(
            ParserTestFixtures.settings.copy(
                routingMode = RoutingMode.ROUTE.code,
                routingRules = rulesJson,
                dnsOverHttpsEnabled = true,
                directDohServers = "",
            ),
        )
        val blankRoot = json.parseToJsonElement(
            blankFactory.getParser(ShareLinks.VLESS).parse(CoreStartOptions(url = ShareLinks.VLESS)),
        ).jsonObject
        assertTrue(blankRoot["dns"]!!.jsonObject["servers"]!!.jsonArray.all { it !is JsonObject })
        assertTrue(
            blankRoot["routing"]!!.jsonObject["rules"]!!.jsonArray.none {
                it.jsonObject["ruleTag"]?.jsonPrimitive?.content == "Direct DNS Upstream"
            },
        )
    }

    @Test
    fun disabledCustomRuleIsOmittedFromRoutingAndDirectDnsUntilReEnabled() = runBlocking {
        val corpDirect = Rule(
            domain = listOf("domain:corp.internal"),
            outboundTag = "direct",
            ruleTag = "Corp Direct",
        )
        val enabledRules = addCustomRouteRule(defaultRouteList, corpDirect)
        val disabledRules = toggleCustomRouteRule(
            enabledRules,
            buildRouteRuleEntries(enabledRules),
            entryIndex = 0,
            enabled = false,
        )

        suspend fun generateConfig(rules: List<Rule>): JsonObject {
            val customFactory = ParserTestFixtures.factory(
                ParserTestFixtures.settings.copy(
                    routingMode = RoutingMode.ROUTE.code,
                    routingRules = encodeRules(rules),
                    dnsOverHttpsEnabled = true,
                    directDnsOverHttpsEnabled = true,
                    directDohServers = "https://dns.alidns.com/dns-query",
                ),
            )
            return json.parseToJsonElement(
                customFactory.getParser(ShareLinks.VLESS).parse(CoreStartOptions(url = ShareLinks.VLESS)),
            ).jsonObject
        }

        val disabledRoot = generateConfig(disabledRules)
        val disabledRoutingTags = disabledRoot["routing"]!!.jsonObject["rules"]!!.jsonArray.map {
            it.jsonObject["ruleTag"]?.jsonPrimitive?.content
        }
        assertFalse("Corp Direct" in disabledRoutingTags)
        val disabledDirectDnsDomains = disabledRoot["dns"]!!.jsonObject["servers"]!!.jsonArray
            .last().jsonObject["domains"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertFalse("domain:corp.internal" in disabledDirectDnsDomains)

        // Custom JSON node following app routing also omits the disabled custom rule.
        val preparedDisabled = json.parseToJsonElement(
            JsonVpnConfig.prepare(
                """{"outbounds":[{"protocol":"vless","tag":"proxy"}]}""",
                JsonVpnTransport(
                    appRouting = JsonAppRouting(
                        routingMode = RoutingMode.ROUTE.code,
                        routingRules = encodeRules(disabledRules),
                        domainStrategy = DomainStrategy.IP_IF_NON_MATCH.code,
                    ),
                ),
                followAppRouting = true,
            ),
        ).jsonObject
        val preparedDisabledTags = preparedDisabled["routing"]!!.jsonObject["rules"]!!.jsonArray.map {
            it.jsonObject["ruleTag"]?.jsonPrimitive?.content
        }
        assertFalse("Corp Direct" in preparedDisabledTags)

        // Toggling the custom rule back ON restores it at its original top priority and in direct DNS.
        val reEnabledRules = toggleCustomRouteRule(
            disabledRules,
            buildRouteRuleEntries(disabledRules),
            entryIndex = 0,
            enabled = true,
        )
        val reEnabledRoot = generateConfig(reEnabledRules)
        val reEnabledRoutingTags = reEnabledRoot["routing"]!!.jsonObject["rules"]!!.jsonArray.map {
            it.jsonObject["ruleTag"]?.jsonPrimitive?.content
        }
        // Index 0..3 are DNS Traffic, Direct DNS Upstream, DNS Upstream, API Traffic.
        assertEquals("Corp Direct", reEnabledRoutingTags[4])
        val reEnabledDirectDnsDomains = reEnabledRoot["dns"]!!.jsonObject["servers"]!!.jsonArray
            .last().jsonObject["domains"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue("domain:corp.internal" in reEnabledDirectDnsDomains)
    }
}
