package com.android.xrayfa.shared.vpn

import com.android.xrayfa.config.JsonAppRouting
import com.android.xrayfa.config.JsonConfigError
import com.android.xrayfa.config.JsonConfigException
import com.android.xrayfa.config.JsonVpnConfig
import com.android.xrayfa.config.JsonVpnTransport
import com.android.xrayfa.datastore.SettingsState
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.jsonFollowAppDns
import com.android.xrayfa.model.jsonFollowAppRouting
import com.android.xrayfa.model.jsonInboundTag
import com.android.xrayfa.model.requireXDriveReady

expect fun jsonVpnTransport(settings: SettingsState): JsonVpnTransport

internal fun SettingsState.toJsonAppRouting(): JsonAppRouting =
    JsonAppRouting(
        routingMode = routingMode,
        routingRules = routingRules,
        domainStrategy = domainStrategy,
    )

fun prepareJsonVpn(
    source: String,
    settings: SettingsState,
    inboundTag: String?,
    followAppRouting: Boolean = false,
    followAppDns: Boolean = true,
): String =
    JsonVpnConfig.prepare(
        text = source,
        transport = jsonVpnTransport(settings),
        inboundTag = inboundTag,
        followAppRouting = followAppRouting,
        followAppDns = followAppDns,
    )

fun prepareJsonVpn(node: Node, settings: SettingsState, source: String? = node.jsonData): String {
    node.requireXDriveReady()
    return prepareJsonVpn(
        source = source ?: throw JsonConfigException(JsonConfigError.INVALID_CONFIG),
        settings = settings,
        inboundTag = node.jsonInboundTag,
        followAppRouting = node.jsonFollowAppRouting,
        followAppDns = node.jsonFollowAppDns,
    )
}
