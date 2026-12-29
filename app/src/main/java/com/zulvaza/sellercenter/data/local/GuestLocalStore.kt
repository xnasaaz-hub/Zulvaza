package com.zulvaza.sellercenter.data.local

import android.content.Context
import android.net.Uri
import com.zulvaza.sellercenter.data.model.MarketplaceCategory
import com.zulvaza.sellercenter.data.model.MarketplaceSubcategory
import com.zulvaza.sellercenter.data.model.ProductDraft
import com.zulvaza.sellercenter.data.model.ProductItem
import com.zulvaza.sellercenter.data.model.ProductStatus
import com.zulvaza.sellercenter.data.model.SellerIdentityDetails
import com.zulvaza.sellercenter.data.model.SellerStore
import com.zulvaza.sellercenter.data.model.SellerVerification
import com.zulvaza.sellercenter.data.model.SocialProfile
import com.zulvaza.sellercenter.data.model.VerificationStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

data class GuestWorkspaceData(
    val verification: SellerVerification = SellerVerification(
        sellerId = GuestLocalStore.GUEST_SELLER_ID,
        status = VerificationStatus.APPROVED
    ),
    val store: SellerStore = SellerStore(
        sellerId = GuestLocalStore.GUEST_SELLER_ID,
        shopName = "Guest Store",
        slug = "guest-store",
        bio = "Saved locally on this device"
    ),
    val products: List<ProductItem> = emptyList(),
    val drafts: List<ProductDraft> = emptyList()
)

class GuestLocalStore(private val context: Context) {

    private val ioMutex = Mutex()

    private val rootDir: File
        get() = File(context.filesDir, ROOT_DIR_NAME).apply { mkdirs() }

    private val mediaRootDir: File
        get() = File(rootDir, MEDIA_DIR_NAME).apply { mkdirs() }

    private val workspaceFile: File
        get() = File(rootDir, WORKSPACE_FILE_NAME)

