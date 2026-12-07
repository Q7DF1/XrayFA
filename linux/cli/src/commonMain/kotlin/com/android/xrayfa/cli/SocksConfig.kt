package com.android.xrayfa.cli

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal const val SOCKS_PORT = 10808

/** Loopback-only explicit proxy; never changes host routing or DNS. */
internal fun socksConfig(
    outbound: JsonObject,
    level: LogLevel,
    routing: JsonObject? = null,
): JsonObject = buildJsonObject {
    putJsonObject("log") {
        put("loglevel", level.wire)
        put("access", "none")
    }
    putJsonArray("inbounds") {
        add(buildJsonObject {
            put("tag", "socks")
            put("listen", "127.0.0.1")
            put("port", SOCKS_PORT)
            put("protocol", "socks")
            putJsonObject("settings") {
                put("auth", "noauth")
                put("udp", true)
            }
        })
    }
    putJsonArray("outbounds") {
        add(JsonObject(outbound + ("tag" to JsonPrimitive("proxy"))))
        if (routing != null) {
            add(directOutbound())
            add(blockOutbound())
        }
    }
    if (routing != null) {
        put("dns", proxiedDnsConfig())
        put("routing", routing)
    }
}

// Keep domain resolution on the managed DNS path for direct connections.
internal fun directOutbound(ipv4Only: Boolean = false): JsonObject = buildJsonObject {
    put("tag", "direct")
    put("protocol", "freedom")
    putJsonObject("settings") { put("domainStrategy", if (ipv4Only) "ForceIPv4" else "ForceIP") }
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
