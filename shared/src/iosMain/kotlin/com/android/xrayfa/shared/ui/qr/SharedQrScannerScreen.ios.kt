@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlin.experimental.ExperimentalNativeApi::class)

package com.android.xrayfa.shared.ui.qr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.interop.UIKitView
import androidx.compose.ui.unit.dp
import com.android.xrayfa.shared.platform.qr.IosQrCameraPermission
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.readValue
import platform.AVFoundation.AVCaptureAutoFocusRangeRestrictionNear
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureDevicePositionBack
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInDualCamera
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInDualWideCamera
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInTripleCamera
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInWideAngleCamera
import platform.AVFoundation.AVCaptureFocusModeContinuousAutoFocus
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.AVFoundation.autoFocusRangeRestriction
import platform.AVFoundation.autoFocusRangeRestrictionSupported
import platform.AVFoundation.defaultDeviceWithDeviceType
import platform.AVFoundation.focusMode
import platform.AVFoundation.isFocusModeSupported
import platform.AVFoundation.minAvailableVideoZoomFactor
import platform.AVFoundation.smoothAutoFocusEnabled
import platform.AVFoundation.smoothAutoFocusSupported
import platform.AVFoundation.videoZoomFactor
import platform.AVFoundation.virtualDeviceSwitchOverVideoZoomFactors
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSNumber
import platform.QuartzCore.CATransaction
import platform.QuartzCore.kCATransactionDisableActions
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

@Composable
actual fun SharedQrScannerScreen(
    onResult: (String) -> Unit,
    onBack: () -> Unit,
    title: String,
    permissionRequiredMessage: String,
) {
    var hasPermission by remember { mutableStateOf(false) }
    var permissionResolved by remember { mutableStateOf(false) }
    var processed by remember { mutableStateOf(false) }
    val currentOnResult by rememberUpdatedState(onResult)

    val handleResult: (String) -> Unit = { value ->
        if (!processed && value.isNotBlank()) {
            processed = true
            currentOnResult(value)
        }
    }

    DisposableEffect(Unit) {
        IosQrCameraPermission.ensureAccess(
            onGranted = {
                hasPermission = true
                permissionResolved = true
            },
            onDenied = {
                hasPermission = false
                permissionResolved = true
            },
        )
        onDispose { }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            hasPermission -> {
                UIKitView(
                    factory = {
                        QrScannerView(onBarcodeDetected = handleResult)
                    },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { view ->
                        (view as? QrScannerView)?.stopSession()
                    },
                )
                QrScannerOverlay()
            }
            permissionResolved -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = permissionRequiredMessage,
                        color = Color.White,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        }

        IconButton(
            onClick = onBack,
            modifier =
                Modifier
                    .statusBarsPadding()
                    .padding(8.dp)
                    .align(Alignment.TopStart),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
            )
        }

        Text(
            text = title,
            color = Color.White,
            modifier =
                Modifier
                    .statusBarsPadding()
                    .padding(top = 12.dp)
                    .align(Alignment.TopCenter),
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@Composable
private fun QrScannerOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val scannerSize = 250.dp.toPx()
        val left = (size.width - scannerSize) / 2
        val top = (size.height - scannerSize) / 2
        val rect = Rect(left, top, left + scannerSize, top + scannerSize)

        clipPath(
            Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = rect,
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                    ),
                )
            },
            clipOp = ClipOp.Difference,
        ) {
            drawRect(Color.Black.copy(alpha = 0.6f))
        }

        drawPath(
            path =
                Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = rect,
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        ),
                    )
                },
            color = Color.White,
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}

