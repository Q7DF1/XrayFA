package com.android.xrayfa.cli

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal fun runtimeConfig(
    outbound: JsonObject,
    level: LogLevel,
    policy: TunPolicy = TunPolicy.CURRENT,
    routing: JsonObject? = null,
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
                    if (routing != null) putJsonObject("sniffing") {
                        put("enabled", true)
                        put("routeOnly", true)
                        putJsonArray("destOverride") {
                            add("http")
                            add("tls")
                            add("quic")
                        }
                    }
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
        putJsonObject("dns") {
            putJsonArray("servers") { add("1.1.1.1") }
            put("queryStrategy", "UseIPv4")
        }
        putJsonObject("routing") {
            put("domainStrategy", routing?.getValue("domainStrategy") ?: JsonPrimitive("AsIs"))
            putJsonArray("rules") {
                add(
                    buildJsonObject {
                        put("type", "field")
                        putJsonArray("inboundTag") { add("tun") }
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
                if (udpUnsupported)
                    add(
                        buildJsonObject {
                            put("type", "field")
                            put("network", "udp")
                            put("outboundTag", "block")
                        }
                    )
                if (routing == null) {
                    add(
                        buildJsonObject {
                            put("type", "field")
                            putJsonArray("inboundTag") { add("tun") }
                            put("outboundTag", "proxy")
                        }
                    )
                } else {
                    routing.getValue("rules").jsonArray.forEach { add(it) }
                }
            }
        }
    }
}
