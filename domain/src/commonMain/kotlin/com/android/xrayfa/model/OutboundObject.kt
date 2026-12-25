package com.android.xrayfa.model

import com.android.xrayfa.model.stream.StreamSettingsObject
import kotlinx.serialization.Serializable

data class OutboundObject<T : AbsOutboundConfigurationObject>(
    val sendThrough: String = "0.0.0.0",
    val protocol: String? = null,
    var settings: T? = null,
    var tag: String,
    val streamSettings: StreamSettingsObject? = null,
    var proxySettings: ProxySettingsObject? = null,
)

abstract class AbsOutboundConfigurationObject

@Serializable
class NoneOutboundConfigurationObject : AbsOutboundConfigurationObject()

@Serializable
data class VLESSOutboundConfigurationObject(
    val address: String,
    val port: Int,
    val id: String,
    val encryption: String = "none",
    val flow: String? = null,
    val level: Int? = null,
    val email: String? = null,
    val multiplex: MultiplexObject? = null,
) : AbsOutboundConfigurationObject()

@Serializable
data class VMESSOutboundConfigurationObject(
    val address: String,
    val port: Int,
    val id: String,
    val security: String = "auto",
    val level: Int? = null,
    val email: String? = null,
    val experiments: String? = null,
    val multiplex: MultiplexObject? = null,
) : AbsOutboundConfigurationObject()

@Serializable
data class TrojanOutboundConfigurationObject(
    val address: String?,
    val port: Int?,
    val password: String?,
    val email: String? = null,
    val level: Int? = null,
) : AbsOutboundConfigurationObject()

@Serializable
data class ShadowSocksOutboundConfigurationObject(
    val address: String,
    val port: Int,
    val method: String,
    val password: String,
    val email: String? = null,
    val level: Int? = null,
) : AbsOutboundConfigurationObject()

@Serializable
data class WireGuardOutboundConfigurationObject(
    val secretKey: String,
    val address: List<String>,
    val peers: List<WireGuardOutboundPeer>,
    val mtu: Int = 1420,
    val reserved: List<Int>? = null,
    val workers: Int? = null,
    val domainStrategy: String? = "ForceIP",
) : AbsOutboundConfigurationObject() {

    @Serializable
    data class WireGuardOutboundPeer(
        val publicKey: String,
        val endpoint: String,
        val allowedIPs: List<String>? = null,
        val keepAlive: Int? = null,
    )
}

@Serializable
data class Hysteria2OutboundConfigurationObject(
    val version: Int = 2,
    val address: String,
    val port: Int,
) : AbsOutboundConfigurationObject()

@Serializable
data class SocksOutboundConfigurationObject(
    val address: String,
    val port: Int,
    val user: String? = null,
    val pass: String? = null,
    val level: Int? = null,
    val email: String? = null,
) : AbsOutboundConfigurationObject()

@Serializable
data class HttpOutboundConfigurationObject(
    val address: String,
    val port: Int,
    val user: String? = null,
    val pass: String? = null,
    val level: Int? = null,
    val email: String? = null,
    val headers: Map<String, String>? = null,
) : AbsOutboundConfigurationObject()

@Serializable
data class ProxySettingsObject(
    var tag: String? = null,
)

@Serializable
data class MultiplexObject(
    val maxInnerConns: Int = 8,
    val xudpMaxInnerConns: Int = 16,
    val xudpProxyUDP443: String = "reject",
    val maxReuseTimes: Int? = null,
    val xudpMaxReuseTimes: Int? = null,
)

/** Local persisted node Mux preference DTO (Room schema compatibility). */
@Serializable
data class MuxObject(
    val enabled: Boolean = true,
    val concurrency: Int = 8,
    val xudpConcurrency: Int = 16,
    val xudpProxyUDP443: String = "reject",
)
