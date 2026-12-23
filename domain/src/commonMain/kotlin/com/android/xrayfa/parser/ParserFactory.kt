package com.android.xrayfa.parser

import com.android.xrayfa.model.ANYTLS_PROTOCOL_PREFIX
import com.android.xrayfa.model.OutboundObject
import com.android.xrayfa.model.SSR_PROTOCOL_PREFIX
import com.android.xrayfa.model.TUIC_PROTOCOL_PREFIX
import com.android.xrayfa.model.protocol.Protocol

/**
 * A simple factory for parsers that provides different parsers for different protocols
 */
class ParserFactory(
    val vlessConfigParser: VLESSConfigParser,
    val vmessConfigParser: VMESSConfigParser,
    val trojanConfigParser: TrojanConfigParser,
    val shadowSocksConfigParser: ShadowSocksConfigParser,
    val hysteria2ConfigParser: Hysteria2ConfigParser,
    val socksConfigParser: SocksConfigParser,
    val httpConfigParser: HttpConfigParser,
    val ssrConfigParser: SsrConfigParser = SsrConfigParser(
        shadowSocksConfigParser.settingsProvider,
        shadowSocksConfigParser.geoIpProvider,
        shadowSocksConfigParser.configEncoder,
    ),
    val unsupportedUriConfigParser: UnsupportedUriConfigParser = UnsupportedUriConfigParser(
        shadowSocksConfigParser.settingsProvider,
        shadowSocksConfigParser.geoIpProvider,
        shadowSocksConfigParser.configEncoder,
    ),
) {

    fun getParserOrNull(url: String): AbstractConfigParser<*, *>? {
        val schemeEnd = url.indexOf("://")
        if (schemeEnd <= 0) return null
        val protocol = url.substring(0, schemeEnd).lowercase()
        val parser = when (protocol) {
            Protocol.VLESS.protocolType -> vlessConfigParser
            Protocol.VMESS.protocolType -> vmessConfigParser
            Protocol.TROJAN.protocolType -> trojanConfigParser
            Protocol.SHADOWSOCKS.protocolType -> shadowSocksConfigParser
            SSR_PROTOCOL_PREFIX -> ssrConfigParser
            ANYTLS_PROTOCOL_PREFIX, TUIC_PROTOCOL_PREFIX -> unsupportedUriConfigParser
            Protocol.HYSTERIA2.protocolType, "hy2" -> hysteria2ConfigParser
            Protocol.SOCKS.protocolType -> socksConfigParser
            "socks5" -> socksConfigParser
            Protocol.HTTP.protocolType -> httpConfigParser
            else -> return null
        }
        parser.otherProtocolParser = { nestedUrl ->
            getParser(nestedUrl).parseOutbound(nestedUrl)
        }
        return parser
    }

    fun getParser(url: String): AbstractConfigParser<*, *> {
        return getParserOrNull(url)
            ?: throw IllegalArgumentException("Unsupported protocol: ${url.substringBefore("://").lowercase()}")
    }
}
