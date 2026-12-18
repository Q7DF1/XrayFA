package com.android.xrayfa.common.utils

import com.android.xrayfa.common.config.XrayLogLevel

/** Severity level derived from Android `logcat -v time` or iOS `AppLogStore` log lines. */
enum class LogLineSeverity {
    ERROR,
    WARNING,
    NORMAL,
}

data class DiagnosticLogMetadata(
    val appVersion: String,
    val xrayCoreVersion: String,
    val osName: String,
    val osVersion: String,
    val deviceModel: String,
    val xrayLogLevel: XrayLogLevel,
    val xrayDnsLog: Boolean,
    val capturedAtEpochSeconds: Long,
    val captureSource: String,
)

data class ClipboardLogExport(
    val text: String,
    val truncated: Boolean,
    val includedLineCount: Int,
    val totalLineCount: Int,
)

/**
 * Pure-Kotlin UTC timestamp formatting using Howard Hinnant's civil-from-days integer math so
 * `:common` needs no `kotlinx-datetime` dependency on Android or iOS.
 */
object DiagnosticTimestampFormatter {
    fun formatIsoUtc(epochSeconds: Long): String {
        val parts = toUtcParts(epochSeconds)
        return "${pad4(parts.year)}-${pad2(parts.month)}-${pad2(parts.day)}T" +
            "${pad2(parts.hour)}:${pad2(parts.minute)}:${pad2(parts.second)}Z"
    }

    fun formatCompactUtc(epochSeconds: Long): String {
        val parts = toUtcParts(epochSeconds)
        return "${pad4(parts.year)}${pad2(parts.month)}${pad2(parts.day)}-" +
            "${pad2(parts.hour)}${pad2(parts.minute)}${pad2(parts.second)}"
    }

    private data class UtcParts(
        val year: Int,
        val month: Int,
        val day: Int,
        val hour: Int,
        val minute: Int,
        val second: Int,
    )

    private fun toUtcParts(epochSeconds: Long): UtcParts {
        val safeEpoch = epochSeconds.coerceAtLeast(0L)
        val days = safeEpoch / 86_400L
        val secondsOfDay = (safeEpoch % 86_400L).toInt()
        val hour = secondsOfDay / 3_600
        val minute = (secondsOfDay % 3_600) / 60
        val second = secondsOfDay % 60

        val z = days + 719_468L
        val era = (if (z >= 0) z else z - 146_096L) / 146_097L
        val doe = (z - era * 146_097L)
        val yoe = (doe - doe / 1460L + doe / 36_524L - doe / 146_096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = (doy - (153L * mp + 2L) / 5L + 1L).toInt()
        val m = (mp + if (mp < 10L) 3L else -9L).toInt()
        val year = (y + if (m <= 2) 1L else 0L).toInt()

        return UtcParts(year = year, month = m, day = d, hour = hour, minute = minute, second = second)
    }

    private fun pad2(v: Int): String = v.toString().padStart(2, '0')
    private fun pad4(v: Int): String = v.toString().padStart(4, '0')
}

/**
 * Redacts common credentials, proxy share links, sensitive key-value pairs, non-loopback IPv4/IPv6
 * addresses, Xray endpoints, and UUIDs. Uses KMP-safe RegexOption.IGNORE_CASE without inline `(?i)`.
 */
object LogSanitizer {
    const val MAX_LINE_CHARS: Int = 4096

    private val urlSchemePattern = Regex(
        """\b(vless|vmess|trojan|ss|ssr|hy2|hysteria2|socks5?|https?)://(\[REDACTED(?:-[A-Z0-9]+)?\]|[^\s"'<>)}\]]+)""",
        RegexOption.IGNORE_CASE,
    )

    private val sensitiveKvPattern = Regex(
        """(?<![A-Za-z0-9_-])("?(?:password|passwd|pwd|passphrase|pass|username|user|id|pbk|publicKey|privateKey|shortId|sid|sni|serverName|auth|token|secret|hwid|x-hwid|authorization|cookie|seed|address|host|dest)"?\s*[:=]\s*["']?)(\[REDACTED(?:-[A-Z0-9]+)?\]|[^"'\s,\]{}&;]+)""",
        RegexOption.IGNORE_CASE,
    )

    private val xrayEndpointPattern = Regex(
        """\b(tcp|udp):(\[[^\]]+\]|[A-Za-z0-9._-]+):(\d{1,5})\b""",
        RegexOption.IGNORE_CASE,
    )

    private val uuidPattern = Regex(
        """\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\b""",
        RegexOption.IGNORE_CASE,
    )

