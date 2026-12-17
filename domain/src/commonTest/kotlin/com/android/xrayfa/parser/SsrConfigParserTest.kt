package com.android.xrayfa.parser

import com.android.xrayfa.common.core.GeoIpProvider
import com.android.xrayfa.common.repository.ConfigParserSettings
import com.android.xrayfa.common.repository.ConfigParserSettingsProvider
import com.android.xrayfa.common.utils.Base64Compat
import com.android.xrayfa.config.KotlinxXrayConfigEncoder
import com.android.xrayfa.dto.ParseLinkInput
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class SsrConfigParserTest {

    private val parser = createParser()

    @Test
    fun decodeProtocol_parsesPlainSsrLinkWithoutRemarks() {
        val link = "ssr://MTk4LjUxLjEwMC4zOjQ0MzpvcmlnaW46YWVzLTI1Ni1jZmI6cGxhaW46Y0dGemMzZHZjbVF6"

        val config = parser.decodeProtocol(link)

        assertEquals("198.51.100.3", config.server)
        assertEquals(443, config.port)
        assertEquals("origin", config.protocol)
        assertEquals("aes-256-cfb", config.method)
        assertEquals("plain", config.obfs)
        assertEquals("password3", config.password)
        assertNull(config.remark)
    }

    @Test
    fun preParse_decodesBase64UrlRemarksAndSetsSsrProtocol() = runBlocking {
        val remarkText = "剩余流量: 100GB | example.com"
        val passwordB64 = Base64Compat.encodeUrlSafeNoPadding("secret".encodeToByteArray())
        val remarkB64 = Base64Compat.encodeUrlSafeNoPadding(remarkText.encodeToByteArray())
        val raw = "198.51.100.1:443:origin:aes-256-cfb:plain:$passwordB64/?remarks=$remarkB64"
        val link = "ssr://${Base64Compat.encodeUrlSafeNoPadding(raw.encodeToByteArray())}"

        val node = parser.preParse(
            ParseLinkInput(
                protocolPrefix = "ssr",
                content = link,
                subscriptionId = 3,
            ),
        )

        assertEquals("ssr", node.protocolPrefix)
        assertEquals("198.51.100.1", node.address)
        assertEquals(443, node.port)
        assertEquals(remarkText, node.remark)
        assertEquals(3, node.subscriptionId)
    }

    @Test
    fun decodeProtocol_supportsIpv6Server() {
        val passwordB64 = Base64Compat.encodeUrlSafeNoPadding("pw".encodeToByteArray())
        val raw = "[2001:db8::1]:8443:auth_sha1_v4:chacha20:tls1.2_ticket_auth:$passwordB64"
        val link = "ssr://${Base64Compat.encodeUrlSafeNoPadding(raw.encodeToByteArray())}"

        val config = parser.decodeProtocol(link)

        assertEquals("2001:db8::1", config.server)
        assertEquals(8443, config.port)
    }

    @Test
    fun parseOutbound_throwsUnsupportedOperationException() {
        val link = "ssr://MTk4LjUxLjEwMC4zOjQ0MzpvcmlnaW46YWVzLTI1Ni1jZmI6cGxhaW46Y0dGemMzZHZjbVF6"

        assertFailsWith<UnsupportedOperationException> {
            parser.parseOutbound(link)
        }
    }

    @Test
    fun decodeProtocol_rejectsInvalidSsrPayload() {
        assertFailsWith<IllegalArgumentException> {
            parser.decodeProtocol("ssr://not-valid-base64!!!")
        }
        val missingFields = Base64Compat.encodeUrlSafeNoPadding("only-host:443".encodeToByteArray())
        assertFailsWith<IllegalArgumentException> {
            parser.decodeProtocol("ssr://$missingFields")
        }
    }

    private fun createParser(): SsrConfigParser {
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
        return SsrConfigParser(settings, geo, KotlinxXrayConfigEncoder())
    }
}
