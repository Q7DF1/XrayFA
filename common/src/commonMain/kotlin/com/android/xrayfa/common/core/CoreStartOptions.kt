package com.android.xrayfa.common.core

/**
 * Platform-neutral start parameters for Xray-core.
 * Android [Parcelable] [com.android.xrayfa.core.StartOptions] converts to this at the app boundary.
 */
data class CoreStartOptions(
    val url: String,
    val preUrl: String? = null,
    val nextUrl: String? = null,
    val jsonConfig: String? = null,
    val jsonInboundTag: String? = null,
    val jsonFollowAppRouting: Boolean = false,
    val jsonFollowAppDns: Boolean = true,
    val startupAttemptId: Long? = null,
    val muxSettings: String? = null,
    val preMuxSettings: String? = null,
    val nextMuxSettings: String? = null,
) {
    override fun toString(): String = "CoreStartOptions(json=${jsonConfig != null}, chained=${preUrl != null || nextUrl != null})"
}