    private val ipv4Pattern = Regex(
        """\b(?:(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\.){3}(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\b""",
    )

    // Matches full and RFC 5952 compressed IPv6 addresses (including IPv4-mapped ::ffff:a.b.c.d).
    // Uses word-character boundaries so C++ scope operators like `Foo::Bar()` are never matched.
    private val ipv6Pattern = Regex(
        """(?<![A-Za-z0-9_:])(?:(?:[A-Fa-f0-9]{1,4}:){7}[A-Fa-f0-9]{1,4}|(?:[A-Fa-f0-9]{1,4}:){1,7}:|(?:[A-Fa-f0-9]{1,4}:){1,6}:[A-Fa-f0-9]{1,4}|(?:[A-Fa-f0-9]{1,4}:){1,5}(?::[A-Fa-f0-9]{1,4}){1,2}|(?:[A-Fa-f0-9]{1,4}:){1,4}(?::[A-Fa-f0-9]{1,4}){1,3}|(?:[A-Fa-f0-9]{1,4}:){1,3}(?::[A-Fa-f0-9]{1,4}){1,4}|(?:[A-Fa-f0-9]{1,4}:){1,2}(?::[A-Fa-f0-9]{1,4}){1,5}|[A-Fa-f0-9]{1,4}:(?:(?::[A-Fa-f0-9]{1,4}){1,6})|:(?:(?::[A-Fa-f0-9]{1,4}){1,7}|:)|::ffff:(?:(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\.){3}(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?))(?![A-Za-z0-9_:])""",
        RegexOption.IGNORE_CASE,
    )

    fun sanitize(line: String, maxLineChars: Int = MAX_LINE_CHARS): String {
        var result =
            if (line.length > maxLineChars) {
                line.substring(0, maxLineChars) + "…[truncated]"
            } else {
                line
            }

        // 1. Redact proxy/HTTP URLs while preserving loopback URLs.
        result = urlSchemePattern.replace(result) { match ->
            val scheme = match.groupValues[1]
            val rest = match.groupValues[2]
            if (isLoopbackAuthority(rest)) match.value else "$scheme://[REDACTED]"
        }

        // 2. Redact sensitive key-value pairs using capture-group boundaries (never corrupts key).
        result = sensitiveKvPattern.replace(result) { match ->
            val prefix = match.groupValues[1]
            val value = match.groupValues[2]
            if (isSafeLiteral(value)) match.value else "$prefix[REDACTED]"
        }

        // 3. Redact Xray-core tcp:/udp: endpoints (preserving loopback).
        result = xrayEndpointPattern.replace(result) { match ->
            val proto = match.groupValues[1]
            val host = match.groupValues[2]
            val port = match.groupValues[3]
            if (isLoopbackHost(host)) match.value else "$proto:[REDACTED]:$port"
        }

        // 4. Redact UUIDs.
        result = uuidPattern.replace(result, "[REDACTED-UUID]")

        // 5. Redact non-loopback IPv6 (before IPv4 so ::ffff:a.b.c.d is handled cleanly).
        result = ipv6Pattern.replace(result) { match ->
            if (isLoopbackIpv6(match.value)) match.value else "[REDACTED-IPv6]"
        }

        // 6. Redact non-loopback IPv4.
        result = ipv4Pattern.replace(result) { match ->
            if (match.value == "127.0.0.1" || match.value == "0.0.0.0") match.value else "[REDACTED-IP]"
        }

        return result
    }

    private fun isLoopbackAuthority(rest: String): Boolean {
        val hostPart = rest.substringBefore('/').substringBefore('?')
        return hostPart.startsWith("127.0.0.1") ||
            hostPart.startsWith("localhost", ignoreCase = true) ||
            hostPart.startsWith("[::1]")
    }

    private fun isLoopbackHost(host: String): Boolean {
        val normalized = host.trim('[', ']')
        return normalized == "127.0.0.1" ||
            normalized == "0.0.0.0" ||
            normalized.equals("localhost", ignoreCase = true) ||
            isLoopbackIpv6(normalized)
    }

    private fun isLoopbackIpv6(value: String): Boolean {
        val lower = value.lowercase()
        return lower == "::1" || lower == "::" || lower == "0:0:0:0:0:0:0:1"
    }

    private fun isSafeLiteral(value: String): Boolean {
        if (value.startsWith("[REDACTED") && value.endsWith("]")) return true
        if (isLoopbackHost(value)) return true
        return value.startsWith("com.android.xrayfa") || value.startsWith("android.")
    }
}

object DiagnosticLogFormatter {
    const val DEFAULT_CLIPBOARD_MAX_CHARS: Int = 60_000

