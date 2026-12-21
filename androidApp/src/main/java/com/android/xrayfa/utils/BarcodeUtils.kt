package com.android.xrayfa.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log

object BarcodeUtils {
    const val TAG = "BarcodeUtils"

    const val BG_COLOR: Int = 0xFFFFFFFF.toInt()
    const val FG_COLOR: Int = 0xFF000000.toInt()

    private const val GALLERY_MAX_PIXELS = 4_000_000L

    internal fun createBitmap(matrix: QrBitMatrix): Bitmap {
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix[x, y]) FG_COLOR else BG_COLOR
            }
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return bitmap
    }

    /**
     * Decodes a QR code from a gallery image URI using native ZXing-C++.
     * Safe to call on a background dispatcher. Uses single-pass [ImageDecoder] (API 28+) with
     * software sRGB ARGB_8888 output, falls back to two-pass [BitmapFactory], adds a white
     * quiet-zone / alpha-composited retry, and tries an in-memory 2x downscale.
     */
    fun decodeQRCodeFromUri(context: Context, uri: Uri): String? {
        var bitmap: Bitmap? = null
        var scaledBitmap: Bitmap? = null
        return try {
            bitmap = decodeUriToSoftwareBitmap(context, uri) ?: return null

            decodeBitmapPasses(bitmap)?.let { return it }

            val w = bitmap.width
            val h = bitmap.height
            if (maxOf(w, h) > 1024 && minOf(w, h) >= 320) {
                scaledBitmap = Bitmap.createScaledBitmap(bitmap, w / 2, h / 2, true)
                decodeBitmapPasses(scaledBitmap)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "decodeQRCodeFromUri failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "decodeQRCodeFromUri OOM")
            null
        } finally {
            if (scaledBitmap != null && scaledBitmap !== bitmap) {
                scaledBitmap.recycle()
            }
            bitmap?.recycle()
        }
    }

    internal fun computeSampleSize(
        width: Int,
        height: Int,
        maxPixels: Long = GALLERY_MAX_PIXELS,
    ): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while ((width.toLong() / sample) * (height.toLong() / sample) > maxPixels) {
            sample *= 2
        }
        return sample
    }

    private fun decodeUriToSoftwareBitmap(context: Context, uri: Uri): Bitmap? {
        try {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                val sampleSize = computeSampleSize(info.size.width, info.size.height)
                if (sampleSize > 1) {
                    decoder.setTargetSampleSize(sampleSize)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "ImageDecoder failed, falling back to BitmapFactory: ${e.javaClass.simpleName}")
        }

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = context.contentResolver.openInputStream(uri) ?: return null
        boundsStream.use { stream ->
            // Returns null by design when inJustDecodeBounds = true; read outWidth/outHeight below.
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }

        val sampleSize = computeSampleSize(boundsOptions.outWidth, boundsOptions.outHeight)
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }

    private fun decodeBitmapPasses(bitmap: Bitmap): String? {
        if (bitmap.width <= 0 || bitmap.height <= 0) return null

        // Native zxing-cpp readBitmap only supports ARGB_8888 (or A_8).
        if (bitmap.config == Bitmap.Config.ARGB_8888) {
            ZxingCppQrScanner.decodeBitmap(bitmap)?.let { return it }
        }

        // Composite onto an opaque white ARGB_8888 canvas with a quiet-zone border:
        // handles non-ARGB_8888 configs (RGB_565/RGBA_F16), black-on-transparent PNGs,
        // and tightly cropped QR screenshots that lack a white quiet zone.
        val pad = maxOf(24, minOf(bitmap.width, bitmap.height) / 16)
        val padded = Bitmap.createBitmap(
            bitmap.width + pad * 2,
            bitmap.height + pad * 2,
            Bitmap.Config.ARGB_8888,
        )
        return try {
            Canvas(padded).apply {
                drawColor(Color.WHITE)
                drawBitmap(bitmap, pad.toFloat(), pad.toFloat(), null)
            }
            ZxingCppQrScanner.decodeBitmap(padded)
        } finally {
            padded.recycle()
        }
    }
}
