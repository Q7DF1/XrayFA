package com.android.xrayfa.core

/**
 * Drops high-frequency Android/OEM UI-rendering and input-plumbing chatter at Verbose/Debug/Info
 * levels so the 3,000-line diagnostic buffer stays focused on Xray-core, VPN, networking, and app
 * logs.
 *
 * Safety guarantees:
 * - Warning (`W`), Error (`E`), Fatal (`F`), and Assert (`A`) lines are NEVER dropped regardless of
 *   tag, so crashes, ANRs, and framework exceptions are always preserved.
 * - Non-header continuation lines (e.g. stack traces, `--------- beginning of ...`) are NEVER
 *   dropped.
 * - Unknown tags (including Xray-core `GoLog`, `Xray*`, `Tun2Socks*`, OkHttp, Ktor, Room, etc.)
 *   are kept by default (denylist, not allowlist).
 */
object AndroidLogNoiseFilter {

    private val logcatTimeHeaderPattern = Regex(
        """^\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3}\s+([VDIWEFA])/(.+?)\(\s*\d+\):""",
    )

    private val noisyInfoDebugTags = setOf(
        // View / frame-rate / rendering / GPU / surface plumbing
        "View",
        "ViewRootImpl",
        "Choreographer",
        "BLASTBufferQueue",
        "BLASTBufferQueue_Java",
        "BufferQueueProducer",
        "BufferQueueConsumer",
        "SurfaceComposerClient",
        "SurfaceView",
        "HWUI",
        "OpenGLRenderer",
        "AdrenoVK-0",
        "AdrenoGLES-0",
        "NativeCustomFrequencyManager",
        "InteractionJankMonitor",
        "DecorView",
        // Input / IME / window / insets plumbing
        "InputTransport",
        "InputMethodManager",
        "InputMethodManagerUtils",
        "ImeFocusController",
        "ImeTracker",
        "InsetsController",
        "InsetsSourceConsumer",
        "WindowManager",
        "WindowOnBackDispatcher",
        "WindowLayoutComponentImpl",
        // Periodic foreground-service notification tick spam
        "NotificationManager",
    )

    private val noisyInfoDebugTagPrefixes = listOf(
        // Dynamic per-window ViewRootImpl tags on Android 14-16 / One UI (e.g. VRI[MainActivity]@33119b5)
        "VRI[",
    )

    fun shouldKeep(rawLine: String): Boolean {
        val match = logcatTimeHeaderPattern.find(rawLine) ?: return true
        val level = match.groupValues[1][0]
        if (level != 'V' && level != 'D' && level != 'I') {
            return true
        }
        val tag = match.groupValues[2].trim()
        if (tag in noisyInfoDebugTags) return false
        return noisyInfoDebugTagPrefixes.none { prefix -> tag.startsWith(prefix) }
    }
}
