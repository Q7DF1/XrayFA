package com.android.xrayfa.model

/**
 * Persisted VPN node — platform-neutral domain model.
 * Room [com.android.xrayfa.database.entity.NodeEntity] maps at the app data boundary.
 */
data class Node(
    val id: Int = 0,
    val protocolPrefix: String,
    val address: String,
    val port: Int,
    val selected: Boolean = false,
    val isPreNode: Boolean = false,
    val isNextNode: Boolean = false,
    val remark: String? = null,
    val subscriptionId: Int,
    val favorite: Boolean = false,
    val jsonData: String? = null,
    val url: String,
    val countryISO: String = "",
    val muxSettings: String? = null,
    // null uses the default (subscription for ordinary nodes); -1 disables it; positive IDs select a hop.
    val preNodeId: Int? = null,
)

const val SSR_PROTOCOL_PREFIX = "ssr"
const val ANYTLS_PROTOCOL_PREFIX = "anytls"
const val TUIC_PROTOCOL_PREFIX = "tuic"

val UNSUPPORTED_PROTOCOL_PREFIXES: Set<String> = setOf(
    SSR_PROTOCOL_PREFIX,
    ANYTLS_PROTOCOL_PREFIX,
    TUIC_PROTOCOL_PREFIX,
)

/** Protocols parsed only to preserve display metadata (e.g. subscription info or unsupported nodes) and not runnable by Xray-core. */
val Node.isUnsupportedProtocol: Boolean
    get() = protocolPrefix.lowercase() in UNSUPPORTED_PROTOCOL_PREFIXES
