package com.android.xrayfa.common.routing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PerAppProxyTest {
    private val selfPkg = "com.android.xrayfa"

    @Test
    fun fromCode_mapsKnownAndUnknownCodes() {
        assertEquals(PerAppProxyMode.ALL, PerAppProxyMode.fromCode(0))
        assertEquals(PerAppProxyMode.PROXY_SELECTED, PerAppProxyMode.fromCode(1))
        assertEquals(PerAppProxyMode.BYPASS_SELECTED, PerAppProxyMode.fromCode(2))
        assertEquals(PerAppProxyMode.ALL, PerAppProxyMode.fromCode(-1))
        assertEquals(PerAppProxyMode.ALL, PerAppProxyMode.fromCode(99))
    }

    @Test
    fun resolvePerAppProxyMode_migratesLegacyStoreSafely() {
        assertEquals(PerAppProxyMode.ALL, resolvePerAppProxyMode(null, emptyList()))
        assertEquals(PerAppProxyMode.ALL, resolvePerAppProxyMode(null, listOf("", "   ")))
        assertEquals(PerAppProxyMode.PROXY_SELECTED, resolvePerAppProxyMode(null, listOf("com.example.a")))
        // Explicit saved mode always wins over legacy package presence.
        assertEquals(
            PerAppProxyMode.ALL,
            resolvePerAppProxyMode(PerAppProxyMode.ALL.code, listOf("com.example.a")),
        )
        assertEquals(
            PerAppProxyMode.PROXY_SELECTED,
            resolvePerAppProxyMode(PerAppProxyMode.PROXY_SELECTED.code, emptyList()),
        )
        assertEquals(
            PerAppProxyMode.BYPASS_SELECTED,
            resolvePerAppProxyMode(PerAppProxyMode.BYPASS_SELECTED.code, listOf("com.example.a")),
        )
    }

    @Test
    fun resolveVpnAppRoutingPlan_allMode_onlyDisallowsSelf() {
        val config = PerAppProxyConfig(
            mode = PerAppProxyMode.ALL,
            proxyPackages = setOf("com.example.a"),
            bypassPackages = setOf("com.example.b"),
        )
        assertEquals(
            VpnAppRoutingPlan.Disallow(setOf(selfPkg)),
            resolveVpnAppRoutingPlan(config, selfPkg),
        )
    }

    @Test
    fun resolveVpnAppRoutingPlan_bypassMode_includesSelfAndSanitizesPackages() {
        val emptyBypass = PerAppProxyConfig(mode = PerAppProxyMode.BYPASS_SELECTED)
        assertEquals(
            VpnAppRoutingPlan.Disallow(setOf(selfPkg)),
            resolveVpnAppRoutingPlan(emptyBypass, selfPkg),
        )

        val populatedBypass = PerAppProxyConfig(
            mode = PerAppProxyMode.BYPASS_SELECTED,
            proxyPackages = setOf("com.ignored.proxy"),
            bypassPackages = setOf("  com.bank.app ", "", "   ", selfPkg),
        )
        assertEquals(
            VpnAppRoutingPlan.Disallow(setOf(selfPkg, "com.bank.app")),
            resolveVpnAppRoutingPlan(populatedBypass, selfPkg),
        )
    }

    @Test
    fun resolveVpnAppRoutingPlan_proxyMode_excludesSelfAndFallsBackWhenEmpty() {
        val populated = PerAppProxyConfig(
            mode = PerAppProxyMode.PROXY_SELECTED,
            proxyPackages = setOf(" com.browser ", selfPkg, "", "com.chat"),
            bypassPackages = setOf("com.ignored.bypass"),
        )
        assertEquals(
            VpnAppRoutingPlan.AllowOnly(setOf("com.browser", "com.chat")),
            resolveVpnAppRoutingPlan(populated, selfPkg),
        )

        val empty = PerAppProxyConfig(mode = PerAppProxyMode.PROXY_SELECTED)
        assertEquals(
            VpnAppRoutingPlan.Disallow(setOf(selfPkg)),
            resolveVpnAppRoutingPlan(empty, selfPkg),
        )

        val onlySelf = PerAppProxyConfig(
            mode = PerAppProxyMode.PROXY_SELECTED,
            proxyPackages = setOf(selfPkg, " "),
        )
        assertEquals(
            VpnAppRoutingPlan.Disallow(setOf(selfPkg)),
            resolveVpnAppRoutingPlan(onlySelf, selfPkg),
        )
    }

    @Test
    fun resolveVpnAppRoutingPlan_rejectsBlankSelfPackageName() {
        assertFailsWith<IllegalArgumentException> {
            resolveVpnAppRoutingPlan(PerAppProxyConfig(), "   ")
        }
    }
}
