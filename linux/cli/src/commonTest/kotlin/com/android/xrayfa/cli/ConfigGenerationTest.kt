package com.android.xrayfa.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConfigGenerationTest {
    private val vlessOutbound = Json.parseToJsonElement(
        """{"protocol":"vless","settings":{"vnext":[{"address":"203.0.113.10","port":443}]}}""",
    ).jsonObject

    private val httpOutbound = Json.parseToJsonElement(
        """{"protocol":"http","settings":{"servers":[{"address":"203.0.113.10","port":8080}]}}""",
    ).jsonObject

    private val baseAppRouting = buildJsonObject {
        put("domainStrategy", "IPIfNonMatch")
        putJsonArray("rules") {
            add(buildJsonObject {
                put("type", "field")
                putJsonArray("inboundTag") { add(JsonPrimitive("api")) }
                put("outboundTag", "api")
                put("ruleTag", "API Traffic")
            })
            add(buildJsonObject {
                put("type", "field")
                putJsonArray("domain") {
                    add(JsonPrimitive("geosite:telegram"))
                    add(JsonPrimitive("geosite:google"))
                }
                put("outboundTag", "proxy")
                put("ruleTag", "Proxy Telegram & Google")
            })
            add(buildJsonObject {
                put("type", "field")
                putJsonArray("domain") {
                    add(JsonPrimitive("geosite:cn"))
                    add(JsonPrimitive("geosite:geolocation-cn"))
                }
                put("outboundTag", "direct")
                put("ruleTag", "Bypass Mainland China")
            })
            add(buildJsonObject {
                put("type", "field")
                putJsonArray("ip") { add(JsonPrimitive("geoip:cn")) }
                put("outboundTag", "direct")
                put("ruleTag", "Bypass Mainland China IP")
            })
            add(buildJsonObject {
                put("type", "field")
                putJsonArray("domain") { add(JsonPrimitive("geosite:category-ads-all")) }
                put("outboundTag", "block")
                put("ruleTag", "Ad Block")
            })
        }
    }

    @Test
    fun composeCliRoutingPrependsPrivateBypassAndPlacesBlockBeforeProxyAndCn() {
        val composed = composeCliRouting(baseAppRouting)
        val rules = composed.getValue("rules").jsonArray.map { it.jsonObject }
        assertEquals(
            listOf(
                "Bypass Private IP",
                "Bypass Private Domain",
                "Ad Block",
                "Proxy Telegram & Google",
                "Bypass Mainland China",
                "Bypass Mainland China IP",
            ).map(::JsonPrimitive),
            rules.map { it["ruleTag"] },
        )
        assertEquals(listOf(JsonPrimitive("geoip:private")), rules[0].getValue("ip").jsonArray.toList())
        assertEquals(listOf(JsonPrimitive("geosite:private")), rules[1].getValue("domain").jsonArray.toList())
        assertFalse(rules.any { it["outboundTag"] == JsonPrimitive("api") })
    }

    @Test
    fun directOutboundUsesModernSockoptDomainStrategyWithoutDeprecatedField() {
        for ((ipv4Only, expected) in listOf(false to "ForceIP", true to "ForceIPv4")) {
            val direct = directOutbound(ipv4Only)
            assertNull(direct.getValue("settings").jsonObject["domainStrategy"])
            assertEquals(
                JsonPrimitive(expected),
                direct.getValue("streamSettings").jsonObject.getValue("sockopt").jsonObject["domainStrategy"],
            )
        }
    }

    @Test
    fun splitDnsIsolatesCnAndPrivateWithoutLeakingOrLooping() {
        val socksDns = splitDnsConfig(ipv4Only = false, allowLocalhost = true)
        assertEquals(JsonPrimitive("UseIP"), socksDns["queryStrategy"])
        val socksServers = socksDns.getValue("servers").jsonArray
        assertEquals(3, socksServers.size)
        assertEquals(JsonPrimitive("tcp://1.1.1.1"), socksServers[0])
        val cn = socksServers[1].jsonObject
        assertEquals(JsonPrimitive("223.5.5.5"), cn["address"])
        assertEquals(JsonPrimitive(true), cn["skipFallback"])
        assertEquals(listOf(JsonPrimitive("geoip:cn")), cn.getValue("expectedIPs").jsonArray.toList())
        val local = socksServers[2].jsonObject
        assertEquals(JsonPrimitive("localhost"), local["address"])
        assertEquals(JsonPrimitive(true), local["skipFallback"])
        assertEquals(JsonPrimitive(true), local["finalQuery"])

        val tunDns = splitDnsConfig(ipv4Only = true, allowLocalhost = false)
        assertEquals(JsonPrimitive("UseIPv4"), tunDns["queryStrategy"])
        val tunServers = tunDns.getValue("servers").jsonArray
        assertEquals(2, tunServers.size)
        assertFalse(tunServers.any { it.toString().contains("localhost") })
    }

    @Test
    fun socksConfigSupportsCustomPortsHttpInboundAndRouteSniffing() {
        val routing = composeCliRouting(baseAppRouting)
        val cfg = socksConfig(vlessOutbound, LogLevel.INFO, routing, socksPort = 10810, httpPort = 10811)
        val inbounds = cfg.getValue("inbounds").jsonArray.map { it.jsonObject }
        assertEquals(2, inbounds.size)
        assertEquals(JsonPrimitive("socks"), inbounds[0]["protocol"])
        assertEquals(JsonPrimitive(10810), inbounds[0]["port"])
        assertEquals(JsonPrimitive(true), inbounds[0].getValue("sniffing").jsonObject["routeOnly"])
        assertEquals(JsonPrimitive("http"), inbounds[1]["protocol"])
        assertEquals(JsonPrimitive(10811), inbounds[1]["port"])
        assertEquals(JsonPrimitive(true), inbounds[1].getValue("sniffing").jsonObject["routeOnly"])

        val global = socksConfig(vlessOutbound, LogLevel.INFO, routing = null)
        assertNull(global["dns"])
        assertNull(global["routing"])
        assertNull(global.getValue("inbounds").jsonArray.single().jsonObject["sniffing"])
    }

    @Test
    fun buildTunFinalConfigKeepsDnsOutFirstAndProtectsDirectUdpForHttpProxy() {
        val routing = composeCliRouting(baseAppRouting)
        val cfg = buildTunFinalConfig(
            outbound = httpOutbound,
            level = LogLevel.INFO,
            underlay = "eth0",
            routing = routing,
            socksPort = 10810,
            httpPort = 10811,
        )
        val inbounds = cfg.getValue("inbounds").jsonArray.map { it.jsonObject }
        assertEquals(listOf("tun", "socks", "http").map(::JsonPrimitive), inbounds.map { it["protocol"] })
        assertEquals(JsonPrimitive("eth0"), inbounds[0].getValue("settings").jsonObject["autoOutboundsInterface"])

        val rules = cfg.getValue("routing").jsonObject.getValue("rules").jsonArray.map { it.jsonObject }
        // Rule 1 MUST stay dns-out before Bypass Private IP (198.18.0.2 is in geoip:private).
        assertEquals(JsonPrimitive("dns-out"), rules[0]["outboundTag"])
        assertEquals(
            listOf("tun", "socks", "http").map(::JsonPrimitive),
            rules[0].getValue("inboundTag").jsonArray.toList(),
        )
        val privateIndex = rules.indexOfFirst { it["ruleTag"] == JsonPrimitive("Bypass Private IP") }
        val cnIpIndex = rules.indexOfFirst { it["ruleTag"] == JsonPrimitive("Bypass Mainland China IP") }
        val proxyRule = rules.single { it["ruleTag"] == JsonPrimitive("Proxy Telegram & Google") }
        assertTrue(privateIndex in 2 until cnIpIndex)
        assertEquals(JsonPrimitive("tcp"), proxyRule["network"])
        // Trailing UDP block comes strictly after CN/private direct rules so 223.5.5.5 UDP DNS works.
        assertEquals(JsonPrimitive("udp"), rules.last()["network"])
        assertEquals(JsonPrimitive("block"), rules.last()["outboundTag"])
    }

    @Test
    fun adaptTlsForTunRespectsDisableSystemRootAndCertificatePinning() {
        val plainTls = buildJsonObject {
            put("protocol", "trojan")
            putJsonObject("streamSettings") {
                put("security", "tls")
                putJsonObject("tlsSettings") { put("serverName", "example.com") }
            }
        }
        assertEquals(
            JsonPrimitive(true),
            adaptTlsForTun(plainTls).getValue("streamSettings").jsonObject
                .getValue("tlsSettings").jsonObject["useSystemCA"],
        )

        val disabledRoot = buildJsonObject {
            put("protocol", "trojan")
            putJsonObject("streamSettings") {
                put("security", "tls")
                putJsonObject("tlsSettings") { put("disableSystemRoot", true) }
            }
        }
        assertNull(
            adaptTlsForTun(disabledRoot).getValue("streamSettings").jsonObject
                .getValue("tlsSettings").jsonObject["useSystemCA"],
        )

        val pinned = buildJsonObject {
            put("protocol", "trojan")
            putJsonObject("streamSettings") {
                put("security", "tls")
                putJsonObject("tlsSettings") { put("pinnedPeerCertSha256", "a".repeat(64)) }
            }
        }
        assertNull(
            adaptTlsForTun(pinned).getValue("streamSettings").jsonObject
                .getValue("tlsSettings").jsonObject["useSystemCA"],
        )

        // JsonNull streamSettings / tlsSettings / pinnedPeerCertSha256 must not crash or bypass useSystemCA.
        val nullStream = buildJsonObject {
            put("protocol", "trojan")
            put("streamSettings", JsonNull)
        }
        assertEquals(nullStream, adaptTlsForTun(nullStream))
        val nullPinned = buildJsonObject {
            put("protocol", "trojan")
            putJsonObject("streamSettings") {
                put("security", "tls")
                putJsonObject("tlsSettings") { put("pinnedPeerCertSha256", JsonNull) }
            }
        }
        assertEquals(
            JsonPrimitive(true),
            adaptTlsForTun(nullPinned).getValue("streamSettings").jsonObject
                .getValue("tlsSettings").jsonObject["useSystemCA"],
        )
    }

    @Test
    fun buildTunFinalConfigHandlesGlobalUdpBlockAndRouteVlessNoTrailingUdpBlock() {
        val socksOutbound = Json.parseToJsonElement(
            """{"protocol":"socks","settings":{"servers":[{"address":"203.0.113.10","port":1080}]}}""",
        ).jsonObject
        val globalHttp = buildTunFinalConfig(httpOutbound, LogLevel.INFO, underlay = "eth0", routing = null)
        val globalHttpRules = globalHttp.getValue("routing").jsonObject.getValue("rules").jsonArray.map { it.jsonObject }
        assertEquals(
            listOf("dns-out", "block", "block", "proxy").map(::JsonPrimitive),
            globalHttpRules.map { it["outboundTag"] },
        )
        assertEquals(JsonPrimitive("udp"), globalHttpRules[2]["network"])

        val globalSocks = buildTunFinalConfig(socksOutbound, LogLevel.INFO, underlay = "eth0", routing = null)
        val globalSocksRules = globalSocks.getValue("routing").jsonObject.getValue("rules").jsonArray.map { it.jsonObject }
        assertEquals(JsonPrimitive("udp"), globalSocksRules[2]["network"])

        val routing = composeCliRouting(baseAppRouting)
        val routeVless = buildTunFinalConfig(vlessOutbound, LogLevel.INFO, underlay = "eth0", routing = routing)
        val routeVlessRules = routeVless.getValue("routing").jsonObject.getValue("rules").jsonArray.map { it.jsonObject }
        assertFalse(routeVlessRules.any { it["network"] == JsonPrimitive("udp") && it["outboundTag"] == JsonPrimitive("block") })
    }

    @Test
    fun resolveListenerPortsValidatesBoundsAndCollisions() {
        assertEquals(SOCKS_PORT to null, resolveListenerPorts(null, null))
        assertEquals(10820 to 10821, resolveListenerPorts("10820", "10821"))
        for ((p, h) in listOf(
            "0" to null,
            "65536" to null,
            "abc" to null,
            null to "0",
            null to "10808",
            "10820" to "10820",
        )) {
            val err = assertFailsWith<CliError> { resolveListenerPorts(p, h) }
            assertEquals(ExitCode.USAGE, err.exitCode)
        }
        assertNotNull(resolveListenerPorts("1", "65535"))
    }

    @Test
    fun preserveServerNameForPinnedAddressBackfillsOmittedTlsAndRealityServerName() {
        val tlsOmitted = buildJsonObject {
            put("protocol", "vless")
            putJsonObject("streamSettings") {
                put("security", "tls")
                putJsonObject("tlsSettings") { put("fingerprint", "chrome") }
            }
        }
        val tlsPreserved = preserveServerNameForPinnedAddress(tlsOmitted, "proxy.example.com")
        assertEquals(
            JsonPrimitive("proxy.example.com"),
            tlsPreserved.getValue("streamSettings").jsonObject
                .getValue("tlsSettings").jsonObject["serverName"],
        )

        val tlsExplicit = buildJsonObject {
            put("protocol", "vless")
            putJsonObject("streamSettings") {
                put("security", "tls")
                putJsonObject("tlsSettings") { put("serverName", "sni.override.example") }
            }
        }
        assertEquals(
            JsonPrimitive("sni.override.example"),
            preserveServerNameForPinnedAddress(tlsExplicit, "proxy.example.com")
                .getValue("streamSettings").jsonObject
                .getValue("tlsSettings").jsonObject["serverName"],
        )

        val realityOmitted = buildJsonObject {
            put("protocol", "vless")
            putJsonObject("streamSettings") {
                put("security", "reality")
                putJsonObject("realitySettings") { put("shortId", "abcd") }
            }
        }
        assertEquals(
            JsonPrimitive("proxy.example.com"),
            preserveServerNameForPinnedAddress(realityOmitted, "proxy.example.com")
                .getValue("streamSettings").jsonObject
                .getValue("realitySettings").jsonObject["serverName"],
        )

        val plain = buildJsonObject {
            put("protocol", "vless")
            putJsonObject("streamSettings") { put("security", "none") }
        }
        assertEquals(plain, preserveServerNameForPinnedAddress(plain, "proxy.example.com"))
    }

    @Test
    fun dnsProbeCodecBuildsQueryAndValidatesResponses() {
        val query = DnsProbeCodec.buildAQuery("example.com", 0x1234)
        assertEquals(0x12, query[0].toInt() and 0xFF)
        assertEquals(0x34, query[1].toInt() and 0xFF)
        assertEquals(0x01, query[2].toInt() and 0xFF) // RD=1
        assertFalse(DnsProbeCodec.hasValidAResponse(query, 0x1234)) // QR=0 query is not a response

        // Valid compressed A response for example.com -> 93.184.216.34
        val validResponse = byteArrayOf(
            0x12, 0x34, // txId
            0x81.toByte(), 0x80.toByte(), // QR=1, RD=1, RA=1, RCODE=0
            0x00, 0x01, // QDCOUNT=1
            0x00, 0x01, // ANCOUNT=1
            0x00, 0x00, 0x00, 0x00,
            7, 'e'.code.toByte(), 'x'.code.toByte(), 'a'.code.toByte(), 'm'.code.toByte(),
            'p'.code.toByte(), 'l'.code.toByte(), 'e'.code.toByte(),
            3, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(), 0,
            0x00, 0x01, 0x00, 0x01, // QTYPE=A, QCLASS=IN
            0xC0.toByte(), 0x0C, // Name pointer to offset 12
            0x00, 0x01, // TYPE=A
            0x00, 0x01, // CLASS=IN
            0x00, 0x00, 0x00, 0x3C, // TTL=60
            0x00, 0x04, // RDLENGTH=4
            93, 184.toByte(), 216.toByte(), 34,
        )
        assertTrue(DnsProbeCodec.hasValidAResponse(validResponse, 0x1234))
        assertFalse(DnsProbeCodec.hasValidAResponse(validResponse, 0x5678))

        // NXDOMAIN (RCODE=3) must fail
        val nxdomain = validResponse.copyOf().also { it[3] = 0x83.toByte() }
        assertFalse(DnsProbeCodec.hasValidAResponse(nxdomain, 0x1234))

        // Truncated answer must fail
        assertFalse(DnsProbeCodec.hasValidAResponse(validResponse.copyOf(validResponse.size - 2), 0x1234))
    }

    @Test
    fun sessionArtifactDirForCleanupOnlyAcceptsOwnedSessionFinalJson() {
        assertEquals(
            "/run/xrayfa/artifacts/42-123456",
            sessionArtifactDirForCleanup("/run/xrayfa/artifacts/42-123456/final.json"),
        )
        for (invalid in listOf(
            null,
            "",
            "/run/xrayfa/artifacts/../etc/final.json",
            "/run/xrayfa/artifacts/42-123456/other.json",
            "/tmp/42-123456/final.json",
            "/run/xrayfa/artifacts/42-123456/nested/final.json",
        )) {
            assertNull(sessionArtifactDirForCleanup(invalid), "expected null for $invalid")
        }
    }
}
