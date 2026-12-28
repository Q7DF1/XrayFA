package com.android.xrayfa.config

import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.Rule
import com.android.xrayfa.common.routing.encodeRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppRoutingBuilderTest {

    @Test
    fun includeInternalRulesFalseStripsInternalTagsPreservesEmptyInboundTagAndCustomTags() {
        val rulesJson = encodeRules(
            listOf(
                Rule(inboundTag = listOf("tun"), port = "53", outboundTag = "dns-out"),
                Rule(inboundTag = listOf("api"), outboundTag = "api"),
                Rule(inboundTag = listOf("socks", "http"), domain = listOf("drop.example"), outboundTag = "direct"),
                Rule(inboundTag = listOf("socks", "custom-in"), domain = listOf("keep-tag.example"), outboundTag = "direct"),
                Rule(inboundTag = emptyList(), domain = listOf("keep-empty.example"), outboundTag = "direct"),
                Rule(domain = listOf("geosite:cn"), outboundTag = "direct"),
            ),
        )
        val routing = AppRoutingBuilder.buildRoutingObject(
            routingMode = RoutingMode.ROUTE.code,
            routingRules = rulesJson,
            domainStrategy = DomainStrategy.IP_IF_NON_MATCH.code,
            tcpOnlyProxy = true,
            includeInternalRules = false,
        )
        assertEquals("IPIfNonMatch", routing.domainStrategy)
        val rules = routing.rules!!
        assertEquals(4, rules.size)
        // First rule is TCP-only proxy UDP direct rule.
        assertEquals("udp", rules[0].network)
        assertEquals("direct", rules[0].outboundTag)
        // Custom inbound tag survives stripping of internal "socks" tag.
        assertEquals(listOf("custom-in"), rules[1].inboundTag)
        assertEquals(listOf("keep-tag.example"), rules[1].domain)
        // Empty inboundTag list is normalized to null instead of dropping the rule.
        assertNull(rules[2].inboundTag)
        assertEquals(listOf("keep-empty.example"), rules[2].domain)
        // Normal domain rule stays untouched.
        assertEquals(listOf("geosite:cn"), rules[3].domain)
    }

    @Test
    fun corruptedOrBlankTagRulesFallBackToDefaultsAndGlobalOmitsApiWhenExcluded() {
        val corrupted = AppRoutingBuilder.buildRoutingObject(
            routingMode = RoutingMode.ROUTE.code,
            routingRules = "{not-valid-json",
            domainStrategy = DomainStrategy.ASIS.code,
            includeInternalRules = false,
        )
        assertEquals("AsIs", corrupted.domainStrategy)
        assertTrue(corrupted.rules!!.any { it.domain?.contains("geosite:cn") == true })

        val blankTag = AppRoutingBuilder.buildRoutingObject(
            routingMode = RoutingMode.ROUTE.code,
            routingRules = encodeRules(listOf(Rule(domain = listOf("a.com"), outboundTag = "   "))),
            domainStrategy = DomainStrategy.IP_ON_DEMAND.code,
            includeInternalRules = false,
        )
        assertEquals("IPOnDemand", blankTag.domainStrategy)
        assertTrue(blankTag.rules!!.any { it.domain?.contains("geosite:cn") == true })

        val global = AppRoutingBuilder.buildRoutingObject(
            routingMode = RoutingMode.GLOBAL.code,
            routingRules = "",
            domainStrategy = DomainStrategy.IP_IF_NON_MATCH.code,
            includeInternalRules = false,
        )
        assertTrue(global.rules!!.none { it.outboundTag == "api" || it.outboundTag == "dns-out" })
        assertTrue(global.rules.any { it.port == "0-65535" && it.outboundTag == "proxy" })

        assertFailsWith<IllegalArgumentException> {
            AppRoutingBuilder.buildRoutingObject(
                routingMode = RoutingMode.GLOBAL.code,
                routingRules = "",
                domainStrategy = 999,
            )
        }
    }

    @Test
    fun dnsInboundTagRoutesBeforePrivateDirectAndAfterTcpOnlyUdpRule() {
        val global = AppRoutingBuilder.buildRoutingObject(
            routingMode = RoutingMode.GLOBAL.code,
            routingRules = "",
            domainStrategy = DomainStrategy.IP_IF_NON_MATCH.code,
            includeInternalRules = false,
            dnsInboundTag = "dns_inbound",
        ).rules!!
        val dnsUpstreamIdx = global.indexOfFirst { it.inboundTag == listOf("dns_inbound") && it.outboundTag == "proxy" }
        val privateDirectIdx = global.indexOfFirst { it.ip == listOf("geoip:private") && it.outboundTag == "direct" }
        assertEquals(0, dnsUpstreamIdx)
        assertTrue(privateDirectIdx > dnsUpstreamIdx)

        val httpGlobal = AppRoutingBuilder.buildRoutingObject(
            routingMode = RoutingMode.GLOBAL.code,
            routingRules = "",
            domainStrategy = DomainStrategy.IP_IF_NON_MATCH.code,
            tcpOnlyProxy = true,
            includeInternalRules = false,
            dnsInboundTag = "dns_inbound",
        ).rules!!
        assertEquals("udp", httpGlobal[0].network)
        assertEquals("direct", httpGlobal[0].outboundTag)
        assertEquals(listOf("dns_inbound"), httpGlobal[1].inboundTag)
        assertEquals("proxy", httpGlobal[1].outboundTag)
    }
}
