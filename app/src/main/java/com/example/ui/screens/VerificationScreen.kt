package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import com.example.R
import com.example.data.model.FaceLivenessCaptureResult
import com.example.data.model.FaceMatchReport
import com.example.data.model.FaceMatchVerdict
import com.example.data.model.SellerIdentityDetails
import com.example.data.model.SellerStore
import com.example.data.model.SellerVerification
import com.example.data.model.VerificationStatus
import com.example.ui.components.CnicDualScannerScreen
import com.example.ui.components.FaceLivenessScreen
import com.example.ui.components.ImageCropDialog
import com.example.ui.components.LocationGpsSection
import com.example.ui.components.SignedRemoteImage
import com.example.ui.components.StoreUsernameField
import com.example.ui.components.StoreUsernameUiState
import com.example.ui.components.ZulvazaFieldShape
import com.example.ui.components.zulvazaOutlinedFieldColors
import com.example.ui.state.CnicOcrBackgroundState
import com.example.ui.state.CnicOcrStatus
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorRedSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.ZulvazaNavy
import com.example.ui.theme.ZulvazaOrange
import com.example.util.BiometricCryptoVault
import com.example.util.CnicMatchValidationResult
import com.example.util.CnicMatchValidator
import com.example.util.CnicVisualTransformation
import com.example.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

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
    onRunFaceMatch: (ByteArray?, ByteArray?, String, String) -> Unit = { _, _, _, _ -> },
    onResetFaceMatch: () -> Unit = {},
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
    var biometricConsentAccepted by remember(verification) {
        mutableStateOf(
            verification.details.biometricConsentAccepted ||
                (verification.details.cnicFront.isNotBlank() && verification.details.facePhoto.isNotBlank())
        )
    }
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

    LaunchedEffect(step, cnicFrontPath, facePhotoPath, localFrontOriginalBytes, localSelfieOriginalBytes) {
        val hasFrontSource = localFrontOriginalBytes != null || localFrontBytes != null || cnicFrontPath.isNotBlank()
        val hasFaceSource = localSelfieOriginalBytes != null || localFaceBytes != null || facePhotoPath.isNotBlank()
        if (step == 2 && !vaultWipedManually && hasFrontSource && hasFaceSource &&
            cnicOcrState.faceMatchReport == null && !cnicOcrState.isMatchingFaces &&
            biometricConsentAccepted
        ) {
            onRunFaceMatch(
                localFrontOriginalBytes ?: localFrontBytes,
                localSelfieOriginalBytes ?: localFaceBytes,
                cnicFrontPath,
                facePhotoPath
            )
        }
    }

    // Apply background OCR extraction results automatically as soon as ready
    LaunchedEffect(cnicOcrState.status, cnicOcrState.extracted) {
        if (cnicOcrState.status == CnicOcrStatus.COMPLETED) {
            if (cnicOcrState.frontText.isNotBlank()) frontScanOcrText = cnicOcrState.frontText
            if (cnicOcrState.backText.isNotBlank()) backScanOcrText = cnicOcrState.backText
            if (!ocrAppliedForScan) {
                val ex = cnicOcrState.extracted
                if (ex.fullName.isNotBlank() && (!userEditedName || fullName.isBlank())) fullName = ex.fullName
                if (ex.cnicDigits.length == 13 && (!userEditedCnic || cnicDigits.length != 13)) cnicDigits = ex.cnicDigits
                if (ex.dateOfBirth.isNotBlank() && (!userEditedDob || dateOfBirth.isBlank())) dateOfBirth = ex.dateOfBirth
                if (ex.issueDate.isNotBlank() && (!userEditedIssue || issueDate.isBlank())) issueDate = ex.issueDate
                if (ex.expiryDate.isNotBlank() && (!userEditedExpiry || expiryDate.isBlank())) expiryDate = ex.expiryDate
                if (ex.gender.isNotBlank() && !userEditedGender) gender = ex.gender
                ocrAppliedForScan = true
            }
        }
    }

    // Contact & Location (Step 4)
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

    // Store setup (Step 5)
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
                ocrAppliedForScan = false
                userEditedName = false
                userEditedCnic = false
                userEditedDob = false
                userEditedIssue = false
                userEditedExpiry = false
                userEditedGender = false
                scanMismatches = emptyList()
                onResetFaceMatch()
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
                        if (facePhotoPath.isNotBlank() || localSelfieOriginalBytes != null || localFaceBytes != null) {
                            onRunFaceMatch(
                                dual.front.originalJpegBytes,
                                localSelfieOriginalBytes ?: localFaceBytes,
                                frontPath,
                                facePhotoPath
                            )
                        }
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
                    ocrAppliedForScan = false
                    userEditedName = false
                    userEditedCnic = false
                    userEditedDob = false
                    userEditedIssue = false
                    userEditedExpiry = false
                    userEditedGender = false
                    onResetFaceMatch()
                    onSaveBiometricToVault(BiometricCryptoVault.SLOT_CNIC_FRONT_ORIGINAL, captured.originalJpegBytes)
                } else {
                    localBackBytes = captured.jpegBytes
                    localBackOriginalBytes = captured.originalJpegBytes
                    backQualitySummary = captured.qualitySummary
                    backScanOcrText = null
                    ocrAppliedForScan = false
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
                            if (facePhotoPath.isNotBlank() || localSelfieOriginalBytes != null || localFaceBytes != null) {
                                onRunFaceMatch(
                                    captured.originalJpegBytes,
                                    localSelfieOriginalBytes ?: localFaceBytes,
                                    frontPath,
                                    facePhotoPath
                                )
                            }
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
                onSaveBiometricToVault(BiometricCryptoVault.SLOT_SELFIE_ORIGINAL, capture.originalSelfieBytes)
                isUploadingFace = true
                scope.launch {
                    try {
                        val uploadedFacePath = onUploadFacePhoto(capture.portraitJpegBytes)
                        facePhotoPath = uploadedFacePath
                        onRunFaceMatch(
                            localFrontOriginalBytes ?: localFrontBytes,
                            capture.originalSelfieBytes,
                            cnicFrontPath,
                            uploadedFacePath
                        )
                        onToast("Live face verified & matched with CNIC", false)
                    } catch (e: Exception) {
                        onToast(e.message ?: "Failed to upload face photo", true)
                    } finally {
                        isUploadingFace = false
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

    if (cropStoreTarget != null) {
        val (isLogo, pickedUri) = cropStoreTarget!!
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
        1 -> "CNIC Card Scan"
        2 -> "Face Liveness Check"
        3 -> "Identity Details"
        4 -> "Contact & Location"
        else -> "Store Profile Setup"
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
                        IconButton(onClick = { if (step > 1) step -= 1 else onBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                    Column {
                        Text("Seller Verification", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Step $step of 5 • $stepTitle",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZulvazaOrange,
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

            Spacer(modifier = Modifier.height(10.dp))

            // 5-Step Progress Dots + Bar
            LinearProgressIndicator(
                progress = { step / 5f },
                color = ZulvazaOrange,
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
                val labels = listOf("1.CNIC", "2.Face", "3.Details", "4.Contact", "5.Store")
                labels.forEachIndexed { idx, lbl ->
                    val sNum = idx + 1
                    val color = when {
                        sNum < step -> SuccessGreen
                        sNum == step -> ZulvazaOrange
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
                Surface(
                    color = ErrorRedSoft,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Default.Error, contentDescription = null, tint = ErrorRed)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                "Previous verification rejected",
                                style = MaterialTheme.typography.titleSmall,
                                color = ErrorRed
                            )
                            Text(
                                verification.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (step) {
                // ================= STEP 1: A. CNIC SCAN =================
                1 -> {
                    val hasCnicFront = cnicFrontPath.isNotBlank() || localFrontBytes != null
                    val hasCnicBack = cnicBackPath.isNotBlank() || localBackBytes != null

                    BiometricConsentCard(
                        accepted = biometricConsentAccepted,
                        onToggle = { biometricConsentAccepted = it },
                        encryptedCount = cnicOcrState.encryptedVaultCount,
                        onRequestSecureWipe = { showSecureWipeConfirm = true }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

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
                                Text(
                                    text = "A. CNIC Card Scan",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = ZulvazaOrange.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "CV + OCR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ZulvazaOrange,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Auto-detects 4 corners, removes background, corrects perspective, and reads English & Urdu CNIC text.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(16.dp))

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
                                    qualityBadge = frontQualitySummary,
                                    onRescan = {
                                        if (!biometricConsentAccepted) {
                                            onToast("Accept biometric & camera consent above first", true)
                                        } else {
                                            cnicRescanStartSide = "Front"
                                            showDualCnicScanner = true
                                        }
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
                                    qualityBadge = backQualitySummary,
                                    onRescan = {
                                        if (!biometricConsentAccepted) {
                                            onToast("Accept biometric & camera consent above first", true)
                                        } else {
                                            cnicRescanStartSide = "Back"
                                            showDualCnicScanner = true
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("capture_cnic_back")
                                )
                            }

                            if (cnicOcrState.status == CnicOcrStatus.COMPLETED &&
                                (cnicOcrState.extracted.cnicDigits.length == 13 || cnicOcrState.extracted.fullName.isNotBlank())
                            ) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Surface(
                                    color = SuccessGreen.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                "Extracted CNIC OCR Summary",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = SuccessGreen,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        if (cnicOcrState.extracted.fullName.isNotBlank()) {
                                            Text(
                                                "Name: ${cnicOcrState.extracted.fullName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                        if (cnicOcrState.extracted.cnicDigits.length == 13) {
                                            Text(
                                                "CNIC: ${Formatters.formatCnicDisplay(cnicOcrState.extracted.cnicDigits)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val cnicReadyToContinue = biometricConsentAccepted &&
                        cnicFrontPath.isNotBlank() &&
                        cnicBackPath.isNotBlank() &&
                        !isUploadingCnic

                    Spacer(modifier = Modifier.height(18.dp))

                    if (cnicReadyToContinue) {
                        Button(
                            onClick = { step = 2 },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("step1_next_button")
                        ) {
                            Text(
                                "Continue to Face Scan",
                                style = MaterialTheme.typography.titleMedium,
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
                            isUploadingCnic -> "Encrypting & Uploading CNIC..."
                            scanTargetSide == "Back" -> "Scan CNIC Back"
                            scanTargetSide == "Front" -> "Scan CNIC Front"
                            else -> "A. Start CNIC Scan"
                        }
                        Button(
                            onClick = {
                                if (!biometricConsentAccepted) {
                                    onToast("Please accept biometric & camera processing consent first", true)
                                } else {
                                    cnicRescanStartSide = scanTargetSide
                                    showDualCnicScanner = true
                                }
                            },
                            enabled = !isUploadingCnic,
                            colors = ButtonDefaults.buttonColors(containerColor = ZulvazaOrange),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("scan_cnic_card_button")
                        ) {
                            if (isUploadingCnic) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(scanLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_id_card_scan),
                                    contentDescription = null,
                                    tint = Color.White,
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

                // ================= STEP 2: B. FACE SCAN & CNIC PORTRAIT MATCH =================
                2 -> {
                    if (!biometricConsentAccepted) {
                        BiometricConsentCard(
                            accepted = false,
                            onToggle = { biometricConsentAccepted = it },
                            encryptedCount = cnicOcrState.encryptedVaultCount,
                            onRequestSecureWipe = { showSecureWipeConfirm = true }
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "B. Live Face Scan",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = ZulvazaNavy.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "Active Liveness",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ZulvazaNavy,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))

                            if (facePhotoPath.isNotBlank() || localFaceBytes != null) {
                                Surface(
                                    color = SuccessGreen.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (faceLivenessMethod.isNotBlank()) {
                                                "Liveness Verified ($faceLivenessMethod)"
                                            } else {
                                                "Live Selfie Captured"
                                            },
                                            color = SuccessGreen,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))

                                val localFaceBmp = remember(localFaceBytes) {
                                    localFaceBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                                }
                                val remoteFaceUrl = resolveFaceUrl(facePhotoPath)
                                Box(
                                    modifier = Modifier
                                        .size(144.dp)
                                        .clip(CircleShape)
                                        .border(3.dp, SuccessGreen, CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        localFaceBmp != null -> {
                                            Image(
                                                bitmap = localFaceBmp.asImageBitmap(),
                                                contentDescription = "Verified live selfie",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        !remoteFaceUrl.isNullOrBlank() -> {
                                            SignedRemoteImage(
                                                url = remoteFaceUrl,
                                                contentDescription = "Verified live selfie",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = ZulvazaOrange.copy(alpha = 0.14f),
                                    modifier = Modifier.size(84.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Face,
                                            contentDescription = null,
                                            tint = ZulvazaOrange,
                                            modifier = Modifier.size(44.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "Live Selfie & Liveness Check",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Complete an active blink or head-turn challenge and straight-ahead capture. Your selfie is compared biometrically against your CNIC portrait.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Button(
                                onClick = {
                                    if (!biometricConsentAccepted) {
                                        onToast("Please accept biometric processing consent first", true)
                                    } else {
                                        showFaceScanner = true
                                    }
                                },
                                enabled = !isUploadingFace,
                                colors = ButtonDefaults.buttonColors(containerColor = ZulvazaOrange),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(vertical = 14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("start_face_verification_button")
                            ) {
                                if (isUploadingFace) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Encrypting & Comparing Face...", maxLines = 1)
                                } else {
                                    Icon(
                                        imageVector = if (facePhotoPath.isNotBlank()) Icons.Default.Refresh else Icons.Default.Face,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (facePhotoPath.isNotBlank()) "Retake Live Face Scan" else "B. Start Live Face Scan",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Biometric CNIC <-> Live Selfie Face Match Card
                    if (facePhotoPath.isNotBlank() || localFaceBytes != null || cnicOcrState.isMatchingFaces) {
                        Spacer(modifier = Modifier.height(14.dp))
                        FaceMatchReportCard(
                            report = cnicOcrState.faceMatchReport,
                            isComparing = cnicOcrState.isMatchingFaces,
                            selfieBytes = localFaceBytes,
                            selfieUrl = resolveFaceUrl(facePhotoPath),
                            onCompareNow = {
                                onRunFaceMatch(
                                    localFrontOriginalBytes ?: localFrontBytes,
                                    localSelfieOriginalBytes ?: localFaceBytes,
                                    cnicFrontPath,
                                    facePhotoPath
                                )
                            }
                        )
                    }

                    val faceReadyToContinue = biometricConsentAccepted &&
                        facePhotoPath.isNotBlank() &&
                        !isUploadingFace &&
                        !cnicOcrState.isMatchingFaces

                    Spacer(modifier = Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = { step = 1 },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(if (faceReadyToContinue) 0.35f else 1f)
                                .defaultMinSize(minHeight = 52.dp)
                        ) { Text("Back", maxLines = 1) }

                        if (faceReadyToContinue) {
                            Button(
                                onClick = { step = 3 },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(0.65f)
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("step2_next_button")
                            ) {
                                Text("Continue to Details", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (!faceReadyToContinue) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = when {
                                isUploadingFace || cnicOcrState.isMatchingFaces -> "Running biometric comparison..."
                                !biometricConsentAccepted -> "Accept biometric consent above to continue."
                                else -> "Complete active liveness face scan above to continue."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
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

                            Text("Identity Details (Verify CNIC Match)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Confirm your details match your uploaded CNIC card.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (cnicOcrState.status == CnicOcrStatus.PROCESSING || cnicOcrState.isVerifyingMatch) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    color = ZulvazaOrange.copy(alpha = 0.10f),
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
                                            color = ZulvazaOrange
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (cnicOcrState.isVerifyingMatch) {
                                                "Verifying details against CNIC..."
                                            } else {
                                                "Reading CNIC details..."
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ZulvazaOrange,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            } else if (cnicOcrState.status == CnicOcrStatus.COMPLETED) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    color = SuccessGreen.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "CNIC scan complete",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SuccessGreen,
                                            fontWeight = FontWeight.SemiBold,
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
                                            tint = ZulvazaOrange,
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
                                                    tint = if (gender == key) ZulvazaOrange else MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    color = ErrorRedSoft,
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
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = { step = 2 },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(0.35f)
                                .defaultMinSize(minHeight = 52.dp)
                        ) { Text("Back", maxLines = 1) }

                        Button(
                            onClick = {
                                when {
                                    fullName.isBlank() -> onToast("Enter your full legal name", true)
                                    !CnicMatchValidator.isValidPakistaniCnicNumber(cnicDigits) ->
                                        onToast("Enter a valid 13-digit Pakistani CNIC", true)
                                    dateOfBirth.isBlank() -> onToast("Select your date of birth", true)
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
                                .weight(0.65f)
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
                                Text("Checking CNIC...", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            } else {
                                Text("Continue to Contact", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // ================= STEP 4: PHONE, WHATSAPP (+92) & LOCATION =================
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
                            val cityBringer = remember { BringIntoViewRequester() }
                            val stateBringer = remember { BringIntoViewRequester() }
                            val streetBringer = remember { BringIntoViewRequester() }
                            val addrBringer = remember { BringIntoViewRequester() }
                            val addr2Bringer = remember { BringIntoViewRequester() }
                            val zipBringer = remember { BringIntoViewRequester() }

                            Text("Contact Numbers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = phoneDigits,
                                onValueChange = { raw -> phoneDigits = Formatters.sanitizeLocalPakistanPhone(raw) },
                                label = { Text("Mobile Phone (11 digits)", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("03001234567", maxLines = 1, softWrap = false) },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                supportingText = {
                                    Text(
                                        text = if (phoneDigits.isNotEmpty() && !phoneDigits.startsWith("0")) {
                                            "Must start with 0 (e.g. 03001234567)"
                                        } else {
                                            "${phoneDigits.length}/11 digits"
                                        },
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

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = whatsappDigits10,
                                onValueChange = { raw ->
                                    whatsappDigits10 = raw.filter { it.isDigit() }.take(10)
                                },
                                label = { Text("WhatsApp (10 digits)", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("3001234567", maxLines = 1, softWrap = false) },
                                prefix = {
                                    Text(
                                        text = "+92 ",
                                        fontWeight = FontWeight.Bold,
                                        color = ZulvazaOrange,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_whatsapp),
                                        contentDescription = "WhatsApp",
                                        tint = Color.Unspecified,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                supportingText = {
                                    Text(
                                        text = if (whatsappDigits10.isNotEmpty() && !whatsappDigits10.startsWith("3")) {
                                            "Start with 3 (e.g. 3001234567)"
                                        } else {
                                            "${whatsappDigits10.length}/10 digits after +92"
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                isError = whatsappDigits10.isNotEmpty() && !Regex("^3\\d{9}$").matches(whatsappDigits10),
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

                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Pickup & Business Location", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(10.dp))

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
                                    onToast("Location updated — verify your address details below", false)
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
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = { step = 3 },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(0.35f)
                                .defaultMinSize(minHeight = 52.dp)
                        ) { Text("Back", maxLines = 1, overflow = TextOverflow.Ellipsis) }

                        Button(
                            onClick = {
                                when {
                                    !Formatters.isValidLocalPakistanPhone(phoneDigits) ->
                                        onToast("Enter valid 11-digit mobile starting with 0 (e.g. 03001234567)", true)
                                    !Regex("^3\\d{9}$").matches(whatsappDigits10) ->
                                        onToast("Enter valid 10-digit WhatsApp after +92 (e.g. 3001234567)", true)
                                    city.isBlank() || street.isBlank() || state.isBlank() || address.isBlank() ->
                                        onToast("Please fill city, state, street, and address", true)
                                    zipCode.length != 5 ->
                                        onToast("Enter a 5-digit Pakistan postal code", true)
                                    else -> step = 5
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(0.65f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("step4_next_button")
                        ) {
                            Text("Next: Store Setup", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // ================= STEP 5: STORE PROFILE SETUP & FINAL SUBMIT =================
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
                                    .background(ZulvazaNavy)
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
                                        .border(2.dp, ZulvazaOrange, CircleShape)
                                        .clickable(enabled = !uploadingStoreLogo) {
                                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        }
                                        .testTag("onboarding_store_logo"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!logoUrl.isNullOrBlank()) {
                                        SignedRemoteImage(url = logoUrl, contentDescription = "Store logo", modifier = Modifier.fillMaxSize())
                                    } else {
                                        Icon(Icons.Default.Storefront, contentDescription = null, tint = ZulvazaOrange, modifier = Modifier.size(32.dp))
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
                        OutlinedButton(
                            onClick = { step = 4 },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            modifier = Modifier
                                .weight(0.35f)
                                .defaultMinSize(minHeight = 52.dp)
                        ) {
                            Text("Back", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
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
                                        val fmReport = cnicOcrState.faceMatchReport
                                        val resolvedScore = fmReport?.scorePercent ?: initial.faceMatchScore
                                        val resolvedVerdict = fmReport?.verdict?.label ?: initial.faceMatchVerdict
                                        val enrichedSummary = buildString {
                                            append(baseSummary)
                                            if (resolvedScore != null && resolvedVerdict.isNotBlank()) {
                                                append("|face_match=${resolvedScore.roundToInt()}%:${resolvedVerdict}")
                                            }
                                            append("|consent=$biometricConsentAccepted")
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
                                            faceMatchScore = resolvedScore,
                                            faceMatchVerdict = resolvedVerdict,
                                            biometricConsentAccepted = biometricConsentAccepted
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
                                .weight(0.65f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("kyc_submit_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Submit Verification", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                tint = ZulvazaOrange,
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
private fun BiometricConsentCard(
    accepted: Boolean,
    onToggle: (Boolean) -> Unit,
    encryptedCount: Int,
    onRequestSecureWipe: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (accepted) SuccessGreen.copy(alpha = 0.08f) else ZulvazaOrange.copy(alpha = 0.08f),
        border = BorderStroke(
            1.dp,
            if (accepted) SuccessGreen.copy(alpha = 0.35f) else ZulvazaOrange.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(!accepted) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = accepted,
                    onCheckedChange = onToggle,
                    colors = CheckboxDefaults.colors(
                        checkedColor = SuccessGreen,
                        uncheckedColor = ZulvazaOrange
                    ),
                    modifier = Modifier.testTag("biometric_consent_checkbox")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Camera & Biometric Consent",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "I consent to on-device OCR, active face liveness, and CNIC portrait comparison. Sensitive files are AES-256 encrypted in app-private storage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (encryptedCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "$encryptedCount encrypted biometric file(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(
                        onClick = onRequestSecureWipe,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 32.dp)
                            .testTag("secure_delete_biometrics_button")
                    ) {
                        Icon(
                            Icons.Default.DeleteForever,
                            contentDescription = "Secure Wipe",
                            tint = ErrorRed,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Secure Wipe",
                            style = MaterialTheme.typography.labelMedium,
                            color = ErrorRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FaceMatchReportCard(
    report: FaceMatchReport?,
    isComparing: Boolean,
    selfieBytes: ByteArray?,
    selfieUrl: String?,
    onCompareNow: () -> Unit
) {
    val verdictColor = when (report?.verdict) {
        FaceMatchVerdict.MATCH -> SuccessGreen
        FaceMatchVerdict.REVIEW -> Color(0xFFD97706)
        FaceMatchVerdict.NO_MATCH -> ErrorRed
        null -> MaterialTheme.colorScheme.outline
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, verdictColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("face_match_result_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CNIC ↔ Selfie Face Match",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (report != null && !isComparing) {
                    Surface(
                        color = verdictColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${report.verdict.label} • ${report.scorePercent.roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = verdictColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isComparing) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = ZulvazaOrange)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Extracting CNIC portrait & comparing biometric geometry...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (report != null) {
                val cnicPortraitBmp = remember(report.cnicPortraitBytes) {
                    report.cnicPortraitBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                }
                val selfieBmp = remember(selfieBytes) {
                    selfieBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.5.dp, verdictColor, RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (cnicPortraitBmp != null) {
                                Image(
                                    bitmap = cnicPortraitBmp.asImageBitmap(),
                                    contentDescription = "Extracted CNIC portrait",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("CNIC Portrait", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = when (report.verdict) {
                                FaceMatchVerdict.MATCH -> Icons.Default.CheckCircle
                                FaceMatchVerdict.REVIEW -> Icons.Default.Warning
                                FaceMatchVerdict.NO_MATCH -> Icons.Default.Error
                            },
                            contentDescription = report.verdict.label,
                            tint = verdictColor,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${report.scorePercent.roundToInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = verdictColor
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.5.dp, verdictColor, RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                selfieBmp != null -> Image(
                                    bitmap = selfieBmp.asImageBitmap(),
                                    contentDescription = "Captured live selfie",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                !selfieUrl.isNullOrBlank() -> SignedRemoteImage(
                                    url = selfieUrl,
                                    contentDescription = "Captured live selfie",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                else -> Icon(Icons.Default.Face, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Live Selfie", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = report.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onCompareNow,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .testTag("rerun_face_match_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Re-run Biometric Match", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Text(
                    text = "Compare the portrait on your CNIC Front with your live selfie.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onCompareNow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("rerun_face_match_button")
                ) {
                    Text("Run Face Match Now")
                }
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
                Surface(
                    color = if (hasCapturedImage) SuccessGreen.copy(alpha = 0.14f) else ZulvazaOrange.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isFrontCard) "CNIC FRONT" else "CNIC BACK",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasCapturedImage) SuccessGreen else ZulvazaOrange,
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
                    border = BorderStroke(1.dp, ZulvazaOrange.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .testTag(if (isFrontCard) "rescan_cnic_front_button" else "rescan_cnic_back_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Rescan $title",
                        tint = ZulvazaOrange,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Rescan",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZulvazaOrange,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (hasCapturedImage) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            else ZulvazaNavy.copy(alpha = 0.05f),
            shadowElevation = if (hasCapturedImage) 3.dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(85.6f / 54f)
                .border(
                    width = 1.8.dp,
                    color = if (hasCapturedImage) SuccessGreen else ZulvazaOrange.copy(alpha = 0.55f * shimmerAlpha),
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
                                        .background(ZulvazaOrange.copy(alpha = 0.35f * shimmerAlpha))
                                )
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    tint = ZulvazaOrange.copy(alpha = 0.7f),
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
                                        color = ZulvazaNavy.copy(alpha = 0.12f),
                                        modifier = Modifier.size(width = 48.dp, height = 56.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = ZulvazaNavy.copy(alpha = 0.55f),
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
                                                .background(ZulvazaNavy.copy(alpha = 0.16f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.65f)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(ZulvazaNavy.copy(alpha = 0.12f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.9f)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(ZulvazaOrange.copy(alpha = 0.24f))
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
                                                .background(ZulvazaNavy.copy(alpha = 0.16f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.60f)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(ZulvazaNavy.copy(alpha = 0.12f))
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ZulvazaNavy.copy(alpha = 0.14f),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Badge,
                                                contentDescription = null,
                                                tint = ZulvazaNavy.copy(alpha = 0.55f),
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
        if (hasCapturedImage && qualityBadge.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = qualityBadge,
                style = MaterialTheme.typography.labelSmall,
                color = SuccessGreen,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
