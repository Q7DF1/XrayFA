package com.android.xrayfa.helper

import java.util.Locale

internal fun formatNotificationBytes(bytes: Double): String {
    val (value, unit) = notificationTrafficUnit(bytes)
    return String.format(Locale.getDefault(), "%.1f %s", value, unit)
}

/** Keep critical text short enough for the status bar chip (less than seven characters). */
internal fun formatNotificationChip(bytesPerSecond: Double): String {
    val units = arrayOf("B", "K", "M", "G", "T")
    var value = if (bytesPerSecond.isFinite()) bytesPerSecond.coerceAtLeast(0.0) else 0.0
    var index = 0
    // Round-up boundaries must not produce a four-digit chip label.
    while (value >= 999.5 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    return String.format(Locale.getDefault(), "%.0f%s/s", value.coerceAtMost(999.0), units[index])
}

private fun notificationTrafficUnit(bytes: Double): Pair<Double, String> {
    var value = if (bytes.isFinite()) bytes.coerceAtLeast(0.0) else 0.0
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    return value to units[index]
}
