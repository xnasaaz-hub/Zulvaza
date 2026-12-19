package com.zulvaza.sellercenter.ui.components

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
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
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
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.zulvaza.sellercenter.data.model.FaceLivenessCaptureResult
import com.zulvaza.sellercenter.ui.icons.CameraAlt
import com.zulvaza.sellercenter.ui.icons.FlashOff
import com.zulvaza.sellercenter.ui.icons.FlashOn
import com.zulvaza.sellercenter.ui.icons.Security
import com.zulvaza.sellercenter.ui.theme.ErrorRed
import com.zulvaza.sellercenter.ui.theme.SuccessGreen
import com.zulvaza.sellercenter.ui.theme.WarningAmber
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class LivenessStage {
    ALIGN_FACE,
    ACTIVE_CHALLENGE,
    CAPTURE_STRAIGHT
}

private enum class QualityChipState {
    OK, WARN, BAD, IDLE
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun FaceLivenessScreen(
    onVerified: (FaceLivenessCaptureResult) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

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

    var faceReady by remember { mutableStateOf(false) }
    var isTooCloseOrBad by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableFloatStateOf(0f) }
    var liveHint by remember { mutableStateOf("Position your face inside the oval") }
    var livenessStage by remember { mutableStateOf(LivenessStage.ALIGN_FACE) }
    var livenessMethodPassed by remember { mutableStateOf("") }
    var lastSharpnessScore by remember { mutableDoubleStateOf(0.0) }

    var lightState by remember { mutableStateOf(QualityChipState.IDLE) }
    var centerState by remember { mutableStateOf(QualityChipState.IDLE) }
    var sharpState by remember { mutableStateOf(QualityChipState.IDLE) }
    var eyesState by remember { mutableStateOf(QualityChipState.IDLE) }

    var capturedResult by remember { mutableStateOf<FaceLivenessCaptureResult?>(null) }
    var verificationCompleted by remember { mutableStateOf(false) }
    var isCapturingPhoto by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var retakeNonce by remember { mutableIntStateOf(0) }
    var detectedFaceNorm by remember { mutableStateOf<RectF?>(null) }