@Suppress("CONFLICTING_OVERLOADS")
private class QrScannerView(
    private val onBarcodeDetected: (String) -> Unit,
) : UIView(frame = CGRectZero.readValue()),
    AVCaptureMetadataOutputObjectsDelegateProtocol {
    private val captureSession = AVCaptureSession()
    private val sessionQueue = dispatch_queue_create("com.android.xrayfa.qr.session", null)
    private var previewLayer: AVCaptureVideoPreviewLayer? = null
    private var metadataOutput: AVCaptureMetadataOutput? = null
    private var stopped = false

    init {
        backgroundColor = UIColor.blackColor
        val layer = AVCaptureVideoPreviewLayer(session = captureSession)
        layer.videoGravity = AVLayerVideoGravityResizeAspectFill
        this.layer.addSublayer(layer)
        previewLayer = layer
        startSessionAsync()
    }

    private fun startSessionAsync() {
        dispatch_async(sessionQueue) {
            if (stopped) return@dispatch_async

            val device = selectBackCamera() ?: return@dispatch_async
            val input =
                AVCaptureDeviceInput.deviceInputWithDevice(device, error = null)
                    as? AVCaptureDeviceInput ?: return@dispatch_async

            captureSession.beginConfiguration()
            var configured = false
            try {
                if (captureSession.canAddInput(input)) {
                    captureSession.addInput(input)
                    val output = AVCaptureMetadataOutput()
                    if (captureSession.canAddOutput(output)) {
                        captureSession.addOutput(output)
                        output.setMetadataObjectsDelegate(this, dispatch_get_main_queue())
                        output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
                        metadataOutput = output
                        configured = true
                    }
                }
            } finally {
                captureSession.commitConfiguration()
            }

            if (!configured || stopped) return@dispatch_async
            configureCameraDevice(device)
            if (!stopped) {
                captureSession.startRunning()
            }
        }
    }

    private fun selectBackCamera(): AVCaptureDevice? {
        val preferredTypes = listOf(
            AVCaptureDeviceTypeBuiltInTripleCamera,
            AVCaptureDeviceTypeBuiltInDualWideCamera,
            AVCaptureDeviceTypeBuiltInDualCamera,
            AVCaptureDeviceTypeBuiltInWideAngleCamera,
        )
        for (type in preferredTypes) {
            val device = AVCaptureDevice.defaultDeviceWithDeviceType(
                deviceType = type,
                mediaType = AVMediaTypeVideo,
                position = AVCaptureDevicePositionBack,
            )
            if (device != null) return device
        }
        return AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
    }

    private fun configureCameraDevice(device: AVCaptureDevice) {
        if (!device.lockForConfiguration(null)) return
        try {
            if (device.isFocusModeSupported(AVCaptureFocusModeContinuousAutoFocus)) {
                device.focusMode = AVCaptureFocusModeContinuousAutoFocus
            }
            if (device.autoFocusRangeRestrictionSupported) {
                device.autoFocusRangeRestriction = AVCaptureAutoFocusRangeRestrictionNear
            }
            if (device.smoothAutoFocusSupported) {
                device.smoothAutoFocusEnabled = true
            }
            // Virtual multi-cameras map videoZoomFactor = 1.0 to 0.5x ultra-wide; start at the
            // wide-angle switchover factor (typically 2.0) so dense QR codes aren't shrunk 2x
            // while keeping automatic macro lens switchover enabled.
            val wideZoom =
                (device.virtualDeviceSwitchOverVideoZoomFactors.firstOrNull() as? NSNumber)
                    ?.doubleValue
                    ?: 1.0
            val minZoom = device.minAvailableVideoZoomFactor
            val maxZoom = device.activeFormat.videoMaxZoomFactor
            if (maxZoom >= minZoom) {
                device.videoZoomFactor = wideZoom.coerceIn(minZoom, maxZoom)
            }
        } finally {
            device.unlockForConfiguration()
        }
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setValue(true, kCATransactionDisableActions)
        previewLayer?.frame = bounds
        CATransaction.commit()
    }

    fun stopSession() {
        dispatch_async(sessionQueue) {
            stopped = true
            metadataOutput?.setMetadataObjectsDelegate(null, null)
            metadataOutput = null
            if (captureSession.isRunning()) {
                captureSession.stopRunning()
            }
        }
    }

    @ObjCSignatureOverride
    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputMetadataObjects: List<*>,
        fromConnection: AVCaptureConnection,
    ) {
        val readable =
            didOutputMetadataObjects.firstOrNull() as? AVMetadataMachineReadableCodeObject
        val value = readable?.stringValue
        if (!value.isNullOrBlank()) {
            onBarcodeDetected(value)
        }
    }
}
