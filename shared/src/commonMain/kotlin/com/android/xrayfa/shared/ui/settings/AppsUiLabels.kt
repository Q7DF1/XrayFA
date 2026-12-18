package com.android.xrayfa.shared.ui.settings

import com.android.xrayfa.common.routing.PerAppProxyMode

/** Focused UI copy for the per-app proxy picker and search screens (KMP-safe placeholders). */
data class AppsUiLabels(
    val modeAllLabel: String = "Proxy all",
    val modeProxyLabel: String = "Proxy only",
    val modeBypassLabel: String = "Bypass",
    val summaryAll: String = "All apps route through the VPN (except XrayFA).",
    val summaryProxySelectedTemplate: String =
        "Selected for VPN: {count}. All other apps connect directly.",
    val summaryProxyEmpty: String =
        "No apps selected yet. Select at least one app, or leaving this screen switches back to Proxy all.",
    val summaryBypassSelectedTemplate: String =
        "Bypassing VPN: {count}. All other apps route through the VPN.",
    val summaryBypassEmpty: String =
        "No apps bypassed yet. All apps currently route through the VPN (except XrayFA).",
    val allModeHint: String = "Switch to Proxy only or Bypass to choose individual apps.",
    val pendingRestartHint: String = "VPN is active — changes apply on exit, or tap Apply now.",
    val applyNowLabel: String = "Apply now",
    val filterProxiedTemplate: String = "Proxied ({count})",
    val filterBypassedTemplate: String = "Bypassed ({count})",
    val filterSystemAppsLabel: String = "System apps",
    val systemBadgeLabel: String = "System",
    val noSelectedInModeMessage: String = "No apps selected in this mode yet.",
    val searchModeBannerTemplate: String = "{mode} · {count} selected",
    val clearedSnackbarMessage: String = "Selection cleared",
    val undoLabel: String = "Undo",
) {
    fun modeLabel(mode: PerAppProxyMode): String =
        when (mode) {
            PerAppProxyMode.ALL -> modeAllLabel
            PerAppProxyMode.PROXY_SELECTED -> modeProxyLabel
            PerAppProxyMode.BYPASS_SELECTED -> modeBypassLabel
        }

    fun formatRuleSummary(mode: PerAppProxyMode, selectedCount: Int): String =
        when (mode) {
            PerAppProxyMode.ALL -> summaryAll
            PerAppProxyMode.PROXY_SELECTED ->
                if (selectedCount > 0) {
                    summaryProxySelectedTemplate.replace("{count}", selectedCount.toString())
                } else {
                    summaryProxyEmpty
                }
            PerAppProxyMode.BYPASS_SELECTED ->
                if (selectedCount > 0) {
                    summaryBypassSelectedTemplate.replace("{count}", selectedCount.toString())
                } else {
                    summaryBypassEmpty
                }
        }

    fun formatSelectedFilter(mode: PerAppProxyMode, selectedCount: Int): String {
        val template =
            if (mode == PerAppProxyMode.BYPASS_SELECTED) filterBypassedTemplate else filterProxiedTemplate
        return template.replace("{count}", selectedCount.toString())
    }

    fun formatSearchModeBanner(mode: PerAppProxyMode, selectedCount: Int): String =
        searchModeBannerTemplate
            .replace("{mode}", modeLabel(mode))
            .replace("{count}", selectedCount.toString())
}
