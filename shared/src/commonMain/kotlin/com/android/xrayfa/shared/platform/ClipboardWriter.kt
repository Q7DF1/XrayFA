package com.android.xrayfa.shared.platform

/** Cross-platform clipboard write for sharing subscription URLs, node links, and logs. */
interface ClipboardWriter {
    fun writeText(
        text: String,
        sensitive: Boolean = false,
    )
}
