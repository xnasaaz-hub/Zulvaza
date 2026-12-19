package com.zulvaza.sellercenter.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.zulvaza.sellercenter.ui.icons.CameraAlt
import androidx.compose.material.icons.filled.Close
import com.zulvaza.sellercenter.ui.icons.ContentCopy
import com.zulvaza.sellercenter.ui.icons.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import com.zulvaza.sellercenter.ui.icons.Inventory2
import com.zulvaza.sellercenter.ui.icons.Link
import androidx.compose.material.icons.filled.LocationOn
import com.zulvaza.sellercenter.ui.icons.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import com.zulvaza.sellercenter.ui.icons.Storefront
import com.zulvaza.sellercenter.ui.icons.Verified
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.zulvaza.sellercenter.R
import com.zulvaza.sellercenter.data.model.ProductItem
import com.zulvaza.sellercenter.data.model.ProductStatus
import com.zulvaza.sellercenter.data.model.SellerStore
import com.zulvaza.sellercenter.data.model.SellerVerification
import com.zulvaza.sellercenter.data.model.SocialPlatform
import com.zulvaza.sellercenter.data.model.VerificationStatus
import com.zulvaza.sellercenter.ui.components.EmptyStateCard
import com.zulvaza.sellercenter.ui.components.ImageCropDialog
import com.zulvaza.sellercenter.ui.components.ProductStatusBadge
import com.zulvaza.sellercenter.ui.components.SignedRemoteImage
import com.zulvaza.sellercenter.ui.components.SocialBrandBadge
import com.zulvaza.sellercenter.ui.components.StoreUsernameField
import com.zulvaza.sellercenter.ui.components.StoreUsernameUiState
import com.zulvaza.sellercenter.ui.components.ZulvazaFieldShape
import com.zulvaza.sellercenter.ui.components.copyToClipboard
import com.zulvaza.sellercenter.ui.components.openExternalUrl
import com.zulvaza.sellercenter.ui.components.zulvazaOutlinedFieldColors
import com.zulvaza.sellercenter.ui.theme.ErrorRed
import com.zulvaza.sellercenter.ui.theme.ErrorRedLight
import com.zulvaza.sellercenter.ui.theme.JetBrainsMonoFontFamily
import com.zulvaza.sellercenter.ui.theme.LocalThemePreset
import com.zulvaza.sellercenter.ui.theme.SuccessGreen
import com.zulvaza.sellercenter.ui.theme.SuccessGreenLight
import com.zulvaza.sellercenter.ui.theme.statusForeground
import com.zulvaza.sellercenter.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreProfileScreen(
    store: SellerStore?,
    verification: SellerVerification,
    products: List<ProductItem>,
    resolveStoreMedia: (String?) -> String?,
    resolveProductImage: (String) -> String?,
    onUploadStoreMediaBytes: suspend (ByteArray, String, String, String?, (Float) -> Unit) -> String,
    onSaveStoreMedia: (Boolean, String) -> Unit,
    onDeleteStoreMedia: (Boolean) -> Unit,
    onEditStore: () -> Unit,
    onShareStore: () -> Unit,
    onOpenProductDetail: (ProductItem) -> Unit,
    onBack: (() -> Unit)? = null,
    onToast: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeSocials = store?.socialProfiles?.filter { it.active && it.url.isNotBlank() }.orEmpty()
    val approvedProducts = remember(products) { products.filter { it.status == ProductStatus.APPROVED } }
    val slugHandle = store?.slug?.takeIf { it.isNotBlank() }
    val storefrontUrl = if (slugHandle != null) {
        "https://zulvaza.com/shop/$slugHandle"
    } else {
        "https://zulvaza.com"
    }

    val sellerLocationLabel = remember(verification.details) {
        listOf(verification.details.city.trim(), verification.details.state.trim())
            .filter { it.isNotBlank() }
            .joinToString(", ")
    }

    var uploadingLogo by remember { mutableStateOf(false) }
    var uploadingBanner by remember { mutableStateOf(false) }
    var mediaSheetTarget by remember { mutableStateOf<Pair<Boolean, String?>?>(null) }
    var cropMediaTarget by remember { mutableStateOf<Pair<Boolean, Uri>?>(null) }
    var pendingCameraIsLogo by remember { mutableStateOf<Boolean?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            cropMediaTarget = true to uri
        }
    }

    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            cropMediaTarget = false to uri
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        val isLogoCapture = pendingCameraIsLogo
        pendingCameraUri = null
        pendingCameraIsLogo = null
        if (success && capturedUri != null && isLogoCapture != null) {
            cropMediaTarget = isLogoCapture to capturedUri
        }
    }

    fun launchStoreCamera(isLogo: Boolean) {
        runCatching {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "store_${if (isLogo) "logo" else "banner"}_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraIsLogo = isLogo
            pendingCameraUri = uri
            cameraCaptureLauncher.launch(uri)
        }.onFailure {
            pendingCameraIsLogo = null
            pendingCameraUri = null
            onToast("Unable to open device camera", true)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val isLogo = pendingCameraIsLogo ?: true
        if (granted) {
            launchStoreCamera(isLogo)
        } else {
            pendingCameraIsLogo = null
            onToast("Camera permission is needed to take a photo", true)
        }
    }

    val activeCropMedia = cropMediaTarget
    if (activeCropMedia != null) {
        val (isLogo, pickedUri) = activeCropMedia
        ImageCropDialog(
            imageUri = pickedUri,
            isCircularLogo = isLogo,
            title = if (isLogo) "Crop & Adjust Store Logo" else "Crop & Adjust Cover Banner",
            onCropped = { croppedBytes ->
                cropMediaTarget = null
                scope.launch {
                    if (isLogo) uploadingLogo = true else uploadingBanner = true
                    try {
                        val uploadedPath = onUploadStoreMediaBytes(
                            croppedBytes,
                            "jpg",
                            "image/jpeg",
                            null
                        ) {}
                        onSaveStoreMedia(isLogo, uploadedPath)
                    } catch (e: Exception) {
                        onToast(e.message ?: "Upload failed", true)
                    } finally {
                        uploadingLogo = false
                        uploadingBanner = false
                    }
                }
            },
            onCancel = { cropMediaTarget = null }
        )
    }

    // JazzCash Business-Style Bottom Sheet for Logo & Banner Preview/Edit/Crop/Delete
    val activeMediaSheet = mediaSheetTarget
    if (activeMediaSheet != null) {
        val (isLogo, currentMediaUrl) = activeMediaSheet
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { mediaSheetTarget = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isLogo) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(124.dp)
                    ) {
                        if (!currentMediaUrl.isNullOrBlank()) {
                            SignedRemoteImage(
                                url = currentMediaUrl,
                                contentDescription = "Store logo preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = "Store logo",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) {
                        if (!currentMediaUrl.isNullOrBlank()) {
                            SignedRemoteImage(
                                url = currentMediaUrl,
                                contentDescription = "Store banner preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_seller_hero),
                                contentDescription = "Default banner preview",
                                contentScale = ContentScale.Crop,
                                alpha = 0.6f,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = if (isLogo) "Edit store logo" else "Edit cover banner",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                Spacer(modifier = Modifier.height(6.dp))

                StoreMediaSheetActionRow(
                    icon = Icons.Default.PhotoLibrary,
                    label = "Choose Photo",
                    tint = MaterialTheme.colorScheme.primary,
                    testTag = if (isLogo) "choose_store_logo_button" else "choose_store_banner_button",
                    onClick = {
                        mediaSheetTarget = null
                        if (isLogo) {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } else {
                            bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    }
                )

                StoreMediaSheetActionRow(
                    icon = Icons.Default.CameraAlt,
                    label = "Take Photo",
                    tint = MaterialTheme.colorScheme.primary,
                    testTag = if (isLogo) "take_store_logo_button" else "take_store_banner_button",
                    onClick = {
                        mediaSheetTarget = null
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            launchStoreCamera(isLogo)
                        } else {
                            pendingCameraIsLogo = isLogo
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }
                )

                if (!currentMediaUrl.isNullOrBlank()) {
                    val delColor = statusForeground(ErrorRed, ErrorRedLight)
                    StoreMediaSheetActionRow(
                        icon = Icons.Default.DeleteOutline,
                        label = "Delete Photo",
                        tint = delColor,
                        labelColor = delColor,
                        testTag = if (isLogo) "delete_store_logo_button" else "delete_store_banner_button",
                        onClick = {
                            mediaSheetTarget = null
                            onDeleteStoreMedia(isLogo)
                        }
                    )
                }
            }
        }
    }

    val bannerUrl = resolveStoreMedia(store?.bannerPath)
    val logoUrl = resolveStoreMedia(store?.logoPath)
    val preset = LocalThemePreset.current
    val verifiedColor = statusForeground(SuccessGreen, SuccessGreenLight)
    val bgColor = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            // Sleek Hero Banner + Seamless Vignette Fade into Surface Background
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 8f)
                    .background(
                        Brush.linearGradient(
                            listOf(preset.ribbonTop, preset.ribbonMid, preset.ribbonBottom)
                        )
                    )
                    .clickable(enabled = !uploadingBanner) {
                        mediaSheetTarget = false to bannerUrl
                    }
                    .testTag("store_profile_banner_box")
            ) {
                if (!bannerUrl.isNullOrBlank()) {
                    SignedRemoteImage(
                        url = bannerUrl,
                        contentDescription = "Store cover banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_seller_hero),
                        contentDescription = "Default store banner",
                        contentScale = ContentScale.Crop,
                        alpha = 0.28f,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Soft top/bottom scrim fading cleanly into active Light/Dark background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.30f),
                                0.45f to Color.Transparent,
                                0.78f to bgColor.copy(alpha = 0.35f),
                                1.0f to bgColor
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("store_profile_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.48f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uploadingBanner) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uploadingBanner) "Uploading..." else "Cover",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Centered Overlapping Avatar & Store Identity (proper negative offset without trailing gap)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-46).dp)
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(modifier = Modifier.size(96.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(3.5.dp, bgColor),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .clickable(enabled = !uploadingLogo) {
                                    mediaSheetTarget = true to logoUrl
                                }
                                .testTag("store_profile_logo_circle")
                        ) {
                            when {
                                uploadingLogo -> {
                                    Box(contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(26.dp),
                                            strokeWidth = 2.5.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                !logoUrl.isNullOrBlank() -> {
                                    SignedRemoteImage(
                                        url = logoUrl,
                                        contentDescription = "Store logo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Storefront,
                                            contentDescription = "Upload store logo",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(40.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            border = BorderStroke(2.dp, bgColor),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Change logo",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = store?.shopName?.takeIf { it.isNotBlank() } ?: "My Store",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (verification.status == VerificationStatus.APPROVED) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified seller",
                                tint = verifiedColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (slugHandle != null || sellerLocationLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = listOfNotNull(
                                    slugHandle?.let { "@$it" },
                                    sellerLocationLabel.takeIf { it.isNotBlank() }
                                ).joinToString("  •  "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val storeBio = store?.bio?.trim().orEmpty()
                    if (storeBio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = storeBio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Clean Action Bar (Edit • Copy • Share)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onEditStore,
                            shape = RoundedCornerShape(14.dp),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("edit_store_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Store", fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    copyToClipboard(context, "Storefront URL", storefrontUrl)
                                    onToast("Link copied", false)
                                }
                                .testTag("copy_store_handle_pill")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy store link",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onShareStore)
                                .testTag("share_store_button")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share store",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Clean Store Snapshot Card
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StoreStatCell(
                                value = approvedProducts.size.toString(),
                                label = "Live",
                                valueColor = MaterialTheme.colorScheme.primary,
                                isMono = true
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(MaterialTheme.colorScheme.outline)
                            )
                            StoreStatCell(
                                value = products.size.toString(),
                                label = "Products",
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                isMono = true
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(MaterialTheme.colorScheme.outline)
                            )
                            StoreStatCell(
                                value = if (verification.status == VerificationStatus.APPROVED) "Verified" else verification.status.label,
                                label = "Status",
                                valueColor = if (verification.status == VerificationStatus.APPROVED) verifiedColor else MaterialTheme.colorScheme.onSurface,
                                isMono = false
                            )
                        }
                    }

                    if (activeSocials.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeSocials.forEach { sp ->
                                SocialBrandBadge(
                                    platform = sp.platform,
                                    label = SocialPlatform.fromKey(sp.platform).displayName,
                                    onClick = { openExternalUrl(context, sp.url) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Storefront Live Products Section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Live Products",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "${approvedProducts.size}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (approvedProducts.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.Inventory2,
                            title = "No live products",
                            subtitle = if (products.isEmpty()) "Add products to display them in your store." else "Pending approval."
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            approvedProducts.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { product ->
                                        Card(
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable { onOpenProductDetail(product) }
                                                .testTag("store_product_card_${product.id}")
                                        ) {
                                            Column {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(1f)
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                ) {
                                                    SignedRemoteImage(
                                                        url = product.imagePaths.firstOrNull()?.let(resolveProductImage),
                                                        contentDescription = product.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = product.name,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = Formatters.formatPkr(product.price),
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreStatCell(
    value: String,
    label: String,
    valueColor: Color,
    isMono: Boolean
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontFamily = if (isMono) JetBrainsMonoFontFamily else null,
            style = if (isMono) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StoreMediaSheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = tint.copy(alpha = 0.1f),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StoreProductRowCard(
    product: ProductItem,
    imageUrl: String?,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("store_product_card_${product.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SignedRemoteImage(
                url = imageUrl,
                contentDescription = product.name,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                ProductStatusBadge(status = product.status)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Formatters.formatPkr(product.price),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (product.category.isNotBlank()) {
                    Text(
                        text = product.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open product details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EditStoreSheetContent(
    initialStore: SellerStore?,
    isBusy: Boolean,
    usernameConflictNonce: Int = 0,
    onCheckStoreUsername: suspend (String) -> String,
    onSaveStore: (SellerStore, () -> Unit) -> Unit,
    onToast: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var shopName by remember(initialStore) { mutableStateOf(initialStore?.shopName ?: "") }
    var slug by remember(initialStore) { mutableStateOf(initialStore?.slug ?: "") }
    var usernameManuallyEdited by remember(initialStore) { mutableStateOf(!initialStore?.slug.isNullOrBlank()) }
    var usernameUiState by remember { mutableStateOf(StoreUsernameUiState()) }
    var bio by remember(initialStore) { mutableStateOf(initialStore?.bio ?: "") }

    val preservedIntroduction = initialStore?.introduction ?: ""
    val preservedLogoPath = initialStore?.logoPath
    val preservedBannerPath = initialStore?.bannerPath
    val preservedSocialProfiles = initialStore?.socialProfiles ?: emptyList()

    val nameRequester = remember { BringIntoViewRequester() }
    val slugRequester = remember { BringIntoViewRequester() }
    val bioRequester = remember { BringIntoViewRequester() }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .heightIn(max = 760.dp)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Edit Store Details", style = MaterialTheme.typography.headlineSmall)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Tap your logo or cover banner on My Store to preview, upload a new photo, or delete.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = shopName,
                    onValueChange = {
                        shopName = it
                        if (!usernameManuallyEdited) {
                            slug = Formatters.generateStoreUsernameFromName(it)
                        }
                    },
                    label = { Text("Store Name") },
                    singleLine = true,
                    shape = ZulvazaFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(nameRequester)
                        .onFocusEvent { if (it.isFocused) scope.launch { delay(180); nameRequester.bringIntoView() } }
                        .testTag("store_name_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                StoreUsernameField(
                    username = slug,
                    storeName = shopName,
                    initialSavedUsername = initialStore?.slug.orEmpty(),
                    recheckTrigger = usernameConflictNonce,
                    onUsernameChange = { slug = it },
                    onUserEdited = { usernameManuallyEdited = true },
                    onCheckUsername = onCheckStoreUsername,
                    onStateChange = { usernameUiState = it },
                    fieldModifier = Modifier
                        .bringIntoViewRequester(slugRequester)
                        .onFocusEvent { if (it.isFocused) scope.launch { delay(180); slugRequester.bringIntoView() } },
                    testTag = "store_slug_input"
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Short Bio") },
                    minLines = 2,
                    shape = ZulvazaFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(bioRequester)
                        .onFocusEvent { if (it.isFocused) scope.launch { delay(180); bioRequester.bringIntoView() } }
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = {
                when {
                    shopName.isBlank() -> onToast("Enter your store name", true)
                    !usernameUiState.canProceed -> onToast("Choose an available store username", true)
                    else -> {
                        onSaveStore(
                            SellerStore(
                                sellerId = initialStore?.sellerId ?: "",
                                shopName = shopName.trim(),
                                slug = slug.trim(),
                                bio = bio.trim(),
                                introduction = preservedIntroduction,
                                logoPath = preservedLogoPath,
                                bannerPath = preservedBannerPath,
                                socialProfiles = preservedSocialProfiles
                            ),
                            onDismiss
                        )
                    }
                }
            },
            enabled = shopName.isNotBlank() && usernameUiState.canProceed && !usernameUiState.isChecking && !isBusy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .testTag("save_store_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text(
                    "Save Store Profile",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
