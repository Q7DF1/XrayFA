@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import com.android.xrayfa.cli.host.xf_asset_file_ok
import com.android.xrayfa.common.json.AppJson
import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.defaultRoutes
import com.android.xrayfa.config.AppRoutingBuilder
import com.android.xrayfa.model.RoutingObject
import kotlinx.cinterop.toKString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import platform.posix.getenv
import platform.posix.geteuid

internal enum class CliRouting {
    ROUTE,
    GLOBAL;

    companion object {
        fun parse(value: String?): CliRouting = when (value) {
            null, "route" -> ROUTE
            "global" -> GLOBAL
            else -> fail(ExitCode.USAGE, "--routing must be route or global")
        }
    }
}

internal fun CliRouting.generatedRouting(): JsonObject? {
    if (this == CliRouting.GLOBAL) return null
    val config = AppRoutingBuilder.buildRoutingObject(
        routingMode = RoutingMode.ROUTE.code,
        routingRules = defaultRoutes,
        domainStrategy = DomainStrategy.IP_IF_NON_MATCH.code,
        includeInternalRules = false,
    )
    return composeCliRouting(AppJson.encodeToJsonElement(RoutingObject.serializer(), config).jsonObject)
}

internal fun missingRoutingAssetsInDir(directory: String): List<String> =
    listOf("geoip.dat", "geosite.dat").filter { asset ->
        xf_asset_file_ok(directory, asset) == 0
    }

internal fun validateExplicitAssets(explicitAssets: String?): String? {
    if (explicitAssets == null) return null
    if (
        explicitAssets.isBlank() ||
            !explicitAssets.startsWith('/') ||
            explicitAssets.any { it.code < 32 || it.code == 127 }
    ) {
        fail(ExitCode.USAGE, "--assets must be an absolute directory path")
    }
    return explicitAssets.trimEnd('/').ifEmpty { "/" }
}

internal fun missingRoutingAssets(corePath: String): List<String> =
    missingRoutingAssetsInDir(corePath.substringBeforeLast('/').ifEmpty { "/" })

internal fun resolveAssetDirectory(
    corePath: String,
    explicitAssets: String? = null,
    coreOption: String? = null,
    privileged: Boolean = false,
): String {
    validateExplicitAssets(explicitAssets)?.let { return it }
    val adjacent = corePath.substringBeforeLast('/').ifEmpty { "/" }
    if (missingRoutingAssetsInDir(adjacent).isEmpty()) return adjacent
    val isolated = getenv("XRAYFA_HOME")?.toKString()?.isNotBlank() == true
    if (coreOption == null && !isolated) {
        if (!privileged && geteuid() != 0u) {
            val envDir = getenv("XRAY_LOCATION_ASSET")?.toKString()?.trim()?.takeIf {
                it.startsWith('/') && it.none { c -> c.code < 32 || c.code == 127 }
            }?.trimEnd('/')?.ifEmpty { "/" }
            if (envDir != null && missingRoutingAssetsInDir(envDir).isEmpty()) {
                return envDir
            }
        }
        for (systemDir in listOf("/usr/local/share/xray", "/usr/share/xray", "/usr/share/v2ray")) {
            if (missingRoutingAssetsInDir(systemDir).isEmpty()) {
                return systemDir
            }
        }
    }
    return adjacent
}

internal fun requireRoutingAssetsInDir(directory: String) {
    val missing = missingRoutingAssetsInDir(directory)
    if (missing.isNotEmpty()) {
        fail(
            ExitCode.DEPENDENCY,
            "Routing requires readable ${missing.joinToString()} in $directory. " +
                "Install the rule files, pass --assets DIR, or use --routing global.",
        )
    }
}

internal fun requireRoutingAssets(corePath: String) {
    requireRoutingAssetsInDir(corePath.substringBeforeLast('/').ifEmpty { "/" })
}