    suspend fun loadWorkspace(): GuestWorkspaceData = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val file = workspaceFile
            if (!file.exists() || file.length() == 0L) {
                return@withLock GuestWorkspaceData()
            }
            return@withLock runCatching {
                deserializeWorkspace(file.readText(Charsets.UTF_8))
            }.getOrElse {
                GuestWorkspaceData()
            }
        }
    }

    suspend fun saveWorkspace(data: GuestWorkspaceData) = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val json = serializeWorkspace(data)
            val tmpFile = File(rootDir, "$WORKSPACE_FILE_NAME.tmp")
            val target = workspaceFile
            tmpFile.writeText(json, Charsets.UTF_8)
            if (target.exists() && !tmpFile.renameTo(target)) {
                target.writeText(json, Charsets.UTF_8)
                runCatching { tmpFile.delete() }
            } else if (!target.exists()) {
                if (!tmpFile.renameTo(target)) {
                    target.writeText(json, Charsets.UTF_8)
                    runCatching { tmpFile.delete() }
                }
            }
        }
    }

    suspend fun saveMediaBytes(
        category: String,
        bytes: ByteArray,
        extension: String
    ): String = withContext(Dispatchers.IO) {
        require(bytes.isNotEmpty()) { "Selected file is empty" }
        val safeCategory = sanitizeSegment(category)
        val safeExt = sanitizeExtension(extension)
        val dir = File(mediaRootDir, safeCategory).apply { mkdirs() }
        val fileName = "${UUID.randomUUID().toString().lowercase(Locale.US)}.$safeExt"
        val outFile = File(dir, fileName)
        outFile.outputStream().use { it.write(bytes) }
        Uri.fromFile(outFile).toString()
    }

    suspend fun copyUriToMedia(
        category: String,
        uri: Uri,
        extension: String,
        maxBytes: Long,
        onProgress: (Float) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        val safeCategory = sanitizeSegment(category)
        val safeExt = sanitizeExtension(extension)
        val dir = File(mediaRootDir, safeCategory).apply { mkdirs() }
        val fileName = "${UUID.randomUUID().toString().lowercase(Locale.US)}.$safeExt"
        val outFile = File(dir, fileName)
        try {
            val resolver = context.contentResolver
            val input = resolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to read selected file")
            onProgress(0.15f)
            var totalRead = 0L
            input.use { src ->
                outFile.outputStream().use { dst ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = src.read(buffer)
                        if (read <= 0) break
                        totalRead += read
                        if (totalRead > maxBytes) {
                            throw IllegalStateException("Selected file exceeds the local size limit")
                        }
                        dst.write(buffer, 0, read)
                    }
                }
            }
            if (totalRead == 0L) {
                throw IllegalStateException("Selected file is empty")
            }
            onProgress(1f)
            Uri.fromFile(outFile).toString()
        } catch (e: Exception) {
            runCatching { outFile.delete() }
            throw e
        }
    }

    suspend fun readOwnedMediaBytes(uriOrPath: String?): ByteArray? = withContext(Dispatchers.IO) {
        val file = resolveOwnedFile(uriOrPath) ?: return@withContext null
        runCatching { file.readBytes() }.getOrNull()
    }

    suspend fun deleteMediaIfOwned(uriOrPath: String?) = withContext(Dispatchers.IO) {
        val file = resolveOwnedFile(uriOrPath) ?: return@withContext
        runCatching { file.delete() }
    }

    suspend fun resolveLocalMediaUri(uriOrPath: String?): String? = withContext(Dispatchers.IO) {
        resolveLocalMediaUriSync(uriOrPath)
    }

    fun resolveLocalMediaUriSync(uriOrPath: String?): String? {
        if (uriOrPath.isNullOrBlank()) return null
        if (uriOrPath.startsWith("file://", ignoreCase = true) ||
            uriOrPath.startsWith("content://", ignoreCase = true) ||
            uriOrPath.startsWith("http://", ignoreCase = true) ||
            uriOrPath.startsWith("https://", ignoreCase = true)
        ) {
            return uriOrPath
        }
        val file = File(uriOrPath)
        return if (file.exists()) Uri.fromFile(file).toString() else null
    }

    suspend fun calculateStorageUsageBytes(): Long = withContext(Dispatchers.IO) {
        fun dirSize(file: File): Long {
            if (!file.exists()) return 0L
            if (file.isFile) return file.length()
            return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
        }
        dirSize(rootDir)
    }

    suspend fun clearAllGuestData() = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            runCatching { rootDir.deleteRecursively() }
            rootDir.mkdirs()
            mediaRootDir.mkdirs()
        }
    }

    private fun resolveOwnedFile(uriOrPath: String?): File? {
        if (uriOrPath.isNullOrBlank()) return null
        val path = when {
            uriOrPath.startsWith("file://", ignoreCase = true) -> Uri.parse(uriOrPath).path
            else -> uriOrPath
        } ?: return null
        val candidate = File(path)
        val mediaCanonical = runCatching { mediaRootDir.canonicalPath }.getOrNull() ?: return null
        val candidateCanonical = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        return if (candidateCanonical.startsWith(mediaCanonical + File.separator) && candidate.exists()) {
            candidate
        } else {
            null
        }
    }

    private fun sanitizeSegment(raw: String): String {
        val cleaned = raw.lowercase(Locale.US).replace(Regex("[^a-z0-9_-]"), "")
        return cleaned.ifBlank { "general" }
    }

    private fun sanitizeExtension(raw: String): String {
        val cleaned = raw.lowercase(Locale.US).trimStart('.').replace(Regex("[^a-z0-9]"), "")
        return cleaned.takeIf { it.isNotBlank() && it.length <= 6 } ?: "bin"
    }

    fun defaultCategories(): List<MarketplaceCategory> = listOf(
        MarketplaceCategory("electronics", "Electronics", "", 1, true),
        MarketplaceCategory("fashion", "Fashion & Apparel", "", 2, true),
        MarketplaceCategory("home-living", "Home & Living", "", 3, true),
        MarketplaceCategory("beauty-care", "Beauty & Personal Care", "", 4, true),
        MarketplaceCategory("groceries", "Groceries & Food", "", 5, true),
        MarketplaceCategory("sports", "Sports & Fitness", "", 6, true),
        MarketplaceCategory("accessories", "Accessories & Jewelry", "", 7, true),
        MarketplaceCategory("other", "Other", "", 99, true)
    )

    fun defaultSubcategories(): List<MarketplaceSubcategory> = listOf(
        MarketplaceSubcategory("elec-phones", "electronics", "Phones & Tablets", 1, true),
        MarketplaceSubcategory("elec-audio", "electronics", "Audio & Headphones", 2, true),
        MarketplaceSubcategory("elec-acc", "electronics", "Chargers & Cables", 3, true),
        MarketplaceSubcategory("fash-men", "fashion", "Men's Clothing", 1, true),
        MarketplaceSubcategory("fash-women", "fashion", "Women's Clothing", 2, true),
        MarketplaceSubcategory("fash-shoes", "fashion", "Footwear", 3, true),
        MarketplaceSubcategory("home-kitchen", "home-living", "Kitchen & Dining", 1, true),
        MarketplaceSubcategory("home-decor", "home-living", "Home Decor", 2, true),
        MarketplaceSubcategory("beauty-skin", "beauty-care", "Skincare", 1, true),
        MarketplaceSubcategory("beauty-makeup", "beauty-care", "Makeup", 2, true),
        MarketplaceSubcategory("groc-snacks", "groceries", "Snacks & Beverages", 1, true),
        MarketplaceSubcategory("groc-staples", "groceries", "Pantry Staples", 2, true),
        MarketplaceSubcategory("sport-gym", "sports", "Gym & Training", 1, true),
        MarketplaceSubcategory("acc-watches", "accessories", "Watches", 1, true),
        MarketplaceSubcategory("acc-bags", "accessories", "Bags & Wallets", 2, true)
    )

    companion object {
        const val GUEST_SELLER_ID = "guest-local-seller"
        const val GUEST_LABEL = "Guest Mode • Saved locally"
        const val CATEGORY_PRODUCT_IMAGES = "product_images"
        const val CATEGORY_PRODUCT_VIDEOS = "product_videos"
        const val CATEGORY_STORE_MEDIA = "store_media"
        const val CATEGORY_KYC_DOCS = "kyc_docs"
        const val CATEGORY_FACE_PHOTOS = "face_photos"

        private const val ROOT_DIR_NAME = "guest_mode"
        private const val MEDIA_DIR_NAME = "media"
        private const val WORKSPACE_FILE_NAME = "guest_workspace.json"

        internal fun serializeWorkspace(data: GuestWorkspaceData): String {
            val root = JSONObject()
            val v = data.verification
            root.put(
                "verification",
                JSONObject().apply {
                    put("sellerId", v.sellerId)
                    put("status", v.status.raw)
                    put("reason", v.reason ?: "")
                    put("submittedAt", v.submittedAt ?: "")
                    put("fullName", v.details.fullName)
                    put("cnic", v.details.cnic)
                    put("gender", v.details.gender)
                    put("dateOfBirth", v.details.dateOfBirth)
                    put("issueDate", v.details.issueDate)
                    put("expiryDate", v.details.expiryDate)
                    put("cnicFront", v.details.cnicFront)
                    put("cnicBack", v.details.cnicBack)
                    put("facePhoto", v.details.facePhoto)
                    put("phone", v.details.phone)
                    put("whatsapp", v.details.whatsapp)
                    put("city", v.details.city)
                    put("street", v.details.street)
                    put("state", v.details.state)
                    put("address", v.details.address)
                    put("address2", v.details.address2)
                    put("zipCode", v.details.zipCode)
                    v.details.latitude?.let { put("latitude", it) }
                    v.details.longitude?.let { put("longitude", it) }
                    put("ocrFrontText", v.details.ocrFrontText)
                    put("ocrBackText", v.details.ocrBackText)
                    put("ocrMatchPassed", v.details.ocrMatchPassed)
                    put("ocrMatchSummary", v.details.ocrMatchSummary)
                    put("cnicFaceDetected", v.details.cnicFaceDetected)
                    put("biometricConsentAccepted", v.details.biometricConsentAccepted)
                }
            )

            val st = data.store
            root.put(
                "store",
                JSONObject().apply {
                    put("sellerId", st.sellerId)
                    put("shopName", st.shopName)
                    put("slug", st.slug)
                    put("bio", st.bio)
                    put("introduction", st.introduction)
                    put("logoPath", st.logoPath ?: "")
                    put("bannerPath", st.bannerPath ?: "")
                    put(
                        "socialProfiles",
                        JSONArray().apply {
                            st.socialProfiles.forEach { sp ->
                                put(
                                    JSONObject().apply {
                                        put("platform", sp.platform)
                                        put("url", sp.url)
                                        put("active", sp.active)
                                    }
                                )
                            }
                        }
                    )
                }
            )

            root.put(
                "products",
                JSONArray().apply {
                    data.products.forEach { p ->
                        put(
                            JSONObject().apply {
                                put("id", p.id)
                                put("sellerId", p.sellerId)
                                put("name", p.name)
                                put("description", p.description)
                                put("price", p.price)
                                put("stock", p.stock)
                                put("sales", p.sales)
                                put("status", p.status.raw)
                                put("rejectionReason", p.rejectionReason ?: "")
                                put("imagePaths", JSONArray(p.imagePaths))
                                put("videoPath", p.videoPath ?: "")
                                put("productCode", p.productCode)
                                put("category", p.category)
                                put("subcategory", p.subcategory)
                                put("attributes", JSONObject(p.attributes))
                                put("createdAt", p.createdAt ?: "")
                            }
                        )
                    }
                }
            )

            root.put(
                "drafts",
                JSONArray().apply {
                    data.drafts.forEach { d ->
                        put(
                            JSONObject().apply {
                                put("id", d.id)
                                put("sellerId", d.sellerId)
                                put("name", d.name)
                                put("description", d.description)
                                if (d.price != null) put("price", d.price)
                                if (d.stock != null) put("stock", d.stock)
                                put("category", d.category)
                                put("subcategory", d.subcategory)
                                put("imagePaths", JSONArray(d.imagePaths))
                                put("videoPath", d.videoPath ?: "")
                                put("attributes", JSONObject(d.attributes))
                                put("updatedAt", d.updatedAt ?: "")
                                put("createdAt", d.createdAt ?: "")
                            }
                        )
                    }
                }
            )

            return root.toString()
        }

        internal fun deserializeWorkspace(raw: String): GuestWorkspaceData {
            val root = JSONObject(raw)
            val vObj = root.optJSONObject("verification")
            val verification = if (vObj != null) {
                SellerVerification(
                    sellerId = vObj.optString("sellerId", GUEST_SELLER_ID).ifBlank { GUEST_SELLER_ID },
                    status = VerificationStatus.fromRaw(vObj.optString("status", VerificationStatus.APPROVED.raw)),
                    reason = vObj.optString("reason").takeIf { it.isNotBlank() },
                    submittedAt = vObj.optString("submittedAt").takeIf { it.isNotBlank() },
                    details = SellerIdentityDetails(
                        fullName = vObj.optString("fullName"),
                        cnic = vObj.optString("cnic"),
                        gender = vObj.optString("gender", "male"),
                        dateOfBirth = vObj.optString("dateOfBirth"),
                        issueDate = vObj.optString("issueDate"),
                        expiryDate = vObj.optString("expiryDate"),
                        cnicFront = vObj.optString("cnicFront"),
                        cnicBack = vObj.optString("cnicBack"),
                        facePhoto = vObj.optString("facePhoto"),
                        phone = vObj.optString("phone"),
                        whatsapp = vObj.optString("whatsapp"),
                        city = vObj.optString("city"),
                        street = vObj.optString("street"),
                        state = vObj.optString("state"),
                        address = vObj.optString("address"),
                        address2 = vObj.optString("address2"),
                        zipCode = vObj.optString("zipCode"),
                        latitude = if (vObj.has("latitude") && !vObj.isNull("latitude")) vObj.optDouble("latitude") else null,
                        longitude = if (vObj.has("longitude") && !vObj.isNull("longitude")) vObj.optDouble("longitude") else null,
                        ocrFrontText = vObj.optString("ocrFrontText"),
                        ocrBackText = vObj.optString("ocrBackText"),
                        ocrMatchPassed = vObj.optBoolean("ocrMatchPassed", false),
                        ocrMatchSummary = vObj.optString("ocrMatchSummary"),
                        cnicFaceDetected = vObj.optBoolean("cnicFaceDetected", false),
                        biometricConsentAccepted = vObj.optBoolean("biometricConsentAccepted", false)
                    )
                )
            } else {
                SellerVerification(sellerId = GUEST_SELLER_ID, status = VerificationStatus.APPROVED)
            }

            val sObj = root.optJSONObject("store")
            val store = if (sObj != null) {
                val socialsArr = sObj.optJSONArray("socialProfiles") ?: JSONArray()
                val socials = buildList {
                    for (i in 0 until socialsArr.length()) {
                        val sp = socialsArr.optJSONObject(i) ?: continue
                        add(SocialProfile(sp.optString("platform"), sp.optString("url"), sp.optBoolean("active", true)))
                    }
                }
                SellerStore(
                    sellerId = sObj.optString("sellerId", GUEST_SELLER_ID).ifBlank { GUEST_SELLER_ID },
                    shopName = sObj.optString("shopName", "Guest Store").ifBlank { "Guest Store" },
                    slug = sObj.optString("slug", "guest-store").ifBlank { "guest-store" },
                    bio = sObj.optString("bio"),
                    introduction = sObj.optString("introduction"),
                    logoPath = sObj.optString("logoPath").takeIf { it.isNotBlank() },
                    bannerPath = sObj.optString("bannerPath").takeIf { it.isNotBlank() },
                    socialProfiles = socials
                )
            } else {
                SellerStore(sellerId = GUEST_SELLER_ID, shopName = "Guest Store", slug = "guest-store")
            }

            val productsArr = root.optJSONArray("products") ?: JSONArray()
            val products = buildList {
                for (i in 0 until productsArr.length()) {
                    val pObj = productsArr.optJSONObject(i) ?: continue
                    val imgArr = pObj.optJSONArray("imagePaths") ?: JSONArray()
                    val imgs = buildList {
                        for (j in 0 until imgArr.length()) {
                            val item = imgArr.optString(j)
                            if (item.isNotBlank()) add(item)
                        }
                    }
                    val attrsObj = pObj.optJSONObject("attributes")
                    val attrs = buildMap {
                        if (attrsObj != null) {
                            val keys = attrsObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                put(k, attrsObj.optString(k))
                            }
                        }
                    }
                    add(
                        ProductItem(
                            id = pObj.optString("id"),
                            sellerId = pObj.optString("sellerId", GUEST_SELLER_ID),
                            name = pObj.optString("name"),
                            description = pObj.optString("description"),
                            price = pObj.optDouble("price", 0.0),
                            stock = pObj.optInt("stock", 0),
                            sales = pObj.optInt("sales", 0),
                            status = ProductStatus.fromRaw(pObj.optString("status", ProductStatus.APPROVED.raw)),
                            rejectionReason = pObj.optString("rejectionReason").takeIf { it.isNotBlank() },
                            imagePaths = imgs,
                            videoPath = pObj.optString("videoPath").takeIf { it.isNotBlank() },
                            productCode = pObj.optString("productCode"),
                            category = pObj.optString("category"),
                            subcategory = pObj.optString("subcategory"),
                            attributes = attrs,
                            createdAt = pObj.optString("createdAt").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }

            val draftsArr = root.optJSONArray("drafts") ?: JSONArray()
            val drafts = buildList {
                for (i in 0 until draftsArr.length()) {
                    val dObj = draftsArr.optJSONObject(i) ?: continue
                    val imgArr = dObj.optJSONArray("imagePaths") ?: JSONArray()
                    val imgs = buildList {
                        for (j in 0 until imgArr.length()) {
                            val item = imgArr.optString(j)
                            if (item.isNotBlank()) add(item)
                        }
                    }
                    val attrsObj = dObj.optJSONObject("attributes")
                    val attrs = buildMap {
                        if (attrsObj != null) {
                            val keys = attrsObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                put(k, attrsObj.optString(k))
                            }
                        }
                    }
                    add(
                        ProductDraft(
                            id = dObj.optString("id"),
                            sellerId = dObj.optString("sellerId", GUEST_SELLER_ID),
                            name = dObj.optString("name"),
                            description = dObj.optString("description"),
                            price = if (dObj.has("price") && !dObj.isNull("price")) dObj.optDouble("price") else null,
                            stock = if (dObj.has("stock") && !dObj.isNull("stock")) dObj.optInt("stock") else null,
                            category = dObj.optString("category"),
                            subcategory = dObj.optString("subcategory"),
                            imagePaths = imgs,
                            videoPath = dObj.optString("videoPath").takeIf { it.isNotBlank() },
                            attributes = attrs,
                            updatedAt = dObj.optString("updatedAt").takeIf { it.isNotBlank() },
                            createdAt = dObj.optString("createdAt").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }

            return GuestWorkspaceData(
                verification = verification,
                store = store,
                products = products,
                drafts = drafts
            )
        }
    }
}
