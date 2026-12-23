package com.android.xrayfa.ui.component

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Size
import android.view.Display
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionFilter
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.viewfinder.compose.MutableCoordinateTransformer
import androidx.camera.viewfinder.core.ImplementationMode
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.xrayfa.R
import com.android.xrayfa.shared.ui.nav.FloatingNavBackdropSource
import com.android.xrayfa.shared.ui.nav.ProvideFloatingNavBackdrop
import com.android.xrayfa.shared.ui.widgets.SharedGlassFloatingActionButton
import com.android.xrayfa.utils.BarcodeUtils
import com.android.xrayfa.utils.ZxingCppQrScanner
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MIN_ANALYZE_INTERVAL_MS = 65L
private const val ANALYSIS_TARGET_WIDTH = 1920
private const val ANALYSIS_TARGET_HEIGHT = 1080
private const val ANALYSIS_MAX_LONG_EDGE = 1920
private const val ANALYSIS_MAX_SHORT_EDGE = 1080
private const val DEFAULT_INITIAL_ZOOM_RATIO = 1.3f
private const val INITIAL_ZOOM_MIN_MAX_RATIO = 2.0f
private const val MAX_PINCH_ZOOM_RATIO = 4.0f
private const val ZOOM_DELTA_THRESHOLD = 0.01f
private val SCANNER_GLASS_SURFACE = Color(0xFF121212)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QRCodeScannerScreen(
    onBack: () -> Unit,
    onResult: (String) -> Unit,
    title: String? = null,
    permissionRequiredMessage: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnResult by rememberUpdatedState(onResult)
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val isProcessed = remember { AtomicBoolean(false) }

    val handleResult: (String) -> Unit = remember(mainExecutor) {
        { result ->
            if (result.isNotBlank() && isProcessed.compareAndSet(false, true)) {
                mainExecutor.execute {
                    currentOnResult(result)
                }
            }
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isTorchOn by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var isDecodingGallery by remember { mutableStateOf(false) }
    var focusTapOffset by remember { mutableStateOf<Offset?>(null) }
    var focusTapToken by remember { mutableLongStateOf(0L) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasCameraPermission = granted
        }
    )

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri ->
            if (uri == null || isDecodingGallery || isProcessed.get()) return@rememberLauncherForActivityResult
            isDecodingGallery = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        BarcodeUtils.decodeQRCodeFromUri(context, uri)
                    }
                    if (!isActive) return@launch
                    if (!result.isNullOrBlank()) {
                        handleResult(result)
                    } else if (!isProcessed.get()) {
                        Toast.makeText(context, R.string.decode_qr_failed, Toast.LENGTH_SHORT).show()
                    }
                } catch (e: CancellationException) {
                    throw e
                } finally {
                    isDecodingGallery = false
                }
            }
        }
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    ProvideFloatingNavBackdrop {
        Scaffold(
            containerColor = Color.Black, // 设置背景为黑色，防止白闪
            floatingActionButton = {
                Box(modifier = Modifier.padding(bottom = 32.dp, end = 8.dp)) { // 额外增加底部间距以避开导航栏
                    // Force dark glass chrome over the always-dark viewfinder regardless of app theme,
                    // and disable the outer drop shadow to avoid a dark halo ring on the dimmed camera preview.
                    MaterialTheme(
                        colorScheme = MaterialTheme.colorScheme.copy(
                            surface = SCANNER_GLASS_SURFACE,
                            onSurface = Color.White,
                        ),
                    ) {
                        SharedGlassFloatingActionButton(
                            onClick = {
                                if (!isDecodingGallery && !isProcessed.get()) {
                                    galleryLauncher.launch("image/*")
                                }
                            },
                            icon = Icons.Default.PhotoLibrary,
                            contentDescription = "Select from Gallery",
                            showShadow = false,
                        )
                    }
                }
            }
        ) { _ ->
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                FloatingNavBackdropSource(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    ) {
                        if (hasCameraPermission) {
                            CameraPreview(
                                isProcessed = isProcessed,
                                onResult = handleResult,
                                isTorchOn = isTorchOn,
                                onFlashUnitAvailabilityChanged = { available ->
                                    hasFlashUnit = available
                                    if (!available) isTorchOn = false
                                },
                                onFocusTap = { offset ->
                                    focusTapOffset = offset
                                    focusTapToken += 1L
                                },
                            )
                            ScannerOverlay()
                            FocusRingOverlay(
                                tapOffset = focusTapOffset,
                                tapToken = focusTapToken,
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = permissionRequiredMessage ?: stringResource(R.string.scan_qr_permission_desc),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(8.dp)
                        .align(Alignment.TopStart)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                // 闪光灯按钮
                if (hasFlashUnit) {
                    IconButton(
                        onClick = { isTorchOn = !isTorchOn },
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(8.dp)
                            .align(Alignment.TopEnd)
                    ) {
                        Icon(
                            imageVector = if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Toggle Torch",
                            tint = Color.White
                        )
                    }
                }

                Text(
                    text = title ?: stringResource(R.string.scan_qr_title),
                    color = Color.White,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(top = 12.dp)
                        .align(Alignment.TopCenter),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }
    }
}

@Composable
private fun CameraPreview(
    isProcessed: AtomicBoolean,
    onResult: (String) -> Unit,
    isTorchOn: Boolean,
    onFlashUnitAvailabilityChanged: (Boolean) -> Unit,
    onFocusTap: (Offset) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnFlashChanged by rememberUpdatedState(onFlashUnitAvailabilityChanged)
    val currentOnFocusTap by rememberUpdatedState(onFocusTap)

    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var targetZoomRatio by remember { mutableFloatStateOf(1f) }
    val coordinateTransformer = remember { MutableCoordinateTransformer() }

    val currentCamera by rememberUpdatedState(camera)
    val currentSurfaceRequest by rememberUpdatedState(surfaceRequest)

    LaunchedEffect(lifecycleOwner) {
        val activity = context.findActivity()
        val previousModeId = activity?.currentDisplay()?.mode?.modeId ?: 0
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val scanner = ZxingCppQrScanner()
        var lastAnalyzeMs = 0L
        var cameraProvider: ProcessCameraProvider? = null
        var previewUseCase: Preview? = null
        var imageAnalysis: ImageAnalysis? = null

        try {
            val provider = ProcessCameraProvider.awaitInstance(context)
            cameraProvider = provider

            val previewResolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                .build()

            val preview = Preview.Builder()
                .setResolutionSelector(previewResolutionSelector)
                .build()
                .apply {
                    setSurfaceProvider { request ->
                        surfaceRequest = request
                    }
                }
            previewUseCase = preview

            val analysisResolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(ANALYSIS_TARGET_WIDTH, ANALYSIS_TARGET_HEIGHT),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                    )
                )
                .setResolutionFilter(
                    ResolutionFilter { supportedSizes, _ ->
                        val capped = supportedSizes.filter { size ->
                            maxOf(size.width, size.height) <= ANALYSIS_MAX_LONG_EDGE &&
                                minOf(size.width, size.height) <= ANALYSIS_MAX_SHORT_EDGE
                        }
                        capped.ifEmpty {
                            listOfNotNull(supportedSizes.minByOrNull { it.width * it.height })
                        }
                    }
                )
                .build()

            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(analysisResolutionSelector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            imageAnalysis = analysis

            analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                try {
                    if (isProcessed.get()) return@setAnalyzer
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastAnalyzeMs < MIN_ANALYZE_INTERVAL_MS) return@setAnalyzer
                    lastAnalyzeMs = now

                    val result = scanner.decode(imageProxy)
                    if (!result.isNullOrBlank()) {
                        currentOnResult(result)
                    }
                } finally {
                    imageProxy.close()
                }
            }

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            provider.unbindAll()
            val boundCamera = provider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                analysis,
            )
            camera = boundCamera
            currentOnFlashChanged(boundCamera.cameraInfo.hasFlashUnit())

            val zoomState = boundCamera.cameraInfo.zoomState.value
            val minZoom = maxOf(zoomState?.minZoomRatio ?: 1f, 1f)
            val maxZoom = zoomState?.maxZoomRatio ?: 1f
            val initialZoom = if (maxZoom >= INITIAL_ZOOM_MIN_MAX_RATIO) {
                DEFAULT_INITIAL_ZOOM_RATIO.coerceIn(minZoom, maxZoom)
            } else {
                minZoom
            }
            targetZoomRatio = initialZoom
            if (initialZoom > 1f) {
                boundCamera.cameraControl.setZoomRatio(initialZoom)
            }

            awaitCancellation()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            e.printStackTrace()
        } finally {
            runCatching { imageAnalysis?.clearAnalyzer() }
            runCatching {
                val boundUseCases = listOfNotNull(previewUseCase, imageAnalysis).toTypedArray()
                if (boundUseCases.isNotEmpty()) {
                    cameraProvider?.unbind(*boundUseCases)
                }
            }
            analysisExecutor.shutdown()
            surfaceRequest = null
            camera = null
            currentOnFlashChanged(false)
            activity?.restoreDisplayMode(previousModeId)
        }
    }

    // 处理闪光灯切换（包含绑定完成后的状态同步）
    LaunchedEffect(camera, isTorchOn) {
        val cam = camera ?: return@LaunchedEffect
        if (cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(isTorchOn)
        }
    }

    surfaceRequest?.let { request ->
        CameraXViewfinder(
            surfaceRequest = request,
            implementationMode = ImplementationMode.EMBEDDED,
            coordinateTransformer = coordinateTransformer,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { tapOffset ->
                        val cam = currentCamera ?: return@detectTapGestures
                        val activeRequest = currentSurfaceRequest ?: return@detectTapGestures
                        val surfacePoint = with(coordinateTransformer) { tapOffset.transform() }
                        if (!surfacePoint.x.isFinite() || !surfacePoint.y.isFinite()) {
                            return@detectTapGestures
                        }
                        val factory = SurfaceOrientedMeteringPointFactory(
                            activeRequest.resolution.width.toFloat(),
                            activeRequest.resolution.height.toFloat(),
                        )
                        val point = factory.createPoint(surfacePoint.x, surfacePoint.y)
                        val action = FocusMeteringAction.Builder(
                            point,
                            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
                        )
                            .setAutoCancelDuration(3, TimeUnit.SECONDS)
                            .build()
                        cam.cameraControl.startFocusAndMetering(action)
                        currentOnFocusTap(tapOffset)
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        val cam = currentCamera ?: return@detectTransformGestures
                        val zoomState = cam.cameraInfo.zoomState.value ?: return@detectTransformGestures
                        val minZoom = maxOf(zoomState.minZoomRatio, 1f)
                        val maxZoom = maxOf(minZoom, minOf(zoomState.maxZoomRatio, MAX_PINCH_ZOOM_RATIO))
                        if (maxZoom <= minZoom) return@detectTransformGestures

                        val nextZoom = (targetZoomRatio * zoom).coerceIn(minZoom, maxZoom)
                        if (abs(nextZoom - targetZoomRatio) >= ZOOM_DELTA_THRESHOLD) {
                            targetZoomRatio = nextZoom
                            cam.cameraControl.setZoomRatio(nextZoom)
                        }
                    }
                },
        )
    }
}

