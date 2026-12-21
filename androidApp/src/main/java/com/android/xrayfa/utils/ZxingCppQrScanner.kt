package com.android.xrayfa.utils

import android.graphics.Bitmap
import android.graphics.Rect
import android.util.Log
import androidx.camera.core.ImageProxy
import zxingcpp.BarcodeReader

/**
 * Native C++ QR scanner backed by `io.github.zxing-cpp:android`.
 *
 * Uses multi-alignment-pattern local grid sampling, sub-pixel finder detection, native inversion,
 * downscaling pyramids, and optional denoising to handle high-density (Version 15-40) and
 * screen-captured QR codes.
 *
 * Confined to the single CameraX analysis executor thread.
 */
internal class ZxingCppQrScanner {
    private val nativeReader: BarcodeReader? = try {
        BarcodeReader(SHARP_OPTIONS)
    } catch (e: Throwable) {
        Log.w(TAG, "Failed to initialize zxing-cpp native reader", e)
        null
    }

    private var frameIndex = 0

    fun decode(imageProxy: ImageProxy): String? {
        val reader = nativeReader ?: return null
        val phase = frameIndex++ and 3
        reader.options = when (phase) {
            1 -> DENOISE_OPTIONS
            3 -> GLOBAL_OPTIONS
            else -> SHARP_OPTIONS
        }
        return try {
            extractBestResult(reader.read(imageProxy))
        } catch (e: Throwable) {
            Log.w(TAG, "zxing-cpp frame decode error", e)
            null
        }
    }

    companion object {
        private const val TAG = "ZxingCppQrScanner"
        private const val GALLERY_CENTER_CROP_RATIO = 0.65f
        private const val GALLERY_MIN_CROP_SIDE = 160

        private val QR_FORMATS = setOf(BarcodeReader.Format.QR_CODE)

        private val SHARP_OPTIONS = BarcodeReader.Options(
            formats = QR_FORMATS,
            tryHarder = true,
            tryRotate = true,
            tryInvert = true,
            tryDownscale = true,
            tryDenoise = false,
            binarizer = BarcodeReader.Binarizer.LOCAL_AVERAGE,
            maxNumberOfSymbols = 1,
            textMode = BarcodeReader.TextMode.PLAIN,
        )

        private val DENOISE_OPTIONS = SHARP_OPTIONS.copy(
            tryDenoise = true,
        )

        private val GLOBAL_OPTIONS = SHARP_OPTIONS.copy(
            binarizer = BarcodeReader.Binarizer.GLOBAL_HISTOGRAM,
        )

        private val GALLERY_PASSES = listOf(SHARP_OPTIONS, DENOISE_OPTIONS, GLOBAL_OPTIONS)

        fun decodeBitmap(bitmap: Bitmap): String? {
            val reader = try {
                BarcodeReader(SHARP_OPTIONS)
            } catch (e: Throwable) {
                Log.w(TAG, "zxing-cpp unavailable for gallery bitmap", e)
                return null
            }

            for (options in GALLERY_PASSES) {
                reader.options = options
                val decoded = try {
                    extractBestResult(reader.read(bitmap))
                } catch (e: Throwable) {
                    Log.w(TAG, "zxing-cpp bitmap decode error: ${e.javaClass.simpleName}: ${e.message}")
                    null
                }
                if (decoded != null) return decoded
            }

            val width = bitmap.width
            val height = bitmap.height
            val cropSide = (minOf(width, height) * GALLERY_CENTER_CROP_RATIO).toInt()
            if (cropSide >= GALLERY_MIN_CROP_SIDE && cropSide < maxOf(width, height)) {
                val left = (width - cropSide) / 2
                val top = (height - cropSide) / 2
                val cropRect = Rect(left, top, left + cropSide, top + cropSide)
                for (options in listOf(SHARP_OPTIONS, DENOISE_OPTIONS)) {
                    reader.options = options
                    val decoded = try {
                        extractBestResult(reader.read(bitmap, cropRect, 0))
                    } catch (e: Throwable) {
                        Log.w(TAG, "zxing-cpp cropped bitmap decode error: ${e.javaClass.simpleName}: ${e.message}")
                        null
                    }
                    if (decoded != null) return decoded
                }
            }
            return null
        }

        private fun extractBestResult(results: List<BarcodeReader.Result>): String? {
            for (result in results) {
                if (result.error != null) continue
                val text = QrTextDecoder.resolveText(
                    decodedText = result.text,
                    rawBytes = result.bytes,
                    hasExplicitEci = QrTextDecoder.hasQrEci(result.symbologyIdentifier),
                )
                if (!text.isNullOrBlank()) return text
            }
            return null
        }
    }
}
