@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import com.android.xrayfa.common.json.AppJson
import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.model.RoutingObject
import com.android.xrayfa.parser.buildRoutingConfig
import com.android.xrayfa.parser.configuredRoutingRules
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import platform.posix.R_OK
import platform.posix.S_IFMT
import platform.posix.S_IFREG
import platform.posix.access
import platform.posix.stat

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
    val rules = configuredRoutingRules().filter { it.outboundTag in setOf("proxy", "direct", "block") }
    val config = buildRoutingConfig(DomainStrategy.IP_IF_NON_MATCH.code, rules)
    return AppJson.encodeToJsonElement(RoutingObject.serializer(), config).jsonObject
}

internal fun missingRoutingAssets(corePath: String): List<String> = memScoped {
    val directory = corePath.substringBeforeLast('/')
    val info = alloc<stat>()
    listOf("geoip.dat", "geosite.dat").filter { asset ->
        val path = "$directory/$asset"
        stat(path, info.ptr) != 0 ||
            (info.st_mode.toInt() and S_IFMT) != S_IFREG ||
            info.st_size <= 0 ||
            access(path, R_OK) != 0
    }
}

internal fun requireRoutingAssets(corePath: String) {
    val directory = corePath.substringBeforeLast('/')
    val missing = missingRoutingAssets(corePath)
    if (missing.isNotEmpty()) fail(
        ExitCode.DEPENDENCY,
        "Routing requires readable ${missing.joinToString()} beside the core in $directory. " +
            "Install the rule files or use --routing global.",
    )
}
