@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.shared.platform.qr

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGColorSpaceCreateDeviceRGB
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextSetInterpolationQuality
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectGetHeight
import platform.CoreGraphics.CGRectGetWidth
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.kCGInterpolationNone
import platform.CoreImage.CIContext
import platform.CoreImage.CIFilter
import platform.CoreImage.createCGImage
import platform.CoreImage.filterWithName
import platform.CoreImage.kCIContextUseSoftwareRenderer
import platform.Foundation.NSData
import platform.Foundation.dataWithBytes
import platform.Foundation.setValue

private const val EXTRA_QUIET_ZONE_MODULES = 3

private val qrCiContext: CIContext by lazy {
    CIContext.contextWithOptions(mapOf(kCIContextUseSoftwareRenderer to true))
}

/**
 * iOS QR bitmap encoder for shared [com.android.xrayfa.shared.ui.qr.AsyncShareQrDialog].
 * Uses native CoreImage `CIQRCodeGenerator` with nearest-neighbor integer scaling and a full
 * four-module white quiet zone (CIQRCodeGenerator includes 1 module; we pad 3 more).
 */
actual fun encodeQrImageBitmap(contents: String, targetSizePx: Int): ImageBitmap? {
    if (contents.isBlank() || targetSizePx <= 0) return null
    return runCatching {
        val utf8Bytes = contents.encodeToByteArray()
        val messageData = utf8Bytes.usePinned { pinned ->
            NSData.dataWithBytes(pinned.addressOf(0), utf8Bytes.size.toULong())
        }
        val filter = CIFilter.filterWithName("CIQRCodeGenerator") ?: return null
        filter.setValue(messageData, forKey = "inputMessage")
        filter.setValue("L", forKey = "inputCorrectionLevel")

        val outputImage = filter.outputImage ?: return null
        val extent = outputImage.extent
        val rawW = CGRectGetWidth(extent).toInt()
        val rawH = CGRectGetHeight(extent).toInt()
        if (rawW <= 0 || rawH <= 0) return null

        val cgImage = qrCiContext.createCGImage(outputImage, fromRect = extent) ?: return null
        try {
            val totalW = rawW + EXTRA_QUIET_ZONE_MODULES * 2
            val totalH = rawH + EXTRA_QUIET_ZONE_MODULES * 2
            val scale = (targetSizePx / maxOf(totalW, totalH)).coerceAtLeast(1)
            val outW = totalW * scale
            val outH = totalH * scale

            val colorSpace = CGColorSpaceCreateDeviceRGB() ?: return null
            try {
                val bytesPerRow = outW * 4
                val pixels = ByteArray(bytesPerRow * outH) { 0xFF.toByte() }
                val drawn = pixels.usePinned { pinned ->
                    val ctx = CGBitmapContextCreate(
                        data = pinned.addressOf(0),
                        width = outW.toULong(),
                        height = outH.toULong(),
                        bitsPerComponent = 8u,
                        bytesPerRow = bytesPerRow.toULong(),
                        space = colorSpace,
                        bitmapInfo = CGImageAlphaInfo.kCGImageAlphaPremultipliedLast.value,
                    ) ?: return@usePinned false
                    try {
                        CGContextSetInterpolationQuality(ctx, kCGInterpolationNone)
                        CGContextDrawImage(
                            ctx,
                            CGRectMake(
                                x = (EXTRA_QUIET_ZONE_MODULES * scale).toDouble(),
                                y = (EXTRA_QUIET_ZONE_MODULES * scale).toDouble(),
                                width = (rawW * scale).toDouble(),
                                height = (rawH * scale).toDouble(),
                            ),
                            cgImage,
                        )
                        true
                    } finally {
                        CGContextRelease(ctx)
                    }
                }
                if (!drawn) return null

                val info = ImageInfo(
                    width = outW,
                    height = outH,
                    colorType = ColorType.RGBA_8888,
                    alphaType = ColorAlphaType.PREMUL,
                )
                Image.makeRaster(info, pixels, bytesPerRow).toComposeImageBitmap()
            } finally {
                CGColorSpaceRelease(colorSpace)
            }
        } finally {
            CGImageRelease(cgImage)
        }
    }.getOrNull()
}
