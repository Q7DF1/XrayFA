package com.android.xrayfa.model

import kotlinx.serialization.Serializable

data class DnsObject(
    val hosts: Map<String, Any>? = null,
    val servers: List<Any>? = null,
    val clientIp: String? = null,
    val queryStrategy: String? = null,
    val disableCache: Boolean? = null,
    val disableFallback: Boolean? = null,
    val disableFallbackIfMatch: Boolean? = null,
    val useSystemHosts: Boolean? = null,
    val tag: String = "dns_inbound",
)

@Serializable
data class DnsServerObject(
    val tag: String? = null,
    val address: String? = null,
    val port: Int? = null,
    val domains: List<String>? = null,
    val expectedIps: List<String>? = null,
    val unexpectedIps: List<String>? = null,
    val skipFallback: Boolean? = null,
    val clientIp: String? = null,
    val queryStrategy: String? = null,
    val timeoutMs: Int? = null,
    val disableCache: Boolean? = null,
    val finalQuery: Boolean? = null,
)