    fun buildFileName(epochSeconds: Long): String =
        "xrayfa-log-${DiagnosticTimestampFormatter.formatCompactUtc(epochSeconds)}.txt"

    fun formatHeader(metadata: DiagnosticLogMetadata, lineCount: Int): String = buildString {
        appendLine("=== XrayFA Diagnostic Log ===")
        appendLine("Captured: ${DiagnosticTimestampFormatter.formatIsoUtc(metadata.capturedAtEpochSeconds)}")
        appendLine("Source: ${metadata.captureSource}")
        appendLine("App Version: ${metadata.appVersion}")
        appendLine("Xray Core: ${metadata.xrayCoreVersion}")
        appendLine("Device: ${metadata.deviceModel} (${metadata.osName} ${metadata.osVersion})")
        appendLine("Xray Log Level: ${metadata.xrayLogLevel.wireValue}")
        appendLine("Xray DNS Log: ${metadata.xrayDnsLog}")
        appendLine("Line Count: $lineCount")
        appendLine("Note: IPs, proxy links, and common credentials are redacted automatically. Domain names, DNS queries, and device info may still appear; review before sharing.")
        appendLine("=============================")
        appendLine()
    }

    fun formatExport(metadata: DiagnosticLogMetadata, lines: List<String>): String = buildString {
        append(formatHeader(metadata, lines.size))
        lines.forEachIndexed { index, raw ->
            if (index > 0) append('\n')
            append(LogSanitizer.sanitize(raw))
        }
    }

    /**
     * Produces a clipboard-safe export bounded to [maxChars] UTF-16 code units (<= ~120 KB in
     * Android Binder IPC), preserving the header and the newest tail lines when trimming.
     */
    fun formatClipboardSafe(
        metadata: DiagnosticLogMetadata,
        lines: List<String>,
        maxChars: Int = DEFAULT_CLIPBOARD_MAX_CHARS,
    ): ClipboardLogExport {
        val sanitized = lines.map { LogSanitizer.sanitize(it) }
        val header = formatHeader(metadata, sanitized.size)
        val fullBody = sanitized.joinToString("\n")
        val full = header + fullBody
        if (full.length <= maxChars) {
            return ClipboardLogExport(
                text = full,
                truncated = false,
                includedLineCount = sanitized.size,
                totalLineCount = sanitized.size,
            )
        }

        // Keep as many newest lines as fit after header + omission banner.
        val bannerReserve = 96
        val budget = (maxChars - header.length - bannerReserve).coerceAtLeast(0)
        val kept = ArrayDeque<String>()
        var used = 0
        for (i in sanitized.lastIndex downTo 0) {
            val line = sanitized[i]
            val extra = if (kept.isEmpty()) line.length else line.length + 1
            if (used + extra <= budget) {
                kept.addFirst(line)
                used += extra
            } else {
                break
            }
        }

        if (kept.isEmpty() && sanitized.isNotEmpty() && budget > 0) {
            val clipped = sanitized.last().take(budget)
            kept.addFirst(clipped)
        }

        val omitted = (sanitized.size - kept.size).coerceAtLeast(0)
        val banner =
            if (omitted > 0) {
                "[... $omitted earlier line(s) omitted for clipboard size limit ...]\n"
            } else {
                "[... truncated for clipboard size limit ...]\n"
            }
        val text = (header + banner + kept.joinToString("\n")).take(maxChars)
        return ClipboardLogExport(
            text = text,
            truncated = true,
            includedLineCount = kept.size,
            totalLineCount = sanitized.size,
        )
    }
}

/** Classifies both Android `logcat -v time` (` E/`, ` W/`) and iOS `AppLogStore` (`] E:`, `] W:`). */
fun classifyLogLineSeverity(line: String): LogLineSeverity =
    when {
        line.contains(" E/") ||
            line.contains(" F/") ||
            line.contains(" A/") ||
            line.contains("] E:") ||
            line.contains("] ERROR:", ignoreCase = true) ||
            line.contains("[Error]", ignoreCase = true) -> LogLineSeverity.ERROR
        line.contains(" W/") ||
            line.contains("] W:") ||
            line.contains("] WARN:", ignoreCase = true) ||
            line.contains("[Warning]", ignoreCase = true) -> LogLineSeverity.WARNING
        else -> LogLineSeverity.NORMAL
    }
