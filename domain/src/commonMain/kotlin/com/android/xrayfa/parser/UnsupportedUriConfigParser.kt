package com.android.xrayfa.parser

import com.android.xrayfa.common.core.GeoIpProvider
import com.android.xrayfa.common.repository.ConfigParserSettingsProvider
import com.android.xrayfa.config.XrayConfigEncoder
import com.android.xrayfa.dto.ParseLinkInput
import com.android.xrayfa.dto.ParsedNode
import com.android.xrayfa.model.ANYTLS_PROTOCOL_PREFIX
import com.android.xrayfa.model.AbsOutboundConfigurationObject
import com.android.xrayfa.model.OutboundObject
import com.android.xrayfa.model.TUIC_PROTOCOL_PREFIX

data class UnsupportedUriConfig(
    val protocol: String,
    val address: String,
    val port: Int,
    val remark: String?,
    val original: String,
)

/**
 * Read-only URI parser for proxy protocols that Xray-core cannot execute (`anytls://`, `tuic://`).
 *
 * Parses address, port, and remark so nodes remain visible in the config list as unsupported
 * entries while rejecting outbound execution.
 */
class UnsupportedUriConfigParser(
    override val settingsProvider: ConfigParserSettingsProvider,
    override val geoIpProvider: GeoIpProvider,
    override val configEncoder: XrayConfigEncoder,
) : AbstractConfigParser<AbsOutboundConfigurationObject, UnsupportedUriConfig>() {

    private val supportedSchemes = setOf(ANYTLS_PROTOCOL_PREFIX, TUIC_PROTOCOL_PREFIX)

    override fun decodeProtocol(url: String): UnsupportedUriConfig {
        val trimmed = url.trim()
        val scheme = trimmed.substringBefore("://", "").lowercase()
        val uri = ShareLinkUri.parse(trimmed, supportedSchemes, defaultPort = 443)
        return UnsupportedUriConfig(
            protocol = scheme,
            address = uri.address,
            port = uri.port,
            remark = uri.remark?.trim()?.takeIf { it.isNotEmpty() },
            original = trimmed,
        )
    }

    override fun encodeProtocol(protocol: UnsupportedUriConfig): String = protocol.original

    override fun parseOutbound(url: String): OutboundObject<AbsOutboundConfigurationObject> {
        val scheme = url.trim().substringBefore("://", "").lowercase().ifEmpty { "unknown" }
        throw UnsupportedOperationException("${scheme.uppercase()} protocol is not supported by Xray-core")
    }

    override suspend fun preParse(link: ParseLinkInput): ParsedNode {
        val config = decodeProtocol(link.content)
        return ParsedNode(
            id = link.id,
            url = link.content,
            protocolPrefix = config.protocol,
            subscriptionId = link.subscriptionId,
            port = config.port,
            address = config.address,
            selected = link.selected,
            remark = config.remark,
            countryISO = countryIsoForServer(config.address),
        )
    }
}
