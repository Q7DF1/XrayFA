package com.android.xrayfa.parser

import com.android.xrayfa.common.core.CoreStartOptions
import com.android.xrayfa.config.NodeMuxConfig
import com.android.xrayfa.model.MultiplexObject
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import kotlin.test.*

class NodeMuxRuntimeTest {
    private val factory = ParserTestFixtures.factory()
    private val id = "00000000-0000-0000-0000-000000000001"
    private val link = "vless://$id@example.com:443?security=tls"
    private fun mux(tcp: Int, udp: Int = 8) = NodeMuxConfig.encode(MultiplexObject(maxInnerConns = tcp, xudpMaxInnerConns = udp))
    private suspend fun config(options: CoreStartOptions) = Json.parseToJsonElement(factory.getParser(options.url).parse(options)).jsonObject

    @Test fun absentMuxIsOmittedAndEachChainHopUsesItsOwnConfiguration() = runBlocking {
        val plainOutbound = config(CoreStartOptions(link))["outbounds"]!!.jsonArray.first().jsonObject
        assertNull(plainOutbound["mux"])
        assertNull(plainOutbound["settings"]!!.jsonObject["multiplex"])
        val outbounds = config(CoreStartOptions(link, preUrl = link, nextUrl = link,
            muxSettings = mux(4), preMuxSettings = mux(2), nextMuxSettings = mux(16)))["outbounds"]!!.jsonArray
        val byTag = outbounds.associate { it.jsonObject["tag"]!!.jsonPrimitive.content to it.jsonObject }
        for ((tag, expected) in mapOf("proxy" to 4, "pre-node" to 2, "next-node" to 16)) {
            assertNull(byTag[tag]!!["mux"])
            assertEquals(expected, byTag[tag]!!["settings"]!!.jsonObject["multiplex"]!!.jsonObject["maxInnerConns"]!!.jsonPrimitive.int)
        }
        assertNull(byTag["direct"]!!["mux"])
        assertNull(byTag["direct"]!!["settings"]?.jsonObject?.get("multiplex"))
    }

    @Test fun visionKeepsXudpAndDisablesTcpMux() = runBlocking {
        val node = "$link&flow=xtls-rprx-vision"
        val outbound = config(CoreStartOptions(node, muxSettings = mux(8, 32)))["outbounds"]!!.jsonArray.first().jsonObject
        assertNull(outbound["mux"])
        val result = outbound["settings"]!!.jsonObject["multiplex"]!!.jsonObject
        assertEquals(0, result["maxInnerConns"]!!.jsonPrimitive.int)
        assertEquals(32, result["xudpMaxInnerConns"]!!.jsonPrimitive.int)
    }

    @Test fun legacyRoomMuxPayloadDecodesAndClampsNegativeValues() {
        val decoded = NodeMuxConfig.decode("""{"enabled":true,"concurrency":-1,"xudpConcurrency":16,"xudpProxyUDP443":"allow"}""")
        assertEquals(MultiplexObject(maxInnerConns = 0, xudpMaxInnerConns = 16, xudpProxyUDP443 = "allow"), decoded)
    }

    @Test fun unsupportedTransportAndProtocolsDoNotApplyStoredMux() = runBlocking {
        for (url in listOf(
            "$link&type=xhttp",
            "hysteria2://password@example.com:443?sni=example.com",
            "trojan://password@example.com:443?security=tls",
            "socks://example.com:1080",
            "http://example.com:8080",
        )) {
            val outbound = config(CoreStartOptions(url, muxSettings = mux(8)))["outbounds"]!!.jsonArray.first().jsonObject
            assertNull(outbound["mux"], url)
            assertNull(outbound["settings"]?.jsonObject?.get("multiplex"), url)
        }
    }

    @Test fun httpOutboundAlwaysInstallsTcpOnlyBypassRulesEvenWithStoredMux() = runBlocking {
        val settings = ParserTestFixtures.settings
        val parser = ParserTestFixtures.factory(settings).getParser("http://example.com:8080")
        val json = Json.parseToJsonElement(parser.parse(CoreStartOptions("http://example.com:8080", muxSettings = mux(8)))).jsonObject
        val rules = json["routing"]!!.jsonObject["rules"]!!.jsonArray
        assertTrue(rules.any { it.jsonObject["ruleTag"]?.jsonPrimitive?.content == "UDP Direct (TCP-only proxy)" })
    }
}
