package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.CnicCaptureResult
import com.example.data.model.CnicDualScanResult
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.ZulvazaOrange
import com.example.util.CnicMatchValidator
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private enum class DualScanPhase {
    SCAN_FRONT,
    FLIP_ANIMATION,
    SCAN_BACK
}

@Composable
fun CnicDualScannerScreen(
    startOnSide: String? = null, // null = normal dual flow, "Front" or "Back" = single-side rescan only
    onCompleted: (CnicDualScanResult) -> Unit,
    onSingleSideCompleted: ((side: String, capture: CnicCaptureResult) -> Unit)? = null,
    onClose: () -> Unit
) {
    val singleSideMode = startOnSide != null
    var frontResult by remember { mutableStateOf<CnicCaptureResult?>(null) }
    var phase by remember {
        mutableStateOf(
            when {
                startOnSide.equals("Back", ignoreCase = true) -> DualScanPhase.SCAN_BACK
                else -> DualScanPhase.SCAN_FRONT
            }
        )
    }

    BackHandler { onClose() }

    when (phase) {
        DualScanPhase.SCAN_FRONT -> {
            key("scan_front") {
                CnicLiveCameraOverlayScreen(
                    sideLabel = "Front",
                    stepBadge = if (singleSideMode) "Rescan • Front Side" else "Step 1 of 2 • Front Side",
                    onCaptured = { captured ->
                        if (singleSideMode && onSingleSideCompleted != null) {
                            onSingleSideCompleted("Front", captured)
                        } else {
                            frontResult = captured
                            phase = DualScanPhase.FLIP_ANIMATION
                        }
                    },
                    onClose = onClose
                )
            }
        }

        DualScanPhase.FLIP_ANIMATION -> {
            CnicFlipTransitionScreen(
                frontResult = frontResult,
                onFinished = { phase = DualScanPhase.SCAN_BACK },
                onClose = onClose
            )
        }

        DualScanPhase.SCAN_BACK -> {
            key("scan_back") {
                CnicLiveCameraOverlayScreen(
                    sideLabel = "Back",
                    stepBadge = if (singleSideMode) "Rescan • Back Side" else "Step 2 of 2 • Back Side",
                    onCaptured = { captured ->
                        if (singleSideMode && onSingleSideCompleted != null) {
                            onSingleSideCompleted("Back", captured)
                        } else {
                            val front = frontResult
                            if (front != null) {
                                onCompleted(CnicDualScanResult(front = front, back = captured))
                            } else {
                                onClose()
                            }
                        }
                    },
                    onClose = onClose
                )
            }
        }
    }
}

