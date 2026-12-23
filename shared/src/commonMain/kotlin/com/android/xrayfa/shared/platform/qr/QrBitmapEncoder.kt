package com.android.xrayfa.shared.platform.qr

import androidx.compose.ui.graphics.ImageBitmap

/**
 * Encodes [contents] into an ISO/IEC 18004 QR [ImageBitmap] with a 4-module white quiet zone.
 * Safe to invoke on `Dispatchers.Default`; returns `null` if [contents] is blank or exceeds QR capacity.
 */
expect fun encodeQrImageBitmap(contents: String, targetSizePx: Int = 512): ImageBitmap?
