package com.android.xrayfa.utils

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Resolves decoded QR text across UTF-8 and legacy GBK/GB18030 byte payloads so Chinese/emoji
 * node remarks do not degrade into '?' or U+FFFD replacement characters when a generator omits
 * the QR ECI header.
 */
internal object QrTextDecoder {
    private val UTF8: Charset = Charsets.UTF_8
    private val GB18030: Charset = Charset.forName("GB18030")

    fun hasQrEci(symbologyIdentifier: String?): Boolean =
        symbologyIdentifier == "]Q2" || symbologyIdentifier == "]Q4" || symbologyIdentifier == "]Q6"

    fun resolveText(
        decodedText: String?,
        rawBytes: ByteArray?,
        hasExplicitEci: Boolean = false,
    ): String? {
        if (rawBytes != null && rawBytes.isNotEmpty()) {
            val needsRecovery = decodedText.isNullOrEmpty() ||
                decodedText.indexOf('\uFFFD') >= 0 ||
                (!hasExplicitEci && containsNonAscii(rawBytes))
            if (needsRecovery) {
                decodeStrict(rawBytes, UTF8)?.let { return it }
                decodeStrict(rawBytes, GB18030)?.let { return it }
            }
        }
        return decodedText?.takeIf { it.isNotEmpty() }
    }

    private fun containsNonAscii(bytes: ByteArray): Boolean {
        for (b in bytes) {
            if ((b.toInt() and 0x80) != 0) return true
        }
        return false
    }

    private fun decodeStrict(bytes: ByteArray, charset: Charset): String? {
        return try {
            charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: Exception) {
            null
        }
    }
}
