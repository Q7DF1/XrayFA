package com.android.xrayfa.shared.platform.qr

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.nayuki.qrcodegen.QrCode
import io.nayuki.qrcodegen.QrSegment

internal const val QR_BG_COLOR: Int = 0xFFFFFFFF.toInt()
internal const val QR_FG_COLOR: Int = 0xFF000000.toInt()

internal class QrRaster(
    val width: Int,
    val height: Int,
    val pixels: IntArray,
)

/**
 * ISO/IEC 18004 QR raster encoder with exact four-module quiet zone, smooth Version 1-40 sizing,
 * optimal 8-mask evaluation, automatic ECL boost within the chosen version, and ECI-26 UTF-8
 * encoding for non-ASCII remarks.
 */
internal object ShareQrMatrixEncoder {
    private const val QUIET_ZONE_MODULES = 4
    private const val ECI_UTF8 = 26
    const val DEFAULT_TARGET_SIZE_PX = 512

    fun encode(contents: String, targetSize: Int = DEFAULT_TARGET_SIZE_PX): QrRaster {
        val qr = if (contents.any { it.code > 0x7F }) {
            val segments = listOf(
                QrSegment.makeEci(ECI_UTF8),
                QrSegment.makeBytes(contents.toByteArray(Charsets.UTF_8)),
            )
            QrCode.encodeSegments(
                segments,
                QrCode.Ecc.LOW,
                QrCode.MIN_VERSION,
                QrCode.MAX_VERSION,
                -1,
                true,
            )
        } else {
            QrCode.encodeText(contents, QrCode.Ecc.LOW)
        }

        val totalModules = qr.size + QUIET_ZONE_MODULES * 2
        val scale = (targetSize / totalModules).coerceAtLeast(1)
        val outSize = totalModules * scale
        val pixels = IntArray(outSize * outSize) { QR_BG_COLOR }

        for (my in 0 until qr.size) {
            val top = (my + QUIET_ZONE_MODULES) * scale
            for (mx in 0 until qr.size) {
                if (!qr.getModule(mx, my)) continue
                val left = (mx + QUIET_ZONE_MODULES) * scale
                for (dy in 0 until scale) {
                    val rowOffset = (top + dy) * outSize + left
                    for (dx in 0 until scale) {
                        pixels[rowOffset + dx] = QR_FG_COLOR
                    }
                }
            }
        }
        return QrRaster(width = outSize, height = outSize, pixels = pixels)
    }

    /** Pure-JVM safe wrapper returning `null` on blank input or QR capacity overflow. */
    fun encodeOrNull(contents: String, targetSize: Int = DEFAULT_TARGET_SIZE_PX): QrRaster? {
        if (contents.isBlank() || targetSize <= 0) return null
        return runCatching { encode(contents, targetSize) }.getOrNull()
    }
}

actual fun encodeQrImageBitmap(contents: String, targetSizePx: Int): ImageBitmap? =
    ShareQrMatrixEncoder.encodeOrNull(contents, targetSizePx)?.let { raster ->
        runCatching {
            val bitmap = Bitmap.createBitmap(raster.width, raster.height, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(raster.pixels, 0, raster.width, 0, 0, raster.width, raster.height)
            bitmap.asImageBitmap()
        }.getOrNull()
    }
