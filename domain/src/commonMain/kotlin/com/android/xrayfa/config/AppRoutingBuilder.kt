package com.android.xrayfa.config

import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.decodeRules
import com.android.xrayfa.common.routing.defaultRoutes
import com.android.xrayfa.model.RoutingObject
import com.android.xrayfa.model.RuleObject
import com.android.xrayfa.parser.toRuleObjects

/**
 * Shared pure-Kotlin app routing builder used by both ordinary protocol parsers
 * and JSON configurations that opt into following app routing settings.
 */
object AppRoutingBuilder {
    const val DEFAULT_DNS_INBOUND_TAG = "dns_inbound"

    fun buildRoutingObject(
        routingMode: Int,
        routingRules: String,
        domainStrategy: Int,
        tcpOnlyProxy: Boolean = false,
        includeInternalRules: Boolean = true,
        dnsInboundTag: String? = if (includeInternalRules) DEFAULT_DNS_INBOUND_TAG else null,
    ): RoutingObject {
        var rules: List<RuleObject> = if (routingMode == RoutingMode.GLOBAL.code) {
            buildGlobalRules(includeApiRule = includeInternalRules)
        } else {
            runCatching { decodeRules(routingRules) }
                .getOrElse { decodeRules(defaultRoutes) }
                .toRuleObjects()
        }

        if (rules.any { it.outboundTag.isNullOrBlank() && it.balancerTag.isNullOrBlank() }) {
            rules = decodeRules(defaultRoutes).toRuleObjects()
        }

        val dnsInboundTags = listOf("tun", "socks")
        val existingRules = rules.filterNot {
            (it.type == "field" &&
                (it.inboundTag == listOf("tun") || it.inboundTag == dnsInboundTags) &&
                it.port == "53" && it.outboundTag == "dns-out") ||
                (dnsInboundTag != null &&
                    it.type == "field" &&
                    it.inboundTag == listOf(dnsInboundTag) &&
                    it.outboundTag == "proxy" &&
                    it.domain == null &&
                    it.ip == null &&
                    it.port == null &&
                    it.network == null)
        }
        val dnsUpstreamRules = dnsInboundTag?.takeIf(String::isNotBlank)?.let { tag ->
            // Route Xray DNS module upstream queries through the primary proxy before
            // geoip:private / geoip:cn direct rules so private UDP DNS IPs (e.g. WireGuard
            // resolvers) and proxy chains cannot leak through direct or pre-node fallbacks.
            listOf(
                RuleObject(
                    type = "field",
                    inboundTag = listOf(tag),
                    outboundTag = "proxy",
                    ruleTag = "DNS Upstream",
                ),
            )
        }.orEmpty()
        val tcpOnlyRules = if (tcpOnlyProxy) buildTcpOnlyProxyRules() else emptyList()
        val bodyRules = if (includeInternalRules) {
            existingRules
        } else {
            val internalInboundTags = setOf("tun", "socks", "http", "api")
            existingRules.mapNotNull { rule ->
                if (rule.outboundTag?.lowercase() in setOf("dns-out", "api")) return@mapNotNull null
                val rawInbounds = rule.inboundTag ?: return@mapNotNull rule
                if (rawInbounds.isEmpty()) return@mapNotNull rule.copy(inboundTag = null)
                val cleaned = rawInbounds.filterNot { it.lowercase() in internalInboundTags }
                if (cleaned.isEmpty()) null else rule.copy(inboundTag = cleaned)
            }
        }
        val finalRules = if (includeInternalRules) {
            // Always intercept device DNS before custom/global catch-all rules. The
            // dns-out outbound forwards these classic port-53 packets to Xray's DNS
            // module, whose upstreams are selected by the DNS setting above.
            val dnsRule = RuleObject(
                type = "field",
                inboundTag = dnsInboundTags,
                port = "53",
                outboundTag = "dns-out",
                ruleTag = "DNS Traffic",
            )
            listOf(dnsRule) + tcpOnlyRules + dnsUpstreamRules + bodyRules
        } else {
            tcpOnlyRules + dnsUpstreamRules + bodyRules
        }

        return RoutingObject(
            domainStrategy = when (domainStrategy) {
                DomainStrategy.ASIS.code -> "AsIs"
                DomainStrategy.IP_IF_NON_MATCH.code -> "IPIfNonMatch"
                DomainStrategy.IP_ON_DEMAND.code -> "IPOnDemand"
                else -> throw IllegalArgumentException("wrong domain strategy")
            },
            rules = finalRules,
        )
    }

    fun buildTcpOnlyProxyRules(): List<RuleObject> =
        listOf(
            RuleObject(
                type = "field",
                network = "udp",
                outboundTag = "direct",
                ruleTag = "UDP Direct (TCP-only proxy)",
            ),
        )

    fun buildGlobalRules(includeApiRule: Boolean = true): List<RuleObject> =
        buildList {
            if (includeApiRule) {
                add(
                    RuleObject(
                        type = "field",
                        inboundTag = listOf("api"),
                        outboundTag = "api",
                    ),
                )
            }
            add(
                RuleObject(
                    type = "field",
                    port = "443",
                    network = "udp",
                    outboundTag = "block",
                ),
            )
            add(
                RuleObject(
                    type = "field",
                    outboundTag = "direct",
                    ip = listOf("geoip:private"),
                ),
            )
            add(
                RuleObject(
                    type = "field",
                    outboundTag = "direct",
                    domain = listOf("geosite:private"),
                ),
            )
            add(
                RuleObject(
                    type = "field",
                    port = "0-65535",
                    outboundTag = "proxy",
                ),
            )
        }
}
