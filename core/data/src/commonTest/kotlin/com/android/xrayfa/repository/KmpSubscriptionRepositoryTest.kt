package com.android.xrayfa.repository

import com.android.xrayfa.common.core.GeoIpProvider
import com.android.xrayfa.common.repository.ConfigParserSettings
import com.android.xrayfa.common.repository.ConfigParserSettingsProvider
import com.android.xrayfa.common.utils.Base64Compat
import com.android.xrayfa.config.KotlinxXrayConfigEncoder
import com.android.xrayfa.parser.HttpConfigParser
import com.android.xrayfa.parser.Hysteria2ConfigParser
import com.android.xrayfa.parser.ParserFactory
import com.android.xrayfa.parser.ShadowSocksConfigParser
import com.android.xrayfa.parser.SocksConfigParser
import com.android.xrayfa.parser.SubscriptionParser
import com.android.xrayfa.parser.TrojanConfigParser
import com.android.xrayfa.parser.VLESSConfigParser
import com.android.xrayfa.parser.VMESSConfigParser
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KmpSubscriptionRepositoryTest {

    private val subscriptionParser = SubscriptionParser()
    private val parserFactory = createParserFactory()

    @Test
    fun parseSubscriptionNodes_preservesSsrInfoNodesAndSkipsOtherUnsupportedProtocols() = runBlocking {
        val raw = listOf(
            "ssr://MTk4LjUxLjEwMC4zOjQ0MzpvcmlnaW46YWVzLTI1Ni1jZmI6cGxhaW46Y0dGemMzZHZjbVF6",
            "trojan://password@192.0.2.1:443?peer=example.com#T1",
            "tuic://user:pass@192.0.2.9:443#TUIC",
            "trojan://password@192.0.2.2:443?peer=example.com#T2",
        ).joinToString("\n")
        val encoded = Base64Compat.encode(raw.encodeToByteArray())

        val nodes = parseSubscriptionNodes(
            content = encoded,
            subscriptionId = 7,
            subscriptionParser = subscriptionParser,
            parserFactory = parserFactory,
        )

        assertEquals(3, nodes.size)
        assertEquals(listOf(null, "T1", "T2"), nodes.map { it.remark })
        assertEquals(listOf("ssr", "trojan", "trojan"), nodes.map { it.protocolPrefix })
        assertEquals(listOf(7, 7, 7), nodes.map { it.subscriptionId })
    }

    @Test
    fun parseSubscriptionNodes_throwsWhenAllNodesUseUnsupportedProtocols() = runBlocking {
        val raw = listOf(
            "tuic://user:pass@192.0.2.9:443#TUIC",
            "anytls://pass@192.0.2.10:443#AnyTLS",
        ).joinToString("\n")
        val encoded = Base64Compat.encode(raw.encodeToByteArray())

        val error = assertFailsWith<SubscriptionParseFailure> {
            parseSubscriptionNodes(
                content = encoded,
                subscriptionId = 7,
                subscriptionParser = subscriptionParser,
                parserFactory = parserFactory,
            )
        }

        assertEquals("parse_node", error.step)
        assertEquals(1, error.nodeIndex)
        assertEquals("unknown", error.protocol)
        assertEquals("Unsupported protocol: tuic", error.cause?.message)
    }

    @Test
    fun parseSubscriptionNodes_stillFailsOnMalformedSupportedNode() = runBlocking {
        val raw = listOf(
            "ssr://MTk4LjUxLjEwMC4zOjQ0MzpvcmlnaW46YWVzLTI1Ni1jZmI6cGxhaW46Y0dGemMzZHZjbVF6",
            "vless://not-a-valid-vless-link",
        ).joinToString("\n")
        val encoded = Base64Compat.encode(raw.encodeToByteArray())

        val error = assertFailsWith<SubscriptionParseFailure> {
            parseSubscriptionNodes(
                content = encoded,
                subscriptionId = 7,
                subscriptionParser = subscriptionParser,
                parserFactory = parserFactory,
            )
        }

        assertEquals("parse_node", error.step)
        assertEquals(2, error.nodeIndex)
        assertEquals("vless", error.protocol)
    }

    @Test
    fun parseSubscriptionNodes_failsOnLineWithoutProtocolScheme() = runBlocking {
        val raw = listOf(
            "not-a-share-link",
            "trojan://password@192.0.2.1:443#T1",
        ).joinToString("\n")
        val encoded = Base64Compat.encode(raw.encodeToByteArray())

        val error = assertFailsWith<SubscriptionParseFailure> {
            parseSubscriptionNodes(
                content = encoded,
                subscriptionId = 7,
                subscriptionParser = subscriptionParser,
                parserFactory = parserFactory,
            )
        }

        assertEquals("parse_node", error.step)
        assertEquals(1, error.nodeIndex)
    }

    @Test
    fun parseSubscriptionNodesWithSummary_stripsLegacyAllowInsecureAndCountsAffectedNodes() = runBlocking {
        val raw = listOf(
            "trojan://password@192.0.2.1:443?peer=example.com&allowInsecure=1#T1",
            "ssr://MTk4LjUxLjEwMC4zOjQ0MzpvcmlnaW46YWVzLTI1Ni1jZmI6cGxhaW46Y0dGemMzZHZjbVF6",
            "trojan://password@192.0.2.2:443?peer=example.com#T2",
            "trojan://password@192.0.2.3:443?skip-cert-verify=true#T3",
        ).joinToString("\n")
        val encoded = Base64Compat.encode(raw.encodeToByteArray())

        val result = parseSubscriptionNodesWithSummary(
            content = encoded,
            subscriptionId = 7,
            subscriptionParser = subscriptionParser,
            parserFactory = parserFactory,
        )

        assertEquals(4, result.nodes.size)
        assertEquals(2, result.strippedAllowInsecureCount)
        assertEquals("trojan://password@192.0.2.1:443?peer=example.com#T1", result.nodes[0].url)
        assertEquals("trojan://password@192.0.2.2:443?peer=example.com#T2", result.nodes[2].url)
        assertEquals("trojan://password@192.0.2.3:443#T3", result.nodes[3].url)
    }

    private fun createParserFactory(): ParserFactory {
        val settings = object : ConfigParserSettingsProvider {
            override suspend fun getConfigParserSettings() = ConfigParserSettings(
                socksListen = "127.0.0.1",
                socksPort = 10808,
                socksUserName = "test",
                socksPassword = "test",
                lanHttpProxyEnable = false,
                httpPort = 10809,
                ipV6Enable = false,
                domainStrategy = 0,
                routingRules = "",
                routingMode = 0,
                geoLiteInstall = false,
            )
        }
        val geo = object : GeoIpProvider {
            override fun countryIsoFromIp(ip: String) = ""
        }
        val encoder = KotlinxXrayConfigEncoder()
        return ParserFactory(
            VLESSConfigParser(settings, geo, encoder),
            VMESSConfigParser(settings, geo, encoder),
            TrojanConfigParser(settings, geo, encoder),
            ShadowSocksConfigParser(settings, geo, encoder),
            Hysteria2ConfigParser(settings, geo, encoder),
            SocksConfigParser(settings, geo, encoder),
            HttpConfigParser(settings, geo, encoder),
        )
    }
}
