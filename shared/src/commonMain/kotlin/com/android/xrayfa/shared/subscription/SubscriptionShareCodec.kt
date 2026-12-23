package com.android.xrayfa.shared.subscription

import com.android.xrayfa.model.protocol.protocolsPrefix

sealed interface SubscriptionShareParseResult {
    data class Parsed(
        val url: String,
        val mark: String,
    ) : SubscriptionShareParseResult

    data object MismatchedNodeLink : SubscriptionShareParseResult

    data object Invalid : SubscriptionShareParseResult
}

/**
 * Pure-Kotlin codec for subscription share links (`cleanUrl#<RFC3986-unreserved-encoded-mark>`).
 * Compatible with v2rayNG's `URI.fragment` parsing (spaces encoded as `%20`, literal `+` preserved).
 */
object SubscriptionShareCodec {
    private val HEX_DIGITS = "0123456789ABCDEF".toCharArray()

    fun stripFragment(url: String): String = url.trim().substringBefore('#').trim()

    fun format(
        url: String,
        mark: String,
    ): String {
        val cleanUrl = stripFragment(url)
        val cleanMark = mark.trim()
        if (cleanMark.isEmpty()) return cleanUrl
        return "$cleanUrl#${percentEncodeFragment(cleanMark)}"
    }

    fun parse(raw: String): SubscriptionShareParseResult {
        val trimmed = raw.trimStart { it.isWhitespace() || it == '\uFEFF' }.trimEnd()
        if (trimmed.isEmpty()) return SubscriptionShareParseResult.Invalid

        val schemeSep = trimmed.indexOf("://")
        if (schemeSep > 0) {
            val scheme = trimmed.substring(0, schemeSep).lowercase()
            if (scheme != "http" && scheme != "https" && scheme in protocolsPrefix) {
                return SubscriptionShareParseResult.MismatchedNodeLink
            }
        }

        val hashIndex = trimmed.indexOf('#')
        val rawBase = if (hashIndex >= 0) trimmed.substring(0, hashIndex).trim() else trimmed
        val rawFragment = if (hashIndex >= 0) trimmed.substring(hashIndex + 1) else null

        if (!validateSubscriptionUrl(rawBase)) {
            return SubscriptionShareParseResult.Invalid
        }

        val decodedMark = rawFragment
            ?.let(::percentDecodeFragmentLenient)
            ?.let(::sanitizeMarkControlChars)
            ?.trim()
            .orEmpty()
        return SubscriptionShareParseResult.Parsed(
            url = rawBase,
            mark = decodedMark,
        )
    }

    private fun percentEncodeFragment(value: String): String {
        val bytes = value.encodeToByteArray()
        val out = StringBuilder(bytes.size * 2)
        for (byte in bytes) {
            val unsigned = byte.toInt() and 0xFF
            if (isUnreservedRfc3986(unsigned)) {
                out.append(unsigned.toChar())
            } else {
                out.append('%')
                out.append(HEX_DIGITS[unsigned ushr 4])
                out.append(HEX_DIGITS[unsigned and 0x0F])
            }
        }
        return out.toString()
    }

    private fun isUnreservedRfc3986(ch: Int): Boolean =
        (ch in 'A'.code..'Z'.code) ||
            (ch in 'a'.code..'z'.code) ||
            (ch in '0'.code..'9'.code) ||
            ch == '-'.code ||
            ch == '.'.code ||
            ch == '_'.code ||
            ch == '~'.code

    /**
     * Decodes valid `%XX` UTF-8 byte runs without turning `+` into space.
     * Malformed `%` escapes are preserved verbatim instead of throwing.
     */
    private fun percentDecodeFragmentLenient(raw: String): String {
        if ('%' !in raw) return raw
        val out = StringBuilder(raw.length)
        val byteBuffer = mutableListOf<Byte>()

        fun flushBytes() {
            if (byteBuffer.isNotEmpty()) {
                out.append(byteBuffer.toByteArray().decodeToString())
                byteBuffer.clear()
            }
        }

        var i = 0
        while (i < raw.length) {
            if (raw[i] == '%' && i + 2 < raw.length) {
                val hi = hexDigit(raw[i + 1])
                val lo = hexDigit(raw[i + 2])
                if (hi >= 0 && lo >= 0) {
                    byteBuffer.add(((hi shl 4) or lo).toByte())
                    i += 3
                    continue
                }
            }
            flushBytes()
            out.append(raw[i])
            i++
        }
        flushBytes()
        return out.toString()
    }

    private fun sanitizeMarkControlChars(value: String): String {
        if (value.none { it.code <= 0x1F || it.code == 0x7F }) return value
        val out = StringBuilder(value.length)
        for (ch in value) {
            when {
                ch == '\r' || ch == '\n' || ch == '\t' -> out.append(' ')
                ch.code <= 0x1F || ch.code == 0x7F -> Unit
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private fun hexDigit(c: Char): Int =
        when (c) {
            in '0'..'9' -> c.code - '0'.code
            in 'A'..'F' -> c.code - 'A'.code + 10
            in 'a'..'f' -> c.code - 'a'.code + 10
            else -> -1
        }
}
