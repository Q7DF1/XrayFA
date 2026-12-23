package com.android.xrayfa.parser

import com.android.xrayfa.common.core.GeoIpProvider
import com.android.xrayfa.common.repository.ConfigParserSettings
import com.android.xrayfa.common.repository.ConfigParserSettingsProvider
import com.android.xrayfa.config.KotlinxXrayConfigEncoder
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ParserFactoryTest {

    private val factory = createFactory()

    @Test
    fun getParserOrNull_returnsParserForSupportedSchemesCaseInsensitive() {
        assertNotNull(factory.getParserOrNull("vless://id@example.com:443"))
        assertNotNull(factory.getParserOrNull("TROJAN://pass@example.com:443"))
        assertNotNull(factory.getParserOrNull("hy2://pass@example.com:443"))
        assertNotNull(factory.getParserOrNull("socks5://example.com:1080"))
        assertNotNull(factory.getParserOrNull("ssr://abc"))
        assertNotNull(factory.getParserOrNull("SSR://abc"))
        assertNotNull(factory.getParserOrNull("anytls://pass@example.com:443"))
        assertNotNull(factory.getParserOrNull("ANYTLS://pass@example.com:443"))
        assertNotNull(factory.getParserOrNull("tuic://uuid:pass@example.com:443"))
        assertNotNull(factory.getParserOrNull("TUIC://uuid:pass@example.com:443"))
    }

    @Test
    fun getParserOrNull_returnsNullForUnsupportedOrMissingScheme() {
        assertNull(factory.getParserOrNull("juicity://abc"))
        assertNull(factory.getParserOrNull("snell://abc"))
        assertNull(factory.getParserOrNull("plain-text-without-scheme"))
        assertNull(factory.getParserOrNull("://missing-scheme"))
    }

    @Test
    fun getParser_throwsForUnsupportedScheme() {
        assertFailsWith<IllegalArgumentException> {
            factory.getParser("juicity://abc")
        }
    }

    private fun createFactory(): ParserFactory {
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
