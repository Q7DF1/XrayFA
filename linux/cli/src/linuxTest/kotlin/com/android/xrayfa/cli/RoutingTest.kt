@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import platform.posix.chmod
import platform.posix.mkdir
import platform.posix.mkdtemp
import platform.posix.rmdir
import platform.posix.symlink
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
    fun generatedConfigsShareAppRulesWithPrivateBypassAdFirstAndTunGuards() {
        val routing = assertNotNull(CliRouting.parse(null).generatedRouting())
        val socks = socksConfig(outbound, LogLevel.INFO, routing)
        val tun = runtimeConfig(outbound, LogLevel.INFO, routing = routing)
        val socksRules = socks.getValue("routing").jsonObject.getValue("rules").jsonArray
        val tunRules = tun.getValue("routing").jsonObject.getValue("rules").jsonArray
        assertEquals(
            listOf(
                "Bypass Private IP",
                "Bypass Private Domain",
                "Ad Block",
                "Proxy Telegram & Google",
                "Bypass Mainland China",
                "Bypass Mainland China IP",
            ).map(::JsonPrimitive),
            socksRules.map { it.jsonObject["ruleTag"] },
        )
        assertEquals(JsonPrimitive("IPIfNonMatch"), routing["domainStrategy"])
        assertEquals(
            listOf("dns-out", "block").map(::JsonPrimitive),
            tunRules.take(2).map { it.jsonObject["outboundTag"] },
        )
        // HTTP outbound in route mode constrains proxy rule to tcp and appends trailing udp block
        // so direct CN DNS (223.5.5.5) and private/CN UDP remain functional.
        val proxyRule = tunRules.single { it.jsonObject["ruleTag"] == JsonPrimitive("Proxy Telegram & Google") }.jsonObject
        assertEquals(JsonPrimitive("tcp"), proxyRule["network"])
        val trailingUdp = tunRules.last().jsonObject
        assertEquals(JsonPrimitive("udp"), trailingUdp["network"])
        assertEquals(JsonPrimitive("block"), trailingUdp["outboundTag"])
        for (config in listOf(socks, tun)) {
            val outputs = config.getValue("outbounds").jsonArray.map { it.jsonObject["tag"] }
            assertEquals(JsonPrimitive("proxy"), outputs.first())
            assertFalse(socksRules.any { it.jsonObject["outboundTag"] !in outputs })
            val direct = config.getValue("outbounds").jsonArray
                .single { it.jsonObject["tag"] == JsonPrimitive("direct") }.jsonObject
            assertNull(direct.getValue("settings").jsonObject["domainStrategy"])
            assertNotNull(direct.getValue("streamSettings").jsonObject.getValue("sockopt").jsonObject["domainStrategy"])
        }
        val socksSniffing = socks.getValue("inbounds").jsonArray.single().jsonObject.getValue("sniffing").jsonObject
        assertEquals(JsonPrimitive(true), socksSniffing["routeOnly"])
        val tunSniffing = tun.getValue("inbounds").jsonArray.single().jsonObject.getValue("sniffing").jsonObject
        assertEquals(JsonPrimitive(true), tunSniffing["routeOnly"])
    }

    @Test
    fun globalKeepsPreviousSocksAndTunPolicies() {
        val routing = CliRouting.parse("global").generatedRouting()
        assertNull(routing)
        val socks = socksConfig(outbound, LogLevel.INFO, routing)
        val tun = runtimeConfig(outbound, LogLevel.INFO, routing = routing)
        assertNull(socks["routing"])
        assertNull(socks.getValue("inbounds").jsonArray.single().jsonObject["sniffing"])
        assertEquals(1, socks.getValue("outbounds").jsonArray.size)
        assertEquals(JsonPrimitive("proxy"),
            tun.getValue("routing").jsonObject.getValue("rules").jsonArray.last().jsonObject["outboundTag"])
        assertEquals(
            listOf(JsonPrimitive("tcp://1.1.1.1")),
            tun.getValue("dns").jsonObject.getValue("servers").jsonArray.toList(),
        )
        assertNull(tun.getValue("inbounds").jsonArray.single().jsonObject["sniffing"])
    }

    @Test
    fun invalidRoutingOptionFailsWithUsage() {
        val error = assertFailsWith<CliError> { CliRouting.parse("invalid") }
        assertEquals(ExitCode.USAGE, error.exitCode)
    }

    @Test
    fun tunFinalConfigWithRoutingPreservesUnderlaySplitDnsAndSniffing() {
        val vless = json.parseToJsonElement("""{"protocol":"vless","settings":{}}""").jsonObject
        val plan = NetworkPlan("eth0", "xfa_1_2", JsonObject(emptyMap()), emptyList())
        val routing = assertNotNull(CliRouting.ROUTE.generatedRouting())
        val config = runtimeFinalConfig(vless, LogLevel.INFO, plan, routing)
        val inbounds = config.getValue("inbounds").jsonArray.map { it.jsonObject }
        assertEquals(2, inbounds.size)
        val tun = inbounds.single { it["protocol"] == JsonPrimitive("tun") }
        assertEquals(JsonPrimitive("eth0"), tun.getValue("settings").jsonObject["autoOutboundsInterface"])
        assertEquals(JsonPrimitive(true), tun.getValue("sniffing").jsonObject["routeOnly"])
        val socks = inbounds.single { it["protocol"] == JsonPrimitive("socks") }
        assertEquals(JsonPrimitive(true), socks.getValue("sniffing").jsonObject["routeOnly"])
        val dns = config.getValue("dns").jsonObject
        val servers = dns.getValue("servers").jsonArray
        assertEquals(2, servers.size)
        assertEquals(JsonPrimitive("tcp://1.1.1.1"), servers[0])
        assertEquals(JsonPrimitive("223.5.5.5"), servers[1].jsonObject["address"])
        assertEquals(JsonPrimitive(true), servers[1].jsonObject["skipFallback"])
        assertEquals(JsonPrimitive("UseIPv4"), dns["queryStrategy"])
        val outbounds = config.getValue("outbounds").jsonArray.map { it.jsonObject["tag"] }
        assertEquals(
            listOf("proxy", "dns-out", "block", "direct").map(::JsonPrimitive),
            outbounds,
        )
        val rules = config.getValue("routing").jsonObject.getValue("rules").jsonArray
        assertEquals(
            listOf("dns-out", "block", "direct", "direct", "block", "proxy", "direct", "direct").map(::JsonPrimitive),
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

        // Group-writable directories (e.g., default umask 0002 -> 0775) and files are accepted.
        assertEquals(0, chmod(root, 509u)) // 0775
        assertEquals(0, chmod("$root/geosite.dat", 436u)) // 0664
        assertEquals(emptyList(), missingRoutingAssetsInDir(root))
        requireRoutingAssetsInDir(root)

        // Valid symlinks to regular files and directories are accepted, matching xray-core;
        // dangling symlinks are rejected.
        unlink("$root/geosite.dat")
        assertEquals(0, symlink("$root/geoip.dat", "$root/geosite.dat"))
        assertEquals(emptyList(), missingRoutingAssets(corePath))
        requireRoutingAssets(corePath)

        val linkDir = "$root-link"
        assertEquals(0, symlink(root, linkDir))
        try {
            assertEquals(emptyList(), missingRoutingAssetsInDir(linkDir))
        } finally {
            unlink(linkDir)
        }

        unlink("$root/geosite.dat")
        assertEquals(0, symlink("$root/does-not-exist.dat", "$root/geosite.dat"))
        assertEquals(listOf("geosite.dat"), missingRoutingAssets(corePath))
        assertEquals(ExitCode.DEPENDENCY, assertFailsWith<CliError> { requireRoutingAssets(corePath) }.exitCode)

        // validateExplicitAssets enforces absolute paths without control characters.
        assertEquals("/tmp/assets", validateExplicitAssets("/tmp/assets/"))
        assertEquals(ExitCode.USAGE, assertFailsWith<CliError> { validateExplicitAssets("relative/path") }.exitCode)
        assertEquals(ExitCode.USAGE, assertFailsWith<CliError> { validateExplicitAssets(" ") }.exitCode)
    }
}
