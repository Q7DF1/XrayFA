@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import platform.posix.F_OK
import platform.posix.access

class LinuxSystemToolsTest {
    @Test
    fun standardToolsResolveToCanonicalNonSymlinkPaths() {
        val ipPath = assertNotNull(findSystemTool("ip"), "ip tool must resolve dynamically")
        assertNull(linkTarget(ipPath), "resolved ip path must be canonical, not a symlink: $ipPath")
        assertTrue(ipPath.endsWith("/ip"))

        val catPath = assertNotNull(findSystemTool("cat"), "cat tool must resolve dynamically")
        assertNull(linkTarget(catPath), "resolved cat path must be canonical: $catPath")

        val unamePath = assertNotNull(findSystemTool("uname"), "uname tool must resolve dynamically")
        assertNull(linkTarget(unamePath), "resolved uname path must be canonical: $unamePath")

        findSystemTool("nft")?.let { nftPath ->
            assertNull(linkTarget(nftPath), "resolved nft path must be canonical: $nftPath")
        }
    }

    @Test
    fun resolveHostIpv4ResolvesLoopback() {
        assertEquals("127.0.0.1", resolveHostIpv4("localhost"))
    }

    @Test
    fun resolverSnapshotFallsBackWhenSystemdResolvedIsInactive() {
        if (access("/run/systemd/resolve", F_OK) == 0) return
        if (access(RESOLV_CONF, F_OK) != 0) return
        val snapshot = resolverSnapshot()
        assertEquals("static-resolv.conf", snapshot.getValue("backend").jsonPrimitive.content)
    }

    @Test
    fun staticResolverMatchesBaselineHandlesRegularAndSymlinkTargets() {
        val regularBaseline = buildJsonObject {
            put("backend", "static-resolv.conf")
            put("path", "/etc/resolv.conf")
            put("mode", 420)
            put("text", "nameserver 192.168.31.1\n")
            put("sha256", "a".repeat(64))
            put("nameservers", JsonArray(listOf(JsonPrimitive("192.168.31.1"))))
            put("search", "")
        }
        val regularModified = buildJsonObject {
            put("backend", "static-resolv.conf")
            put("path", "/etc/resolv.conf")
            put("mode", 420)
            put("text", "nameserver 198.18.0.2\n")
            put("sha256", "b".repeat(64))
            put("nameservers", JsonArray(listOf(JsonPrimitive("198.18.0.2"))))
            put("search", "")
        }
        assertTrue(staticResolverMatchesBaseline(regularBaseline, regularBaseline))
        assertFalse(staticResolverMatchesBaseline(regularModified, regularBaseline))

        val symlinkBaseline = buildJsonObject {
            put("backend", "static-resolv.conf")
            put("path", "/etc/resolv.conf")
            put("linkTarget", "/run/NetworkManager/resolv.conf")
            put("mode", 420)
            put("text", "nameserver 192.168.31.1\n")
            put("sha256", "a".repeat(64))
            put("nameservers", JsonArray(listOf(JsonPrimitive("192.168.31.1"))))
            put("search", "")
        }
        val symlinkAfterDhcpUpdate = buildJsonObject {
            put("backend", "static-resolv.conf")
            put("path", "/etc/resolv.conf")
            put("linkTarget", "/run/NetworkManager/resolv.conf")
            put("mode", 420)
            put("text", "nameserver 192.168.31.2\n")
            put("sha256", "c".repeat(64))
            put("nameservers", JsonArray(listOf(JsonPrimitive("192.168.31.2"))))
            put("search", "")
        }
        assertTrue(staticResolverMatchesBaseline(symlinkAfterDhcpUpdate, symlinkBaseline))
        assertFalse(staticResolverMatchesBaseline(regularModified, symlinkBaseline))
    }
}