@Composable
private fun FocusRingOverlay(tapOffset: Offset?, tapToken: Long) {
    if (tapOffset == null || tapToken == 0L) return
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(1.35f) }

    LaunchedEffect(tapToken) {
        alpha.snapTo(1f)
        scale.snapTo(1.35f)
        scale.animateTo(1f, animationSpec = tween(durationMillis = 160))
        alpha.animateTo(0f, animationSpec = tween(durationMillis = 440))
    }

    if (alpha.value > 0.01f) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = 28.dp.toPx() * scale.value
            drawCircle(
                color = Color.White.copy(alpha = alpha.value),
                radius = radius,
                center = tapOffset,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

@Composable
fun ScannerOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val scannerSize = 250.dp.toPx()
        val left = (size.width - scannerSize) / 2
        val top = (size.height - scannerSize) / 2
        val rect = Rect(left, top, left + scannerSize, top + scannerSize)

        clipPath(Path().apply {
            addRoundRect(
                RoundRect(
                    rect = rect,
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
            )
        }, clipOp = ClipOp.Difference) {
            drawRect(Color.Black.copy(alpha = 0.6f))
        }

        drawPath(
            path = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = rect,
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                    )
                )
            },
            color = Color.White,
            style = Stroke(width = 2.dp.toPx())
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Activity.currentDisplay(): Display =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        display ?: @Suppress("DEPRECATION") windowManager.defaultDisplay
    } else {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay
    }

/** 相机会把窗口锁在 60Hz。离开扫码后把进页面前的显示模式写回去。 */
private fun Activity.restoreDisplayMode(modeId: Int) {
    if (modeId == 0) return
    val apply = {
        val attrs = window.attributes
        attrs.preferredDisplayModeId = modeId
        window.attributes = attrs
    }
    apply()
    window.decorView.post(apply)
}
