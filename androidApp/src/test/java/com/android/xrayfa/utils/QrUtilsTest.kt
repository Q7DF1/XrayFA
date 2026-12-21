package com.android.xrayfa.utils

import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrUtilsTest {

    @Test
    fun computeSampleSizePreservesWidthOnTallScreenshots() {
        assertEquals(2, BarcodeUtils.computeSampleSize(1080, 10000))
        assertEquals(2, BarcodeUtils.computeSampleSize(4000, 3000))
        assertEquals(4, BarcodeUtils.computeSampleSize(8000, 6000))
        assertEquals(1, BarcodeUtils.computeSampleSize(1080, 2400))
    }

    @Test
    fun textDecoderRecoversMissingEciUtf8AndGbkChineseRemarks() {
        val expected = "vless://11111111-2222-3333-4444-555555555555@example.invalid:443#香港高速节点"
        val utf8Bytes = expected.toByteArray(Charsets.UTF_8)
        val gbkBytes = expected.toByteArray(Charset.forName("GB18030"))

        val latin1Mojibake = String(utf8Bytes, Charsets.ISO_8859_1)
        assertEquals(
            expected,
            QrTextDecoder.resolveText(latin1Mojibake, utf8Bytes, hasExplicitEci = false),
        )

        val brokenUtf8 = String(gbkBytes, Charsets.UTF_8)
        assertEquals(
            expected,
            QrTextDecoder.resolveText(brokenUtf8, gbkBytes, hasExplicitEci = false),
        )

        val japanese = "vless://id@example.invalid:443#日本語"
        assertEquals(
            japanese,
            QrTextDecoder.resolveText(
                japanese,
                japanese.toByteArray(Charset.forName("Shift_JIS")),
                hasExplicitEci = true,
            ),
        )
    }

    @Test
    fun hasQrEciMatchesIso18004SymbologyIdentifiers() {
        assertFalse(QrTextDecoder.hasQrEci("]Q1"))
        assertTrue(QrTextDecoder.hasQrEci("]Q2"))
        assertTrue(QrTextDecoder.hasQrEci("]Q4"))
        assertTrue(QrTextDecoder.hasQrEci("]Q6"))
        assertFalse(QrTextDecoder.hasQrEci(null))
    }
}
