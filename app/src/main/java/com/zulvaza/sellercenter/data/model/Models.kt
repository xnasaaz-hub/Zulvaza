package com.zulvaza.sellercenter.data.model

data class UserSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSec: Long,
    val userId: String,
    val email: String
) {
    fun isExpired(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Boolean {
        return nowEpochSec >= (expiresAtEpochSec - 30L)
    }
}

data class MfaFactor(
    val id: String,
    val factorType: String,
    val status: String,
    val friendlyName: String? = null
)

data class MfaTotpEnrollment(
    val factorId: String,
    val qrCodeSvgUri: String,
    val secret: String,
    val totpUri: String
)

data class LoginResult(
    val session: UserSession,
    val requiresMfa: Boolean,
    val verifiedTotpFactorId: String? = null
)

data class ActiveDeviceSession(
    val rowId: String = "",
    val deviceId: String,
    val deviceType: String = "Mobile",
    val os: String = "Android",
    val browser: String = "ZULVAZA App",
    val userAgent: String = "",
    val ipAddress: String = "Unknown",
    val city: String = "",
    val country: String = "",
    val isOnlineRaw: Boolean = false,
    val lastSeenAtIso: String = "",
    val createdAtIso: String = "",
    val lastSeenEpochSec: Long = 0L,
    val createdAtEpochSec: Long = 0L,
    val isCurrentDevice: Boolean = false
) {
    fun isCurrentlyOnline(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Boolean {
        return isOnlineRaw && lastSeenEpochSec > 0L && (nowEpochSec - lastSeenEpochSec) < 75L
    }

    val isOnline: Boolean
        get() = isCurrentlyOnline()

    val locationDisplay: String
        get() = listOf(city.trim(), country.trim())
            .filter { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            .joinToString(", ")
            .ifBlank { "Unknown location" }

    val deviceName: String get() = browser
    val osVersion: String get() = os
    val cityCountry: String get() = locationDisplay
}

enum class VerificationStatus(val raw: String, val label: String) {
    UNSUBMITTED("unsubmitted", "Unsubmitted"),
    PENDING("pending", "Under Review"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Rejected"),
    SUSPENDED("suspended", "Suspended");

    companion object {
        fun fromRaw(raw: String?): VerificationStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: UNSUBMITTED
    }
}

data class SellerIdentityDetails(
    val fullName: String = "",
    val cnic: String = "",
    val gender: String = "male",
    val dateOfBirth: String = "",
    val issueDate: String = "",
    val expiryDate: String = "",
    val cnicFront: String = "",
    val cnicBack: String = "",
    val facePhoto: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val city: String = "",
    val street: String = "",
    val state: String = "",
    val address: String = "",
    val address2: String = "",
    val zipCode: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val ocrFrontText: String = "",
    val ocrBackText: String = "",
    val ocrMatchPassed: Boolean = false,
    val ocrMatchSummary: String = "",
    val cnicFaceDetected: Boolean = false,
    val faceMatchScore: Float? = null,
    val faceMatchVerdict: String = "",
    val biometricConsentAccepted: Boolean = false
)

data class SellerVerification(
    val sellerId: String = "",
    val status: VerificationStatus = VerificationStatus.UNSUBMITTED,
    val details: SellerIdentityDetails = SellerIdentityDetails(),
    val reason: String? = null,
    val submittedAt: String? = null,
    val reviewedAt: String? = null
)

data class VerificationEvent(
    val id: String,
    val status: String,
    val reason: String?,
    val createdAt: String?
)

enum class SocialPlatform(val key: String, val displayName: String) {
    FACEBOOK("facebook", "Facebook"),
    INSTAGRAM("instagram", "Instagram"),
    WHATSAPP("whatsapp", "WhatsApp"),
    TIKTOK("tiktok", "TikTok"),
    YOUTUBE("youtube", "YouTube"),
    X("x", "X"),
    LINKEDIN("linkedin", "LinkedIn"),
    WEBSITE("website", "Website");

    companion object {
        fun fromKey(key: String): SocialPlatform =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: WEBSITE
    }
}

data class SocialProfile(
    val platform: String,
    val url: String,
    val active: Boolean = true
)

data class SellerStore(
    val sellerId: String = "",
    val shopName: String = "",
    val slug: String = "",
    val bio: String = "",
    val introduction: String = "",
    val logoPath: String? = null,
    val bannerPath: String? = null,
    val socialProfiles: List<SocialProfile> = emptyList()
)

enum class ProductStatus(val raw: String, val label: String) {
    PENDING("pending", "Pending"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Rejected"),
    SUSPENDED("suspended", "Suspended");

    companion object {
        fun fromRaw(raw: String?): ProductStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

data class MarketplaceCategory(
    val slug: String,
    val name: String,
    val icon: String = "",
    val sortOrder: Int = 0,
    val enabled: Boolean = true
)

data class MarketplaceSubcategory(
    val id: String,
    val categorySlug: String,
    val name: String,
    val sortOrder: Int = 0,
    val enabled: Boolean = true
)

fun formatCategoryLabel(category: String, subcategory: String): String {
    val cleanCat = category.trim()
    val cleanSub = subcategory.trim()
    return when {
        cleanCat.isBlank() -> ""
        cleanSub.isBlank() -> cleanCat
        else -> "$cleanCat › $cleanSub"
    }
}

data class ProductItem(
    val id: String,
    val sellerId: String,
    val name: String,
    val description: String,
    val price: Double,
    val stock: Int,
    val sales: Int,
    val status: ProductStatus,
    val rejectionReason: String? = null,
    val imagePaths: List<String> = emptyList(),
    val videoPath: String? = null,
    val productCode: String = "",
    val category: String = "",
    val subcategory: String = "",
    val attributes: Map<String, String> = emptyMap(),
    val createdAt: String? = null
) {
    val categoryLabel: String
        get() = formatCategoryLabel(category, subcategory)
}

data class ProductDraft(
    val id: String,
    val sellerId: String,
    val name: String = "",
    val description: String = "",
    val price: Double? = null,
    val stock: Int? = null,
    val category: String = "",
    val subcategory: String = "",
    val imagePaths: List<String> = emptyList(),
    val videoPath: String? = null,
    val attributes: Map<String, String> = emptyMap(),
    val updatedAt: String? = null,
    val createdAt: String? = null
)

enum class PasswordStrength(val label: String, val level: Int) {
    EMPTY("Enter password", 0),
    WEAK("Weak", 1),
    MEDIUM("Medium", 2),
    STRONG("Strong", 3)
}

enum class DeepLinkDestination {
    LOGIN,
    SIGNUP,
    FORGOT_PASSWORD,
    DASHBOARD,
    PRODUCTS,
    STORE,
    ONBOARDING
}

enum class NotificationEventKey(val raw: String) {
    VERIFICATION_SUBMITTED("verification_submitted"),
    VERIFICATION_APPROVED("verification_approved"),
    VERIFICATION_REJECTED("verification_rejected"),
    VERIFICATION_SUSPENDED("verification_suspended"),
    PRODUCT_APPROVED("product_approved"),
    PRODUCT_REJECTED("product_rejected"),
    PRODUCT_SUSPENDED("product_suspended"),
    NEW_DEVICE_LOGIN("new_device_login"),
    APP_UPDATE_AVAILABLE("app_update_available"),
    GENERAL("general");

    companion object {
        fun fromRaw(raw: String?): NotificationEventKey =
            entries.firstOrNull { it.raw.equals(raw?.trim(), ignoreCase = true) } ?: GENERAL
    }
}

data class SellerNotificationItem(
    val id: String,
    val eventKey: NotificationEventKey,
    val heading: String,
    val message: String,
    val imageUrl: String? = null,
    val path: String? = null,
    val createdAt: String? = null,
    val readAt: String? = null,
    val extraData: Map<String, String> = emptyMap()
) {
    val isRead: Boolean
        get() = !readAt.isNullOrBlank()
}

data class AppUpdateReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String,
    val mandatory: Boolean = false,
    val packageName: String? = null
)

data class AppUpdateCheckResponse(
    val updateAvailable: Boolean,
    val release: AppUpdateReleaseInfo? = null
)

data class SellerDeviceRegistrationResult(
    val recorded: Boolean,
    val revoked: Boolean
)

sealed class SellerLoginApiResult {
    data class Success(val session: UserSession) : SellerLoginApiResult()
    data class EmailUnverified(val message: String, val codeSent: Boolean) : SellerLoginApiResult()
    data class WrongPassword(val message: String) : SellerLoginApiResult()
    data class Locked(val message: String, val retryAfterSeconds: Int) : SellerLoginApiResult()
    data class ServerUnavailable(val message: String) : SellerLoginApiResult()
    data class Error(val message: String, val statusCode: Int) : SellerLoginApiResult()
}

data class SecurityActivityEvent(
    val id: String,
    val event: String,
    val label: String,
    val detail: String = "",
    val ip: String = "",
    val device: String = "",
    val createdAt: String = ""
) {
    val isWarning: Boolean
        get() = event.equals("login_locked", ignoreCase = true) ||
            event.equals("backup_code_used", ignoreCase = true)
}

data class SellerSecurityState(
    val authenticator: Boolean = false,
    val backupCodesLeft: Int = 0,
    val backupCodesTotal: Int = 8,
    val events: List<SecurityActivityEvent> = emptyList()
)

data class SellerRecoveryResult(
    val recovered: Boolean,
    val authenticatorRemoved: Boolean
)

enum class FaceMatchVerdict(val label: String) {
    MATCH("Match"),
    REVIEW("Review"),
    NO_MATCH("No Match")
}

data class FaceMatchReport(
    val scorePercent: Float = 0f,
    val verdict: FaceMatchVerdict = FaceMatchVerdict.REVIEW,
    val cnicPortraitBytes: ByteArray? = null,
    val detail: String = "",
    val evaluatedAtEpochMs: Long = 0L
)

data class FaceLivenessCaptureResult(
    val portraitJpegBytes: ByteArray,
    val originalSelfieBytes: ByteArray,
    val livenessPassed: Boolean,
    val livenessMethod: String = "Blink & Head Turn",
    val blurScore: Double = 0.0
)

data class CnicCaptureResult(
    val jpegBytes: ByteArray,
    val originalJpegBytes: ByteArray = jpegBytes,
    val extractedText: String = "",
    val detectedCnicDigits: String? = null,
    val detectedDates: List<String> = emptyList(),
    val hasDetectedFace: Boolean = false,
    val facePosition: String? = null,
    val perspectiveCorrected: Boolean = false,
    val qualitySummary: String = "",
    val blurScore: Double = 0.0,
    val glareRatio: Double = 0.0
)

data class CnicDualScanResult(
    val front: CnicCaptureResult,
    val back: CnicCaptureResult
)
