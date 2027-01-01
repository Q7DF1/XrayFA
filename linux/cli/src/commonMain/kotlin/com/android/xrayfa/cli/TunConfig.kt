package com.android.xrayfa.cli

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal fun adaptTlsForTun(outbound: JsonObject): JsonObject {
    val stream = outbound["streamSettings"] as? JsonObject ?: return outbound
    if ((stream["security"] as? JsonPrimitive)?.contentOrNull != "tls") return outbound
    val tls = stream["tlsSettings"] as? JsonObject ?: JsonObject(emptyMap())
    val disableSystemRoot = (tls["disableSystemRoot"] as? JsonPrimitive)?.booleanOrNull == true
    val pinned = (tls["pinnedPeerCertSha256"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    if (disableSystemRoot || pinned != null) return outbound
    val updatedTls = JsonObject(tls + ("useSystemCA" to JsonPrimitive(true)))
    val updatedStream = JsonObject(stream + ("tlsSettings" to updatedTls))
    return JsonObject(outbound + ("streamSettings" to updatedStream))
}

/**
 * Preserve TLS/REALITY SNI when a hostname endpoint is pinned to an IPv4 address for TUN
 * bootstrap, without overriding an explicit user-configured serverName.
 */
internal fun preserveServerNameForPinnedAddress(
    outbound: JsonObject,
    originalHost: String,
): JsonObject {
    if (originalHost.isBlank()) return outbound
    val stream = outbound["streamSettings"] as? JsonObject ?: return outbound
    val settingsKey = when ((stream["security"] as? JsonPrimitive)?.contentOrNull) {
        "tls" -> "tlsSettings"
        "reality" -> "realitySettings"
        else -> return outbound
    }
    val securitySettings = stream[settingsKey] as? JsonObject ?: JsonObject(emptyMap())
    val explicitServerName =
        (securitySettings["serverName"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    if (explicitServerName != null) return outbound
    val updatedSecurity = JsonObject(securitySettings + ("serverName" to JsonPrimitive(originalHost)))
    val updatedStream = JsonObject(stream + (settingsKey to updatedSecurity))
    return JsonObject(outbound + ("streamSettings" to updatedStream))
}

private val ARTIFACT_CONFIG_PATH = Regex("^/run/xrayfa/artifacts/[0-9]+-[0-9]+/final\\.json$")

/** Return the session artifact directory only for validated `/run/xrayfa/artifacts/<pid>-<ts>/final.json` paths. */
internal fun sessionArtifactDirForCleanup(configPath: String?): String? {
    if (configPath == null || !ARTIFACT_CONFIG_PATH.matches(configPath)) return null
    return configPath.substringBeforeLast('/')
}

/** Minimal RFC 1035 DNS A-record query encoder and response validator for direct virtual-DNS probing. */
internal object DnsProbeCodec {
    fun buildAQuery(domain: String, txId: Int): ByteArray {
        val labels = domain.trimEnd('.').split('.')
        require(labels.isNotEmpty() && labels.all { it.isNotEmpty() && it.length <= 63 && it.all { ch -> ch.code in 33..126 } }) {
            "Invalid DNS probe domain"
        }
        val out = mutableListOf<Byte>()
        fun writeU16(v: Int) {
            out += ((v ushr 8) and 0xFF).toByte()
            out += (v and 0xFF).toByte()
        }
        writeU16(txId and 0xFFFF)
        writeU16(0x0100) // Standard query, recursion desired (RD=1)
        writeU16(1) // QDCOUNT = 1
        writeU16(0) // ANCOUNT = 0
        writeU16(0) // NSCOUNT = 0
        writeU16(0) // ARCOUNT = 0
        for (label in labels) {
            val encoded = label.encodeToByteArray()
            out += encoded.size.toByte()
            for (b in encoded) out += b
        }
        out += 0
        writeU16(1) // QTYPE = A
        writeU16(1) // QCLASS = IN
        return out.toByteArray()
    }

    fun hasValidAResponse(packet: ByteArray, expectedTxId: Int): Boolean {
        if (packet.size < 12) return false
        fun readU16(offset: Int): Int =
            ((packet[offset].toInt() and 0xFF) shl 8) or (packet[offset + 1].toInt() and 0xFF)
        if (readU16(0) != (expectedTxId and 0xFFFF)) return false
        val flags = readU16(2)
        if ((flags and 0x8000) == 0) return false // Must be a response (QR=1)
        if ((flags and 0x000F) != 0) return false // Must be NOERROR (RCODE=0)
        val qdCount = readU16(4)
        val anCount = readU16(6)
        if (anCount < 1) return false

        fun skipName(start: Int): Int {
            var pos = start
            var steps = 0
            while (pos < packet.size && steps < 128) {
                val len = packet[pos].toInt() and 0xFF
                if (len == 0) return pos + 1
                if ((len and 0xC0) == 0xC0) {
                    return if (pos + 1 < packet.size) pos + 2 else -1
                }
                if ((len and 0xC0) != 0) return -1
                pos += 1 + len
                if (pos > packet.size) return -1
                steps++
            }
            return -1
        }

        var offset = 12
        repeat(qdCount) {
            offset = skipName(offset)
            if (offset < 0 || offset + 4 > packet.size) return false
            offset += 4 // QTYPE + QCLASS
        }
        repeat(anCount) {
            offset = skipName(offset)
            if (offset < 0 || offset + 10 > packet.size) return false
            val rrType = readU16(offset)
            val rrClass = readU16(offset + 2)
            val rdLength = readU16(offset + 8)
            offset += 10
            if (offset + rdLength > packet.size) return false
            if (rrType == 1 && rrClass == 1 && rdLength == 4) return true
            offset += rdLength
        }
        return false
    }
}

internal fun runtimeConfig(
    outbound: JsonObject,
    level: LogLevel,
    policy: TunPolicy = TunPolicy.CURRENT,
    routing: JsonObject? = null,
    dnsInboundTags: List<String> = listOf("tun"),
): JsonObject {
    val proxy = outbound.toMutableMap().apply { put("tag", JsonPrimitive("proxy")) }
    val udpUnsupported = outbound["protocol"]?.jsonPrimitive?.content in setOf("http", "socks")
    return buildJsonObject {
        putJsonObject("log") {
            put("loglevel", level.wire)
            put("access", "none")
        }
        putJsonArray("inbounds") {
            add(
                buildJsonObject {
                    put("tag", "tun")
                    put("protocol", "tun")
                    put("port", 0)
                    if (routing != null) put("sniffing", loopbackSniffing())
                    putJsonObject("settings") {
                        put("name", policy.interfaceName)
                        put("mtu", policy.mtu)
                        putJsonArray("gateway") { add(policy.gatewayCidr) }
                        putJsonArray("autoSystemRoutingTable") { policy.routes.forEach(::add) }
                        put("autoOutboundsInterface", "auto")
                        put("autoSystemDnsToGateway", false)
                    }
                }
            )
        }
        putJsonArray("outbounds") {
            add(JsonObject(proxy))
            add(
                buildJsonObject {
                    put("tag", "dns-out")
                    put("protocol", "dns")
                }
            )
            add(blockOutbound())
            if (routing != null) add(directOutbound(ipv4Only = true))
        }
        put(
            "dns",
            if (routing != null) splitDnsConfig(ipv4Only = true, allowLocalhost = false)
            else proxiedDnsConfig(ipv4Only = true),
        )
        putJsonObject("routing") {
            put("domainStrategy", routing?.getValue("domainStrategy") ?: JsonPrimitive("AsIs"))
            putJsonArray("rules") {
                // Rule 1 MUST precede Bypass Private IP because virtual DNS (198.18.0.2) is in geoip:private.
                add(
                    buildJsonObject {
                        put("type", "field")
                        putJsonArray("inboundTag") { dnsInboundTags.forEach(::add) }
                        put("port", "53")
                        put("outboundTag", "dns-out")
                    }
                )
                add(
                    buildJsonObject {
                        put("type", "field")
                        putJsonArray("ip") { add("::/0") }
                        put("outboundTag", "block")
                    }
                )
                if (routing == null) {
                    if (udpUnsupported)
                        add(
                            buildJsonObject {
                                put("type", "field")
                                put("network", "udp")
                                put("outboundTag", "block")
                            }
                        )
                    add(
                        buildJsonObject {
                            put("type", "field")
                            putJsonArray("inboundTag") { add("tun") }
                            put("outboundTag", "proxy")
                        }
                    )
                } else {
                    routing.getValue("rules").jsonArray.forEach { element ->
                        val rule = element.jsonObject
                        if (udpUnsupported && rule["outboundTag"]?.jsonPrimitive?.content == "proxy") {
                            add(JsonObject(rule + ("network" to JsonPrimitive("tcp"))))
                        } else {
                            add(rule)
                        }
                    }
                    // Block only UDP that would otherwise fall through to a UDP-unsupported proxy,
                    // keeping direct UDP (including 223.5.5.5 CN DNS and LAN/CN traffic) functional.
                    if (udpUnsupported)
                        add(
                            buildJsonObject {
                                put("type", "field")
                                put("network", "udp")
                                put("outboundTag", "block")
                            }
                        )
                }
            }
        }
    }
}

/** Shared TUN final configuration builder used by both `run --tun` and `check --tun`. */
internal fun buildTunFinalConfig(
    outbound: JsonObject,
    level: LogLevel,
    underlay: String,
    policy: TunPolicy = TunPolicy.CURRENT,
    routing: JsonObject? = null,
    socksPort: Int = SOCKS_PORT,
    httpPort: Int? = null,
): JsonObject {
    val adapted = adaptTlsForTun(outbound)
    val dnsTags = buildList {
        add("tun")
        add("socks")
        if (httpPort != null) add("http")
    }
    val base = runtimeConfig(adapted, level, policy, routing, dnsInboundTags = dnsTags).toMutableMap()
    val tunInbound = base.getValue("inbounds").jsonArray.single().jsonObject.toMutableMap()
    tunInbound["settings"] =
        JsonObject(
            tunInbound.getValue("settings").jsonObject + ("autoOutboundsInterface" to JsonPrimitive(underlay))
        )
    val localInbounds = loopbackInbounds(socksPort, httpPort, routingEnabled = routing != null)
    base["inbounds"] = JsonArray(listOf(JsonObject(tunInbound)) + localInbounds)
    return JsonObject(base)
}
