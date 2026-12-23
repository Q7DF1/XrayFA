package com.android.xrayfa.shared.platform.qr

import com.android.xrayfa.shared.subscription.SubscriptionShareCodec
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidQrEncoderTest {
    @Test
    fun shortAndDenseLinksKeepExactlyFourQuietModulesAndDecode() {
        for (length in listOf(50, 200, 500, 1000, 1800, 2500)) {
            val content = "https://example.com/share?data=" + "a".repeat(length)
            val raster = requireNotNull(ShareQrMatrixEncoder.encodeOrNull(content))
            assertTrue("Expected compact <= 512px bitmap, got ${raster.width}", raster.width <= 512)
            val bounds = requireNotNull(enclosingDarkBounds(raster))
            // Top-left finder is seven modules wide.
            val left = bounds[0]
            var finderWidth = 0
            while (raster.isDark(left + finderWidth, bounds[1])) finderWidth++
            val module = finderWidth / 7
            assertEquals(4 * module, left)
            assertEquals(4 * module, bounds[1])
            assertEquals(4 * module, raster.width - left - bounds[2])
            assertEquals(4 * module, raster.height - bounds[1] - bounds[3])
            val source = RGBLuminanceSource(raster.width, raster.height, raster.pixels)
            assertEquals(content, QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text)
        }
    }

    @Test
    fun utf8ChineseAndEmojiRemarksRoundTripWithoutQuestionMarks() {
        val content = "vless://11111111-2222-3333-4444-555555555555@example.invalid:443?security=reality#🇭🇰 香港专线 01"
        val raster = requireNotNull(ShareQrMatrixEncoder.encodeOrNull(content))
        val source = RGBLuminanceSource(raster.width, raster.height, raster.pixels)
        val decoded = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
        assertEquals(content, decoded)
    }

    @Test
    fun mediumLongLinksStayCompactInsteadOfJumpingToVersion40() {
        val content = "vless://11111111-2222-3333-4444-555555555555@example.invalid:443?data=" +
            "a".repeat(930)
        val raster = requireNotNull(ShareQrMatrixEncoder.encodeOrNull(content))
        val bounds = requireNotNull(enclosingDarkBounds(raster))
        val left = bounds[0]
        var finderWidth = 0
        while (raster.isDark(left + finderWidth, bounds[1])) finderWidth++
        val modulePx = finderWidth / 7
        val qrModules = bounds[2] / modulePx
        // ~1000 bytes at ECC LOW needs Version 22 (105 modules), nowhere near Version 40 (177).
        assertTrue(
            "Expected compact Version ~22 QR (<= 117 modules), got $qrModules",
            qrModules <= 117,
        )
    }

    @Test
    fun formattedSubscriptionLinkRoundTripsAndOversizedPayloadReturnsNull() {
        val formatted = SubscriptionShareCodec.format(
            url = "https://sub.example.com/api/v1/client?token=secret123",
            mark = "My Airport 专线",
        )
        val raster = requireNotNull(ShareQrMatrixEncoder.encodeOrNull(formatted))
        val source = RGBLuminanceSource(raster.width, raster.height, raster.pixels)
        assertEquals(formatted, QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text)

        assertNull(ShareQrMatrixEncoder.encodeOrNull("   "))
        assertNull(ShareQrMatrixEncoder.encodeOrNull("https://example.com/" + "a".repeat(4000)))
    }

    private fun QrRaster.isDark(x: Int, y: Int): Boolean = pixels[y * width + x] == QR_FG_COLOR

    private fun enclosingDarkBounds(raster: QrRaster): IntArray? {
        var left = raster.width
        var top = raster.height
        var right = -1
        var bottom = -1
        for (y in 0 until raster.height) {
            for (x in 0 until raster.width) {
                if (raster.isDark(x, y)) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        if (right < left || bottom < top) return null
        return intArrayOf(left, top, right - left + 1, bottom - top + 1)
    }
}
