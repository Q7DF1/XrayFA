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
