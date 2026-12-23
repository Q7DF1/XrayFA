package com.android.xrayfa.parser

import com.android.xrayfa.common.utils.Base64Compat

/**
 *
 * Parse subscription link
 */
class SubscriptionParser {

    fun parseUrl(content: String): List<String> {
        val cleaned = content.trimStart { it.isWhitespace() || it == '\uFEFF' }.trimEnd()
        if (cleaned.isEmpty()) return emptyList()

        val rawLines = splitNonEmptyLines(cleaned)
        if (rawLines.isNotEmpty() && rawLines.all(::isShareUriLine)) {
            return rawLines
        }

        val decoded = Base64Compat.decodeFlexible(cleaned)
            .decodeToString()
            .trimStart { it == '\uFEFF' }
        return splitNonEmptyLines(decoded)
    }

    private fun splitNonEmptyLines(text: String): List<String> =
        text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

    private fun isShareUriLine(line: String): Boolean {
        val schemeEnd = line.indexOf("://")
        if (schemeEnd <= 0) return false
        val first = line[0]
        if (first !in 'a'..'z' && first !in 'A'..'Z') return false
        for (i in 1 until schemeEnd) {
            val ch = line[i]
            val valid = (ch in 'a'..'z') ||
                (ch in 'A'..'Z') ||
                (ch in '0'..'9') ||
                ch == '+' || ch == '-' || ch == '.'
            if (!valid) return false
        }
        val beforeFragment = line.substringBefore('#')
        return schemeEnd + 3 < beforeFragment.length && beforeFragment.none { it.isWhitespace() }
    }
}