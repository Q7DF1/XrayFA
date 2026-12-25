package com.android.xrayfa.config

import com.android.xrayfa.model.AbsOutboundConfigurationObject
import com.android.xrayfa.model.MultiplexObject
import com.android.xrayfa.model.MuxObject
import com.android.xrayfa.model.OutboundObject
import com.android.xrayfa.model.VLESSOutboundConfigurationObject
import com.android.xrayfa.model.VMESSOutboundConfigurationObject
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Local node option; deliberately excluded from share links. */
object NodeMuxConfig {
    private val json = Json { encodeDefaults = true }

    fun decode(value: String): MuxObject = json.decodeFromString<MuxObject>(value).also(::validate)
    fun encode(value: MuxObject): String = json.encodeToString(value.also(::validate))

    fun validate(value: MuxObject) {
        require(value.enabled) { "Mux must be enabled when configured" }
        require(value.concurrency in -1..128) { "Invalid Mux TCP concurrency" }
        require(value.xudpConcurrency in -1..1024) { "Invalid XUDP concurrency" }
        require(value.xudpProxyUDP443 in setOf("reject", "allow", "skip")) { "Invalid Mux UDP/443 policy" }
    }

    /** Maps persisted Mux preferences (including legacy -1 disable values) to Xray native multiplex. */
    fun toMultiplex(value: MuxObject, disableTcp: Boolean = false): MultiplexObject? {
        val tcp = if (disableTcp) 0 else value.concurrency.coerceAtLeast(0)
        val udp = value.xudpConcurrency.coerceAtLeast(0)
        if (tcp == 0 && udp == 0) return null
        return MultiplexObject(
            maxInnerConns = tcp,
            xudpMaxInnerConns = udp,
            xudpProxyUDP443 = value.xudpProxyUDP443,
        )
    }
}

/** Shared by runtime, delay tests, and the outbound preview. */
@Suppress("UNCHECKED_CAST")
fun <T : AbsOutboundConfigurationObject> withNodeMux(
    outbound: OutboundObject<T>, settings: String?,
): OutboundObject<T> {
    if (settings == null) return outbound
    // Subscription updates can change the transport while retaining a local override.
    // Xray-core v26.12.22 native multiplex applies only to VLESS and VMess (not XHTTP).
    if (outbound.streamSettings?.network in setOf("xhttp", "splithttp")) return outbound
    val configured = NodeMuxConfig.decode(settings)
    return when (val current = outbound.settings) {
        is VLESSOutboundConfigurationObject -> {
            val vision = !current.flow.isNullOrEmpty()
            val multiplex = NodeMuxConfig.toMultiplex(configured, disableTcp = vision)
            outbound.copy(settings = current.copy(multiplex = multiplex) as T)
        }
        is VMESSOutboundConfigurationObject -> {
            val multiplex = NodeMuxConfig.toMultiplex(configured)
            outbound.copy(settings = current.copy(multiplex = multiplex) as T)
        }
        else -> outbound
    }
}
