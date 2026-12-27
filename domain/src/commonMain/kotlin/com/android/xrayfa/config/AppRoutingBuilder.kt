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

    fun buildRoutingObject(
        routingMode: Int,
        routingRules: String,
        domainStrategy: Int,
        tcpOnlyProxy: Boolean = false,
        includeInternalRules: Boolean = true,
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

        if (tcpOnlyProxy) {
            rules = buildTcpOnlyProxyRules() + rules
        }

        val dnsInboundTags = listOf("tun", "socks")
        val existingRules = rules.filterNot {
            it.type == "field" &&
                (it.inboundTag == listOf("tun") || it.inboundTag == dnsInboundTags) &&
                it.port == "53" && it.outboundTag == "dns-out"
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
            listOf(dnsRule) + existingRules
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
