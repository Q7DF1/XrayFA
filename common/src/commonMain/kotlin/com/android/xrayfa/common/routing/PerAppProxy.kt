package com.android.xrayfa.common.routing

/** Explicit per-app VPN routing mode. */
enum class PerAppProxyMode(val code: Int) {
    /** Route all apps through VPN (except the VPN host app itself). */
    ALL(0),

    /** Route only selected apps through VPN; all other apps connect directly. */
    PROXY_SELECTED(1),

    /** Bypass VPN for selected apps; all other apps route through VPN. */
    BYPASS_SELECTED(2),
    ;

    companion object {
        fun fromCode(code: Int): PerAppProxyMode =
            entries.firstOrNull { it.code == code } ?: ALL
    }
}

/**
 * Persisted per-app proxy configuration with independent package sets per mode.
 *
 * Switching between [PerAppProxyMode.PROXY_SELECTED] and [PerAppProxyMode.BYPASS_SELECTED]
 * preserves both selections without overwriting either list.
 */
data class PerAppProxyConfig(
    val mode: PerAppProxyMode = PerAppProxyMode.ALL,
    val proxyPackages: Set<String> = emptySet(),
    val bypassPackages: Set<String> = emptySet(),
) {
    fun packagesFor(mode: PerAppProxyMode = this.mode): Set<String> =
        when (mode) {
            PerAppProxyMode.ALL -> emptySet()
            PerAppProxyMode.PROXY_SELECTED -> proxyPackages
            PerAppProxyMode.BYPASS_SELECTED -> bypassPackages
        }
}

/**
 * Resolved Android `VpnService.Builder` application routing instructions.
 *
 * Android forbids mixing `addAllowedApplication` and `addDisallowedApplication` on the same
 * builder; this sealed type encodes the mutually exclusive contract directly.
 */
sealed interface VpnAppRoutingPlan {
    /** Call `addAllowedApplication` for each package. Never empty and never contains self. */
    data class AllowOnly(val packages: Set<String>) : VpnAppRoutingPlan

    /** Call `addDisallowedApplication` for each package. Always contains self. */
    data class Disallow(val packages: Set<String>) : VpnAppRoutingPlan
}

/**
 * Backward-compatible mode resolution:
 * - If [savedModeCode] is present, honor the explicit user choice.
 * - If [savedModeCode] is absent (upgrading from legacy single allow-list), preserve prior
 *   behavior: non-empty legacy list -> [PerAppProxyMode.PROXY_SELECTED], empty -> [PerAppProxyMode.ALL].
 */
fun resolvePerAppProxyMode(
    savedModeCode: Int?,
    legacyAllowedPackages: Collection<String>,
): PerAppProxyMode =
    when {
        savedModeCode != null -> PerAppProxyMode.fromCode(savedModeCode)
        legacyAllowedPackages.any { it.isNotBlank() } -> PerAppProxyMode.PROXY_SELECTED
        else -> PerAppProxyMode.ALL
    }

/**
 * Resolves [config] into a loopback-safe [VpnAppRoutingPlan] for [selfPackageName].
 *
 * [selfPackageName] is never allowed in [VpnAppRoutingPlan.AllowOnly] and is always included in
 * [VpnAppRoutingPlan.Disallow]. When [PerAppProxyMode.PROXY_SELECTED] has no valid packages,
 * this safely falls back to `Disallow(setOf(self))` because Android `VpnService` cannot build an
 * empty allow-list without routing all apps (including self) into TUN.
 */
fun resolveVpnAppRoutingPlan(
    config: PerAppProxyConfig,
    selfPackageName: String,
): VpnAppRoutingPlan {
    val self = selfPackageName.trim()
    require(self.isNotEmpty()) { "selfPackageName must not be blank" }
    return when (config.mode) {
        PerAppProxyMode.ALL -> VpnAppRoutingPlan.Disallow(setOf(self))
        PerAppProxyMode.BYPASS_SELECTED -> {
            val disallowed = buildSet {
                add(self)
                config.bypassPackages.forEach { pkg ->
                    val trimmed = pkg.trim()
                    if (trimmed.isNotEmpty()) add(trimmed)
                }
            }
            VpnAppRoutingPlan.Disallow(disallowed)
        }
        PerAppProxyMode.PROXY_SELECTED -> {
            val allowed = config.proxyPackages
                .asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != self }
                .toSet()
            if (allowed.isEmpty()) {
                VpnAppRoutingPlan.Disallow(setOf(self))
            } else {
                VpnAppRoutingPlan.AllowOnly(allowed)
            }
        }
    }
}
