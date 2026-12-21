package com.android.xrayfa.utils

import io.nayuki.qrcodegen.QrCode
import io.nayuki.qrcodegen.QrSegment

internal class QrBitMatrix(
    val width: Int,
    val height: Int = width,
) {
    private val bits = BooleanArray(width * height)

    operator fun get(x: Int, y: Int): Boolean = bits[y * width + x]

    fun setRegion(left: Int, top: Int, regionWidth: Int, regionHeight: Int) {
        for (y in top until (top + regionHeight)) {
            val rowOffset = y * width
            for (x in left until (left + regionWidth)) {
                bits[rowOffset + x] = true
            }
        }
    }

    /** Returns `[left, top, width, height]` of the tightest bounding box of dark pixels. */
    val enclosingRectangle: IntArray?
        get() {
            var left = width
            var top = height
            var right = -1
            var bottom = -1
            for (y in 0 until height) {
                val rowOffset = y * width
                for (x in 0 until width) {
                    if (bits[rowOffset + x]) {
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

/**
 * ISO/IEC 18004 QR matrix encoder with exact four-module quiet zone, smooth Version 1-40 sizing,
 * optimal 8-mask evaluation, automatic ECL boost within the chosen version, and ECI-26 UTF-8
 * encoding for non-ASCII remarks.
 */
internal object ShareQrMatrixEncoder {
    private const val QUIET_ZONE_MODULES = 4
    private const val ECI_UTF8 = 26

    fun encode(contents: String, targetSize: Int = 1600): QrBitMatrix {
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

        return QrBitMatrix(totalModules * scale).apply {
            for (y in 0 until qr.size) {
                for (x in 0 until qr.size) {
                    if (qr.getModule(x, y)) {
                        setRegion(
                            left = (x + QUIET_ZONE_MODULES) * scale,
                            top = (y + QUIET_ZONE_MODULES) * scale,
                            regionWidth = scale,
                            regionHeight = scale,
                        )
                    }
                }
            }
        }
    }
}
