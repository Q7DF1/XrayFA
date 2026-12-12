package com.android.xrayfa.shared.subscription

import com.android.xrayfa.model.Subscription
import kotlin.math.roundToLong

private const val KB = 1024L
private const val MB = KB * 1024L
private const val GB = MB * 1024L
private const val TB = GB * 1024L

/** Formats a byte count into a compact human-readable string (e.g. `42.5 GB`). */
fun formatTrafficBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe >= TB -> "${formatOneDecimal(safe, TB)} TB"
        safe >= GB -> "${formatOneDecimal(safe, GB)} GB"
        safe >= MB -> "${formatOneDecimal(safe, MB)} MB"
        safe >= KB -> "${formatOneDecimal(safe, KB)} KB"
        else -> "$safe B"
    }
}

private fun formatOneDecimal(value: Long, unit: Long): String {
    val tenths = ((value.toDouble() / unit.toDouble()) * 10.0).roundToLong()
    val whole = tenths / 10L
    val frac = tenths % 10L
    return if (frac == 0L) "$whole" else "$whole.$frac"
}

/**
 * Formats a Unix epoch timestamp (in seconds, UTC) as `YYYY-MM-DD` using Howard Hinnant's
 * civil-from-days algorithm so it works identically on Android and iOS without platform date APIs.
 */
fun formatEpochDate(epochSeconds: Long): String {
    val days = floorDiv(epochSeconds, 86_400L)
    val z = days + 719_468L
    val era = floorDiv(z, 146_097L)
    val doe = (z - era * 146_097L).toInt() // [0, 146096]
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365 // [0, 399]
    val y = yoe.toLong() + era * 400L
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100) // [0, 365]
    val mp = (5 * doy + 2) / 153 // [0, 11]
    val d = doy - (153 * mp + 2) / 5 + 1 // [1, 31]
    val m = mp + if (mp < 10) 3 else -9 // [1, 12]
    val year = y + if (m <= 2) 1L else 0L
    return "${year.toString().padStart(4, '0')}-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
}

private fun floorDiv(a: Long, b: Long): Long {
    var q = a / b
    if ((a xor b) < 0L && q * b != a) q -= 1L
    return q
}

/** Allows only http/https URLs before forwarding to the system browser. */
fun isSafeHttpUrl(url: String?): Boolean {
    val trimmed = url?.trim().orEmpty()
    if (trimmed.isEmpty()) return false
    return Regex("^https?://[^\\s/?#]+", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
}

data class SubscriptionUsageRingState(
    val progress: Float,
    val isExpired: Boolean,
)

/**
 * Resolves circular usage progress for the active subscription button.
 * Returns null when the subscription has no finite traffic quota.
 */
fun resolveSubscriptionUsageRing(
    subscription: Subscription?,
    nowEpochSeconds: Long,
): SubscriptionUsageRingState? {
    if (subscription == null) return null
    val total = subscription.totalBytes ?: return null
    if (total <= 0L) return null
    val progress = (subscription.usedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val expire = subscription.expireEpochSeconds
    val isExpired = expire != null && expire > 0L && expire < nowEpochSeconds
    return SubscriptionUsageRingState(
        progress = progress,
        isExpired = isExpired,
    )
}
