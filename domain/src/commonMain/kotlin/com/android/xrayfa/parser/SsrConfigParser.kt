package com.android.xrayfa.parser

import com.android.xrayfa.common.core.GeoIpProvider
import com.android.xrayfa.common.repository.ConfigParserSettingsProvider
import com.android.xrayfa.common.utils.Base64Compat
import com.android.xrayfa.config.XrayConfigEncoder
import com.android.xrayfa.dto.ParseLinkInput
import com.android.xrayfa.dto.ParsedNode
import com.android.xrayfa.dto.SsrConfig
import com.android.xrayfa.model.AbsOutboundConfigurationObject
import com.android.xrayfa.model.OutboundObject
import com.android.xrayfa.model.SSR_PROTOCOL_PREFIX

/**
 * Read-only ShadowsocksR (`ssr://`) link parser.
 *
 * Parses server, port, and Base64URL-encoded `remarks` so subscription info nodes are preserved
 * in the node list for display, while rejecting outbound execution because Xray-core does not
 * support the SSR protocol.
 */
class SsrConfigParser(
    override val settingsProvider: ConfigParserSettingsProvider,
    override val geoIpProvider: GeoIpProvider,
    override val configEncoder: XrayConfigEncoder,
) : AbstractConfigParser<AbsOutboundConfigurationObject, SsrConfig>() {

    override fun decodeProtocol(url: String): SsrConfig {
        val trimmed = url.trim()
        require(trimmed.startsWith("ssr://", ignoreCase = true)) { "Not a valid SSR URL" }
        val encodedPayload = trimmed.substring(6).trim()
        require(encodedPayload.isNotEmpty()) { "Invalid SSR URL" }

        val decoded = runCatching { decodeBase64Url(encodedPayload) }
            .getOrElse { throw IllegalArgumentException("Invalid SSR URL", it) }

        val querySplit = decoded.split("?", limit = 2)
        val mainPart = querySplit[0].trimEnd('/')
        val queryPart = querySplit.getOrNull(1).orEmpty()

        // Format: server:port:protocol:method:obfs:password_base64 (server may be IPv6 with ':')
        val fields = splitFromRight(mainPart, 5)
            ?: throw IllegalArgumentException("Invalid SSR URL")
        val server = fields[0].trim().removeSurrounding("[", "]")
        val port = fields[1].trim().toIntOrNull()
        val protocol = fields[2].trim()
        val method = fields[3].trim()
        val obfs = fields[4].trim()
        val passwordEncoded = fields[5].trim()

        require(server.isNotBlank()) { "SSR server is required" }
        require(port != null && port in 1..65535) { "SSR port must be between 1 and 65535" }
        require(protocol.isNotBlank() && method.isNotBlank() && obfs.isNotBlank()) { "Invalid SSR URL" }

        val password = runCatching { decodeBase64Url(passwordEncoded) }.getOrDefault(passwordEncoded)
        val params = parseQueryParams(queryPart)
        val remark = params["remarks"]
            ?.let { raw -> runCatching { decodeBase64Url(raw) }.getOrDefault(raw) }
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val group = params["group"]
            ?.let { raw -> runCatching { decodeBase64Url(raw) }.getOrDefault(raw) }
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        return SsrConfig(
            server = server,
            port = port,
            protocol = protocol,
            method = method,
            obfs = obfs,
            password = password,
            remark = remark,
            group = group,
            original = trimmed,
        )
    }

    override fun encodeProtocol(protocol: SsrConfig): String = protocol.original

    override fun parseOutbound(url: String): OutboundObject<AbsOutboundConfigurationObject> {
        throw UnsupportedOperationException("SSR protocol is not supported by Xray-core")
    }

    override suspend fun preParse(link: ParseLinkInput): ParsedNode {
        val config = decodeProtocol(link.content)
        return ParsedNode(
            id = link.id,
            url = link.content,
            protocolPrefix = SSR_PROTOCOL_PREFIX,
            subscriptionId = link.subscriptionId,
            port = config.port,
            address = config.server,
            selected = link.selected,
            remark = config.remark,
            countryISO = countryIsoForServer(config.server),
        )
    }

    private fun decodeBase64Url(value: String): String {
        val normalized = value.trim().replace('-', '+').replace('_', '/')
        return Base64Compat.decode(normalized).decodeToString()
    }

    private fun splitFromRight(input: String, splits: Int): List<String>? {
        val result = ArrayList<String>(splits + 1)
        var end = input.length
        repeat(splits) {
            val idx = input.lastIndexOf(':', end - 1)
            if (idx < 0) return null
            result.add(input.substring(idx + 1, end))
            end = idx
        }
        result.add(input.substring(0, end))
        result.reverse()
        return result
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        return query.split('&')
            .mapNotNull { entry ->
                val idx = entry.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                entry.substring(0, idx).lowercase() to entry.substring(idx + 1)
            }
            .toMap()
    }
}
