package com.android.xrayfa.config

import com.android.xrayfa.model.MultiplexObject
import com.android.xrayfa.model.OutboundObject
import com.android.xrayfa.model.VLESSOutboundConfigurationObject
import com.android.xrayfa.model.VMESSOutboundConfigurationObject
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Local node option; deliberately excluded from share links. */
object NodeMuxConfig {
    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
    }

    /**
     * Decodes both the Xray-core v26.12.22+ [MultiplexObject] format and legacy Room-persisted
     * `MuxObject` payloads (`enabled`/`concurrency`/`xudpConcurrency`), clamping legacy `-1`
     * ("disabled") values to `0`.
     */
    fun decode(value: String): MultiplexObject {
        val obj = Json.parseToJsonElement(value) as? JsonObject
            ?: throw IllegalArgumentException("Invalid Multiplex configuration")
        val parsed = if (obj.containsKey("maxInnerConns") || obj.containsKey("xudpMaxInnerConns")) {
            json.decodeFromJsonElement<MultiplexObject>(obj)
        } else {
            val enabled = obj["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
            require(enabled) { "Mux must be enabled when configured" }
            val tcp = (obj["concurrency"]?.jsonPrimitive?.intOrNull ?: 8).coerceAtLeast(0)
            val udp = (obj["xudpConcurrency"]?.jsonPrimitive?.intOrNull ?: 16).coerceAtLeast(0)
            val udp443 = (obj["xudpProxyUDP443"] as? JsonPrimitive)
                ?.takeIf(JsonPrimitive::isString)?.content?.ifBlank { "reject" } ?: "reject"
            MultiplexObject(maxInnerConns = tcp, xudpMaxInnerConns = udp, xudpProxyUDP443 = udp443)
        }
        return parsed.also(::validate)
    }

    fun encode(value: MultiplexObject): String = json.encodeToString(value.also(::validate))

    fun validate(value: MultiplexObject) {
        require(value.maxInnerConns in 0..128) { "Invalid Mux TCP maxInnerConns" }
        require(value.xudpMaxInnerConns in 0..1024) { "Invalid XUDP maxInnerConns" }
        require(value.xudpProxyUDP443 in setOf("reject", "allow", "skip")) { "Invalid Mux UDP/443 policy" }
        require(value.maxReuseTimes == null || value.maxReuseTimes >= 0) { "Invalid Mux maxReuseTimes" }
        require(value.xudpMaxReuseTimes == null || value.xudpMaxReuseTimes >= 0) { "Invalid XUDP maxReuseTimes" }
    }
}

/** Shared by runtime, delay tests, and the outbound preview. */
@Suppress("UNCHECKED_CAST")
fun <T : com.android.xrayfa.model.AbsOutboundConfigurationObject> withNodeMux(
    outbound: OutboundObject<T>, settings: String?,
): OutboundObject<T> {
    if (settings == null) return outbound
    // Xray-core v26.12.22+ supports native Multiplex only on VLESS and VMess (and not XHTTP).
    if (outbound.protocol !in setOf("vmess", "vless") ||
        outbound.streamSettings?.network in setOf("xhttp", "splithttp")) return outbound
    val configured = NodeMuxConfig.decode(settings)
    return when (val current = outbound.settings) {
        is VLESSOutboundConfigurationObject -> {
            val effective = if (!current.flow.isNullOrEmpty()) configured.copy(maxInnerConns = 0) else configured
            val multiplex = effective.takeIf { it.maxInnerConns > 0 || it.xudpMaxInnerConns > 0 }
            outbound.copy(settings = current.copy(multiplex = multiplex) as T)
        }
        is VMESSOutboundConfigurationObject -> {
            val multiplex = configured.takeIf { it.maxInnerConns > 0 || it.xudpMaxInnerConns > 0 }
            outbound.copy(settings = current.copy(multiplex = multiplex) as T)
        }
        else -> outbound
    }
}