@Composable
private fun CnicFlipTransitionScreen(
    frontResult: CnicCaptureResult?,
    onFinished: () -> Unit,
    onClose: () -> Unit
) {
    var flipStarted by remember { mutableStateOf(false) }
    val density = LocalDensity.current.density

    val rotationYDeg by animateFloatAsState(
        targetValue = if (flipStarted) 180f else 0f,
        animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
        label = "cnicCardFlipRotation"
    )

    val frontBitmap = remember(frontResult) {
        frontResult?.jpegBytes?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
    }

    LaunchedEffect(Unit) {
        delay(260)
        flipStarted = true
        delay(1450)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060B14))
            .systemBarsPadding()
            .padding(24.dp)
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(48.dp)
                .background(Color.White.copy(alpha = 0.08f), CircleShape)
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close scanner", tint = Color.White)
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = SuccessGreen.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Front Scanned • Flip Card to Back",
                        color = SuccessGreen,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // 3D Animated Flipping Card
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .aspectRatio(85.6f / 54f)
                    .graphicsLayer {
                        rotationY = rotationYDeg
                        cameraDistance = 12f * density
                    }
            ) {
                if (rotationYDeg <= 90f) {
                    // Front Face
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(2.5.dp, SuccessGreen),
                        color = Color(0xFF0F172A),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (frontBitmap != null) {
                                Image(
                                    bitmap = frontBitmap.asImageBitmap(),
                                    contentDescription = "Scanned CNIC front",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp)
                            ) {
                                Text(
                                    text = "CNIC Front Captured",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                } else {
                    // Back Face (counter-rotated 180° so content isn't mirrored)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(2.5.dp, ZulvazaOrange),
                        color = Color(0xFF131D33),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationY = 180f }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "CNIC BACK SIDE",
                                    color = ZulvazaOrange,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Default.FlipCameraAndroid,
                                    contentDescription = null,
                                    tint = ZulvazaOrange,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color.White.copy(alpha = 0.22f))
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color.White.copy(alpha = 0.16f))
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "QR / Address & Signature Side",
                                    color = Color.White.copy(alpha = 0.72f),
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier.size(34.dp)
                                ) {}
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Turn your CNIC to the Back side",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Preparing camera to auto-scan and crop the back side...",
                color = Color.White.copy(alpha = 0.74f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun CnicLiveCameraOverlayScreen(
    sideLabel: String, // "Front" or "Back"
    stepBadge: String = "CNIC $sideLabel • Auto-Scan",
    onCaptured: (CnicCaptureResult) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val topOffsetPx = with(LocalDensity.current) { 18.dp.toPx() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionDenied = !granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val isFrontSide = sideLabel.equals("Front", ignoreCase = true)
    var torchEnabled by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var showSuccessTick by remember { mutableStateOf(false) }
    var capturedReadyResult by remember { mutableStateOf<CnicCaptureResult?>(null) }
    var cardDetectedState by remember { mutableStateOf(false) }
    var featureReadyState by remember { mutableStateOf(false) }
    var detectedFaceBoxNorm by remember { mutableStateOf<RectF?>(null) }
    var liveHint by remember {
        mutableStateOf(
            if (isFrontSide) "Place CNIC Front inside the frame"
            else "Place CNIC Back inside the frame"
        )
    }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }

    val cardFaceDetector = remember {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setMinFaceSize(0.08f)
                .build()
        )
    }
    val textRecognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cardFaceDetector.close() }
            runCatching { textRecognizer.close() }
        }
    }

    val animatedTickScale by animateFloatAsState(
        targetValue = if (showSuccessTick) 1f else 0.4f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "cnicSuccessTickScale"
    )

    val scanInfinite = rememberInfiniteTransition(label = "cnicScanBeam")
    val scanLineFraction by scanInfinite.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanLineFraction"
    )

    LaunchedEffect(capturedReadyResult) {
        val result = capturedReadyResult ?: return@LaunchedEffect
        showSuccessTick = true
        delay(550)
        onCaptured(result)
    }

    fun triggerAutoCapture(hasFace: Boolean, facePos: String?) {
        val capture = imageCapture ?: return
        if (isCapturing || showSuccessTick) return
        isCapturing = true
        val vpW = previewSize.width
        val vpH = previewSize.height
        capture.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val rotated = imageProxyToRotatedBitmap(image)
                    image.close()
                    if (rotated == null) {
                        isCapturing = false
                        return
                    }
                    // Crop strictly to the exact pixels inside the CNIC guide frame
                    val croppedBitmap = cropBitmapToCnicFrame(
                        rotated = rotated,
                        previewWidthPx = vpW,
                        previewHeightPx = vpH,
                        topOffsetPx = topOffsetPx
                    )
                    val cleanCardBitmap = enhanceCapturedCnicClarity(croppedBitmap)
                    val baos = ByteArrayOutputStream()
                    cleanCardBitmap.compress(Bitmap.CompressFormat.JPEG, 96, baos)
                    capturedReadyResult = CnicCaptureResult(
                        jpegBytes = baos.toByteArray(),
                        extractedText = "",
                        hasDetectedFace = isFrontSide && hasFace,
                        facePosition = facePos
                    )
                }

                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                    cameraError = exception.message ?: "Capture failed"
                }
            }
        )
    }

    fun focusOnPoint(normX: Float, normY: Float) {
        val cam = boundCamera ?: return
        runCatching {
            val factory = SurfaceOrientedMeteringPointFactory(1f, 1f)
            val point = factory.createPoint(normX.coerceIn(0.1f, 0.9f), normY.coerceIn(0.1f, 0.9f))
            val action = FocusMeteringAction.Builder(
                point,
                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
            )
                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                .build()
            cam.cameraControl.startFocusAndMetering(action)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060B14))
            .systemBarsPadding()
            .onSizeChanged { previewSize = it }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val w = previewSize.width.toFloat().coerceAtLeast(1f)
                    val h = previewSize.height.toFloat().coerceAtLeast(1f)
                    focusOnPoint(offset.x / w, offset.y / h)
                }
            }
    ) {
        if (!hasCameraPermission) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = ZulvazaOrange.copy(alpha = 0.16f),
                    modifier = Modifier.size(84.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = ZulvazaOrange,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Camera Access Required",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (permissionDenied) {
                        "Camera permission was denied. Live CNIC card scanning is required for identity verification."
                    } else {
                        "Grant camera permission so the scanner can detect and verify your CNIC $sideLabel automatically."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = onClose,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Cancel", color = Color.White, maxLines = 1)
                    }
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = ZulvazaOrange),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Allow Camera", maxLines = 1)
                    }
                }
            }
        } else {
            val previewView = remember {
                PreviewView(context).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            }
            val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }

            DisposableEffect(lifecycleOwner, sideLabel) {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                val mainExecutor = ContextCompat.getMainExecutor(context)
                var prevSignature: IntArray? = null
                var confirmedCardHits = 0
                var lastAnalyzedMs = 0L

                val ratioSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()

                val highResCaptureSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                    .build()

                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder()
                            .setResolutionSelector(ratioSelector)
                            .build()
                            .also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                        val capture = ImageCapture.Builder()
                            .setResolutionSelector(highResCaptureSelector)
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                            .build()

                        val analysis = ImageAnalysis.Builder()
                            .setResolutionSelector(ratioSelector)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .apply {
                                setAnalyzer(analyzerExecutor) { proxy ->
                                    val now = System.currentTimeMillis()
                                    if (now - lastAnalyzedMs < 240L || isCapturing || showSuccessTick) {
                                        proxy.close()
                                        return@setAnalyzer
                                    }
                                    lastAnalyzedMs = now

                                    val metrics = evaluateCnicFrame(proxy, prevSignature)
                                    prevSignature = metrics.signature

                                    var featureMatched = false
                                    var upsideDownFaceDetected = false
                                    var wrongSideDetected = false
                                    var faceNormRect: RectF? = null
                                    var faceSideStr: String? = null

                                    val cardStructureSeen = metrics.meanLuma in 55.0..195.0 &&
                                        metrics.edgeScore >= 7.2 &&
                                        metrics.borderContrast >= 6.0 &&
                                        metrics.quadrantsWithTexture >= 3

                                    // Adapt exposure dynamically to keep card text crisp without blowing out highlights
                                    runCatching {
                                        val cam = boundCamera
                                        if (cam != null) {
                                            val expRange = cam.cameraInfo.exposureState.exposureCompensationRange
                                            val desiredEv = when {
                                                metrics.meanLuma > 185.0 -> -2
                                                metrics.meanLuma > 135.0 -> -1
                                                metrics.meanLuma < 72.0 -> 1
                                                else -> 0
                                            }
                                            val clampedEv = desiredEv.coerceIn(expRange.lower, expRange.upper)
                                            if (cam.cameraInfo.exposureState.exposureCompensationIndex != clampedEv) {
                                                cam.cameraControl.setExposureCompensationIndex(clampedEv)
                                            }
                                        }
                                    }

                                    if (cardStructureSeen) {
                                        val analysisBitmap = yuvImageProxyToCroppedCardBitmap(
                                            proxy = proxy,
                                            previewWidthPx = previewSize.width,
                                            previewHeightPx = previewSize.height,
                                            topOffsetPx = topOffsetPx
                                        )
                                        if (analysisBitmap != null) {
                                            if (isFrontSide) {
                                                val detection = detectPrintedFaceOnCardBitmap(
                                                    detector = cardFaceDetector,
                                                    cardBitmap = analysisBitmap
                                                )
                                                featureMatched = detection.faceFound
                                                upsideDownFaceDetected = detection.upsideDownFound
                                                faceNormRect = detection.normRect
                                                faceSideStr = detection.sidePosition
                                            } else {
                                                // Back side: verify rich card texture + ensure it isn't actually Front side
                                                val backTextureOk = hasCnicBackCardTexture(analysisBitmap)
                                                val frontDetection = detectPrintedFaceOnCardBitmap(
                                                    detector = cardFaceDetector,
                                                    cardBitmap = analysisBitmap
                                                )
                                                if (frontDetection.faceFound) {
                                                    wrongSideDetected = true
                                                    featureMatched = false
                                                } else {
                                                    featureMatched = backTextureOk
                                                }
                                            }

                                            if (!featureMatched && !upsideDownFaceDetected && !wrongSideDetected) {
                                                val recognizedText = runCatching {
                                                    Tasks.await(
                                                        textRecognizer.process(InputImage.fromBitmap(analysisBitmap, 0)),
                                                        450,
                                                        TimeUnit.MILLISECONDS
                                                    ).text
                                                }.getOrDefault("")
                                                if (recognizedText.isNotBlank()) {
                                                    wrongSideDetected = CnicMatchValidator.isWrongCnicSide(
                                                        expectedSide = sideLabel,
                                                        rawText = recognizedText,
                                                        hasFaceDetected = false
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    proxy.close()

                                    mainExecutor.execute {
                                        if (isCapturing || showSuccessTick) return@execute
                                        when {
                                            metrics.meanLuma < 55.0 -> {
                                                confirmedCardHits = 0
                                                cardDetectedState = false
                                                featureReadyState = false
                                                detectedFaceBoxNorm = null
                                                liveHint = "Too dark — move to brighter light or tap flash"
                                            }
                                            metrics.meanLuma > 195.0 -> {
                                                confirmedCardHits = 0
                                                cardDetectedState = false
                                                featureReadyState = false
                                                detectedFaceBoxNorm = null
                                                liveHint = "Too bright — reduce glare or tilt card slightly"
                                            }
                                            !cardStructureSeen -> {
                                                confirmedCardHits = 0
                                                cardDetectedState = false
                                                featureReadyState = false
                                                detectedFaceBoxNorm = null
                                                liveHint = "Place CNIC $sideLabel inside the frame"
                                            }
                                            wrongSideDetected -> {
                                                confirmedCardHits = 0
                                                cardDetectedState = true
                                                featureReadyState = false
                                                detectedFaceBoxNorm = null
                                                liveHint = "Wrong side detected — flip card to CNIC $sideLabel"
                                            }
                                            isFrontSide && upsideDownFaceDetected && !featureMatched -> {
                                                confirmedCardHits = 0
                                                cardDetectedState = true
                                                featureReadyState = false
                                                detectedFaceBoxNorm = null
                                                liveHint = "Card is upside down — rotate CNIC right-side up"
                                            }
                                            !featureMatched -> {
                                                confirmedCardHits = (confirmedCardHits - 1).coerceAtLeast(0)
                                                cardDetectedState = true
                                                featureReadyState = false
                                                detectedFaceBoxNorm = null
                                                liveHint = if (isFrontSide) {
                                                    "Keep the CNIC portrait face clear inside the frame"
                                                } else {
                                                    "Keep the CNIC Back details & QR code inside the frame"
                                                }
                                            }
                                            !metrics.isSteady -> {
                                                cardDetectedState = true
                                                featureReadyState = true
                                                detectedFaceBoxNorm = faceNormRect
                                                liveHint = "Hold steady — focusing card text..."
                                            }
                                            else -> {
                                                confirmedCardHits++
                                                cardDetectedState = true
                                                featureReadyState = true
                                                detectedFaceBoxNorm = faceNormRect
                                                liveHint = "Locked! Capturing CNIC $sideLabel..."
                                                if (confirmedCardHits >= 2) {
                                                    triggerAutoCapture(
                                                        hasFace = featureMatched,
                                                        facePos = faceSideStr
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                        imageCapture = capture
                        cameraProvider.unbindAll()
                        val camera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            capture,
                            analysis
                        )
                        boundCamera = camera
                        // Center-card AF/AE metering and gentle anti-glare exposure bias
                        runCatching {
                            val expRange = camera.cameraInfo.exposureState.exposureCompensationRange
                            if (expRange.contains(-1)) {
                                camera.cameraControl.setExposureCompensationIndex(-1)
                            }
                            val factory = SurfaceOrientedMeteringPointFactory(1f, 1f)
                            val centerPt = factory.createPoint(0.5f, 0.48f)
                            val action = FocusMeteringAction.Builder(
                                centerPt,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                            )
                                .setAutoCancelDuration(4, TimeUnit.SECONDS)
                                .build()
                            camera.cameraControl.startFocusAndMetering(action)
                        }
                    } catch (e: Exception) {
                        cameraError = e.message ?: "Unable to start rear camera"
                    }
                }, mainExecutor)

                onDispose {
                    runCatching { cameraProviderFuture.get().unbindAll() }
                    analyzerExecutor.shutdown()
                }
            }

            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // Darkened mask + 85.6:54 ID Card frame + live detected face target + scanning beam
            val frameColor = when {
                showSuccessTick || (cardDetectedState && featureReadyState) -> SuccessGreen
                else -> ZulvazaOrange
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val cardRatio = 85.6f / 54f
                val frameWidth = size.width * 0.88f
                val frameHeight = frameWidth / cardRatio
                val left = (size.width - frameWidth) / 2f
                val top = (size.height - frameHeight) / 2f - topOffsetPx
                val rect = Rect(left, top, left + frameWidth, top + frameHeight)
                val roundRect = RoundRect(rect, CornerRadius(18.dp.toPx(), 18.dp.toPx()))
                val cutPath = Path().apply { addRoundRect(roundRect) }

                clipPath(cutPath, clipOp = ClipOp.Difference) {
                    drawRect(Color(0xFF060B14).copy(alpha = 0.82f))
                }

                // Border outline matching exact crop bounds
                drawRoundRect(
                    color = frameColor.copy(alpha = 0.65f),
                    topLeft = Offset(left, top),
                    size = Size(frameWidth, frameHeight),
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )

                // Live detected portrait highlight on CNIC Front (left, right, or center) or alignment guides
                if (!showSuccessTick) {
                    val faceBox = detectedFaceBoxNorm
                    if (isFrontSide && faceBox != null) {
                        val fLeft = left + faceBox.left * frameWidth
                        val fTop = top + faceBox.top * frameHeight
                        val fWidth = (faceBox.width() * frameWidth).coerceAtLeast(16.dp.toPx())
                        val fHeight = (faceBox.height() * frameHeight).coerceAtLeast(16.dp.toPx())
                        drawRoundRect(
                            color = SuccessGreen.copy(alpha = 0.90f),
                            topLeft = Offset(fLeft, fTop),
                            size = Size(fWidth, fHeight),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                    } else if (!isFrontSide) {
                        val guideStroke = 1.2.dp.toPx()
                        val guideCol = Color.White.copy(alpha = 0.20f)
                        val qrSide = frameHeight * 0.34f
                        drawRoundRect(
                            color = guideCol,
                            topLeft = Offset(left + frameWidth - qrSide - frameWidth * 0.07f, top + frameHeight * 0.50f),
                            size = Size(qrSide, qrSide),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(width = guideStroke)
                        )
                    }
                }

                // Bold corner brackets
                val bracketLen = 30.dp.toPx()
                val bracketStroke = 4.5.dp.toPx()
                // Top-left
                drawLine(frameColor, Offset(left, top + bracketLen), Offset(left, top + 8.dp.toPx()), bracketStroke, StrokeCap.Round)
                drawLine(frameColor, Offset(left + 8.dp.toPx(), top), Offset(left + bracketLen, top), bracketStroke, StrokeCap.Round)
                // Top-right
                drawLine(frameColor, Offset(left + frameWidth - bracketLen, top), Offset(left + frameWidth - 8.dp.toPx(), top), bracketStroke, StrokeCap.Round)
                drawLine(frameColor, Offset(left + frameWidth, top + 8.dp.toPx()), Offset(left + frameWidth, top + bracketLen), bracketStroke, StrokeCap.Round)
                // Bottom-left
                drawLine(frameColor, Offset(left, top + frameHeight - bracketLen), Offset(left, top + frameHeight - 8.dp.toPx()), bracketStroke, StrokeCap.Round)
                drawLine(frameColor, Offset(left + 8.dp.toPx(), top + frameHeight), Offset(left + bracketLen, top + frameHeight), bracketStroke, StrokeCap.Round)
                // Bottom-right
                drawLine(frameColor, Offset(left + frameWidth - bracketLen, top + frameHeight), Offset(left + frameWidth - 8.dp.toPx(), top + frameHeight), bracketStroke, StrokeCap.Round)
                drawLine(frameColor, Offset(left + frameWidth, top + frameHeight - bracketLen), Offset(left + frameWidth, top + frameHeight - 8.dp.toPx()), bracketStroke, StrokeCap.Round)

                if (!showSuccessTick) {
                    val beamY = top + frameHeight * scanLineFraction
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                frameColor.copy(alpha = 0.92f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(left + 12.dp.toPx(), beamY),
                        end = Offset(left + frameWidth - 12.dp.toPx(), beamY),
                        strokeWidth = 2.5.dp.toPx()
                    )
                }
            }

            // Animated Green Tick Overlay after Auto-Capture
            AnimatedVisibility(
                visible = showSuccessTick,
                enter = fadeIn() + scaleIn(initialScale = 0.6f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(bottom = 36.dp)
                ) {
                    Surface(
                        color = SuccessGreen,
                        shape = CircleShape,
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .size(92.dp)
                            .scale(animatedTickScale)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "CNIC captured successfully",
                                tint = Color.White,
                                modifier = Modifier.size(50.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        color = Color.Black.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "CNIC $sideLabel Scanned!",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Top Glassmorphic Controls + Segmented Front/Back Stepper
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                            .testTag("cnic_camera_close")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close scanner", tint = Color.White)
                    }

                    Surface(
                        color = Color(0xFF0F172A).copy(alpha = 0.84f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = null,
                                tint = ZulvazaOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stepBadge,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            torchEnabled = !torchEnabled
                            boundCamera?.cameraControl?.enableTorch(torchEnabled)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                            .testTag("cnic_camera_torch")
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Toggle flash",
                            tint = if (torchEnabled) ZulvazaOrange else Color.White
                        )
                    }
                }
            }

            // Minimal floating status pill at bottom (no 3-chip dark box or progress bars)
            if (!showSuccessTick) {
                Surface(
                    color = Color(0xFF0F172A).copy(alpha = 0.88f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (cardDetectedState && featureReadyState) SuccessGreen.copy(alpha = 0.5f)
                        else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (cardDetectedState && featureReadyState) Icons.Default.CheckCircle else Icons.Default.DocumentScanner,
                            contentDescription = null,
                            tint = if (cameraError != null) Color(0xFFFCA5A5) else if (cardDetectedState && featureReadyState) SuccessGreen else ZulvazaOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = cameraError ?: liveHint,
                            color = if (cameraError != null) Color(0xFFFCA5A5) else Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

private data class FrameMetrics(
    val meanLuma: Double,
    val edgeScore: Double,
    val borderContrast: Double,
    val quadrantsWithTexture: Int,
    val isSteady: Boolean,
    val signature: IntArray
)

private data class CnicCardFaceResult(
    val faceFound: Boolean,
    val upsideDownFound: Boolean,
    val normRect: RectF? = null,
    val sidePosition: String? = null
)

private fun detectPrintedFaceOnCardBitmap(
    detector: com.google.mlkit.vision.face.FaceDetector,
    cardBitmap: Bitmap
): CnicCardFaceResult {
    return try {
        val faces = Tasks.await(
            detector.process(InputImage.fromBitmap(cardBitmap, 0)),
            500,
            TimeUnit.MILLISECONDS
        )
        val w = cardBitmap.width.toFloat().coerceAtLeast(1f)
        val h = cardBitmap.height.toFloat().coerceAtLeast(1f)
        val validFace = faces.firstOrNull { face ->
            val box = face.boundingBox
            box.width() >= w * 0.05f && box.height() >= h * 0.10f
        }
        if (validFace != null) {
            val box = validFace.boundingBox
            val norm = RectF(
                (box.left / w).coerceIn(0f, 1f),
                (box.top / h).coerceIn(0f, 1f),
                (box.right / w).coerceIn(0f, 1f),
                (box.bottom / h).coerceIn(0f, 1f)
            )
            val centerX = (norm.left + norm.right) / 2f
            val side = when {
                centerX < 0.42f -> "Left"
                centerX > 0.58f -> "Right"
                else -> "Center"
            }
            return CnicCardFaceResult(
                faceFound = true,
                upsideDownFound = false,
                normRect = norm,
                sidePosition = side
            )
        }

        // Fast check for 180-degree rotated card so user gets clear rotation guidance
        val rotated180 = Matrix().let { m ->
            m.postRotate(180f)
            Bitmap.createBitmap(cardBitmap, 0, 0, cardBitmap.width, cardBitmap.height, m, false)
        }
        val upsideFaces = Tasks.await(
            detector.process(InputImage.fromBitmap(rotated180, 0)),
            400,
            TimeUnit.MILLISECONDS
        )
        CnicCardFaceResult(
            faceFound = false,
            upsideDownFound = upsideFaces.isNotEmpty()
        )
    } catch (_: Exception) {
        CnicCardFaceResult(faceFound = false, upsideDownFound = false)
    }
}

private fun hasCnicBackCardTexture(cardBitmap: Bitmap): Boolean {
    val w = cardBitmap.width
    val h = cardBitmap.height
    if (w < 48 || h < 32) return false
    var nonUniformBuckets = 0
    val cols = 3
    val rows = 2
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val sx = (w * c / cols).coerceIn(0, w - 1)
            val ex = (w * (c + 1) / cols).coerceIn(sx + 2, w)
            val sy = (h * r / rows).coerceIn(0, h - 1)
            val ey = (h * (r + 1) / rows).coerceIn(sy + 2, h)
            val stepX = ((ex - sx) / 8).coerceAtLeast(1)
            val stepY = ((ey - sy) / 6).coerceAtLeast(1)
            var edgeAcc = 0L
            var count = 0
            for (y in sy until (ey - stepY) step stepY) {
                for (x in sx until (ex - stepX) step stepX) {
                    val p = cardBitmap.getPixel(x, y)
                    val pr = cardBitmap.getPixel(x + stepX, y)
                    val lum1 = ((p shr 16) and 0xFF) * 3 + ((p shr 8) and 0xFF) * 6 + (p and 0xFF)
                    val lum2 = ((pr shr 16) and 0xFF) * 3 + ((pr shr 8) and 0xFF) * 6 + (pr and 0xFF)
                    edgeAcc += abs(lum1 - lum2) / 10
                    count++
                }
            }
            if (count > 0 && (edgeAcc.toDouble() / count) >= 5.0) {
                nonUniformBuckets++
            }
        }
    }
    return nonUniformBuckets >= 4
}

private fun evaluateCnicFrame(proxy: ImageProxy, prevSignature: IntArray?): FrameMetrics {
    val yPlane = proxy.planes[0]
    val buffer = yPlane.buffer
    val rowStride = yPlane.rowStride
    val width = proxy.width
    val height = proxy.height

    val startX = (width * 0.14).toInt()
    val endX = (width * 0.86).toInt().coerceAtLeast(startX + 16)
    val startY = (height * 0.24).toInt()
    val endY = (height * 0.76).toInt().coerceAtLeast(startY + 16)
    val midX = (startX + endX) / 2
    val midY = (startY + endY) / 2

    val gridCols = 8
    val gridRows = 5
    val signature = IntArray(gridCols * gridRows)
    var lumaSum = 0L
    var edgeSum = 0L
    var sampleCount = 0

    val quadEdges = LongArray(4)
    val quadCounts = IntArray(4)

    val stepX = ((endX - startX) / 24).coerceAtLeast(4)
    val stepY = ((endY - startY) / 16).coerceAtLeast(4)

    for (y in startY until (endY - stepY) step stepY) {
        val rowOffset = y * rowStride
        val nextRowOffset = (y + stepY) * rowStride
        for (x in startX until (endX - stepX) step stepX) {
            val idx = rowOffset + x
            val rightIdx = rowOffset + x + stepX
            val downIdx = nextRowOffset + x
            if (idx < buffer.limit() && rightIdx < buffer.limit() && downIdx < buffer.limit()) {
                val p = buffer.get(idx).toInt() and 0xFF
                val pr = buffer.get(rightIdx).toInt() and 0xFF
                val pd = buffer.get(downIdx).toInt() and 0xFF
                val e = abs(p - pr) + abs(p - pd)
                lumaSum += p
                edgeSum += e
                sampleCount++
                val qIdx = (if (y >= midY) 2 else 0) + (if (x >= midX) 1 else 0)
                quadEdges[qIdx] += e.toLong()
                quadCounts[qIdx]++
            }
        }
    }

    var texturedQuadrants = 0
    for (q in 0..3) {
        val c = quadCounts[q].coerceAtLeast(1)
        if ((quadEdges[q].toDouble() / c) >= 4.0) {
            texturedQuadrants++
        }
    }

    var borderDiffSum = 0L
    var borderSamples = 0
    val margin = 12
    for (x in startX until endX step stepX) {
        val topOut = ((startY - margin).coerceAtLeast(0)) * rowStride + x
        val topIn = ((startY + margin).coerceAtMost(height - 1)) * rowStride + x
        val botIn = ((endY - margin).coerceAtLeast(0)) * rowStride + x
        val botOut = ((endY + margin).coerceAtMost(height - 1)) * rowStride + x
        if (topOut < buffer.limit() && topIn < buffer.limit() && botIn < buffer.limit() && botOut < buffer.limit()) {
            borderDiffSum += abs((buffer.get(topOut).toInt() and 0xFF) - (buffer.get(topIn).toInt() and 0xFF))
            borderDiffSum += abs((buffer.get(botIn).toInt() and 0xFF) - (buffer.get(botOut).toInt() and 0xFF))
            borderSamples += 2
        }
    }

    var sigIdx = 0
    for (r in 0 until gridRows) {
        val y = startY + ((endY - startY) * (r + 0.5) / gridRows).toInt()
        for (c in 0 until gridCols) {
            val x = startX + ((endX - startX) * (c + 0.5) / gridCols).toInt()
            val pos = y * rowStride + x
            signature[sigIdx++] = if (pos in 0 until buffer.limit()) (buffer.get(pos).toInt() and 0xFF) else 0
        }
    }

    val isSteady = if (prevSignature == null || prevSignature.size != signature.size) {
        false
    } else {
        var diffSum = 0
        for (i in signature.indices) {
            diffSum += abs(signature[i] - prevSignature[i])
        }
        (diffSum.toDouble() / signature.size) < 11.5
    }

    val count = sampleCount.coerceAtLeast(1)
    return FrameMetrics(
        meanLuma = lumaSum.toDouble() / count,
        edgeScore = edgeSum.toDouble() / count,
        borderContrast = borderDiffSum.toDouble() / borderSamples.coerceAtLeast(1),
        quadrantsWithTexture = texturedQuadrants,
        isSteady = isSteady,
        signature = signature
    )
}

private fun yuvImageProxyToCroppedCardBitmap(
    proxy: ImageProxy,
    previewWidthPx: Int,
    previewHeightPx: Int,
    topOffsetPx: Float
): Bitmap? {
    return try {
        val raw = proxy.toBitmap()
        val rotation = proxy.imageInfo.rotationDegrees
        val rotated = if (rotation != 0) {
            val m = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        } else {
            raw
        }
        cropBitmapToCnicFrame(rotated, previewWidthPx, previewHeightPx, topOffsetPx)
    } catch (_: Exception) {
        null
    }
}

/**
 * Computes exact PreviewView FILL_CENTER inverse projection of the 85.6:54 CNIC frame
 * so ONLY the card pixels inside the green border are extracted, with zero background.
 */
private fun cropBitmapToCnicFrame(
    rotated: Bitmap,
    previewWidthPx: Int,
    previewHeightPx: Int,
    topOffsetPx: Float
): Bitmap {
    val bmpW = rotated.width
    val bmpH = rotated.height
    val cardRatio = 85.6f / 54f

    if (previewWidthPx <= 0 || previewHeightPx <= 0) {
        val cropW = (bmpW * 0.88f).roundToInt().coerceIn(32, bmpW)
        val cropH = (cropW / cardRatio).roundToInt().coerceIn(32, bmpH)
        val left = ((bmpW - cropW) / 2f).roundToInt().coerceIn(0, (bmpW - cropW).coerceAtLeast(0))
        val top = ((bmpH - cropH) / 2f).roundToInt().coerceIn(0, (bmpH - cropH).coerceAtLeast(0))
        return Bitmap.createBitmap(rotated, left, top, cropW, cropH)
    }

    val viewW = previewWidthPx.toFloat()
    val viewH = previewHeightPx.toFloat()
    val frameWidth = viewW * 0.88f
    val frameHeight = frameWidth / cardRatio
    val rectLeft = (viewW - frameWidth) / 2f
    val rectTop = (viewH - frameHeight) / 2f - topOffsetPx
    val rectRight = rectLeft + frameWidth
    val rectBottom = rectTop + frameHeight

    // FILL_CENTER scale of rotated bitmap into view bounds
    val scale = max(viewW / bmpW.toFloat(), viewH / bmpH.toFloat())
    val scaledW = bmpW * scale
    val scaledH = bmpH * scale
    val offsetX = (viewW - scaledW) / 2f
    val offsetY = (viewH - scaledH) / 2f

    val bmpLeft = ((rectLeft - offsetX) / scale).roundToInt().coerceIn(0, (bmpW - 32).coerceAtLeast(0))
    val bmpTop = ((rectTop - offsetY) / scale).roundToInt().coerceIn(0, (bmpH - 32).coerceAtLeast(0))
    val bmpRight = ((rectRight - offsetX) / scale).roundToInt().coerceIn(bmpLeft + 32, bmpW)
    val bmpBottom = ((rectBottom - offsetY) / scale).roundToInt().coerceIn(bmpTop + 32, bmpH)

    val cropW = (bmpRight - bmpLeft).coerceIn(1, bmpW - bmpLeft)
    val cropH = (bmpBottom - bmpTop).coerceIn(1, bmpH - bmpTop)
    return Bitmap.createBitmap(rotated, bmpLeft, bmpTop, cropW, cropH)
}

private fun enhanceCapturedCnicClarity(source: Bitmap): Bitmap {
    return try {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(out)
        val contrast = 1.09f
        val translate = (-0.5f * contrast + 0.5f) * 255f - 4f
        val matrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        out
    } catch (_: Exception) {
        source
    }
}

private fun imageProxyToRotatedBitmap(image: ImageProxy): Bitmap? {
    val buffer = image.planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val rotation = image.imageInfo.rotationDegrees
    if (rotation == 0) return raw
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
}
