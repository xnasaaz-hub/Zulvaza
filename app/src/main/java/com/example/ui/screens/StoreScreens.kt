package com.example.ui.screens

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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.ProductItem
import com.example.data.model.ProductStatus
import com.example.data.model.SellerStore
import com.example.data.model.SellerVerification
import com.example.data.model.SocialPlatform
import com.example.data.model.VerificationStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ImageCropDialog
import com.example.ui.components.ProductStatusBadge
import com.example.ui.components.SignedRemoteImage
import com.example.ui.components.SocialBrandBadge
import com.example.ui.components.StoreUsernameField
import com.example.ui.components.StoreUsernameUiState
import com.example.ui.components.ZulvazaFieldShape
import com.example.ui.components.copyToClipboard
import com.example.ui.components.openExternalUrl
import com.example.ui.components.zulvazaOutlinedFieldColors
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.ZulvazaNavy
import com.example.ui.theme.ZulvazaOrange
import com.example.util.Formatters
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
        listOf(verification.details.state.trim(), verification.details.city.trim())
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
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "store_${if (isLogo) "logo" else "banner"}_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraIsLogo = isLogo
        pendingCameraUri = uri
        cameraCaptureLauncher.launch(uri)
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

    if (cropMediaTarget != null) {
        val (isLogo, pickedUri) = cropMediaTarget!!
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
    if (mediaSheetTarget != null) {
        val (isLogo, currentMediaUrl) = mediaSheetTarget!!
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
                        border = BorderStroke(2.dp, ZulvazaOrange.copy(alpha = 0.7f)),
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
                                    tint = ZulvazaOrange,
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ZulvazaNavy,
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
                    text = if (isLogo) "Edit your store logo" else "Edit your store banner",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                Spacer(modifier = Modifier.height(6.dp))

                StoreMediaSheetActionRow(
                    icon = Icons.Default.PhotoLibrary,
                    label = "Choose Photo",
                    tint = ZulvazaNavy,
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
                    tint = ZulvazaNavy,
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
                    StoreMediaSheetActionRow(
                        icon = Icons.Default.DeleteOutline,
                        label = "Delete Photo",
                        tint = ErrorRed,
                        labelColor = ErrorRed,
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
        ) {
            // Hero Cover Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(Brush.linearGradient(listOf(ZulvazaNavy, ZulvazaOrange)))
                    .clickable(enabled = !uploadingBanner) {
                        mediaSheetTarget = false to bannerUrl
                    }
                    .testTag("store_profile_banner_box")
            ) {
                if (!bannerUrl.isNullOrBlank()) {
                    SignedRemoteImage(
                        url = bannerUrl,
                        contentDescription = "Store cover banner",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_seller_hero),
                        contentDescription = "Default store banner",
                        contentScale = ContentScale.Crop,
                        alpha = 0.48f,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Multi-stop depth scrim for crisp contrast on top buttons & lower transition
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Transparent,
                                    ZulvazaNavy.copy(alpha = 0.62f)
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.50f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onBack)
                                .testTag("store_profile_back_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Home",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.size(44.dp))
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.52f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uploadingBanner) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    uploadingBanner -> "Uploading..."
                                    !bannerUrl.isNullOrBlank() -> "Edit Cover"
                                    else -> "Add Cover"
                                },
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Layered Store Identity Container overlapping Hero Cover
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-26).dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                ) {
                    // Store Logo Emblem + Title + Verified Pill + Handle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(84.dp)) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(2.5.dp, ZulvazaOrange.copy(alpha = 0.85f)),
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable(enabled = !uploadingLogo) {
                                        mediaSheetTarget = true to logoUrl
                                    }
                                    .testTag("store_profile_logo_circle")
                            ) {
                                when {
                                    uploadingLogo -> {
                                        Box(contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp, color = ZulvazaOrange)
                                        }
                                    }
                                    !logoUrl.isNullOrBlank() -> {
                                        SignedRemoteImage(
                                            url = logoUrl,
                                            contentDescription = "Store logo",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    else -> {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.background(ZulvazaOrange.copy(alpha = 0.08f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Storefront,
                                                contentDescription = "Upload store logo",
                                                tint = ZulvazaOrange,
                                                modifier = Modifier.size(36.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = ZulvazaOrange,
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.background),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 4.dp, y = 4.dp)
                                    .size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "Edit logo",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = store?.shopName?.takeIf { it.isNotBlank() } ?: "Set Up Your Storefront",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (verification.status == VerificationStatus.APPROVED) {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = "Verified seller",
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            if (slugHandle != null) {
                                Surface(
                                    color = ZulvazaOrange.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ZulvazaOrange.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            copyToClipboard(context, "Storefront URL", storefrontUrl)
                                            onToast("Copied $storefrontUrl", false)
                                        }
                                        .testTag("copy_store_handle_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "zulvaza.com/shop/$slugHandle",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ZulvazaOrange,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copy storefront URL",
                                            tint = ZulvazaOrange,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Balanced Full-Width Action Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onEditStore,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.2.dp, ZulvazaOrange.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ZulvazaOrange),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("edit_store_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Store", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        Button(
                            onClick = onShareStore,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ZulvazaNavy,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("share_store_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Store", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Storefront KPI Ribbon
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StoreStatColumn(
                            value = products.size.toString(),
                            label = "Listings",
                            accentColor = ZulvazaNavy,
                            modifier = Modifier.weight(1f)
                        )
                        StoreStatColumn(
                            value = approvedProducts.size.toString(),
                            label = "Approved",
                            accentColor = SuccessGreen,
                            modifier = Modifier.weight(1f)
                        )
                        StoreStatColumn(
                            value = if (verification.status == VerificationStatus.APPROVED) "Live" else verification.status.label,
                            label = "Store Badge",
                            accentColor = if (verification.status == VerificationStatus.APPROVED) ZulvazaOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Bio, Description & Location Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "About Store",
                                style = MaterialTheme.typography.labelLarge,
                                color = ZulvazaOrange,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            val storeBio = store?.bio
                            if (!storeBio.isNullOrBlank()) {
                                Text(
                                    text = storeBio,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }

                            Text(
                                text = store?.introduction?.takeIf { it.isNotBlank() }
                                    ?: "Tap Edit Store to add your store bio, specialties, and delivery information.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (sellerLocationLabel.isNotBlank()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = CircleShape,
                                        color = ZulvazaOrange.copy(alpha = 0.12f),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = ZulvazaOrange,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = sellerLocationLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.testTag("store_about_location")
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
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Approved Catalog Section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ZulvazaOrange.copy(alpha = 0.12f),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Inventory2,
                                        contentDescription = null,
                                        tint = ZulvazaOrange,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Store Catalog",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            color = SuccessGreen.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "${approvedProducts.size} Live",
                                style = MaterialTheme.typography.labelMedium,
                                color = SuccessGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (approvedProducts.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.Inventory2,
                            title = if (products.isEmpty()) "No Products Yet" else "No Approved Products Yet",
                            subtitle = if (products.isEmpty()) {
                                "Add products from the Add Product tab to display them on your public store profile."
                            } else {
                                "Your ${products.size} submitted product(s) will appear here automatically once approved."
                            }
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            approvedProducts.forEach { product ->
                                StoreProductRowCard(
                                    product = product,
                                    imageUrl = product.imagePaths.firstOrNull()?.let(resolveProductImage),
                                    onClick = { onOpenProductDetail(product) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                    .size(82.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProductStatusBadge(status = product.status)
                    if (product.category.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = product.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Formatters.formatPkr(product.price),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        color = ZulvazaOrange,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Stock: ${product.stock}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreStatColumn(
    value: String,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
    var introduction by remember(initialStore) { mutableStateOf(initialStore?.introduction ?: "") }

    val preservedLogoPath = initialStore?.logoPath
    val preservedBannerPath = initialStore?.bannerPath
    val preservedSocialProfiles = initialStore?.socialProfiles ?: emptyList()

    val nameRequester = remember { BringIntoViewRequester() }
    val slugRequester = remember { BringIntoViewRequester() }
    val bioRequester = remember { BringIntoViewRequester() }
    val introRequester = remember { BringIntoViewRequester() }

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
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = introduction,
                    onValueChange = { introduction = it },
                    label = { Text("About / Store Description") },
                    minLines = 3,
                    shape = ZulvazaFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(introRequester)
                        .onFocusEvent { if (it.isFocused) scope.launch { delay(180); introRequester.bringIntoView() } }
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
                                introduction = introduction.trim(),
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
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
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
