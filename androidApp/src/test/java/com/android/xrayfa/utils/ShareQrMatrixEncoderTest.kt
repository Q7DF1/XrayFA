package com.android.xrayfa.utils

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Test

class ShareQrMatrixEncoderTest {
    @Test
    fun shortAndDenseLinksKeepExactlyFourQuietModulesAndDecode() {
        for (length in listOf(50, 200, 500, 1000, 1800, 2500)) {
            val content = "https://example.com/share?data=" + "a".repeat(length)
            val matrix = ShareQrMatrixEncoder.encode(content)
            val bounds = requireNotNull(matrix.enclosingRectangle)
            // Top-left finder is seven modules wide.
            val left = bounds[0]
            var finderWidth = 0
            while (matrix[left + finderWidth, bounds[1]]) finderWidth++
            val module = finderWidth / 7
            assertEquals(4 * module, left)
            assertEquals(4 * module, bounds[1])
            assertEquals(4 * module, matrix.width - left - bounds[2])
            assertEquals(4 * module, matrix.height - bounds[1] - bounds[3])
            val pixels = IntArray(matrix.width * matrix.height) { index ->
                if (matrix[index % matrix.width, index / matrix.width]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
            val source = RGBLuminanceSource(matrix.width, matrix.height, pixels)
            assertEquals(content, QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text)
        }
    }

    @Test
    fun utf8ChineseAndEmojiRemarksRoundTripWithoutQuestionMarks() {
        val content = "vless://11111111-2222-3333-4444-555555555555@example.invalid:443?security=reality#🇭🇰 香港专线 01"
        val matrix = ShareQrMatrixEncoder.encode(content)
        val pixels = IntArray(matrix.width * matrix.height) { index ->
            if (matrix[index % matrix.width, index / matrix.width]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        val source = RGBLuminanceSource(matrix.width, matrix.height, pixels)
        val decoded = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
        assertEquals(content, decoded)
    }

    @Test
    fun mediumLongLinksStayCompactInsteadOfJumpingToVersion40() {
        val content = "vless://11111111-2222-3333-4444-555555555555@example.invalid:443?data=" +
            "a".repeat(930)
        val matrix = ShareQrMatrixEncoder.encode(content)
        val bounds = requireNotNull(matrix.enclosingRectangle)
        val left = bounds[0]
        var finderWidth = 0
        while (matrix[left + finderWidth, bounds[1]]) finderWidth++
        val modulePx = finderWidth / 7
        val qrModules = bounds[2] / modulePx
        // ~1000 bytes at ECC LOW needs Version 22 (105 modules), nowhere near Version 40 (177).
        org.junit.Assert.assertTrue(
            "Expected compact Version ~22 QR (<= 117 modules), got $qrModules",
            qrModules <= 117,
        )
    }
}
