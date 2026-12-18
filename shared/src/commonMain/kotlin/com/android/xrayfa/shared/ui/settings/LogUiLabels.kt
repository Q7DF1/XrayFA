package com.android.xrayfa.shared.ui.settings

import com.android.xrayfa.common.config.XrayLogLevel

/** Focused UI copy for the Logs & Diagnostics screen (KMP-safe placeholders). */
data class LogUiLabels(
    val title: String = "Logs & diagnostics",
    val backLabel: String = "Cancel",
    val clearLabel: String = "Clear",
    val sectionCaptureExport: String = "Capture & export",
    val sectionAppLogs: String = "App logs",
    val sectionXraySettings: String = "Xray core logs",
    val sectionFeedback: String = "Feedback",
    val sectionPreview: String = "Log preview",
    val statusIdle: String = "Idle · 0 lines",
    val statusCapturingRecent: String = "Capturing recent logs…",
    val statusRecordingTimedTemplate: String = "Recording · {time} left · {count} lines",
    val statusRecordingContinuousTemplate: String = "Recording · {count} lines",
    val statusCapturedTemplate: String = "Captured · {count} lines",
    val statusInProcessTemplate: String = "In-process logs · {count} lines",
    val durationTitle: String = "Recording duration",
    val durationDescription: String = "Automatically stop live capture after this duration",
    val duration30s: String = "30 sec",
    val duration1m: String = "1 min",
    val duration5m: String = "5 min",
    val durationContinuous: String = "Continuous (max 15m)",
    val actionStartRecording: String = "Start recording",
    val actionStopRecording: String = "Stop recording",
    val actionGrabRecent: String = "Grab recent",
    val exportSaveTitle: String = "Save log file",
    val exportSaveDescription: String = "Save sanitized .txt file to device for desktop review",
    val exportShareTitle: String = "Share log file",
    val exportShareDescription: String = "Send sanitized .txt file to another app or computer",
    val exportCopyTitle: String = "Copy to clipboard",
    val exportCopyDescription: String = "Copy diagnostic header and latest log lines",
    val privacyNote: String =
        "IP addresses, proxy links, and common credentials are redacted automatically. Domain names (including DNS queries) and device info may still appear — review before sharing.",
    val xrayLevelTitle: String = "Log level",
    val xrayLevelDescription: String = "Controls Xray-core output verbosity",
    val xrayLevelNone: String = "None",
    val xrayLevelError: String = "Error",
    val xrayLevelWarning: String = "Warning (default)",
    val xrayLevelInfo: String = "Info",
    val xrayLevelDebug: String = "Debug",
    val xrayDnsTitle: String = "DNS query log",
    val xrayDnsDescription: String = "Log DNS lookups in Xray-core (queried domains will appear in logs)",
    val xrayDnsDisabledDescription: String = "Unavailable while log level is None",
    val xrayRestartNote: String =
        "Changes restart an active VPN automatically. Custom JSON and XDRIVE profiles keep their own log section.",
    val iosExtensionNote: String =
        "On iOS, Xray-core runs inside the Network Extension process; this viewer shows host app logs only.",
    val bugReportTitle: String = "Bug Report",
    val bugReportDescriptionExport: String =
        "Submit a GitHub issue (export a log file above to attach if needed)",
    val bugReportDescriptionCopy: String =
        "Submit a GitHub issue (copy logs above if needed)",
    val previewTitleTemplate: String = "Preview ({count} lines)",
    val previewExpand: String = "Tap to view captured lines",
    val previewCollapse: String = "Tap to hide preview",
    val previewEmpty: String = "No logs captured yet. Tap Grab recent or Start recording.",
    val previewTruncatedNoticeTemplate: String =
        "Showing latest {shown} of {total} lines — export file for the full log.",
    val savedSnackbar: String = "Log file saved",
    val saveFailedSnackbar: String = "Could not save log file",
    val shareFailedSnackbar: String = "Could not share log file",
    val copiedSnackbar: String = "Logs copied to clipboard",
    val copiedTruncatedSnackbarTemplate: String =
        "Copied latest {shown} of {total} lines (clipboard limit)",
    val copyFailedSnackbar: String = "Could not copy logs to clipboard",
    val recentEmptySnackbar: String = "No recent log entries found",
    val captureFailedSnackbar: String = "Could not capture logs",
) {
    fun levelLabel(level: XrayLogLevel): String =
        when (level) {
            XrayLogLevel.NONE -> xrayLevelNone
            XrayLogLevel.ERROR -> xrayLevelError
            XrayLogLevel.WARNING -> xrayLevelWarning
            XrayLogLevel.INFO -> xrayLevelInfo
            XrayLogLevel.DEBUG -> xrayLevelDebug
        }

    fun formatDurationOption(seconds: Long): String =
        when (seconds) {
            30L -> duration30s
            60L -> duration1m
            300L -> duration5m
            else -> durationContinuous
        }

    fun formatRecordingTimed(remainingSeconds: Long, count: Int): String {
        val mins = (remainingSeconds / 60L).toString().padStart(2, '0')
        val secs = (remainingSeconds % 60L).toString().padStart(2, '0')
        return statusRecordingTimedTemplate
            .replace("{time}", "$mins:$secs")
            .replace("{count}", count.toString())
    }

    fun formatRecordingContinuous(count: Int): String =
        statusRecordingContinuousTemplate.replace("{count}", count.toString())

    fun formatCaptured(count: Int): String =
        statusCapturedTemplate.replace("{count}", count.toString())

    fun formatInProcess(count: Int): String =
        statusInProcessTemplate.replace("{count}", count.toString())

    fun formatPreviewTitle(count: Int): String =
        previewTitleTemplate.replace("{count}", count.toString())

    fun formatPreviewTruncatedNotice(shown: Int, total: Int): String =
        previewTruncatedNoticeTemplate
            .replace("{shown}", shown.toString())
            .replace("{total}", total.toString())

    fun formatCopiedTruncated(shown: Int, total: Int): String =
        copiedTruncatedSnackbarTemplate
            .replace("{shown}", shown.toString())
            .replace("{total}", total.toString())
}
