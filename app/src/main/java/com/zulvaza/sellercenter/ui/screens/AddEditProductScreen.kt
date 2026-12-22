package com.zulvaza.sellercenter.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zulvaza.sellercenter.data.model.MarketplaceCategory
import com.zulvaza.sellercenter.data.model.MarketplaceSubcategory
import com.zulvaza.sellercenter.data.model.ProductDraft
import com.zulvaza.sellercenter.data.model.ProductItem
import com.zulvaza.sellercenter.data.model.VerificationStatus
import com.zulvaza.sellercenter.ui.components.ProductMediaGallery
import com.zulvaza.sellercenter.ui.components.ZulvazaFieldShape
import com.zulvaza.sellercenter.ui.components.zulvazaOutlinedFieldColors
import com.zulvaza.sellercenter.ui.icons.Category
import com.zulvaza.sellercenter.ui.icons.CloudUpload
import com.zulvaza.sellercenter.ui.icons.ErrorOutline
import com.zulvaza.sellercenter.ui.icons.PhotoLibrary
import com.zulvaza.sellercenter.ui.icons.Publish
import com.zulvaza.sellercenter.ui.icons.RadioButtonUnchecked
import com.zulvaza.sellercenter.ui.icons.Save
import com.zulvaza.sellercenter.ui.icons.VerifiedUser
import com.zulvaza.sellercenter.ui.theme.ErrorRed
import com.zulvaza.sellercenter.ui.theme.ErrorRedLight
import com.zulvaza.sellercenter.ui.theme.ErrorRedSoft
import com.zulvaza.sellercenter.ui.theme.SuccessGreen
import com.zulvaza.sellercenter.ui.theme.SuccessGreenLight
import com.zulvaza.sellercenter.ui.theme.WarningAmber
import com.zulvaza.sellercenter.ui.theme.WarningAmberLight
import com.zulvaza.sellercenter.ui.theme.WarningAmberSoft
import com.zulvaza.sellercenter.ui.theme.statusForeground
import com.zulvaza.sellercenter.ui.theme.statusSoftContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddEditProductScreen(
    editingProduct: ProductItem?,
    resumingDraft: ProductDraft?,
    sellerId: String,
    verificationStatus: VerificationStatus = VerificationStatus.APPROVED,
    isBusy: Boolean,
    formResetKey: Int = 0,
    categories: List<MarketplaceCategory> = emptyList(),
    subcategories: List<MarketplaceSubcategory> = emptyList(),
    isCategoriesLoading: Boolean = false,
    categoriesLoaded: Boolean = false,
    categoriesError: String? = null,
    onLoadCategories: (forceRefresh: Boolean) -> Unit = {},
    resolveImageUrl: (String) -> String?,
    resolveVideoUrl: (String) -> String? = { null },
    onUploadImage: suspend (Uri, (Float) -> Unit) -> String,
    onUploadVideo: suspend (Uri, (Float) -> Unit) -> String,
    onSaveDraft: suspend (ProductDraft, Boolean) -> ProductDraft?,
    onSubmitProduct: (
        editingProduct: ProductItem?,
        name: String,
        category: String,
        subcategory: String,
        price: Double,
        stock: Int,
        description: String,
        imagePaths: List<String>,
        videoPath: String?,
        attributes: Map<String, String>,
        draftIdToDelete: String?
    ) -> Unit,
    onOpenVerification: (() -> Unit)? = null,
    onToast: (String, Boolean) -> Unit,
    onBack: (() -> Unit)?
) {
    if (onBack != null) {
        BackHandler { onBack() }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        onLoadCategories(false)
    }

    var currentDraftId by remember(editingProduct, resumingDraft, formResetKey) {
        mutableStateOf(resumingDraft?.id ?: "")
    }
    var name by remember(editingProduct, resumingDraft, formResetKey) {
        mutableStateOf(editingProduct?.name ?: resumingDraft?.name ?: "")
    }
    var category by remember(editingProduct, resumingDraft, formResetKey) {
        mutableStateOf(
            (editingProduct?.category ?: resumingDraft?.category).orEmpty().trim()
        )
    }
    var subcategory by remember(editingProduct, resumingDraft, formResetKey) {
        mutableStateOf(
            (editingProduct?.subcategory ?: resumingDraft?.subcategory).orEmpty().trim()
        )
    }
    var categoryError by remember(editingProduct, resumingDraft, formResetKey) {
        mutableStateOf<String?>(null)
    }
    var showCategorySheet by remember { mutableStateOf(false) }
    var showSubcategorySheet by remember { mutableStateOf(false) }

    val selectedCategoryObj = remember(category, categories) {
        if (category.isBlank()) null else categories.firstOrNull { it.name == category }
    }
    val availableSubcategories = remember(selectedCategoryObj, subcategories) {
        if (selectedCategoryObj == null) {
            emptyList()
        } else {
            subcategories.filter { it.categorySlug == selectedCategoryObj.slug }
        }
    }
    val isPreviousCategory = editingProduct != null &&
        categoriesLoaded &&
        category.isNotBlank() &&
        selectedCategoryObj == null
    val isPreviousSubcategory = editingProduct != null &&
        categoriesLoaded &&
        subcategory.isNotBlank() &&
        availableSubcategories.none { it.name == subcategory }

    val categoryDisplayText = when {
        category.isBlank() -> ""
        isPreviousCategory -> "$category (previous)"
        else -> category
    }
    val subcategoryDisplayText = when {
        subcategory.isBlank() -> ""
        isPreviousSubcategory -> "$subcategory (previous)"
        else -> subcategory
    }

    // Strictly digits-only PKR integer pricing & stock
    var priceText by remember(editingProduct, resumingDraft, formResetKey) {
        mutableStateOf(
            (editingProduct?.price ?: resumingDraft?.price)
                ?.toInt()
                ?.toString()
                ?.filter { it.isDigit() }
                ?: ""
        )
    }
    var stockText by remember(editingProduct, resumingDraft, formResetKey) {
        mutableStateOf(
            (editingProduct?.stock ?: resumingDraft?.stock)
                ?.toString()
                ?.filter { it.isDigit() }
                ?: ""
        )
    }
    var description by remember(editingProduct, resumingDraft, formResetKey) {
        mutableStateOf(editingProduct?.description ?: resumingDraft?.description ?: "")
    }
    var imagePaths by remember(editingProduct, resumingDraft, formResetKey) {
        mutableStateOf(editingProduct?.imagePaths ?: resumingDraft?.imagePaths ?: emptyList())
    }
    var videoPath by remember(editingProduct, resumingDraft, formResetKey) {
        mutableStateOf(editingProduct?.videoPath ?: resumingDraft?.videoPath)
    }
    val preservedAttributes = remember(editingProduct, resumingDraft, formResetKey) {
        editingProduct?.attributes ?: resumingDraft?.attributes ?: emptyMap()
    }
    var policyAccepted by remember(editingProduct, resumingDraft, formResetKey) {
        mutableStateOf(editingProduct != null)
    }
    val canPublishByKyc = verificationStatus == VerificationStatus.APPROVED
    val categoriesLoadFailed = categoriesError != null

    val nameRequester = remember { BringIntoViewRequester() }
    val priceRequester = remember { BringIntoViewRequester() }
    val stockRequester = remember { BringIntoViewRequester() }
    val categoryRequester = remember { BringIntoViewRequester() }
    val descRequester = remember { BringIntoViewRequester() }

    var isUploadingMedia by remember(editingProduct, resumingDraft, formResetKey) { mutableStateOf(false) }
    var mediaUploadProgress by remember(editingProduct, resumingDraft, formResetKey) { mutableFloatStateOf(0f) }
    var mediaUploadLabel by remember(editingProduct, resumingDraft, formResetKey) { mutableStateOf("") }
    var pendingPhotoUris by remember(editingProduct, resumingDraft, formResetKey) { mutableStateOf<List<Uri>>(emptyList()) }
    var selectedVideoUri by remember(editingProduct, resumingDraft, formResetKey) { mutableStateOf<Uri?>(null) }
    var showInlineVideoPlayer by remember(editingProduct, resumingDraft, formResetKey) { mutableStateOf(false) }
    var autosaveLabel by remember(editingProduct, resumingDraft, formResetKey) { mutableStateOf<String?>(null) }

    // Autosave draft every 2.5s of inactivity when adding a new product
    LaunchedEffect(name, category, subcategory, priceText, stockText, description, imagePaths, videoPath) {
        if (editingProduct != null) return@LaunchedEffect
        if (
            name.isBlank() &&
            description.isBlank() &&
            imagePaths.isEmpty() &&
            videoPath == null &&
            category.isBlank() &&
            subcategory.isBlank()
        ) {
            return@LaunchedEffect
        }
        delay(2500)
        val draft = ProductDraft(
            id = currentDraftId,
            sellerId = sellerId,
            name = name,
            description = description,
            price = priceText.toDoubleOrNull(),
            stock = stockText.toIntOrNull(),
            category = category.trim(),
            subcategory = subcategory.trim(),
            imagePaths = imagePaths,
            videoPath = videoPath,
            attributes = preservedAttributes
        )
        val saved = onSaveDraft(draft, true)
        if (saved != null) {
            currentDraftId = saved.id
            autosaveLabel = "Draft saved"
        }
    }

    // Unified single media picker accepting both Photos & Video together
    val unifiedMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 9)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val videoUris = uris.filter { uri ->
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val last = uri.lastPathSegment.orEmpty().lowercase()
            mime.startsWith("video/") ||
                last.endsWith(".mp4") ||
                last.endsWith(".mov") ||
                last.endsWith(".webm") ||
                last.endsWith(".mkv")
        }
        val remainingPhotoSlots = (8 - imagePaths.size).coerceAtLeast(0)
        val pickedPhotos = uris.filterNot { it in videoUris }.take(remainingPhotoSlots)
        val pickedVideo = videoUris.firstOrNull()

        if (uris.count { it !in videoUris } > remainingPhotoSlots && remainingPhotoSlots == 0 && pickedVideo == null) {
            onToast("Maximum 8 product photos allowed", true)
            return@rememberLauncherForActivityResult
        }

        val totalTasks = pickedPhotos.size + (if (pickedVideo != null) 1 else 0)
        if (totalTasks == 0) return@rememberLauncherForActivityResult

        pendingPhotoUris = pickedPhotos
        if (pickedVideo != null) {
            selectedVideoUri = pickedVideo
        }

        scope.launch {
            isUploadingMedia = true
            mediaUploadProgress = 0f
            var completedTasks = 0
            try {
                pickedPhotos.forEachIndexed { idx, uri ->
                    mediaUploadLabel = "Uploading photo ${idx + 1} of ${pickedPhotos.size}..."
                    val path = onUploadImage(uri) { p ->
                        mediaUploadProgress = (completedTasks + p) / totalTasks.toFloat()
                    }
                    imagePaths = (imagePaths + path).distinct()
                    pendingPhotoUris = pendingPhotoUris.filterNot { it == uri }
                    completedTasks++
                    mediaUploadProgress = completedTasks / totalTasks.toFloat()
                }

                if (pickedVideo != null) {
                    mediaUploadLabel = "Uploading product video..."
                    try {
                        val path = onUploadVideo(pickedVideo) { p ->
                            mediaUploadProgress = (completedTasks + p) / totalTasks.toFloat()
                        }
                        videoPath = path
                        completedTasks++
                    } catch (e: Exception) {
                        selectedVideoUri = null
                        throw e
                    }
                }

                val summaryParts = buildList {
                    if (pickedPhotos.isNotEmpty()) add("${pickedPhotos.size} photo(s)")
                    if (pickedVideo != null) add("1 video")
                }
                if (summaryParts.isNotEmpty()) {
                    onToast("Uploaded ${summaryParts.joinToString(" & ")}", false)
                }
            } catch (e: Exception) {
                onToast(e.message ?: "Media upload failed", true)
            } finally {
                pendingPhotoUris = emptyList()
                mediaUploadLabel = ""
                isUploadingMedia = false
            }
        }
    }

    fun triggerPublish() {
        val price = priceText.toDoubleOrNull()
        val stock = stockText.toIntOrNull()
        if (categoriesLoadFailed) return
        if (category.isBlank()) {
            categoryError = "Choose a category"
            scope.launch { categoryRequester.bringIntoView() }
            return
        }
        when {
            !canPublishByKyc -> onToast(
                "KYC verification must be approved before publishing (Current: ${verificationStatus.label}). You can save a draft.",
                true
            )
            name.trim().length < 3 -> onToast("Enter a product name (at least 3 characters)", true)
            imagePaths.size < 2 -> onToast("Upload at least 2 clear product photos", true)
            videoPath.isNullOrBlank() -> onToast("Upload 1 required product video", true)
            price == null || price <= 0.0 -> onToast("Enter a valid PKR price", true)
            stock == null || stock < 0 -> onToast("Enter valid stock quantity", true)
            description.trim().length < 10 -> onToast("Enter a clear description (at least 10 characters)", true)
            !policyAccepted -> onToast("Please confirm the ZULVAZA Seller Listing Policy before publishing", true)
            else -> {
                onSubmitProduct(
                    editingProduct,
                    name.trim(),
                    category.trim(),
                    subcategory.trim(),
                    price,
                    stock,
                    description.trim(),
                    imagePaths,
                    videoPath,
                    preservedAttributes,
                    currentDraftId.takeIf { it.isNotBlank() }
                )
            }
        }
    }

    fun triggerSaveDraft() {
        scope.launch {
            val saved = onSaveDraft(
                ProductDraft(
                    id = currentDraftId,
                    sellerId = sellerId,
                    name = name,
                    description = description,
                    price = priceText.toDoubleOrNull(),
                    stock = stockText.toIntOrNull(),
                    category = category.trim(),
                    subcategory = subcategory.trim(),
                    imagePaths = imagePaths,
                    videoPath = videoPath,
                    attributes = preservedAttributes
                ),
                false
            )
            if (saved != null) {
                currentDraftId = saved.id
                autosaveLabel = "Draft saved"
            }
        }
    }

    if (showCategorySheet) {
        CategoryPickerSheet(
            categories = categories,
            selectedCategory = category,
            previousCategory = if (isPreviousCategory) category else null,
            isLoading = isCategoriesLoading,
            error = categoriesError,
            onRetry = { onLoadCategories(true) },
            onSelect = { pickedName ->
                if (pickedName != category) {
                    subcategory = ""
                }
                category = pickedName
                categoryError = null
                showCategorySheet = false
            },
            onDismiss = { showCategorySheet = false }
        )
    }

    if (showSubcategorySheet && category.isNotBlank()) {
        SubcategoryPickerSheet(
            categoryName = categoryDisplayText,
            subcategories = availableSubcategories,
            selectedSubcategory = subcategory,
            previousSubcategory = if (isPreviousSubcategory) subcategory else null,
            onSelect = { pickedSub ->
                subcategory = pickedSub
                showSubcategorySheet = false
            },
            onDismiss = { showSubcategorySheet = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Pinned Studio Top Bar with Draft & Publish actions
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("product_studio_back")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                        Column(
                            modifier = Modifier.padding(start = if (onBack == null) 6.dp else 0.dp)
                        ) {
                            Text(
                                text = if (editingProduct != null) "Edit Product" else "Add Product",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val activeAutosaveLabel = autosaveLabel
                            Text(
                                text = when {
                                    editingProduct != null -> "Updates go live after review"
                                    activeAutosaveLabel != null -> activeAutosaveLabel
                                    else -> "Create & publish listing"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeAutosaveLabel != null) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (editingProduct == null) {
                            OutlinedButton(
                                onClick = ::triggerSaveDraft,
                                enabled = !isBusy && !isUploadingMedia,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("save_draft_button")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Draft", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Button(
                            onClick = ::triggerPublish,
                            enabled = !isBusy && !isUploadingMedia && !categoriesLoadFailed,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (canPublishByKyc) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (canPublishByKyc) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("submit_product_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Publish", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            }
        }

        PullToRefreshBox(
            isRefreshing = isCategoriesLoading,
            onRefresh = { onLoadCategories(true) },
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // KYC Verification Policy Gate Banner
                if (!canPublishByKyc) {
                    val isRejected = verificationStatus == VerificationStatus.REJECTED || verificationStatus == VerificationStatus.SUSPENDED
                    val accent = if (isRejected) statusForeground(ErrorRed, ErrorRedLight) else statusForeground(WarningAmber, WarningAmberLight)
                    val softBg = if (isRejected) statusSoftContainer(ErrorRedLight, ErrorRedSoft) else statusSoftContainer(WarningAmberLight, WarningAmberSoft)
                    Surface(
                        color = softBg,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_kyc_policy_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isRejected) Icons.Default.ErrorOutline else Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Verification Required to Publish",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                            Text(
                                text = "Seller policy requires approved KYC before listings go live (Status: ${verificationStatus.label}). You can prepare and save drafts now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isRejected && onOpenVerification != null) {
                                OutlinedButton(
                                    onClick = onOpenVerification,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Update Verification", color = accent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // Section 1: Unified Media Upload (Photos + Playable Video)
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.PhotoLibrary,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "Product Media",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${imagePaths.size}/8 photos (min 2) • ${if (videoPath != null) "1/1 video ready" else "1 video required"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (imagePaths.size >= 2 && videoPath != null) {
                                            statusForeground(SuccessGreen, SuccessGreenLight)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = {
                                unifiedMediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            enabled = !isUploadingMedia,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 50.dp)
                                .testTag("add_product_pick_media")
                        ) {
                            Icon(
                                Icons.Default.CloudUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isUploadingMedia) mediaUploadLabel.ifBlank { "Uploading media..." } else "Add Photos & Videos",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isUploadingMedia) {
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { mediaUploadProgress.coerceIn(0.05f, 1f) },
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                        }

                        val activeVideoPlayUrl = selectedVideoUri?.toString()
                            ?: videoPath?.let { resolveVideoUrl(it) }
                        val hasAnyMedia = imagePaths.isNotEmpty() ||
                            pendingPhotoUris.isNotEmpty() ||
                            videoPath != null ||
                            selectedVideoUri != null

                        if (hasAnyMedia) {
                            val previewPhotoUrls = remember(imagePaths, pendingPhotoUris) {
                                imagePaths.map { resolveImageUrl(it) } +
                                    pendingPhotoUris.map { it.toString() }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            ProductMediaGallery(
                                imageUrls = previewPhotoUrls,
                                videoUrl = activeVideoPlayUrl,
                                uploadedPhotoCount = imagePaths.size,
                                isVideoUploading = (videoPath == null && selectedVideoUri != null && isUploadingMedia),
                                showCoverBadge = true,
                                onRemovePhoto = { idx ->
                                    if (idx in imagePaths.indices) {
                                        imagePaths = imagePaths.filterIndexed { i, _ -> i != idx }
                                    }
                                },
                                onRemoveVideo = {
                                    videoPath = null
                                    selectedVideoUri = null
                                    showInlineVideoPlayer = false
                                }
                            )
                        } else if (!isUploadingMedia) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Select 2+ photos & 1 short product video using the button above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Section 2: Product Name, Price & Stock, Category & Sub-category, Description
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Listing Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Product Name") },
                            placeholder = { Text("e.g. Multani Hand-Embroidered Khaddar Suit") },
                            singleLine = true,
                            shape = ZulvazaFieldShape,
                            colors = zulvazaOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(nameRequester)
                                .onFocusEvent { if (it.isFocused) scope.launch { delay(180); nameRequester.bringIntoView() } }
                                .testTag("product_name_input")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = priceText,
                                onValueChange = { raw -> priceText = raw.filter { c -> c.isDigit() } },
                                label = { Text("Price (PKR)") },
                                prefix = { Text("Rs. ", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .bringIntoViewRequester(priceRequester)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(180); priceRequester.bringIntoView() } }
                                    .testTag("product_price_input")
                            )
                            OutlinedTextField(
                                value = stockText,
                                onValueChange = { raw -> stockText = raw.filter { c -> c.isDigit() } },
                                label = { Text("Stock Qty") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = ZulvazaFieldShape,
                                colors = zulvazaOutlinedFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .bringIntoViewRequester(stockRequester)
                                    .onFocusEvent { if (it.isFocused) scope.launch { delay(180); stockRequester.bringIntoView() } }
                                    .testTag("product_stock_input")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Category Load Error Banner with Retry
                        AnimatedVisibility(visible = categoriesLoadFailed) {
                            val errFg = statusForeground(ErrorRed, ErrorRedLight)
                            Surface(
                                color = statusSoftContainer(ErrorRedLight, ErrorRedSoft),
                                shape = ZulvazaFieldShape,
                                border = BorderStroke(1.dp, errFg.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                                    .testTag("categories_error_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = errFg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Could not load categories",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = errFg,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    OutlinedButton(
                                        onClick = { onLoadCategories(true) },
                                        enabled = !isCategoriesLoading,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, errFg.copy(alpha = 0.55f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("retry_categories_button")
                                    ) {
                                        Text(
                                            text = "Retry",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = errFg,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        // Required Category Picker (directly under Price)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(categoryRequester)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Category",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (categoryError != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = " *",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            PickerFieldRow(
                                value = categoryDisplayText,
                                placeholder = "Select category",
                                enabled = !categoriesLoadFailed,
                                isFocused = showCategorySheet,
                                isError = categoryError != null,
                                isLoading = isCategoriesLoading && !categoriesLoaded,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Category,
                                        contentDescription = null,
                                        tint = if (categoryError != null) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = { showCategorySheet = true },
                                testTag = "product_category_dropdown"
                            )
                            AnimatedVisibility(visible = categoryError != null) {
                                Text(
                                    text = categoryError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .padding(start = 4.dp, top = 4.dp)
                                        .testTag("product_category_error")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Optional Sub-category Picker (directly under Category)
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Sub-category",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (category.isNotBlank()) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            PickerFieldRow(
                                value = subcategoryDisplayText,
                                placeholder = "Select sub-category",
                                enabled = category.isNotBlank() && !categoriesLoadFailed,
                                isFocused = showSubcategorySheet,
                                isError = false,
                                isLoading = false,
                                leadingIcon = null,
                                onClick = { showSubcategorySheet = true },
                                testTag = "product_subcategory_dropdown"
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Product Description") },
                            placeholder = { Text("Describe material, size, warranty, or key features (min 10 chars)") },
                            minLines = 3,
                            shape = ZulvazaFieldShape,
                            colors = zulvazaOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(descRequester)
                                .onFocusEvent { if (it.isFocused) scope.launch { delay(180); descRequester.bringIntoView() } }
                                .testTag("product_description_input")
                        )
                    }
                }

                // Section 3: Listing Policy Checklist & Confirmation
                val hasPhotos = imagePaths.size >= 2
                val hasVideo = !videoPath.isNullOrBlank()
                val hasValidName = name.trim().length >= 3
                val hasValidPrice = (priceText.toDoubleOrNull() ?: 0.0) > 0.0
                val hasValidDesc = description.trim().length >= 10
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Listing Policy Checklist",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        PolicyCheckRow("2+ clear product photos", hasPhotos)
                        PolicyCheckRow("1 product video", hasVideo)
                        PolicyCheckRow("Category selected", category.isNotBlank())
                        PolicyCheckRow("Title (3+ chars) & description (10+ chars)", hasValidName && hasValidDesc)
                        PolicyCheckRow("Valid PKR price & stock", hasValidPrice && stockText.isNotBlank())

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { policyAccepted = !policyAccepted }
                                .padding(vertical = 4.dp)
                                .testTag("product_policy_checkbox"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = policyAccepted,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = MaterialTheme.colorScheme.primary,
                                    uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    checkmarkColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "I confirm this item is authentic and follows ZULVAZA Seller Policy (no prohibited or counterfeit items).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PickerFieldRow(
    value: String,
    placeholder: String,
    enabled: Boolean,
    isFocused: Boolean,
    isError: Boolean,
    isLoading: Boolean,
    leadingIcon: (@Composable () -> Unit)?,
    onClick: () -> Unit,
    testTag: String
) {
    val targetBorderColor = when {
        isError -> MaterialTheme.colorScheme.error
        isFocused -> MaterialTheme.colorScheme.primary
        !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outline
    }
    val borderColor by animateColorAsState(targetValue = targetBorderColor, label = "picker_border")
    val borderWidth = if (isFocused || isError) 1.5.dp else 1.dp
    val containerColor = if (enabled) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }

    Surface(
        shape = ZulvazaFieldShape,
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(ZulvazaFieldShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (leadingIcon != null) {
                leadingIcon()
            }
            Text(
                text = value.ifBlank { placeholder },
                style = MaterialTheme.typography.bodyLarge,
                color = when {
                    value.isNotBlank() && enabled -> MaterialTheme.colorScheme.onSurface
                    value.isNotBlank() -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.72f else 0.5f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (enabled) {
                        if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPickerSheet(
    categories: List<MarketplaceCategory>,
    selectedCategory: String,
    previousCategory: String?,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    val trimmedQuery = searchQuery.trim()
    val filteredCategories = remember(categories, trimmedQuery) {
        if (trimmedQuery.isBlank()) {
            categories
        } else {
            categories.filter { it.name.contains(trimmedQuery, ignoreCase = true) }
        }
    }
    val showPrevious = previousCategory != null &&
        (trimmedQuery.isBlank() || previousCategory.contains(trimmedQuery, ignoreCase = true))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Select Category",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRetry,
                        enabled = !isLoading,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("category_sheet_refresh")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh categories",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("category_sheet_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search categories") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = ZulvazaFieldShape,
                colors = zulvazaOutlinedFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("category_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            when {
                isLoading && categories.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                error != null && categories.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Could not load categories",
                            style = MaterialTheme.typography.bodyMedium,
                            color = statusForeground(ErrorRed, ErrorRedLight),
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(
                            onClick = onRetry,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Retry")
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                    ) {
                        if (showPrevious && previousCategory != null) {
                            item(key = "__previous_cat__") {
                                PickerOptionRow(
                                    label = "$previousCategory (previous)",
                                    selected = selectedCategory == previousCategory,
                                    onClick = { onSelect(previousCategory) },
                                    testTag = "category_option_previous"
                                )
                            }
                        }
                        items(filteredCategories, key = { it.slug }) { cat ->
                            PickerOptionRow(
                                label = cat.name,
                                selected = selectedCategory == cat.name,
                                onClick = { onSelect(cat.name) },
                                testTag = "category_option_${cat.slug}"
                            )
                        }
                        if (filteredCategories.isEmpty() && !showPrevious) {
                            item(key = "__empty__") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp, horizontal = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (trimmedQuery.isBlank()) "No categories available" else "No matching categories",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubcategoryPickerSheet(
    categoryName: String,
    subcategories: List<MarketplaceSubcategory>,
    selectedSubcategory: String,
    previousSubcategory: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Select Sub-category",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (categoryName.isNotBlank()) {
                        Text(
                            text = categoryName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("subcategory_sheet_close")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                item(key = "__no_subcategory__") {
                    PickerOptionRow(
                        label = "No sub-category",
                        selected = selectedSubcategory.isBlank(),
                        onClick = { onSelect("") },
                        testTag = "subcategory_option_none"
                    )
                }
                if (previousSubcategory != null) {
                    item(key = "__previous_sub__") {
                        PickerOptionRow(
                            label = "$previousSubcategory (previous)",
                            selected = selectedSubcategory == previousSubcategory,
                            onClick = { onSelect(previousSubcategory) },
                            testTag = "subcategory_option_previous"
                        )
                    }
                }
                items(subcategories, key = { it.id.ifBlank { "${it.categorySlug}_${it.name}" } }) { sub ->
                    PickerOptionRow(
                        label = sub.name,
                        selected = selectedSubcategory == sub.name,
                        onClick = { onSelect(sub.name) },
                        testTag = "subcategory_option_${sub.id}"
                    )
                }
            }
        }
    }
}

@Composable
private fun PickerOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.surface
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun PolicyCheckRow(label: String, met: Boolean) {
    val activeColor = statusForeground(SuccessGreen, SuccessGreenLight)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (met) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (met) activeColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (met) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (met) FontWeight.Medium else FontWeight.Normal
        )
    }
}
