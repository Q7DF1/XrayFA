package com.android.xrayfa.parser

import com.android.xrayfa.common.core.GeoIpProvider
import com.android.xrayfa.common.repository.ConfigParserSettings
import com.android.xrayfa.common.repository.ConfigParserSettingsProvider
import com.android.xrayfa.config.KotlinxXrayConfigEncoder
import com.android.xrayfa.dto.ParseLinkInput
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.isUnsupportedProtocol
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class UnsupportedUriConfigParserTest {

    private val parser = createParser()

    @Test
    fun preParse_parsesAnytlsWithUnescapedSpacesAndPipeInRemark() = runBlocking {
        val link = "anytls://secret-pass@jp.example.com:8443/?sni=jp.example.com#印度 专线 |FR 2费"

        val node = parser.preParse(
            ParseLinkInput(
                protocolPrefix = "anytls",
                content = link,
                subscriptionId = 5,
            ),
        )

        assertEquals("anytls", node.protocolPrefix)
        assertEquals("jp.example.com", node.address)
        assertEquals(8443, node.port)
        assertEquals("印度 专线 |FR 2费", node.remark)
        assertEquals(5, node.subscriptionId)
        assertTrue(
            Node(
                protocolPrefix = node.protocolPrefix,
                address = node.address,
                port = node.port,
                subscriptionId = node.subscriptionId,
                url = node.url,
            ).isUnsupportedProtocol,
        )
    }

    @Test
    fun preParse_parsesTuicWithIpv6UuidPasswordAndEncodedRemark() = runBlocking {
        val link = "TUIC://00000000-0000-0000-0000-000000000001:pw@[2001:db8::1]:443?congestion_control=bbr#TUIC%20HK"

        val node = parser.preParse(
            ParseLinkInput(
                protocolPrefix = "tuic",
                content = link,
                subscriptionId = 7,
            ),
        )

        assertEquals("tuic", node.protocolPrefix)
        assertEquals("2001:db8::1", node.address)
        assertEquals(443, node.port)
        assertEquals("TUIC HK", node.remark)
        assertTrue(
            Node(
                protocolPrefix = node.protocolPrefix,
                address = node.address,
                port = node.port,
                subscriptionId = node.subscriptionId,
                url = node.url,
            ).isUnsupportedProtocol,
        )
    }

    @Test
    fun decodeProtocol_defaultsPortTo443WhenOmitted() {
        val config = parser.decodeProtocol("anytls://pw@example.com#DefaultPort")
        assertEquals("example.com", config.address)
        assertEquals(443, config.port)
        assertEquals("DefaultPort", config.remark)
    }

    @Test
    fun parseOutbound_throwsUnsupportedOperationException() {
        assertFailsWith<UnsupportedOperationException> {
            parser.parseOutbound("anytls://pw@example.com:443#AnyTLS")
        }
        assertFailsWith<UnsupportedOperationException> {
            parser.parseOutbound("tuic://uuid:pw@example.com:443#TUIC")
        }
    }

    @Test
    fun decodeProtocol_rejectsMalformedLinks() {
        assertFailsWith<IllegalArgumentException> {
            parser.decodeProtocol("anytls://example.com:443")
        }
        assertFailsWith<IllegalArgumentException> {
            parser.decodeProtocol("tuic://uuid:pw@:443")
        }
        assertFailsWith<IllegalArgumentException> {
            parser.decodeProtocol("vless://uuid@example.com:443")
        }
    }

    private fun createParser(): UnsupportedUriConfigParser {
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
        return UnsupportedUriConfigParser(settings, geo, KotlinxXrayConfigEncoder())
    }
}