    val animatedProgress by animateFloatAsState(
        targetValue = scanProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "faceProgress"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "biometricScanAnim")
    val scanWaveFraction by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "faceScanWave"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotPulse"
    )

    val detector = remember {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.16f)
            .build()
        FaceDetection.getClient(options)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { detector.close() }
        }
    }

    fun resetForRetry(message: String) {
        capturedResult = null
        verificationCompleted = false
        isCapturingPhoto = false
        scanProgress = 0f
        faceReady = false
        isTooCloseOrBad = false
        detectedFaceNorm = null
        lightState = QualityChipState.IDLE
        centerState = QualityChipState.IDLE
        sharpState = QualityChipState.IDLE
        eyesState = QualityChipState.IDLE
        livenessStage = LivenessStage.ALIGN_FACE
        livenessMethodPassed = ""
        liveHint = message
        retakeNonce++
    }

    fun captureStraightPortrait(activeLivenessPassed: Boolean, activeMethod: String, sharpness: Double) {
        val capture = imageCapture ?: return
        if (isCapturingPhoto || capturedResult != null) return
        if (!activeLivenessPassed) {
            liveHint = "Blink once, smile, or turn your head slightly first"
            return
        }
        isCapturingPhoto = true
        liveHint = "Capturing clear biometric portrait..."
        capture.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val originalBmp = faceImageProxyToRotatedBitmap(image)
                    image.close()
                    if (originalBmp == null) {
                        resetForRetry("Could not read camera frame — hold steady")
                        return
                    }
                    detector.process(InputImage.fromBitmap(originalBmp, 0))
                        .addOnSuccessListener(ContextCompat.getMainExecutor(context)) { faces ->
                            if (faces.size > 1) {
                                resetForRetry("Multiple faces detected — only one person allowed")
                                return@addOnSuccessListener
                            }
                            val verifiedFace = faces.firstOrNull()
                            val isClearPortrait = verifiedFace != null &&
                                hasAllFaceLandmarks(verifiedFace) &&
                                abs(verifiedFace.headEulerAngleY) <= 16f &&
                                abs(verifiedFace.headEulerAngleX) <= 16f &&
                                abs(verifiedFace.headEulerAngleZ) <= 15f &&
                                (verifiedFace.leftEyeOpenProbability ?: 0.85f) >= 0.40f &&
                                (verifiedFace.rightEyeOpenProbability ?: 0.85f) >= 0.40f

                            if (!isClearPortrait) {
                                resetForRetry("Look straight with eyes open and hold steady")
                                return@addOnSuccessListener
                            }

                            val originalFullBytes = compressPortraitJpegUnder5Mb(originalBmp)
                            val cropped = cropCrispFacePortrait(originalBmp, verifiedFace.boundingBox)
                            val enhanced = enhancePortraitClarity(cropped)
                            val portraitBytes = compressPortraitJpegUnder5Mb(enhanced)

                            val result = FaceLivenessCaptureResult(
                                portraitJpegBytes = portraitBytes,
                                originalSelfieBytes = originalFullBytes,
                                livenessPassed = true,
                                livenessMethod = activeMethod.ifBlank { "Biometric Liveness" },
                                blurScore = sharpness
                            )
                            capturedResult = result
                            isCapturingPhoto = false
                            verificationCompleted = true
                            onVerified(result)
                        }
                        .addOnFailureListener(ContextCompat.getMainExecutor(context)) {
                            resetForRetry("Face check failed — try again in even lighting")
                        }
                }

                override fun onError(exception: ImageCaptureException) {
                    isCapturingPhoto = false
                    cameraError = exception.message ?: "Unable to capture face photo"
                }
            }
        )
    }

    val primaryColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050A12))
            .systemBarsPadding()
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
                    color = primaryColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.5.dp, primaryColor.copy(alpha = 0.42f)),
                    modifier = Modifier.size(88.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Camera Access Required",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (permissionDenied) {
                        "Front camera permission is needed for live biometric face verification."
                    } else {
                        "Allow camera access to scan your face and verify identity securely."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = onClose,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Cancel", color = Color.White)
                    }
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryColor,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Allow Camera", fontWeight = FontWeight.Bold)
                    }
                }
            }
            return@Box
        }

        if (verificationCompleted && capturedResult != null) {
            val tickScale by animateFloatAsState(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "faceVerifiedTick"
            )
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = SuccessGreen,
                    shape = CircleShape,
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .size(92.dp)
                        .scale(tickScale)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Face verified",
                            tint = Color.White,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Face Verified",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            return@Box
        }

        val previewView = remember {
            PreviewView(context).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        }
        val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }

        DisposableEffect(lifecycleOwner, retakeNonce) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val mainExecutor = ContextCompat.getMainExecutor(context)
            var lastProcessedMs = 0L
            var lastMeteredMs = 0L
            var alignedHoldFrames = 0
            var straightCaptureFrames = 0
            var sawEyesOpenBeforeBlink = false
            var sawEyesClosedDuringBlink = false
            var sawHeadTurned = false
            var sawNeutralSmile = false
            var currentStage = LivenessStage.ALIGN_FACE
            var passedMethod = ""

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
                        .also { it.setSurfaceProvider(previewView.surfaceProvider) }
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
                                if (now - lastProcessedMs < 110L || verificationCompleted || isCapturingPhoto) {
                                    proxy.close()
                                    return@setAnalyzer
                                }
                                lastProcessedMs = now

                                val mediaImage = proxy.image
                                if (mediaImage == null) {
                                    proxy.close()
                                    return@setAnalyzer
                                }
                                val rot = proxy.imageInfo.rotationDegrees
                                val imgW = if (rot == 90 || rot == 270) proxy.height else proxy.width
                                val imgH = if (rot == 90 || rot == 270) proxy.width else proxy.height
                                val quality = evaluateFaceFrameQuality(proxy)
                                val input = InputImage.fromMediaImage(mediaImage, rot)

                                detector.process(input)
                                    .addOnSuccessListener(mainExecutor) { faces ->
                                        if (verificationCompleted || isCapturingPhoto) return@addOnSuccessListener
                                        lastSharpnessScore = quality.sharpness

                                        runCatching {
                                            val cam = boundCamera
                                            if (cam != null) {
                                                val expRange = cam.cameraInfo.exposureState.exposureCompensationRange
                                                val desiredEv = when {
                                                    quality.meanLuma > 192.0 -> -1
                                                    quality.meanLuma < 72.0 -> 1
                                                    else -> 0
                                                }.coerceIn(expRange.lower, expRange.upper)
                                                if (cam.cameraInfo.exposureState.exposureCompensationIndex != desiredEv) {
                                                    cam.cameraControl.setExposureCompensationIndex(desiredEv)
                                                }
                                            }
                                        }

                                        // Update live quality indicators
                                        lightState = when {
                                            quality.meanLuma < 44.0 || quality.meanLuma > 220.0 -> QualityChipState.BAD
                                            quality.meanLuma < 65.0 || quality.meanLuma > 198.0 -> QualityChipState.WARN
                                            else -> QualityChipState.OK
                                        }
                                        sharpState = when {
                                            quality.sharpness >= 5.0 -> QualityChipState.OK
                                            quality.sharpness >= 4.0 -> QualityChipState.WARN
                                            else -> QualityChipState.BAD
                                        }

                                        if (quality.meanLuma < 44.0) {
                                            alignedHoldFrames = 0
                                            straightCaptureFrames = 0
                                            faceReady = false
                                            isTooCloseOrBad = true
                                            detectedFaceNorm = null
                                            centerState = QualityChipState.IDLE
                                            eyesState = QualityChipState.IDLE
                                            scanProgress = 0.05f
                                            liveHint = "Too dark — face brighter light"
                                            return@addOnSuccessListener
                                        }

                                        if (quality.meanLuma > 220.0) {
                                            alignedHoldFrames = 0
                                            straightCaptureFrames = 0
                                            faceReady = false
                                            isTooCloseOrBad = true
                                            detectedFaceNorm = null
                                            centerState = QualityChipState.IDLE
                                            eyesState = QualityChipState.IDLE
                                            scanProgress = 0.08f
                                            liveHint = "Too bright — avoid direct backlight"
                                            return@addOnSuccessListener
                                        }

                                        if (faces.isEmpty()) {
                                            alignedHoldFrames = 0
                                            straightCaptureFrames = 0
                                            faceReady = false
                                            isTooCloseOrBad = false
                                            detectedFaceNorm = null
                                            centerState = QualityChipState.IDLE
                                            eyesState = QualityChipState.IDLE
                                            scanProgress = 0f
                                            liveHint = "Position your face inside the oval"
                                            return@addOnSuccessListener
                                        }

                                        if (faces.size > 1) {
                                            alignedHoldFrames = 0
                                            straightCaptureFrames = 0
                                            faceReady = false
                                            isTooCloseOrBad = true
                                            detectedFaceNorm = null
                                            centerState = QualityChipState.BAD
                                            eyesState = QualityChipState.IDLE
                                            scanProgress = 0.10f
                                            liveHint = "Only one face should be in frame"
                                            return@addOnSuccessListener
                                        }

                                        val face = faces.first()
                                        val box = face.boundingBox
                                        val cx = box.centerX().toFloat() / imgW.coerceAtLeast(1)
                                        val cy = box.centerY().toFloat() / imgH.coerceAtLeast(1)
                                        val sizeFrac = box.width().toFloat() / imgW.coerceAtLeast(1)
                                        val yaw = abs(face.headEulerAngleY)
                                        val pitch = abs(face.headEulerAngleX)
                                        val roll = abs(face.headEulerAngleZ)
                                        val leftEyeOpen = face.leftEyeOpenProbability ?: 0.85f
                                        val rightEyeOpen = face.rightEyeOpenProbability ?: 0.85f
                                        val smileProb = face.smilingProbability ?: 0.1f
                                        val landmarksOk = hasAllFaceLandmarks(face)

                                        eyesState = when {
                                            !landmarksOk -> QualityChipState.BAD
                                            leftEyeOpen >= 0.45f && rightEyeOpen >= 0.45f -> QualityChipState.OK
                                            else -> QualityChipState.WARN
                                        }

                                        val normLeft = 1f - (box.right.toFloat() / imgW.coerceAtLeast(1))
                                        val normRight = 1f - (box.left.toFloat() / imgW.coerceAtLeast(1))
                                        val normTop = box.top.toFloat() / imgH.coerceAtLeast(1)
                                        val normBottom = box.bottom.toFloat() / imgH.coerceAtLeast(1)
                                        detectedFaceNorm = RectF(
                                            normLeft.coerceIn(0f, 1f),
                                            normTop.coerceIn(0f, 1f),
                                            normRight.coerceIn(0f, 1f),
                                            normBottom.coerceIn(0f, 1f)
                                        )

                                        if (now - lastMeteredMs > 1600L) {
                                            lastMeteredMs = now
                                            runCatching {
                                                val cam = boundCamera
                                                if (cam != null) {
                                                    val pt = SurfaceOrientedMeteringPointFactory(1f, 1f)
                                                        .createPoint(cx.coerceIn(0.2f, 0.8f), cy.coerceIn(0.2f, 0.8f))
                                                    val action = FocusMeteringAction.Builder(
                                                        pt,
                                                        FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                                                    )
                                                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                                        .build()
                                                    cam.cameraControl.startFocusAndMetering(action)
                                                }
                                            }
                                        }

                                        // Basic framing & obstruction guard across all stages
                                        when {
                                            sizeFrac > 0.68f -> {
                                                centerState = QualityChipState.WARN
                                                faceReady = false
                                                isTooCloseOrBad = true
                                                liveHint = "Move slightly back from camera"
                                                return@addOnSuccessListener
                                            }
                                            sizeFrac < 0.18f -> {
                                                centerState = QualityChipState.WARN
                                                faceReady = false
                                                isTooCloseOrBad = false
                                                liveHint = "Move closer to fill the oval"
                                                return@addOnSuccessListener
                                            }
                                            cx !in 0.26f..0.74f || cy !in 0.22f..0.76f -> {
                                                centerState = QualityChipState.WARN
                                                faceReady = false
                                                isTooCloseOrBad = false
                                                liveHint = "Center your face inside the oval"
                                                return@addOnSuccessListener
                                            }
                                            !landmarksOk -> {
                                                centerState = QualityChipState.BAD
                                                faceReady = false
                                                isTooCloseOrBad = true
                                                liveHint = "Keep eyes, nose & mouth clearly visible"
                                                return@addOnSuccessListener
                                            }
                                            else -> {
                                                centerState = QualityChipState.OK
                                            }
                                        }

                                        when (currentStage) {
                                            LivenessStage.ALIGN_FACE -> {
                                                if (yaw > 13f || pitch > 13f || roll > 13f) {
                                                    alignedHoldFrames = 0
                                                    faceReady = false
                                                    isTooCloseOrBad = false
                                                    scanProgress = 0.16f
                                                    liveHint = "Look straight ahead at the camera"
                                                } else {
                                                    alignedHoldFrames++
                                                    faceReady = true
                                                    isTooCloseOrBad = false
                                                    scanProgress = (0.18f + alignedHoldFrames * 0.08f).coerceAtMost(0.34f)
                                                    liveHint = "Great! Starting liveness check..."
                                                    if (alignedHoldFrames >= 2) {
                                                        currentStage = LivenessStage.ACTIVE_CHALLENGE
                                                        livenessStage = LivenessStage.ACTIVE_CHALLENGE
                                                        sawEyesOpenBeforeBlink = leftEyeOpen >= 0.50f && rightEyeOpen >= 0.50f
                                                        sawEyesClosedDuringBlink = false
                                                        sawHeadTurned = false
                                                        sawNeutralSmile = smileProb < 0.35f
                                                    }
                                                }
                                            }

                                            LivenessStage.ACTIVE_CHALLENGE -> {
                                                faceReady = true
                                                isTooCloseOrBad = false
                                                scanProgress = 0.56f

                                                // Active Blink check: Open -> Closed -> Open
                                                if (leftEyeOpen >= 0.50f && rightEyeOpen >= 0.50f) {
                                                    if (sawEyesClosedDuringBlink) {
                                                        passedMethod = "Blink Verified"
                                                        livenessMethodPassed = passedMethod
                                                        currentStage = LivenessStage.CAPTURE_STRAIGHT
                                                        livenessStage = LivenessStage.CAPTURE_STRAIGHT
                                                        straightCaptureFrames = 0
                                                        scanProgress = 0.72f
                                                        liveHint = "Liveness confirmed! Hold straight..."
                                                        return@addOnSuccessListener
                                                    }
                                                    sawEyesOpenBeforeBlink = true
                                                } else if (sawEyesOpenBeforeBlink && leftEyeOpen < 0.34f && rightEyeOpen < 0.34f) {
                                                    sawEyesClosedDuringBlink = true
                                                    scanProgress = 0.65f
                                                    liveHint = "Now open both eyes"
                                                    return@addOnSuccessListener
                                                }

                                                // Active Smile check: Neutral -> Smile
                                                if (smileProb < 0.35f) {
                                                    sawNeutralSmile = true
                                                } else if (sawNeutralSmile && smileProb >= 0.65f && yaw <= 12f) {
                                                    passedMethod = "Smile Verified"
                                                    livenessMethodPassed = passedMethod
                                                    currentStage = LivenessStage.CAPTURE_STRAIGHT
                                                    livenessStage = LivenessStage.CAPTURE_STRAIGHT
                                                    straightCaptureFrames = 0
                                                    scanProgress = 0.72f
                                                    liveHint = "Smile confirmed! Hold straight..."
                                                    return@addOnSuccessListener
                                                }

                                                // Active Head Motion check: Turn >= 12° -> Return <= 9°
                                                if (yaw >= 12f) {
                                                    sawHeadTurned = true
                                                    scanProgress = 0.66f
                                                    liveHint = "Now look straight back at the camera"
                                                } else if (sawHeadTurned && yaw <= 9f) {
                                                    passedMethod = "Head Motion Verified"
                                                    livenessMethodPassed = passedMethod
                                                    currentStage = LivenessStage.CAPTURE_STRAIGHT
                                                    livenessStage = LivenessStage.CAPTURE_STRAIGHT
                                                    straightCaptureFrames = 0
                                                    scanProgress = 0.72f
                                                    liveHint = "Motion confirmed! Hold still..."
                                                } else {
                                                    liveHint = "Blink, smile, or turn head slightly"
                                                }
                                            }

                                            LivenessStage.CAPTURE_STRAIGHT -> {
                                                when {
                                                    yaw > 12f || pitch > 12f || roll > 12f -> {
                                                        straightCaptureFrames = 0
                                                        faceReady = false
                                                        liveHint = "Look straight ahead at the camera"
                                                    }
                                                    leftEyeOpen < 0.42f || rightEyeOpen < 0.42f -> {
                                                        straightCaptureFrames = 0
                                                        faceReady = false
                                                        liveHint = "Keep both eyes clearly open"
                                                    }
                                                    quality.sharpness < 4.2 -> {
                                                        straightCaptureFrames = (straightCaptureFrames - 1).coerceAtLeast(0)
                                                        faceReady = false
                                                        liveHint = "Hold still — image slightly blurry"
                                                    }
                                                    else -> {
                                                        straightCaptureFrames++
                                                        faceReady = true
                                                        val p = (0.72f + (straightCaptureFrames / 3f) * 0.28f).coerceIn(0.72f, 1f)
                                                        scanProgress = p
                                                        liveHint = if (p >= 1f) {
                                                            "Capturing biometric portrait..."
                                                        } else {
                                                            "Hold steady... ${(p * 100).roundToInt()}%"
                                                        }
                                                        if (straightCaptureFrames >= 3) {
                                                            captureStraightPortrait(
                                                                activeLivenessPassed = true,
                                                                activeMethod = passedMethod,
                                                                sharpness = quality.sharpness
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .addOnCompleteListener {
                                        proxy.close()
                                    }
                            }
                        }

                    imageCapture = capture
                    cameraProvider.unbindAll()
                    val camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_FRONT_CAMERA,
                        preview,
                        capture,
                        analysis
                    )
                    boundCamera = camera
                    runCatching {
                        val pt = SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(0.5f, 0.44f)
                        val action = FocusMeteringAction.Builder(
                            pt,
                            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                        )
                            .setAutoCancelDuration(3, TimeUnit.SECONDS)
                            .build()
                        camera.cameraControl.startFocusAndMetering(action)
                    }
                } catch (e: Exception) {
                    cameraError = e.message ?: "Unable to start front camera"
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

        val targetRingColor = when {
            isTooCloseOrBad -> ErrorRed
            livenessStage == LivenessStage.CAPTURE_STRAIGHT && faceReady -> SuccessGreen
            faceReady -> primaryColor
            else -> primaryColor.copy(alpha = 0.90f)
        }
        val ringColor by animateColorAsState(
            targetValue = targetRingColor,
            animationSpec = tween(220),
            label = "faceRingColor"
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val ovalW = min(size.width * 0.70f, size.height * 0.40f)
            val ovalH = ovalW * 1.28f
            val left = (size.width - ovalW) / 2f
            val top = (size.height - ovalH) / 2f - size.height * 0.085f
            val ovalCx = left + ovalW / 2f
            val ovalCy = top + ovalH / 2f
            val ovalRect = Rect(left, top, left + ovalW, top + ovalH)
            val ovalPath = Path().apply { addOval(ovalRect) }

            // Dark biometric mask outside oval aperture
            clipPath(ovalPath, clipOp = ClipOp.Difference) {
                drawRect(Color(0xFF050A12).copy(alpha = 0.84f))
            }

            // Subtle scanning wave inside oval aperture
            if (!isCapturingPhoto) {
                clipPath(ovalPath) {
                    val waveY = top + ovalH * scanWaveFraction
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                ringColor.copy(alpha = 0.22f),
                                ringColor.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            startY = waveY - 36.dp.toPx(),
                            endY = waveY + 18.dp.toPx()
                        ),
                        topLeft = Offset(left, waveY - 36.dp.toPx()),
                        size = Size(ovalW, 54.dp.toPx())
                    )
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, ringColor.copy(alpha = 0.82f), Color.Transparent)
                        ),
                        start = Offset(left + 12.dp.toPx(), waveY),
                        end = Offset(left + ovalW - 12.dp.toPx(), waveY),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Base oval track
            drawOval(
                color = Color.White.copy(alpha = 0.20f),
                topLeft = Offset(left, top),
                size = Size(ovalW, ovalH),
                style = Stroke(width = 3.dp.toPx())
            )

            // Biometric radar tick marks outside oval ring
            val tickCount = 36
            val padOuter = 13.dp.toPx()
            val rxBase = ovalW / 2f + padOuter
            val ryBase = ovalH / 2f + padOuter
            for (i in 0 until tickCount) {
                val frac = i.toFloat() / tickCount
                val angle = -PI / 2.0 + frac * 2.0 * PI
                val lit = frac <= animatedProgress
                val tickLen = if (i % 3 == 0) 7.dp.toPx() else 3.5.dp.toPx()
                val startX = ovalCx + (rxBase * cos(angle)).toFloat()
                val startY = ovalCy + (ryBase * sin(angle)).toFloat()
                val endX = ovalCx + ((rxBase + tickLen) * cos(angle)).toFloat()
                val endY = ovalCy + ((ryBase + tickLen) * sin(angle)).toFloat()
                drawLine(
                    color = if (lit) ringColor else Color.White.copy(alpha = 0.22f),
                    start = Offset(startX, startY),
                    end = Offset(endX, endY),
                    strokeWidth = if (i % 3 == 0) 2.2.dp.toPx() else 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Smooth outer progress arc
            val arcPad = 6.dp.toPx()
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = Offset(left - arcPad, top - arcPad),
                size = Size(ovalW + arcPad * 2f, ovalH + arcPad * 2f),
                style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Corner lock brackets around live detected face box
            val fRect = detectedFaceNorm
            if (fRect != null && faceReady) {
                val fx1 = (fRect.left * size.width).coerceIn(left + 6.dp.toPx(), left + ovalW - 6.dp.toPx())
                val fy1 = (fRect.top * size.height).coerceIn(top + 6.dp.toPx(), top + ovalH - 6.dp.toPx())
                val fx2 = (fRect.right * size.width).coerceIn(left + 6.dp.toPx(), left + ovalW - 6.dp.toPx())
                val fy2 = (fRect.bottom * size.height).coerceIn(top + 6.dp.toPx(), top + ovalH - 6.dp.toPx())
                val corner = 14.dp.toPx()
                val strokeW = 2.4.dp.toPx()
                val bracketColor = if (livenessStage == LivenessStage.CAPTURE_STRAIGHT) SuccessGreen else ringColor
                if (fx2 - fx1 > 34f && fy2 - fy1 > 34f) {
                    drawLine(bracketColor, Offset(fx1, fy1 + corner), Offset(fx1, fy1), strokeW, StrokeCap.Round)
                    drawLine(bracketColor, Offset(fx1, fy1), Offset(fx1 + corner, fy1), strokeW, StrokeCap.Round)
                    drawLine(bracketColor, Offset(fx2 - corner, fy1), Offset(fx2, fy1), strokeW, StrokeCap.Round)
                    drawLine(bracketColor, Offset(fx2, fy1), Offset(fx2, fy1 + corner), strokeW, StrokeCap.Round)
                    drawLine(bracketColor, Offset(fx1, fy2 - corner), Offset(fx1, fy2), strokeW, StrokeCap.Round)
                    drawLine(bracketColor, Offset(fx1, fy2), Offset(fx1 + corner, fy2), strokeW, StrokeCap.Round)
                    drawLine(bracketColor, Offset(fx2 - corner, fy2), Offset(fx2, fy2), strokeW, StrokeCap.Round)
                    drawLine(bracketColor, Offset(fx2, fy2), Offset(fx2, fy2 - corner), strokeW, StrokeCap.Round)
                }
            }
        }

        // Top Biometric Header HUD
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .testTag("face_liveness_close")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close face scanner", tint = Color.White)
            }

            Surface(
                color = Color(0xFF0B1220).copy(alpha = 0.88f),
                shape = CircleShape,
                border = BorderStroke(1.dp, ringColor.copy(alpha = 0.52f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(ringColor.copy(alpha = pulseAlpha))
                    )
                    Text(
                        text = when (livenessStage) {
                            LivenessStage.ALIGN_FACE -> "FACE ALIGN"
                            LivenessStage.ACTIVE_CHALLENGE -> "LIVENESS CHECK"
                            LivenessStage.CAPTURE_STRAIGHT -> "CAPTURING"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1
                    )
                }
            }

            Surface(
                color = Color(0xFF0B1220).copy(alpha = 0.72f),
                shape = CircleShape,
                border = BorderStroke(
                    1.dp,
                    when (lightState) {
                        QualityChipState.OK -> SuccessGreen.copy(alpha = 0.6f)
                        QualityChipState.WARN -> WarningAmber.copy(alpha = 0.6f)
                        QualityChipState.BAD -> ErrorRed.copy(alpha = 0.6f)
                        QualityChipState.IDLE -> Color.White.copy(alpha = 0.22f)
                    }
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (lightState == QualityChipState.BAD) Icons.Default.FlashOff else Icons.Default.FlashOn,
                        contentDescription = "Lighting quality",
                        tint = when (lightState) {
                            QualityChipState.OK -> SuccessGreen
                            QualityChipState.WARN -> WarningAmber
                            QualityChipState.BAD -> ErrorRed
                            QualityChipState.IDLE -> Color.White.copy(alpha = 0.75f)
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Bottom Glassy Biometric HUD Card
        Surface(
            color = Color(0xFF0B1220).copy(alpha = 0.90f),
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            shadowElevation = 12.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 3-Step Biometric Progress Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    LivenessStageNode(
                        label = "Align",
                        done = livenessStage.ordinal > LivenessStage.ALIGN_FACE.ordinal,
                        active = livenessStage == LivenessStage.ALIGN_FACE,
                        accent = primaryColor
                    )
                    LivenessStageConnector(
                        filled = livenessStage.ordinal > LivenessStage.ALIGN_FACE.ordinal,
                        accent = SuccessGreen
                    )
                    LivenessStageNode(
                        label = "Liveness",
                        done = livenessStage.ordinal > LivenessStage.ACTIVE_CHALLENGE.ordinal,
                        active = livenessStage == LivenessStage.ACTIVE_CHALLENGE,
                        accent = primaryColor
                    )
                    LivenessStageConnector(
                        filled = livenessStage.ordinal > LivenessStage.ACTIVE_CHALLENGE.ordinal,
                        accent = SuccessGreen
                    )
                    LivenessStageNode(
                        label = "Capture",
                        done = verificationCompleted,
                        active = livenessStage == LivenessStage.CAPTURE_STRAIGHT,
                        accent = SuccessGreen
                    )
                }

                // Live Guidance Headline
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isCapturingPhoto) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = SuccessGreen
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = if (livenessStage == LivenessStage.CAPTURE_STRAIGHT && faceReady) {
                                Icons.Default.Security
                            } else {
                                Icons.Default.Face
                            },
                            contentDescription = null,
                            tint = ringColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = cameraError ?: liveHint,
                        color = when {
                            cameraError != null || isTooCloseOrBad -> Color(0xFFFCA5A5)
                            livenessStage == LivenessStage.CAPTURE_STRAIGHT && faceReady -> Color(0xFF86EFAC)
                            else -> Color.White
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Compact Live Biometric Quality Indicators
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FaceQualityChip(label = "Light", state = lightState, modifier = Modifier.weight(1f))
                    FaceQualityChip(label = "Center", state = centerState, modifier = Modifier.weight(1f))
                    FaceQualityChip(label = "Sharp", state = sharpState, modifier = Modifier.weight(1f))
                    FaceQualityChip(label = "Eyes", state = eyesState, modifier = Modifier.weight(1f))
                }

                // Smooth Manual Capture Button once active liveness is confirmed
                AnimatedVisibility(
                    visible = livenessStage == LivenessStage.CAPTURE_STRAIGHT,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut()
                ) {
                    Button(
                        onClick = {
                            captureStraightPortrait(
                                activeLivenessPassed = true,
                                activeMethod = livenessMethodPassed,
                                sharpness = lastSharpnessScore
                            )
                        },
                        enabled = !isCapturingPhoto && imageCapture != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SuccessGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("face_manual_capture_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isCapturingPhoto) "Capturing..." else "Capture Portrait Now",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LivenessStageNode(
    label: String,
    done: Boolean,
    active: Boolean,
    accent: Color
) {
    val dotColor by animateColorAsState(
        targetValue = when {
            done -> SuccessGreen
            active -> accent
            else -> Color.White.copy(alpha = 0.24f)
        },
        label = "livenessNode_$label"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(dotColor),
            contentAlignment = Alignment.Center
        ) {
            if (done) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            } else if (active) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
        Text(
            text = label,
            color = if (done || active) Color.White else Color.White.copy(alpha = 0.45f),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (active || done) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun LivenessStageConnector(
    filled: Boolean,
    accent: Color
) {
    val color by animateColorAsState(
        targetValue = if (filled) accent else Color.White.copy(alpha = 0.18f),
        label = "livenessConnector"
    )
    Box(
        modifier = Modifier
            .padding(horizontal = 8.dp)
            .width(24.dp)
            .height(2.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun FaceQualityChip(
    label: String,
    state: QualityChipState,
    modifier: Modifier = Modifier
) {
    val indicatorColor = when (state) {
        QualityChipState.OK -> SuccessGreen
        QualityChipState.WARN -> WarningAmber
        QualityChipState.BAD -> ErrorRed
        QualityChipState.IDLE -> Color.White.copy(alpha = 0.35f)
    }
    Surface(
        color = Color.White.copy(alpha = if (state == QualityChipState.OK) 0.12f else 0.06f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, indicatorColor.copy(alpha = if (state == QualityChipState.IDLE) 0.18f else 0.55f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(indicatorColor)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = if (state == QualityChipState.IDLE) Color.White.copy(alpha = 0.65f) else Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class FaceFrameQuality(
    val meanLuma: Double,
    val sharpness: Double
)

private fun hasAllFaceLandmarks(face: Face): Boolean {
    return face.getLandmark(FaceLandmark.LEFT_EYE) != null &&
        face.getLandmark(FaceLandmark.RIGHT_EYE) != null &&
        face.getLandmark(FaceLandmark.NOSE_BASE) != null &&
        face.getLandmark(FaceLandmark.MOUTH_BOTTOM) != null
}

private fun evaluateFaceFrameQuality(proxy: ImageProxy): FaceFrameQuality {
    val plane = proxy.planes.firstOrNull() ?: return FaceFrameQuality(120.0, 10.0)
    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val w = proxy.width
    val h = proxy.height
    var sum = 0L
    var edgeSum = 0L
    var count = 0
    val stepX = (w / 18).coerceAtLeast(3)
    val stepY = (h / 18).coerceAtLeast(3)
    val startY = h / 4
    val endY = (3 * h / 4) - stepY
    val startX = w / 4
    val endX = (3 * w / 4) - stepX
    for (y in startY until endY step stepY) {
        val rowOff = y * rowStride
        val nextRowOff = (y + stepY) * rowStride
        for (x in startX until endX step stepX) {
            val idx = rowOff + x
            val rightIdx = rowOff + x + stepX
            val downIdx = nextRowOff + x
            if (idx in 0 until buffer.limit() && rightIdx in 0 until buffer.limit() && downIdx in 0 until buffer.limit()) {
                val p = buffer.get(idx).toInt() and 0xFF
                val pr = buffer.get(rightIdx).toInt() and 0xFF
                val pd = buffer.get(downIdx).toInt() and 0xFF
                sum += p
                edgeSum += (abs(p - pr) + abs(p - pd))
                count++
            }
        }
    }
    return if (count > 0) {
        FaceFrameQuality(
            meanLuma = sum.toDouble() / count,
            sharpness = edgeSum.toDouble() / count
        )
    } else {
        FaceFrameQuality(120.0, 10.0)
    }
}

private fun faceImageProxyToRotatedBitmap(image: ImageProxy): Bitmap? {
    val buffer = image.planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val rot = image.imageInfo.rotationDegrees
    val matrix = Matrix().apply {
        if (rot != 0) postRotate(rot.toFloat())
        postScale(-1f, 1f)
    }
    return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
}

private fun cropCrispFacePortrait(source: Bitmap, faceBox: android.graphics.Rect?): Bitmap {
    val w = source.width
    val h = source.height
    if (faceBox == null || w <= 0 || h <= 0) {
        val side = min(w, h)
        val left = ((w - side) / 2).coerceAtLeast(0)
        val top = ((h - side) / 2).coerceAtLeast(0)
        return Bitmap.createBitmap(source, left, top, side.coerceAtLeast(1), side.coerceAtLeast(1))
    }
    val boxSize = max(faceBox.width(), faceBox.height())
    val targetSide = (boxSize * 1.9f).roundToInt().coerceIn(240, min(w, h))
    val cx = faceBox.centerX()
    val cy = (faceBox.centerY() - boxSize * 0.05f).roundToInt()
    val left = (cx - targetSide / 2).coerceIn(0, (w - targetSide).coerceAtLeast(0))
    val top = (cy - targetSide / 2).coerceIn(0, (h - targetSide).coerceAtLeast(0))
    val cropW = targetSide.coerceAtMost(w - left).coerceAtLeast(1)
    val cropH = targetSide.coerceAtMost(h - top).coerceAtLeast(1)
    return Bitmap.createBitmap(source, left, top, cropW, cropH)
}

private fun enhancePortraitClarity(source: Bitmap): Bitmap {
    return try {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(out)
        val contrast = 1.06f
        val translate = (-0.5f * contrast + 0.5f) * 255f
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

private fun compressPortraitJpegUnder5Mb(source: Bitmap): ByteArray {
    val maxDim = 1200
    val scale = minOf(maxDim.toFloat() / max(source.width, 1), maxDim.toFloat() / max(source.height, 1), 1f)
    val resized = if (scale < 1f) {
        Bitmap.createScaledBitmap(
            source,
            (source.width * scale).roundToInt().coerceAtLeast(1),
            (source.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
    } else {
        source
    }
    var quality = 94
    var bytes: ByteArray
    do {
        val baos = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        bytes = baos.toByteArray()
        quality -= 8
    } while (bytes.size > 4_800_000 && quality >= 50)
    return bytes
}
