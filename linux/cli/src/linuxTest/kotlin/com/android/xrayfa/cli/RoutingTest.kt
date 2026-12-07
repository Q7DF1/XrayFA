@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import platform.posix.mkdir
import platform.posix.mkdtemp
import platform.posix.rmdir
import platform.posix.unlink
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RoutingTest {
    private val outbound = json.parseToJsonElement("""{"protocol":"http","settings":{}}""").jsonObject

    private fun temporary(block: (String) -> Unit) = memScoped {
        val template = "/tmp/xrayfa-routing-test-XXXXXX".cstr.getPointer(this)
        val root = mkdtemp(template)?.toKString() ?: error("mkdtemp failed")
        try {
            block(root)
        } finally {
            unlink("$root/geoip.dat")
            unlink("$root/geosite.dat")
            rmdir("$root/geoip.dat")
            rmdir("$root/geosite.dat")
            rmdir(root)
        }
    }

    @Test
    fun generatedConfigsShareAppRulesWithProxyFallbackAndTunGuards() {
        val routing = assertNotNull(CliRouting.parse(null).generatedRouting())
        val socks = socksConfig(outbound, LogLevel.INFO, routing)
        val tun = runtimeConfig(outbound, LogLevel.INFO, routing = routing)
        val socksRules = socks.getValue("routing").jsonObject.getValue("rules").jsonArray
        val tunRules = tun.getValue("routing").jsonObject.getValue("rules").jsonArray
        assertEquals(
            listOf("Proxy Telegram & Google", "Bypass Mainland China", "Bypass Mainland China IP", "Ad Block")
                .map(::JsonPrimitive),
            socksRules.map { it.jsonObject["ruleTag"] },
        )
        assertEquals(JsonPrimitive("IPIfNonMatch"), routing["domainStrategy"])
        assertEquals(listOf("dns-out", "block", "block").map(::JsonPrimitive),
            tunRules.take(3).map { it.jsonObject["outboundTag"] })
        assertEquals(socksRules.toList(), tunRules.drop(3))
        for (config in listOf(socks, tun)) {
            val outputs = config.getValue("outbounds").jsonArray.map { it.jsonObject["tag"] }
            assertEquals(JsonPrimitive("proxy"), outputs.first())
            assertFalse(socksRules.any { it.jsonObject["outboundTag"] !in outputs })
        }
        val sniffing = tun.getValue("inbounds").jsonArray.single().jsonObject.getValue("sniffing").jsonObject
        assertEquals(JsonPrimitive(true), sniffing["routeOnly"])
    }

    @Test
    fun globalKeepsPreviousSocksAndTunPolicies() {
        val routing = CliRouting.parse("global").generatedRouting()
        assertNull(routing)
        val socks = socksConfig(outbound, LogLevel.INFO, routing)
        val tun = runtimeConfig(outbound, LogLevel.INFO, routing = routing)
        assertNull(socks["routing"])
        assertEquals(1, socks.getValue("outbounds").jsonArray.size)
        assertEquals(JsonPrimitive("proxy"),
            tun.getValue("routing").jsonObject.getValue("rules").jsonArray.last().jsonObject["outboundTag"])
        assertNull(tun.getValue("inbounds").jsonArray.single().jsonObject["sniffing"])
    }

    @Test
    fun invalidRoutingOptionFailsWithUsage() {
        val error = assertFailsWith<CliError> { CliRouting.parse("invalid") }
        assertEquals(ExitCode.USAGE, error.exitCode)
    }

    @Test
    fun tunFinalConfigWithRoutingPreservesUnderlayDnsAndSniffing() {
        val vless = json.parseToJsonElement("""{"protocol":"vless","settings":{}}""").jsonObject
        val plan = NetworkPlan("eth0", "xfa_1_2", JsonObject(emptyMap()), emptyList())
        val routing = assertNotNull(CliRouting.ROUTE.generatedRouting())
        val config = runtimeFinalConfig(vless, LogLevel.INFO, plan, routing)
        val inbounds = config.getValue("inbounds").jsonArray.map { it.jsonObject }
        assertEquals(2, inbounds.size)
        val tun = inbounds.single { it["protocol"] == JsonPrimitive("tun") }
        assertEquals(JsonPrimitive("eth0"), tun.getValue("settings").jsonObject["autoOutboundsInterface"])
        assertEquals(JsonPrimitive(true), tun.getValue("sniffing").jsonObject["routeOnly"])
        val dns = config.getValue("dns").jsonObject
        assertEquals(listOf(JsonPrimitive("tcp://1.1.1.1")), dns.getValue("servers").jsonArray.toList())
        assertEquals(JsonPrimitive("UseIPv4"), dns["queryStrategy"])
        val outbounds = config.getValue("outbounds").jsonArray.map { it.jsonObject["tag"] }
        assertEquals(
            listOf("proxy", "dns-out", "block", "direct").map(::JsonPrimitive),
            outbounds,
        )
        val rules = config.getValue("routing").jsonObject.getValue("rules").jsonArray
        assertEquals(
            listOf("dns-out", "block", "proxy", "direct", "direct", "block").map(::JsonPrimitive),
            rules.map { it.jsonObject["outboundTag"] },
        )
    }

    @Test
    fun requireRoutingAssetsValidatesPresenceNonEmptyAndFileType() = temporary { root ->
        val corePath = "$root/xray"
        val bothMissing = assertFailsWith<CliError> { requireRoutingAssets(corePath) }
        assertEquals(ExitCode.DEPENDENCY, bothMissing.exitCode)
        assertEquals(listOf("geoip.dat", "geosite.dat"), missingRoutingAssets(corePath))

        // Empty file and directory must both be rejected.
        newFile("$root/geoip.dat", "")
        assertEquals(0, mkdir("$root/geosite.dat", 448u))
        assertEquals(listOf("geoip.dat", "geosite.dat"), missingRoutingAssets(corePath))
        assertTrue(assertFailsWith<CliError> { requireRoutingAssets(corePath) }.exitCode == ExitCode.DEPENDENCY)

        // Replace with valid non-empty regular files.
        unlink("$root/geoip.dat")
        rmdir("$root/geosite.dat")
        newFile("$root/geoip.dat", "geoip")
        assertEquals(listOf("geosite.dat"), missingRoutingAssets(corePath))
        newFile("$root/geosite.dat", "geosite")
        assertEquals(emptyList(), missingRoutingAssets(corePath))
        requireRoutingAssets(corePath)
    }
}
