package com.zulvaza.sellercenter.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.zulvaza.sellercenter.ui.icons.Logout
import com.zulvaza.sellercenter.ui.icons.Badge
import com.zulvaza.sellercenter.ui.icons.CalendarMonth
import com.zulvaza.sellercenter.ui.icons.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import com.zulvaza.sellercenter.ui.icons.Error
import androidx.compose.material.icons.filled.Face
import com.zulvaza.sellercenter.ui.icons.LocationCity
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import com.zulvaza.sellercenter.ui.icons.Storefront
import com.zulvaza.sellercenter.ui.icons.DeleteForever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zulvaza.sellercenter.R
import com.zulvaza.sellercenter.data.model.FaceLivenessCaptureResult
import com.zulvaza.sellercenter.data.model.FaceMatchReport
import com.zulvaza.sellercenter.data.model.FaceMatchVerdict
import com.zulvaza.sellercenter.data.model.SellerIdentityDetails
import com.zulvaza.sellercenter.data.model.SellerStore
import com.zulvaza.sellercenter.data.model.SellerVerification
import com.zulvaza.sellercenter.data.model.VerificationStatus
import com.zulvaza.sellercenter.ui.components.CnicDualScannerScreen
import com.zulvaza.sellercenter.ui.components.FaceLivenessScreen
import com.zulvaza.sellercenter.ui.components.ImageCropDialog
import com.zulvaza.sellercenter.ui.components.LocationGpsSection
import com.zulvaza.sellercenter.ui.components.SignedRemoteImage
import com.zulvaza.sellercenter.ui.components.StoreUsernameField
import com.zulvaza.sellercenter.ui.components.StoreUsernameUiState
import com.zulvaza.sellercenter.ui.components.ZulvazaFieldShape
import com.zulvaza.sellercenter.ui.components.zulvazaOutlinedFieldColors
import com.zulvaza.sellercenter.ui.icons.Security
import com.zulvaza.sellercenter.ui.state.CnicOcrBackgroundState
import com.zulvaza.sellercenter.ui.state.CnicOcrStatus
import com.zulvaza.sellercenter.ui.theme.ErrorRed
import com.zulvaza.sellercenter.ui.theme.ErrorRedLight
import com.zulvaza.sellercenter.ui.theme.ErrorRedSoft
import com.zulvaza.sellercenter.ui.theme.SuccessGreen
import com.zulvaza.sellercenter.ui.theme.SuccessGreenLight
import com.zulvaza.sellercenter.ui.theme.WarningAmber
import com.zulvaza.sellercenter.ui.theme.statusForeground
import com.zulvaza.sellercenter.ui.theme.statusSoftContainer
import com.zulvaza.sellercenter.util.BiometricCryptoVault
import com.zulvaza.sellercenter.util.CnicMatchValidationResult
import com.zulvaza.sellercenter.util.CnicMatchValidator
import com.zulvaza.sellercenter.util.CnicVisualTransformation
import com.zulvaza.sellercenter.util.FaceVerificationEngine
import com.zulvaza.sellercenter.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun VerificationScreen(
    verification: SellerVerification,
    store: SellerStore?,
    cnicOcrState: CnicOcrBackgroundState,
    canNavigateBack: Boolean,
    isBusy: Boolean,
    usernameConflictNonce: Int = 0,
    resolveDocUrl: (String) -> String?,
    resolveFaceUrl: (String) -> String?,
    resolveStoreMedia: (String?) -> String?,
    onUploadCnic: suspend (ByteArray, String) -> String,
    onProcessCnicOcrBackground: (ByteArray?, ByteArray?, Boolean, String, String) -> Unit,
    onVerifyCnicMatchWithBackend: suspend (String, String, String, String, String, String) -> CnicMatchValidationResult,
    onUploadFacePhoto: suspend (ByteArray) -> String,
    onSaveBiometricToVault: (String, ByteArray) -> Unit = { _, _ -> },
    onSecureDeleteBiometrics: () -> Unit = {},
    onUploadStoreMediaBytes: suspend (ByteArray, String, String, String?, (Float) -> Unit) -> String,
    onCheckStoreUsername: suspend (String) -> String,
    onSubmit: (SellerIdentityDetails, SellerStore?) -> Unit,
    onToast: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    onSignOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(1) }

    // Sub-screen overlays inside wizard
    var showDualCnicScanner by remember { mutableStateOf(false) }
    var cnicRescanStartSide by remember { mutableStateOf<String?>(null) }
    var showFaceScanner by remember { mutableStateOf(false) }
    var isUploadingCnic by remember { mutableStateOf(false) }
    var isUploadingFace by remember { mutableStateOf(false) }

    // Store crop target for Step 5
    var cropStoreTarget by remember { mutableStateOf<Pair<Boolean, Uri>?>(null) }
    var uploadingStoreLogo by remember { mutableStateOf(false) }
    var uploadingStoreBanner by remember { mutableStateOf(false) }

    // OCR state & local preview bytes
    var frontScanOcrText by remember(verification) {
        mutableStateOf(verification.details.ocrFrontText.takeIf { it.isNotBlank() })
    }
    var backScanOcrText by remember(verification) {
        mutableStateOf(verification.details.ocrBackText.takeIf { it.isNotBlank() })
    }
    var ocrAppliedForScan by remember { mutableStateOf(false) }
    var localFrontBytes by remember { mutableStateOf<ByteArray?>(null) }
    var localFrontOriginalBytes by remember { mutableStateOf<ByteArray?>(null) }
    var localBackBytes by remember { mutableStateOf<ByteArray?>(null) }
    var localBackOriginalBytes by remember { mutableStateOf<ByteArray?>(null) }
    var localFaceBytes by remember { mutableStateOf<ByteArray?>(null) }
    var localSelfieOriginalBytes by remember { mutableStateOf<ByteArray?>(null) }
    var frontQualitySummary by remember { mutableStateOf("") }
    var backQualitySummary by remember { mutableStateOf("") }
    var faceLivenessMethod by remember { mutableStateOf("") }
    var faceMatchReport by remember { mutableStateOf<FaceMatchReport?>(null) }
    var isCheckingFaceMatch by remember { mutableStateOf(false) }
    var vaultWipedManually by remember { mutableStateOf(false) }
    var showSecureWipeConfirm by remember { mutableStateOf(false) }
    var scanMismatches by remember { mutableStateOf<List<String>>(emptyList()) }

    // Date picker target ("dob", "issue", or "expiry")
    var datePickerTarget by remember { mutableStateOf<String?>(null) }

    val initial = verification.details
    var fullName by remember(verification) { mutableStateOf(initial.fullName) }
    var cnicDigits by remember(verification) { mutableStateOf(Formatters.sanitizeCnicDigits(initial.cnic)) }
    var gender by remember(verification) { mutableStateOf(initial.gender.ifBlank { "male" }) }
    var dateOfBirth by remember(verification) { mutableStateOf(initial.dateOfBirth) }
    var issueDate by remember(verification) { mutableStateOf(initial.issueDate) }
    var expiryDate by remember(verification) { mutableStateOf(initial.expiryDate) }
    var cnicFrontPath by remember(verification) { mutableStateOf(initial.cnicFront) }
    var cnicBackPath by remember(verification) { mutableStateOf(initial.cnicBack) }
    var facePhotoPath by remember(verification) { mutableStateOf(initial.facePhoto) }

    var userEditedName by remember(verification) { mutableStateOf(false) }
    var userEditedCnic by remember(verification) { mutableStateOf(false) }
    var userEditedDob by remember(verification) { mutableStateOf(false) }
    var userEditedIssue by remember(verification) { mutableStateOf(false) }
    var userEditedExpiry by remember(verification) { mutableStateOf(false) }
    var userEditedGender by remember(verification) { mutableStateOf(false) }

    // Contact (Step 4) & Location (Step 5)
    var phoneDigits by remember(verification) { mutableStateOf(Formatters.formatLocalPakistanPhone(initial.phone)) }
    var whatsappDigits10 by remember(verification) { mutableStateOf(Formatters.stripPakistanPrefix(initial.whatsapp)) }
    var city by remember(verification) { mutableStateOf(initial.city) }
    var street by remember(verification) { mutableStateOf(initial.street) }
    var state by remember(verification) { mutableStateOf(initial.state) }
    var address by remember(verification) { mutableStateOf(initial.address) }
    var address2 by remember(verification) { mutableStateOf(initial.address2) }
    var zipCode by remember(verification) { mutableStateOf(initial.zipCode) }
    var latitude by remember(verification) { mutableStateOf<Double?>(initial.latitude) }
    var longitude by remember(verification) { mutableStateOf<Double?>(initial.longitude) }
    var genderExpanded by remember { mutableStateOf(false) }

    // Apply OCR extraction automatically (English & Urdu CNIC) without locking out partial side updates
    LaunchedEffect(cnicOcrState.status, cnicOcrState.extracted, cnicOcrState.frontText, cnicOcrState.backText) {
        if (cnicOcrState.status == CnicOcrStatus.COMPLETED) {
            if (cnicOcrState.frontText.isNotBlank()) frontScanOcrText = cnicOcrState.frontText
            if (cnicOcrState.backText.isNotBlank()) backScanOcrText = cnicOcrState.backText
            val ex = cnicOcrState.extracted
            val normalizedCnic = CnicMatchValidator.normalizeUrduDigits(ex.cnicDigits).filter { it.isDigit() }
            if (ex.fullName.isNotBlank() && (!userEditedName || fullName.isBlank())) fullName = ex.fullName
            if (normalizedCnic.length == 13 && (!userEditedCnic || cnicDigits.length != 13)) cnicDigits = normalizedCnic
            if (ex.dateOfBirth.isNotBlank() && (!userEditedDob || dateOfBirth.isBlank())) dateOfBirth = CnicMatchValidator.normalizeUrduDigits(ex.dateOfBirth)
            if (ex.issueDate.isNotBlank() && (!userEditedIssue || issueDate.isBlank())) issueDate = CnicMatchValidator.normalizeUrduDigits(ex.issueDate)
            if (ex.expiryDate.isNotBlank() && (!userEditedExpiry || expiryDate.isBlank())) expiryDate = CnicMatchValidator.normalizeUrduDigits(ex.expiryDate)
            if (ex.gender.isNotBlank() && !userEditedGender) gender = ex.gender
            if (ex.address.isNotBlank() && address.isBlank()) address = ex.address
        }
    }

    // Store setup (Step 6)
    var shopName by remember(store) { mutableStateOf(store?.shopName.orEmpty()) }
    var shopSlug by remember(store) { mutableStateOf(store?.slug.orEmpty()) }
    var usernameManuallyEdited by remember(store) { mutableStateOf(!store?.slug.isNullOrBlank()) }
    var usernameUiState by remember { mutableStateOf(StoreUsernameUiState()) }
    var shopBio by remember(store) { mutableStateOf(store?.bio.orEmpty()) }
    var shopIntro by remember(store) { mutableStateOf(store?.introduction.orEmpty()) }
    var shopLogoPath by remember(store) { mutableStateOf(store?.logoPath) }
    var shopBannerPath by remember(store) { mutableStateOf(store?.bannerPath) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) cropStoreTarget = true to uri
    }

    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) cropStoreTarget = false to uri
    }

    BackHandler {
        when {
            showDualCnicScanner -> showDualCnicScanner = false
            showFaceScanner -> showFaceScanner = false
            cropStoreTarget != null -> cropStoreTarget = null
            step > 1 -> step -= 1
            canNavigateBack -> onBack()
        }
    }

    if (showDualCnicScanner) {
        CnicDualScannerScreen(
            startOnSide = cnicRescanStartSide,
            onCompleted = { dual ->
                showDualCnicScanner = false
                cnicRescanStartSide = null
                vaultWipedManually = false
                localFrontBytes = dual.front.jpegBytes
                localFrontOriginalBytes = dual.front.originalJpegBytes
                localBackBytes = dual.back.jpegBytes
                localBackOriginalBytes = dual.back.originalJpegBytes
                frontQualitySummary = dual.front.qualitySummary
                backQualitySummary = dual.back.qualitySummary
                frontScanOcrText = null
                backScanOcrText = null
                userEditedName = false
                userEditedCnic = false
                userEditedDob = false
                userEditedIssue = false
                userEditedExpiry = false
                userEditedGender = false
                scanMismatches = emptyList()
                onSaveBiometricToVault(BiometricCryptoVault.SLOT_CNIC_FRONT_ORIGINAL, dual.front.originalJpegBytes)
                onSaveBiometricToVault(BiometricCryptoVault.SLOT_CNIC_BACK_ORIGINAL, dual.back.originalJpegBytes)

                isUploadingCnic = true
                scope.launch {
                    try {
                        val frontPath = onUploadCnic(dual.front.jpegBytes, "front")
                        val backPath = onUploadCnic(dual.back.jpegBytes, "back")
                        cnicFrontPath = frontPath
                        cnicBackPath = backPath
                        onProcessCnicOcrBackground(
                            dual.front.jpegBytes,
                            dual.back.jpegBytes,
                            dual.front.hasDetectedFace,
                            frontPath,
                            backPath
                        )
                        onToast("CNIC scan encrypted & uploaded", false)
                    } catch (e: Exception) {
                        onToast(e.message ?: "Failed to upload CNIC images", true)
                    } finally {
                        isUploadingCnic = false
                    }
                }
            },
            onSingleSideCompleted = { side, captured ->
                showDualCnicScanner = false
                cnicRescanStartSide = null
                vaultWipedManually = false
                val isFront = side.equals("Front", ignoreCase = true)
                if (isFront) {
                    localFrontBytes = captured.jpegBytes
                    localFrontOriginalBytes = captured.originalJpegBytes
                    frontQualitySummary = captured.qualitySummary
                    frontScanOcrText = null
                    userEditedName = false
                    userEditedCnic = false
                    userEditedDob = false
                    userEditedIssue = false
                    userEditedExpiry = false
                    userEditedGender = false
                    onSaveBiometricToVault(BiometricCryptoVault.SLOT_CNIC_FRONT_ORIGINAL, captured.originalJpegBytes)
                } else {
                    localBackBytes = captured.jpegBytes
                    localBackOriginalBytes = captured.originalJpegBytes
                    backQualitySummary = captured.qualitySummary
                    backScanOcrText = null
                    onSaveBiometricToVault(BiometricCryptoVault.SLOT_CNIC_BACK_ORIGINAL, captured.originalJpegBytes)
                }
                scanMismatches = emptyList()

                isUploadingCnic = true
                scope.launch {
                    try {
                        if (isFront) {
                            val frontPath = onUploadCnic(captured.jpegBytes, "front")
                            cnicFrontPath = frontPath
                            onProcessCnicOcrBackground(
                                captured.jpegBytes,
                                localBackBytes,
                                captured.hasDetectedFace,
                                frontPath,
                                cnicBackPath
                            )
                        } else {
                            val backPath = onUploadCnic(captured.jpegBytes, "back")
                            cnicBackPath = backPath
                            onProcessCnicOcrBackground(
                                localFrontBytes,
                                captured.jpegBytes,
                                cnicOcrState.frontFaceDetected,
                                cnicFrontPath,
                                backPath
                            )
                        }
                        onToast("CNIC scan complete", false)
                    } catch (e: Exception) {
                        onToast(e.message ?: "Failed to upload CNIC image", true)
                    } finally {
                        isUploadingCnic = false
                    }
                }
            },
            onClose = {
                showDualCnicScanner = false
                cnicRescanStartSide = null
            }
        )
        return
    }

    if (showFaceScanner) {
        FaceLivenessScreen(
            onVerified = { capture: FaceLivenessCaptureResult ->
                showFaceScanner = false
                vaultWipedManually = false
                localFaceBytes = capture.portraitJpegBytes
                localSelfieOriginalBytes = capture.originalSelfieBytes
                faceLivenessMethod = if (capture.livenessPassed) capture.livenessMethod else "Liveness unconfirmed"
                faceMatchReport = null
                onSaveBiometricToVault(BiometricCryptoVault.SLOT_SELFIE_ORIGINAL, capture.originalSelfieBytes)
                isUploadingFace = true
                scope.launch {
                    try {
                        val uploadedFacePath = onUploadFacePhoto(capture.portraitJpegBytes)
                        facePhotoPath = uploadedFacePath
                        onToast("Face photo uploaded", false)
                    } catch (e: Exception) {
                        onToast(e.message ?: "Failed to upload face photo", true)
                    } finally {
                        isUploadingFace = false
                    }
                }
                val cnicFrontForMatch = localFrontBytes ?: localFrontOriginalBytes
                if (cnicFrontForMatch != null && cnicFrontForMatch.isNotEmpty()) {
                    isCheckingFaceMatch = true
                    scope.launch {
                        try {
                            faceMatchReport = FaceVerificationEngine.verifyCnicAgainstSelfie(
                                cnicFrontBytes = cnicFrontForMatch,
                                selfieBytes = capture.portraitJpegBytes
                            )
                        } catch (_: Exception) {
                            faceMatchReport = null
                        } finally {
                            isCheckingFaceMatch = false
                        }
                    }
                }
            },
            onClose = { showFaceScanner = false }
        )
        return
    }

    if (showSecureWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showSecureWipeConfirm = false },
            title = { Text("Securely Wipe Biometric Files?") },
            text = {
                Text(
                    "This overwrites and permanently erases locally encrypted CNIC originals, extracted portrait, and selfie files from device storage. You can rescan anytime."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSecureWipeConfirm = false
                        vaultWipedManually = true
                        localFrontBytes = null
                        localFrontOriginalBytes = null
                        localBackBytes = null
                        localBackOriginalBytes = null
                        localFaceBytes = null
                        localSelfieOriginalBytes = null
                        frontQualitySummary = ""
                        backQualitySummary = ""
                        faceLivenessMethod = ""
                        faceMatchReport = null
                        isCheckingFaceMatch = false
                        if (verification.status == VerificationStatus.UNSUBMITTED) {
                            cnicFrontPath = ""
                            cnicBackPath = ""
                            facePhotoPath = ""
                            frontScanOcrText = null
                            backScanOcrText = null
                        }
                        onSecureDeleteBiometrics()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text("Wipe Securely")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSecureWipeConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val activeCropStoreTarget = cropStoreTarget
    if (activeCropStoreTarget != null) {
        val (isLogo, pickedUri) = activeCropStoreTarget
        ImageCropDialog(
            imageUri = pickedUri,
            isCircularLogo = isLogo,
            title = if (isLogo) "Crop & Adjust Store Logo" else "Crop & Adjust Cover Banner",
            onCropped = { croppedBytes ->
                cropStoreTarget = null
                scope.launch {
                    if (isLogo) uploadingStoreLogo = true else uploadingStoreBanner = true
                    try {
                        val uploaded = onUploadStoreMediaBytes(croppedBytes, "jpg", "image/jpeg", null) {}
                        if (isLogo) {
                            shopLogoPath = uploaded
                            onToast("Store logo cropped & uploaded", false)
                        } else {
                            shopBannerPath = uploaded
                            onToast("Cover banner cropped & uploaded", false)
                        }
                    } catch (e: Exception) {
                        onToast(e.message ?: "Upload failed", true)
                    } finally {
                        uploadingStoreLogo = false
                        uploadingStoreBanner = false
                    }
                }
            },
            onCancel = { cropStoreTarget = null }
        )
    }

    if (datePickerTarget != null) {
        val currentValue = when (datePickerTarget) {
            "dob" -> dateOfBirth
            "issue" -> issueDate
            else -> expiryDate
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = parseIsoDateToMillis(currentValue)
        )
        DatePickerDialog(
            onDismissRequest = { datePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = pickerState.selectedDateMillis
                        if (millis != null) {
                            val formatted = Formatters.formatMillisToIsoDate(millis)
                            when (datePickerTarget) {
                                "dob" -> {
                                    dateOfBirth = formatted
                                    userEditedDob = true
                                }
                                "issue" -> {
                                    issueDate = formatted
                                    userEditedIssue = true
                                }
                                else -> {
                                    expiryDate = formatted
                                    userEditedExpiry = true
                                }
                            }
                            scanMismatches = emptyList()
                        }
                        datePickerTarget = null
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { datePickerTarget = null }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val stepTitle = when (step) {
        1 -> "CNIC Scan"
        2 -> "Face Scan"
        3 -> "Details"
        4 -> "Contact"
        5 -> "Location"
        else -> "Store"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 580.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (step > 1 || canNavigateBack) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.size(42.dp)
                        ) {
                            IconButton(
                                onClick = { if (step > 1) step -= 1 else onBack() },
                                modifier = Modifier.testTag("verification_top_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Column {
                        Text(
                            text = "Seller Verification",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Step $step of 6 • $stepTitle",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (!canNavigateBack) {
                    TextButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Log out")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 6-Step Progress Bar
            LinearProgressIndicator(
                progress = { step / 6f },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val labels = listOf("1.CNIC", "2.Face", "3.Details", "4.Contact", "5.Loc", "6.Store")
                labels.forEachIndexed { idx, lbl ->
                    val sNum = idx + 1
                    val color = when {
                        sNum < step -> statusForeground(SuccessGreen, SuccessGreenLight)
                        sNum == step -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        color = color,
                        fontWeight = if (sNum == step) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            if (verification.status == VerificationStatus.REJECTED && !verification.reason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                val errFg = statusForeground(ErrorRed, ErrorRedLight)
                Surface(
                    color = statusSoftContainer(ErrorRedLight, ErrorRedSoft),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Default.Error, contentDescription = null, tint = errFg)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                "Previous verification rejected",
                                style = MaterialTheme.typography.titleSmall,
                                color = errFg
                            )
                            Text(
                                verification.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (step) {
                // ================= STEP 1: CNIC SCAN =================
                1 -> {
                    val hasCnicFront = cnicFrontPath.isNotBlank() || localFrontBytes != null
                    val hasCnicBack = cnicBackPath.isNotBlank() || localBackBytes != null

                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Text(
                                        text = "CNIC Scan",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "English & Urdu CNIC auto-fill supported",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (cnicOcrState.encryptedVaultCount > 0) {
                                    TextButton(
                                        onClick = { showSecureWipeConfirm = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 32.dp)
                                            .testTag("secure_delete_biometrics_button")
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteForever,
                                            contentDescription = "Clear scans",
                                            tint = ErrorRed,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Clear Scans",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ErrorRed,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Column(
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CnicStepPreviewTile(
                                    title = "Front Side",
                                    isFrontCard = true,
                                    localBytes = localFrontBytes,
                                    signedUrl = resolveDocUrl(cnicFrontPath),
                                    hasPath = hasCnicFront,
                                    isUploading = isUploadingCnic,
                                    onRescan = {
                                        cnicRescanStartSide = "Front"
                                        showDualCnicScanner = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("capture_cnic_front")
                                )
                                CnicStepPreviewTile(
                                    title = "Back Side",
                                    isFrontCard = false,
                                    localBytes = localBackBytes,
                                    signedUrl = resolveDocUrl(cnicBackPath),
                                    hasPath = hasCnicBack,
                                    isUploading = isUploadingCnic,
                                    onRescan = {
                                        cnicRescanStartSide = "Back"
                                        showDualCnicScanner = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("capture_cnic_back")
                                )
                            }
                        }
                    }

                    val cnicReadyToContinue = cnicFrontPath.isNotBlank() &&
                        cnicBackPath.isNotBlank() &&
                        !isUploadingCnic

                    Spacer(modifier = Modifier.height(18.dp))

                    if (cnicReadyToContinue) {
                        Button(
                            onClick = {
                                step = 2
                                if (facePhotoPath.isBlank() && localFaceBytes == null && !isUploadingFace) {
                                    showFaceScanner = true
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("step1_next_button")
                        ) {
                            Text(
                                "Continue",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        val scanTargetSide = when {
                            hasCnicFront && !hasCnicBack -> "Back"
                            !hasCnicFront && hasCnicBack -> "Front"
                            else -> null
                        }
                        val scanLabel = when {
                            isUploadingCnic -> "Uploading CNIC..."
                            scanTargetSide == "Back" -> "Scan CNIC Back"
                            scanTargetSide == "Front" -> "Scan CNIC Front"
                            else -> "Start CNIC Scan"
                        }
                        Button(
                            onClick = {
                                cnicRescanStartSide = scanTargetSide
                                showDualCnicScanner = true
                            },
                            enabled = !isUploadingCnic,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("scan_cnic_card_button")
                        ) {
                            if (isUploadingCnic) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(scanLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_id_card_scan),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = scanLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // ================= STEP 2: FACE VERIFICATION =================
                2 -> {
                    val hasFaceCaptured = facePhotoPath.isNotBlank() || localFaceBytes != null
                    val matchVerdict = faceMatchReport?.verdict
                    val verdictAccent = when {
                        matchVerdict == FaceMatchVerdict.MATCH -> SuccessGreen
                        matchVerdict == FaceMatchVerdict.REVIEW -> WarningAmber
                        matchVerdict == FaceMatchVerdict.NO_MATCH -> ErrorRed
                        hasFaceCaptured -> SuccessGreen
                        else -> MaterialTheme.colorScheme.primary
                    }

                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Face Verification",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (hasFaceCaptured) {
                                            "Biometric selfie & liveness status"
                                        } else {
                                            "Live biometric selfie check"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = verdictAccent.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, verdictAccent.copy(alpha = 0.35f))
                                ) {
                                    Icon(
                                        imageVector = if (hasFaceCaptured) Icons.Default.Security else Icons.Default.Face,
                                        contentDescription = null,
                                        tint = verdictAccent,
                                        modifier = Modifier
                                            .padding(9.dp)
                                            .size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            if (hasFaceCaptured) {
                                val localFaceBmp = remember(localFaceBytes) {
                                    localFaceBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                                }
                                val cnicPortraitBmp = remember(faceMatchReport?.cnicPortraitBytes) {
                                    faceMatchReport?.cnicPortraitBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                                }
                                val remoteFaceUrl = resolveFaceUrl(facePhotoPath)

                                if (cnicPortraitBmp != null && localFaceBmp != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(104.dp)
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Image(
                                                    bitmap = cnicPortraitBmp.asImageBitmap(),
                                                    contentDescription = "CNIC portrait",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "CNIC Photo",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Surface(
                                            shape = CircleShape,
                                            color = verdictAccent.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, verdictAccent.copy(alpha = 0.5f)),
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = when (matchVerdict) {
                                                        FaceMatchVerdict.MATCH -> Icons.Default.Check
                                                        FaceMatchVerdict.REVIEW -> Icons.Default.Error
                                                        FaceMatchVerdict.NO_MATCH -> Icons.Default.Error
                                                        null -> Icons.Default.Security
                                                    },
                                                    contentDescription = null,
                                                    tint = verdictAccent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(104.dp)
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .border(2.5.dp, verdictAccent, RoundedCornerShape(20.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Image(
                                                    bitmap = localFaceBmp.asImageBitmap(),
                                                    contentDescription = "Verified selfie",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Live Selfie",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(156.dp)
                                            .clip(CircleShape)
                                            .border(3.5.dp, verdictAccent, CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when {
                                            localFaceBmp != null -> {
                                                Image(
                                                    bitmap = localFaceBmp.asImageBitmap(),
                                                    contentDescription = "Verified selfie",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            !remoteFaceUrl.isNullOrBlank() -> {
                                                SignedRemoteImage(
                                                    url = remoteFaceUrl,
                                                    contentDescription = "Verified selfie",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // Verification status pills row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (faceLivenessMethod.isNotBlank()) {
                                        Surface(
                                            color = SuccessGreen.copy(alpha = 0.12f),
                                            shape = CircleShape,
                                            border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = SuccessGreen,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = faceLivenessMethod,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SuccessGreen,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    if (isCheckingFaceMatch) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                            shape = CircleShape
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(12.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "Matching...",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    } else if (faceMatchReport != null) {
                                        val report = faceMatchReport!!
                                        val badgeLabel = when (report.verdict) {
                                            FaceMatchVerdict.MATCH -> "Matched • ${report.scorePercent.roundToInt()}%"
                                            FaceMatchVerdict.REVIEW -> "Review • ${report.scorePercent.roundToInt()}%"
                                            FaceMatchVerdict.NO_MATCH -> "Low Match • ${report.scorePercent.roundToInt()}%"
                                        }
                                        Surface(
                                            color = verdictAccent.copy(alpha = 0.12f),
                                            shape = CircleShape,
                                            border = BorderStroke(1.dp, verdictAccent.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = badgeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = verdictAccent,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                val reportDetail = faceMatchReport?.detail.orEmpty()
                                if (reportDetail.isNotBlank() && matchVerdict != FaceMatchVerdict.MATCH) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Surface(
                                        color = verdictAccent.copy(alpha = 0.10f),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, verdictAccent.copy(alpha = 0.30f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = reportDetail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                OutlinedButton(
                                    onClick = { showFaceScanner = true },
                                    enabled = !isUploadingFace,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("retake_face_verification_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Retake Selfie",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                val pulseTransition = rememberInfiniteTransition(label = "faceHeroPulse")
                                val ringScale by pulseTransition.animateFloat(
                                    initialValue = 0.94f,
                                    targetValue = 1.06f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(1400, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "faceHeroRingScale"
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(152.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(144.dp)
                                            .graphicsLayer {
                                                scaleX = ringScale
                                                scaleY = ringScale
                                            }
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
                                        modifier = Modifier.size(116.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Face,
                                                contentDescription = "Face Verification",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(56.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "Ready for Face Scan",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Blink, smile, or gently turn your head to confirm liveness.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Good Light", "No Glare", "Look Straight").forEach { tip ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = tip,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val faceReadyToContinue = facePhotoPath.isNotBlank() && !isUploadingFace

                    Spacer(modifier = Modifier.height(18.dp))

                    if (hasFaceCaptured) {
                        Button(
                            onClick = { step = 3 },
                            enabled = faceReadyToContinue,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("step2_next_button")
                        ) {
                            if (isUploadingFace) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Uploading...",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            } else {
                                Text(
                                    text = "Continue",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = { showFaceScanner = true },
                            enabled = !isUploadingFace,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("start_face_verification_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Open Face Scanner",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                // ================= STEP 3: IDENTITY DETAILS (AUTO-FILLED FROM OCR) =================
                3 -> {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            val nameBringer = remember { BringIntoViewRequester() }
                            val cnicBringer = remember { BringIntoViewRequester() }

                            Text("Identity Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                            if (cnicOcrState.status == CnicOcrStatus.PROCESSING || cnicOcrState.isVerifyingMatch) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (cnicOcrState.isVerifyingMatch) {
                                                "Verifying CNIC..."
                                            } else {
                                                "Reading CNIC..."
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = fullName,
                                onValueChange = {
                                    fullName = it
                                    userEditedName = true
                                    scanMismatches = emptyList()
                                },
                                label = { Text("Full Legal Name", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(nameBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); nameBringer.bringIntoView() } }
                                    .testTag("kyc_full_name")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = cnicDigits,
                                onValueChange = { raw ->
                                    cnicDigits = Formatters.sanitizeCnicDigits(raw)
                                    userEditedCnic = true
                                    scanMismatches = emptyList()
                                },
                                label = { Text("CNIC Number", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("12345-1234567-1", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                                visualTransformation = remember { CnicVisualTransformation() },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                supportingText = {
                                    Text(
                                        text = if (cnicDigits.length == 13 && !CnicMatchValidator.isValidPakistaniCnicNumber(cnicDigits)) {
                                            "Invalid CNIC format (must start with 1–9 and not repeat)"
                                        } else {
                                            "${cnicDigits.length}/13 digits"
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                isError = cnicDigits.isNotEmpty() && !CnicMatchValidator.isValidPakistaniCnicNumber(cnicDigits),
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(cnicBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); cnicBringer.bringIntoView() } }
                                    .testTag("kyc_cnic")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            DateSelectorField(
                                label = "Date of Birth",
                                value = dateOfBirth,
                                onClick = { datePickerTarget = "dob" },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("kyc_dob")
                            )

                            val isUnder18 = dateOfBirth.isNotBlank() && !CnicMatchValidator.isAtLeast18YearsOld(dateOfBirth)
                            if (isUnder18) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    color = statusSoftContainer(ErrorRedLight, ErrorRedSoft),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("kyc_under18_error")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Error,
                                            contentDescription = "Age requirement not met",
                                            tint = ErrorRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "You must be at least 18 years old based on calendar date of birth to register as a seller.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ErrorRed,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                if (maxWidth < 310.dp) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        DateSelectorField(
                                            label = "Issue Date",
                                            value = issueDate,
                                            onClick = { datePickerTarget = "issue" },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        DateSelectorField(
                                            label = "Expiry Date",
                                            value = expiryDate,
                                            onClick = { datePickerTarget = "expiry" },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                } else {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        DateSelectorField(
                                            label = "Issue Date",
                                            value = issueDate,
                                            onClick = { datePickerTarget = "issue" },
                                            modifier = Modifier.weight(1f)
                                        )
                                        DateSelectorField(
                                            label = "Expiry Date",
                                            value = expiryDate,
                                            onClick = { datePickerTarget = "expiry" },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            val genderOptions = listOf(
                                Triple("male", "Male", R.drawable.ic_gender_male),
                                Triple("female", "Female", R.drawable.ic_gender_female),
                                Triple("other", "Other", R.drawable.ic_gender_other)
                            )
                            val selectedGender = genderOptions.firstOrNull { it.first == gender } ?: genderOptions.first()

                            ExposedDropdownMenuBox(
                                expanded = genderExpanded,
                                onExpandedChange = { genderExpanded = !genderExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedGender.second,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Gender") },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(id = selectedGender.third),
                                            contentDescription = selectedGender.second,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = genderExpanded) },
                                    shape = ZulvazaFieldShape,
                                    colors = zulvazaOutlinedFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .testTag("kyc_gender")
                                )
                                ExposedDropdownMenu(
                                    expanded = genderExpanded,
                                    onDismissRequest = { genderExpanded = false }
                                ) {
                                    genderOptions.forEach { (key, label, iconRes) ->
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(id = iconRes),
                                                    contentDescription = label,
                                                    tint = if (gender == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            },
                                            text = { Text(label) },
                                            onClick = {
                                                gender = key
                                                userEditedGender = true
                                                genderExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            if (scanMismatches.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Surface(
                                    color = statusSoftContainer(ErrorRedLight, ErrorRedSoft),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cnic_mismatch_error_card")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(Icons.Default.Error, contentDescription = "CNIC mismatch", tint = ErrorRed, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "CNIC Details Do Not Match Scanned Card",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = ErrorRed,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            scanMismatches.forEach { reason ->
                                                Text("• $reason", style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = {
                            when {
                                fullName.isBlank() -> onToast("Enter your full legal name", true)
                                !CnicMatchValidator.isValidPakistaniCnicNumber(cnicDigits) ->
                                    onToast("Enter a valid 13-digit Pakistani CNIC", true)
                                dateOfBirth.isBlank() -> onToast("Select your date of birth", true)
                                !CnicMatchValidator.isAtLeast18YearsOld(dateOfBirth) ->
                                    onToast("Sellers must be at least 18 years old based on calendar date of birth", true)
                                issueDate.isBlank() || expiryDate.isBlank() -> onToast("Select CNIC issue and expiry dates", true)
                                expiryDate <= issueDate -> onToast("CNIC expiry date must be after issue date", true)
                                else -> {
                                    scope.launch {
                                        val matchResult = onVerifyCnicMatchWithBackend(
                                            fullName,
                                            cnicDigits,
                                            issueDate,
                                            expiryDate,
                                            cnicFrontPath,
                                            cnicBackPath
                                        )
                                        if (!matchResult.isMatch) {
                                            scanMismatches = matchResult.mismatches
                                            onToast("Entered details do not match your uploaded CNIC card.", true)
                                        } else {
                                            scanMismatches = emptyList()
                                            step = 4
                                        }
                                    }
                                }
                            }
                        },
                        enabled = !cnicOcrState.isVerifyingMatch,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("kyc_next_step_button")
                    ) {
                        if (cnicOcrState.isVerifyingMatch) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verifying...", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Text(
                                "Continue",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // ================= STEP 4: CONTACT NUMBERS =================
                4 -> {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            val phoneBringer = remember { BringIntoViewRequester() }
                            val whatsappBringer = remember { BringIntoViewRequester() }

                            Text("Contact Numbers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = phoneDigits,
                                onValueChange = { raw -> phoneDigits = Formatters.sanitizeLocalPakistanPhone(raw) },
                                label = { Text("Mobile Number", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("03001234567", maxLines = 1, softWrap = false) },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = "Mobile Number") },
                                supportingText = {
                                    Text(
                                        text = "${phoneDigits.length}/11",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                isError = phoneDigits.isNotEmpty() && !Formatters.isValidLocalPakistanPhone(phoneDigits),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(phoneBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); phoneBringer.bringIntoView() } }
                                    .testTag("kyc_phone")
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = whatsappDigits10,
                                onValueChange = { raw ->
                                    whatsappDigits10 = raw.filter { it.isDigit() }.take(10)
                                },
                                label = { Text("WhatsApp Number", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("3001234567", maxLines = 1, softWrap = false) },
                                prefix = {
                                    Text(
                                        text = "+92 ",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_whatsapp),
                                        contentDescription = "WhatsApp",
                                        tint = Color.Unspecified,
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                supportingText = {
                                    Text(
                                        text = "${whatsappDigits10.length}/10",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                isError = whatsappDigits10.isNotEmpty() && whatsappDigits10.length != 10,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(whatsappBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); whatsappBringer.bringIntoView() } }
                                    .testTag("kyc_whatsapp")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = {
                            when {
                                !Formatters.isValidLocalPakistanPhone(phoneDigits) ->
                                    onToast("Enter 11-digit mobile starting with 0", true)
                                whatsappDigits10.length != 10 ->
                                    onToast("Enter 10-digit WhatsApp number", true)
                                else -> step = 5
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("step4_next_button")
                    ) {
                        Text(
                            "Continue",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // ================= STEP 5: BUSINESS LOCATION =================
                5 -> {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            val cityBringer = remember { BringIntoViewRequester() }
                            val stateBringer = remember { BringIntoViewRequester() }
                            val streetBringer = remember { BringIntoViewRequester() }
                            val addrBringer = remember { BringIntoViewRequester() }
                            val addr2Bringer = remember { BringIntoViewRequester() }
                            val zipBringer = remember { BringIntoViewRequester() }

                            Text("Business Location", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(12.dp))

                            LocationGpsSection(
                                latitude = latitude,
                                longitude = longitude,
                                onCoordinatesChanged = { lat, lng ->
                                    latitude = lat
                                    longitude = lng
                                },
                                onAddressGeocoded = { geo ->
                                    if (geo.city.isNotBlank()) city = geo.city
                                    if (geo.street.isNotBlank()) street = geo.street
                                    if (geo.state.isNotBlank()) state = geo.state
                                    if (geo.address.isNotBlank()) address = geo.address
                                    if (geo.zipCode.isNotBlank()) zipCode = geo.zipCode
                                    onToast("Location updated", false)
                                },
                                onError = { msg -> onToast(msg, true) }
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = city,
                                onValueChange = { city = it },
                                label = { Text("City", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("Quetta", maxLines = 1, softWrap = false) },
                                leadingIcon = { Icon(Icons.Default.LocationCity, contentDescription = null) },
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(cityBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); cityBringer.bringIntoView() } }
                                    .testTag("kyc_city")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = state,
                                onValueChange = { state = it },
                                label = { Text("Province / State", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("Balochistan", maxLines = 1, softWrap = false) },
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(stateBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); stateBringer.bringIntoView() } }
                                    .testTag("kyc_state")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = street,
                                onValueChange = { street = it },
                                label = { Text("Street / Sector / Block", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(streetBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); streetBringer.bringIntoView() } }
                                    .testTag("kyc_street")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                label = { Text("Full Address Line 1", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(addrBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); addrBringer.bringIntoView() } }
                                    .testTag("kyc_address")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = address2,
                                onValueChange = { address2 = it },
                                label = { Text("Address Line 2 (Optional)", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(addr2Bringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); addr2Bringer.bringIntoView() } }
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = zipCode,
                                onValueChange = { raw -> zipCode = raw.filter { it.isDigit() }.take(5) },
                                label = { Text("Postal / Zip Code", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("54000", maxLines = 1, softWrap = false) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                isError = zipCode.isNotEmpty() && zipCode.length != 5,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(zipBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); zipBringer.bringIntoView() } }
                                    .testTag("kyc_zip")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = {
                            when {
                                city.isBlank() || street.isBlank() || state.isBlank() || address.isBlank() ->
                                    onToast("Please fill city, state, street, and address", true)
                                zipCode.length != 5 ->
                                    onToast("Enter a 5-digit postal code", true)
                                else -> step = 6
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("step5_next_button")
                    ) {
                        Text(
                            "Continue",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // ================= STEP 6: STORE PROFILE SETUP & FINAL SUBMIT =================
                else -> {
                    val bannerUrl = resolveStoreMedia(shopBannerPath)
                    val logoUrl = resolveStoreMedia(shopLogoPath)
                    val storeNameBringer = remember { BringIntoViewRequester() }
                    val storeSlugBringer = remember { BringIntoViewRequester() }
                    val storeBioBringer = remember { BringIntoViewRequester() }
                    val storeIntroBringer = remember { BringIntoViewRequester() }

                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("Set Up Your Storefront", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Upload your store logo, cover banner, and brand details before submitting for review.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            // Banner Picker (16:9)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(138.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable(enabled = !uploadingStoreBanner) {
                                        bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                    .testTag("onboarding_store_banner")
                            ) {
                                if (!bannerUrl.isNullOrBlank()) {
                                    SignedRemoteImage(url = bannerUrl, contentDescription = "Store banner", modifier = Modifier.fillMaxSize())
                                }
                                Surface(
                                    color = Color.Black.copy(alpha = 0.56f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.align(Alignment.Center)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (uploadingStoreBanner) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                        } else {
                                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = when {
                                                uploadingStoreBanner -> "Uploading banner..."
                                                !bannerUrl.isNullOrBlank() -> "Change cover banner"
                                                else -> "Upload cover banner (16:9)"
                                            },
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Logo Picker (1:1)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(74.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                        .clickable(enabled = !uploadingStoreLogo) {
                                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        }
                                        .testTag("onboarding_store_logo"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!logoUrl.isNullOrBlank()) {
                                        SignedRemoteImage(url = logoUrl, contentDescription = "Store logo", modifier = Modifier.fillMaxSize())
                                    } else {
                                        Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                                    }
                                    if (uploadingStoreLogo) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.45f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Store Logo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = if (!logoUrl.isNullOrBlank()) "Logo selected • Tap to change & crop" else "Tap circle to pick & crop logo (1:1)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = shopName,
                                onValueChange = {
                                    shopName = it
                                    if (!usernameManuallyEdited) {
                                        shopSlug = Formatters.generateStoreUsernameFromName(it)
                                    }
                                },
                                label = { Text("Store Name") },
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(storeNameBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); storeNameBringer.bringIntoView() } }
                                    .testTag("onboarding_store_name")
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            StoreUsernameField(
                                username = shopSlug,
                                storeName = shopName,
                                initialSavedUsername = store?.slug.orEmpty(),
                                recheckTrigger = usernameConflictNonce,
                                onUsernameChange = { shopSlug = it },
                                onUserEdited = { usernameManuallyEdited = true },
                                onCheckUsername = onCheckStoreUsername,
                                onStateChange = { usernameUiState = it },
                                fieldModifier = Modifier
                                    .bringIntoViewRequester(storeSlugBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); storeSlugBringer.bringIntoView() } },
                                testTag = "onboarding_store_slug"
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = shopBio,
                                onValueChange = { shopBio = it },
                                label = { Text("Short Store Bio") },
                                minLines = 2,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(storeBioBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); storeBioBringer.bringIntoView() } }
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = shopIntro,
                                onValueChange = { shopIntro = it },
                                label = { Text("Store Description (Optional)") },
                                minLines = 3,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(storeIntroBringer)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(160); storeIntroBringer.bringIntoView() } }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    val phoneE164 = Formatters.normalizePakistanPhoneToE164(phoneDigits)
                    val whatsappE164 = "+92$whatsappDigits10"

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                when {
                                    shopName.isBlank() -> onToast("Enter your store name", true)
                                    !usernameUiState.canProceed -> onToast("Choose an available store username", true)
                                    else -> {
                                        val ocrFront = cnicOcrState.frontText.ifBlank { frontScanOcrText.orEmpty() }
                                        val ocrBack = cnicOcrState.backText.ifBlank { backScanOcrText.orEmpty() }
                                        val finalValidation = CnicMatchValidator.validateAgainstEnteredDetails(
                                            fullName = fullName.trim(),
                                            cnicDigits = cnicDigits,
                                            issueDateIso = issueDate,
                                            expiryDateIso = expiryDate,
                                            frontText = ocrFront,
                                            backText = ocrBack
                                        )
                                        val baseSummary = CnicMatchValidator.buildMatchSummary(
                                            extracted = cnicOcrState.extracted,
                                            validation = finalValidation,
                                            faceDetectedOnFront = cnicOcrState.frontFaceDetected
                                        )
                                        val enrichedSummary = buildString {
                                            append(baseSummary)
                                            append("|consent=true")
                                        }
                                        val finalDetails = SellerIdentityDetails(
                                            fullName = fullName.trim(),
                                            cnic = cnicDigits,
                                            gender = gender,
                                            dateOfBirth = dateOfBirth,
                                            issueDate = issueDate,
                                            expiryDate = expiryDate,
                                            cnicFront = cnicFrontPath,
                                            cnicBack = cnicBackPath,
                                            facePhoto = facePhotoPath,
                                            phone = phoneE164,
                                            whatsapp = whatsappE164,
                                            city = city.trim(),
                                            street = street.trim(),
                                            state = state.trim(),
                                            address = address.trim(),
                                            address2 = address2.trim(),
                                            zipCode = zipCode,
                                            latitude = latitude,
                                            longitude = longitude,
                                            ocrFrontText = ocrFront,
                                            ocrBackText = ocrBack,
                                            ocrMatchPassed = finalValidation.isMatch,
                                            ocrMatchSummary = enrichedSummary,
                                            cnicFaceDetected = cnicOcrState.frontFaceDetected,
                                            faceMatchScore = null,
                                            faceMatchVerdict = "",
                                            biometricConsentAccepted = true
                                        )
                                        val finalStore = SellerStore(
                                            sellerId = store?.sellerId.orEmpty(),
                                            shopName = shopName.trim(),
                                            slug = shopSlug.trim(),
                                            bio = shopBio.trim(),
                                            introduction = shopIntro.trim(),
                                            logoPath = shopLogoPath,
                                            bannerPath = shopBannerPath,
                                            socialProfiles = store?.socialProfiles ?: emptyList()
                                        )
                                        onSubmit(finalDetails, finalStore)
                                    }
                                }
                            },
                            enabled = shopName.isNotBlank() &&
                                usernameUiState.canProceed &&
                                !usernameUiState.isChecking &&
                                !isBusy &&
                                !uploadingStoreLogo &&
                                !uploadingStoreBanner,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("kyc_submit_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Submit Verification",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

private fun parseIsoDateToMillis(iso: String): Long? {
    if (iso.isBlank()) return null
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        sdf.parse(iso)?.time
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun DateSelectorField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = ZulvazaFieldShape,
        color = Color.White,
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, ZulvazaFieldShape)
            .clip(ZulvazaFieldShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                val formattedDate = Formatters.formatIsoToDmyDisplay(value)
                Text(
                    text = formattedDate.ifBlank { "DD/MM/YYYY" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (formattedDate.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


@Composable
private fun CnicStepPreviewTile(
    title: String,
    isFrontCard: Boolean,
    localBytes: ByteArray?,
    signedUrl: String?,
    hasPath: Boolean,
    isUploading: Boolean,
    qualityBadge: String = "",
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val localBmp = remember(localBytes) {
        localBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
    }
    val hasCapturedImage = localBmp != null || (hasPath && !signedUrl.isNullOrBlank())
    val pulseInfinite = rememberInfiniteTransition(label = "cnicPlaceholderPulse_$title")
    val shimmerAlpha by pulseInfinite.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cnicPulse"
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val okFg = statusForeground(SuccessGreen, SuccessGreenLight)
                val primaryColor = MaterialTheme.colorScheme.primary
                val neutralMock = MaterialTheme.colorScheme.onSurfaceVariant
                Surface(
                    color = if (hasCapturedImage) okFg.copy(alpha = 0.14f) else primaryColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isFrontCard) "CNIC FRONT" else "CNIC BACK",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasCapturedImage) okFg else primaryColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hasCapturedImage) {
                OutlinedButton(
                    onClick = onRescan,
                    enabled = !isUploading,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .testTag(if (isFrontCard) "rescan_cnic_front_button" else "rescan_cnic_back_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Rescan $title",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Rescan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        val okFg = statusForeground(SuccessGreen, SuccessGreenLight)
        val primaryColor = MaterialTheme.colorScheme.primary
        val neutralMock = MaterialTheme.colorScheme.onSurfaceVariant
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (hasCapturedImage) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            shadowElevation = if (hasCapturedImage) 3.dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(85.6f / 54f)
                .border(
                    width = 1.8.dp,
                    color = if (hasCapturedImage) okFg else primaryColor.copy(alpha = 0.55f * shimmerAlpha),
                    shape = RoundedCornerShape(18.dp)
                )
                .clip(RoundedCornerShape(18.dp))
                .clickable(enabled = !isUploading, onClick = onRescan)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                when {
                    isUploading && localBmp == null -> {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    }
                    localBmp != null -> {
                        Image(
                            bitmap = localBmp.asImageBitmap(),
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    hasPath && !signedUrl.isNullOrBlank() -> {
                        SignedRemoteImage(
                            url = signedUrl,
                            contentDescription = title,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        // Crisp Front / Back CNIC vector mockup placeholder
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
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(primaryColor.copy(alpha = 0.35f * shimmerAlpha))
                                )
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    tint = primaryColor.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (isFrontCard) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = neutralMock.copy(alpha = 0.14f),
                                        modifier = Modifier.size(width = 48.dp, height = 56.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = neutralMock.copy(alpha = 0.55f),
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.85f)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(neutralMock.copy(alpha = 0.20f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.65f)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(neutralMock.copy(alpha = 0.14f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.9f)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(primaryColor.copy(alpha = 0.28f))
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.85f)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(neutralMock.copy(alpha = 0.20f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.60f)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(neutralMock.copy(alpha = 0.14f))
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = neutralMock.copy(alpha = 0.16f),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Badge,
                                                contentDescription = null,
                                                tint = neutralMock.copy(alpha = 0.55f),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "Tap to scan ${title.lowercase(Locale.US)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                if (hasCapturedImage) {
                    Surface(
                        color = SuccessGreen,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Captured",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(3.dp)
                                .size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
