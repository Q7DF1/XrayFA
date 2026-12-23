package com.android.xrayfa.model.protocol

import com.android.xrayfa.model.ANYTLS_PROTOCOL_PREFIX
import com.android.xrayfa.model.SSR_PROTOCOL_PREFIX
import com.android.xrayfa.model.TUIC_PROTOCOL_PREFIX
import com.android.xrayfa.model.protocol.Protocol.SHADOWSOCKS
import com.android.xrayfa.model.protocol.Protocol.TROJAN
import com.android.xrayfa.model.protocol.Protocol.VLESS
import com.android.xrayfa.model.protocol.Protocol.VMESS
import com.android.xrayfa.model.protocol.Protocol.HYSTERIA2
import com.android.xrayfa.model.protocol.Protocol.HTTP
import com.android.xrayfa.model.protocol.Protocol.SOCKS

/**
 * @param protocolType protocol type == protocolPrefix
 */
enum class Protocol(
    val protocolType: String
) {
    VLESS("vless"),

    VMESS("vmess"),

    SHADOWSOCKS("ss"),

    TROJAN("trojan"),

    HYSTERIA2("hysteria2"),

    SOCKS("socks"),

    HTTP("http");


}
val protocolsPrefix = listOf(
    VLESS.protocolType,
    VMESS.protocolType,
    SHADOWSOCKS.protocolType,
    SSR_PROTOCOL_PREFIX,
    ANYTLS_PROTOCOL_PREFIX,
    TUIC_PROTOCOL_PREFIX,
    TROJAN.protocolType,
    HYSTERIA2.protocolType,
    "hy2",
    SOCKS.protocolType,
    "socks5",
    HTTP.protocolType
)
val protocolPrefixMap = mapOf(
    SHADOWSOCKS.protocolType to SHADOWSOCKS,
    VLESS.protocolType to VLESS,
    VMESS.protocolType to VMESS,
    TROJAN.protocolType to TROJAN,
    HYSTERIA2.protocolType to HYSTERIA2,
    "hy2" to HYSTERIA2,
    SOCKS.protocolType to SOCKS,
    "socks5" to SOCKS,
    HTTP.protocolType to HTTP
)
