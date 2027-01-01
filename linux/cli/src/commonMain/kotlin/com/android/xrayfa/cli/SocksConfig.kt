package com.android.xrayfa.cli

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal const val SOCKS_PORT = 10808

internal fun parsePort(value: String?, option: String): Int? {
    if (value == null) return null
    val parsed = value.toIntOrNull()
    if (parsed == null || parsed !in 1..65535) fail(ExitCode.USAGE, "$option must be 1..65535")
    return parsed
}

internal fun resolveListenerPorts(portOption: String?, httpPortOption: String?): Pair<Int, Int?> {
    val socksPort = parsePort(portOption, "--port") ?: SOCKS_PORT
    val httpPort = parsePort(httpPortOption, "--http-port")
    if (httpPort != null && httpPort == socksPort) {
        fail(ExitCode.USAGE, "--http-port must differ from --port")
    }
    return socksPort to httpPort
}

internal fun loopbackSniffing(): JsonObject = buildJsonObject {
    put("enabled", true)
    put("routeOnly", true)
    putJsonArray("destOverride") {
        add("http")
        add("tls")
        add("quic")
    }
}

internal fun socksInbound(
    port: Int = SOCKS_PORT,
    tag: String = "socks",
    sniffing: JsonObject? = null,
): JsonObject = buildJsonObject {
    put("tag", tag)
    put("listen", "127.0.0.1")
    put("port", port)
    put("protocol", "socks")
    putJsonObject("settings") {
        put("auth", "noauth")
        put("udp", true)
    }
    if (sniffing != null) put("sniffing", sniffing)
}

internal fun httpInbound(
    port: Int,
    tag: String = "http",
    sniffing: JsonObject? = null,
): JsonObject = buildJsonObject {
    put("tag", tag)
    put("listen", "127.0.0.1")
    put("port", port)
    put("protocol", "http")
    putJsonObject("settings") {}
    if (sniffing != null) put("sniffing", sniffing)
}

internal fun loopbackInbounds(
    socksPort: Int = SOCKS_PORT,
    httpPort: Int? = null,
    routingEnabled: Boolean = false,
): List<JsonObject> {
    val sniffing = if (routingEnabled) loopbackSniffing() else null
    return buildList {
        add(socksInbound(port = socksPort, sniffing = sniffing))
        if (httpPort != null) add(httpInbound(port = httpPort, sniffing = sniffing))
    }
}

/**
 * Normalize App routing rules for Linux CLI:
 * 1. Keep private IP/domain traffic direct so LAN/intranet targets never traverse remote proxies.
 * 2. Evaluate block (ad) rules before proxy/direct rules so Google/CN ads are actually blocked.
 */
internal fun composeCliRouting(baseRouting: JsonObject): JsonObject {
    val allowedTags = setOf("proxy", "direct", "block")
    val appRules =
        baseRouting["rules"]?.jsonArray.orEmpty()
            .map { it.jsonObject }
            .filter { it["outboundTag"]?.jsonPrimitive?.content in allowedTags }
    val blockRules = appRules.filter { it["outboundTag"]?.jsonPrimitive?.content == "block" }
    val otherRules = appRules.filter { it["outboundTag"]?.jsonPrimitive?.content != "block" }
    val privateRules = listOf(
        buildJsonObject {
            put("type", "field")
            putJsonArray("ip") { add("geoip:private") }
            put("outboundTag", "direct")
            put("ruleTag", "Bypass Private IP")
        },
        buildJsonObject {
            put("type", "field")
            putJsonArray("domain") { add("geosite:private") }
            put("outboundTag", "direct")
            put("ruleTag", "Bypass Private Domain")
        },
    )
    return buildJsonObject {
        put("domainStrategy", baseRouting["domainStrategy"] ?: JsonPrimitive("IPIfNonMatch"))
        put("rules", JsonArray(privateRules + blockRules + otherRules))
    }
}

/** Loopback-only explicit proxy; never changes host routing or DNS. */
internal fun socksConfig(
    outbound: JsonObject,
    level: LogLevel,
    routing: JsonObject? = null,
    socksPort: Int = SOCKS_PORT,
    httpPort: Int? = null,
): JsonObject = buildJsonObject {
    putJsonObject("log") {
        put("loglevel", level.wire)
        put("access", "none")
    }
    put("inbounds", JsonArray(loopbackInbounds(socksPort, httpPort, routingEnabled = routing != null)))
    putJsonArray("outbounds") {
        add(JsonObject(outbound + ("tag" to JsonPrimitive("proxy"))))
        if (routing != null) {
            add(directOutbound())
            add(blockOutbound())
        }
    }
    if (routing != null) {
        put("dns", splitDnsConfig(ipv4Only = false, allowLocalhost = true))
        put("routing", routing)
    }
}

// Keep domain resolution on the managed DNS path using sockopt (avoids deprecated freedom.domainStrategy).
internal fun directOutbound(ipv4Only: Boolean = false): JsonObject = buildJsonObject {
    put("tag", "direct")
    put("protocol", "freedom")
    putJsonObject("settings") {}
    putJsonObject("streamSettings") {
        putJsonObject("sockopt") {
            put("domainStrategy", if (ipv4Only) "ForceIPv4" else "ForceIP")
        }
    }
}

internal fun blockOutbound(): JsonObject = buildJsonObject {
    put("tag", "block")
    put("protocol", "blackhole")
}

// TCP DNS can use the proxy outbound even when the node does not support UDP.
internal fun proxiedDnsConfig(ipv4Only: Boolean = false): JsonObject = buildJsonObject {
    putJsonArray("servers") { add("tcp://1.1.1.1") }
    put("queryStrategy", if (ipv4Only) "UseIPv4" else "UseIP")
}

/**
 * Split DNS for route mode:
 * - Non-CN domains use proxied TCP 1.1.1.1 only (`skipFallback: true` prevents leaking them to CN DNS).
 * - Mainland China domains resolve directly via 223.5.5.5 (`geoip:cn` -> direct), with fallback to
 *   proxied 1.1.1.1 if unreachable or if returned IPs do not match `geoip:cn`.
 * - In unprivileged SOCKS5 mode only (`allowLocalhost = true`), `geosite:private` resolves via host
 *   `localhost` with `finalQuery: true` so LAN hostnames never leak to 1.1.1.1 (never enabled in TUN
 *   mode where /etc/resolv.conf points back into TUN virtual DNS).
 */
internal fun splitDnsConfig(
    ipv4Only: Boolean = false,
    allowLocalhost: Boolean = !ipv4Only,
): JsonObject = buildJsonObject {
    putJsonArray("servers") {
        add("tcp://1.1.1.1")
        addJsonObject {
            put("address", "223.5.5.5")
            putJsonArray("domains") {
                add("geosite:cn")
                add("geosite:geolocation-cn")
            }
            putJsonArray("expectedIPs") { add("geoip:cn") }
            put("skipFallback", true)
        }
        if (allowLocalhost) {
            addJsonObject {
                put("address", "localhost")
                putJsonArray("domains") { add("geosite:private") }
                put("skipFallback", true)
                put("finalQuery", true)
            }
        }
    }
    put("queryStrategy", if (ipv4Only) "UseIPv4" else "UseIP")
}
