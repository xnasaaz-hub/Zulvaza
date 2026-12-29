package com.zulvaza.sellercenter.ui.state

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.zulvaza.sellercenter.BuildConfig
import com.zulvaza.sellercenter.data.local.GuestLocalStore
import com.zulvaza.sellercenter.data.local.GuestWorkspaceData
import com.zulvaza.sellercenter.data.local.OfflineWorkspaceCache
import com.zulvaza.sellercenter.data.local.SessionStore
import com.zulvaza.sellercenter.data.model.ActiveDeviceSession
import com.zulvaza.sellercenter.data.model.DeepLinkDestination
import com.zulvaza.sellercenter.data.model.MarketplaceCategory
import com.zulvaza.sellercenter.data.model.MarketplaceSubcategory
import com.zulvaza.sellercenter.data.model.MfaFactor
import com.zulvaza.sellercenter.data.model.MfaTotpEnrollment
import com.zulvaza.sellercenter.data.model.ProductDraft
import com.zulvaza.sellercenter.data.model.ProductItem
import com.zulvaza.sellercenter.data.model.ProductStatus
import com.zulvaza.sellercenter.data.model.SellerIdentityDetails
import com.zulvaza.sellercenter.data.model.SellerLoginApiResult
import com.zulvaza.sellercenter.data.model.SellerNotificationItem
import com.zulvaza.sellercenter.data.model.SellerSecurityState
import com.zulvaza.sellercenter.data.model.SellerStore
import com.zulvaza.sellercenter.data.model.SellerVerification
import com.zulvaza.sellercenter.data.model.UserSession
import com.zulvaza.sellercenter.data.model.VerificationEvent
import com.zulvaza.sellercenter.data.model.VerificationStatus
import com.zulvaza.sellercenter.data.remote.DashboardApiClient
import com.zulvaza.sellercenter.data.remote.DashboardApiException
import com.zulvaza.sellercenter.data.remote.GeminiAiService
import com.zulvaza.sellercenter.data.remote.GeminiCnicExtractionResult
import com.zulvaza.sellercenter.data.remote.PasswordChangeOtpMode
import com.zulvaza.sellercenter.data.remote.SellerAuthCodeResult
import com.zulvaza.sellercenter.data.remote.SupabaseClient
import com.zulvaza.sellercenter.data.remote.SupabaseConfig
import com.zulvaza.sellercenter.data.remote.SupabaseException
import com.zulvaza.sellercenter.data.remote.SupabaseRealtimeSessions
import com.zulvaza.sellercenter.ui.theme.ThemeMode
import com.zulvaza.sellercenter.ui.theme.ThemePreset
import com.zulvaza.sellercenter.util.ApkUpdateManager
import com.zulvaza.sellercenter.util.ApkUpdateUiState
import com.zulvaza.sellercenter.util.BiometricAuthHelper
import com.zulvaza.sellercenter.util.BiometricAvailability
import com.zulvaza.sellercenter.util.BiometricCryptoVault
import com.zulvaza.sellercenter.util.CnicMatchValidationResult
import com.zulvaza.sellercenter.util.CnicMatchValidator
import com.zulvaza.sellercenter.util.ExtractedCnicDetails
import com.zulvaza.sellercenter.util.Formatters
import com.zulvaza.sellercenter.util.NetworkMonitor
import com.zulvaza.sellercenter.util.NotificationHelper
import com.zulvaza.sellercenter.util.PushEventBus
import com.zulvaza.sellercenter.util.ensureFirebaseInitialized
import com.zulvaza.sellercenter.worker.ApkUpdateCheckWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class RootDestination {
    SPLASH,
    WELCOME,
    SIGNUP,
    LOGIN,
    VERIFICATION,
    MAIN
}

enum class MainTab {
    HOME,
    PRODUCTS,
    ADD_PRODUCT,
    MY_STORE
}

data class ToastBanner(
    val message: String,
    val isError: Boolean = false,
    val id: Long = System.currentTimeMillis()
)

enum class CnicOcrStatus {
    IDLE,
    PROCESSING,
    COMPLETED,
    FAILED
}

data class CnicOcrBackgroundState(
    val status: CnicOcrStatus = CnicOcrStatus.IDLE,
    val frontText: String = "",
    val backText: String = "",
    val extracted: ExtractedCnicDetails = ExtractedCnicDetails(),
    val frontFaceDetected: Boolean = false,
    val isVerifyingMatch: Boolean = false,
    val matchResult: CnicMatchValidationResult? = null,
    val encryptedVaultCount: Int = 0,
    val errorMessage: String? = null
)

enum class RecoveryStep {
    NONE,
    EMAIL,
    OTP,
    NEW_PASSWORD,
    SUCCESS
}

data class SellerUiState(
    val rootDestination: RootDestination = RootDestination.SPLASH,
    val activeTab: MainTab = MainTab.HOME,
    val splashStep: Int = 0,
    val splashStatusText: String = "Checking account",
    val session: UserSession? = null,
    val verification: SellerVerification = SellerVerification(),
    val verificationEvents: List<VerificationEvent> = emptyList(),
    val store: SellerStore? = null,
    val products: List<ProductItem> = emptyList(),
    val drafts: List<ProductDraft> = emptyList(),
    val marketplaceCategories: List<MarketplaceCategory> = emptyList(),
    val marketplaceSubcategories: List<MarketplaceSubcategory> = emptyList(),
    val isCategoriesLoading: Boolean = false,
    val categoriesLoaded: Boolean = false,
    val categoriesError: String? = null,
    val signedUrls: Map<String, String> = emptyMap(),
    val localPreviewUrls: Map<String, String> = emptyMap(),
    val mfaFactors: List<MfaFactor> = emptyList(),
    val activeDevices: List<ActiveDeviceSession> = emptyList(),
    val isDevicesRefreshing: Boolean = false,
    val pendingMfaSession: UserSession? = null,
    val pendingMfaFactorId: String? = null,
    val loginLockedUntilEpochMs: Long = 0L,
    val recoveryNoticeMessage: String? = null,
    val mfaEnrollment: MfaTotpEnrollment? = null,
    val securityState: SellerSecurityState? = null,
    val isSecurityLoading: Boolean = false,
    val securityError: String? = null,
    val oneTimeBackupCodes: List<String>? = null,
    val otpPendingEmail: String? = null,
    val otpErrorNonce: Int = 0,
    val loginVerifyEmail: String? = null,
    val loginVerifyCodeSent: Boolean = true,
    val loginVerifyServerError: String? = null,
    val loginVerifyOtpErrorNonce: Int = 0,
    val loginVerifyResendCooldownNonce: Int = 0,
    val loginOtpPendingEmail: String? = null,
    val recoveryStep: RecoveryStep = RecoveryStep.NONE,
    val recoveryEmail: String = "",
    val recoveryAccessToken: String? = null,
    val recoveryErrorMessage: String? = null,
    val recoveryOtpErrorNonce: Int = 0,
    val authErrorMessage: String? = null,
    val isBusy: Boolean = false,
    val isDataLoading: Boolean = false,
    val isOnline: Boolean = true,
    val isOfflineMode: Boolean = false,
    val isGuestMode: Boolean = false,
    val guestStorageBytes: Long = 0L,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val themePreset: ThemePreset = ThemePreset.SUNSET,
    val toast: ToastBanner? = null,
    val openStoreProfileRequest: Boolean = false,
    val openVerificationFromAccount: Boolean = false,
    val notifications: List<SellerNotificationItem> = emptyList(),
    val isNotificationsLoading: Boolean = false,
    val isNotificationActionBusy: Boolean = false,
    val notificationsError: String? = null,
    val openNotificationsRequest: Boolean = false,
    val openSettingsRouteRequest: String? = null,
    val permissionsPromptCompleted: Boolean = true,
    val usernameConflictNonce: Int = 0,
    val cnicOcrState: CnicOcrBackgroundState = CnicOcrBackgroundState(),
    val hasAppPin: Boolean = false,
    val isAppPinEnabled: Boolean = false,
    val isAppLocked: Boolean = false,
    val showPinSetupPrompt: Boolean = false,
    val biometricAvailability: BiometricAvailability = BiometricAvailability.UNAVAILABLE,
    val isAppBiometricEnabled: Boolean = false
) {
    val unreadNotificationCount: Int
        get() = notifications.count { !it.isRead }
}

class SellerViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionStore = SessionStore(application.applicationContext)
    private val guestStore = GuestLocalStore(application.applicationContext)
    private val supabase = SupabaseClient()
    private val dashboardApi = DashboardApiClient()
    private val apkUpdateManager = ApkUpdateManager(
        context = application.applicationContext,
        dashboardApi = dashboardApi,
        sessionStore = sessionStore
    )

    private val _uiState = MutableStateFlow(SellerUiState())
    val uiState: StateFlow<SellerUiState> = _uiState.asStateFlow()
    val updateState: StateFlow<ApkUpdateUiState> = apkUpdateManager.state

    private var pendingDeepLink: DeepLinkDestination? = null
    private var pendingNotificationPath: String? = null
    private var pendingSignupPassword: String? = null
    // Held only in memory while the login email-verification screen is open; never persisted or logged.
    private var pendingLoginEmailVerifyPassword: String? = null
    private var pendingRecoverySession: UserSession? = null
    private var cnicOcrJob: Job? = null
    private var heartbeatJob: Job? = null
    @Volatile private var isAppInForeground: Boolean = true
    @Volatile private var lastSyncedPushKey: String? = null
    private val refreshResumeMutex = Mutex()
    private val sessionRevokeMutex = Mutex()
    private val backgroundExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w("SellerViewModel", "Background coroutine error", throwable)
    }
    private val backgroundSyncScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + Dispatchers.IO + backgroundExceptionHandler
    )
    private val realtimeSessions = SupabaseRealtimeSessions(
        onSessionsChanged = { refreshActiveDevicesSilent() },
        onCurrentDeviceRevoked = { handleRemoteDeviceRevoked() },
        onNotificationsChanged = { refreshServerNotifications(silent = true) }
    )

    init {
        runCatching { NotificationHelper.ensureChannel(application.applicationContext) }
        runCatching { apkUpdateManager.initialize() }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { ApkUpdateCheckWorker.schedulePeriodic(application.applicationContext) }
        }
        viewModelScope.launch {
            runCatching {
                val permsDone = sessionStore.isPermissionsPromptDone()
                val pinExists = sessionStore.hasAppPin()
                val pinEnabled = sessionStore.isAppPinEnabled()
                val bioEnabled = sessionStore.isAppBiometricEnabled()
                val bioAvail = BiometricAuthHelper.checkAvailability(application.applicationContext)
                val vaultCount = withContext(Dispatchers.IO) {
                    BiometricCryptoVault.storedSlotCount(application.applicationContext)
                }
                _uiState.update {
                    it.copy(
                        permissionsPromptCompleted = permsDone,
                        hasAppPin = pinExists,
                        isAppPinEnabled = pinEnabled,
                        isAppBiometricEnabled = bioEnabled,
                        biometricAvailability = bioAvail,
                        cnicOcrState = it.cnicOcrState.copy(encryptedVaultCount = vaultCount)
                    )
                }
            }
        }
        viewModelScope.launch {
            PushEventBus.incomingEvents.collect { eventKey ->
                runCatching {
                    val active = _uiState.value.session ?: return@runCatching
                    refreshServerNotifications(silent = true)
                    val lower = eventKey.lowercase(Locale.US)
                    if (lower == "app_update_available") {
                        apkUpdateManager.refreshMetadata(active.accessToken, force = true)
                    }
                    if (lower.contains("product") || lower.contains("suspend") || lower.contains("reject") ||
                        lower.contains("approv") || lower.contains("verif") || lower == "general"
                    ) {
                        withValidSession { valid ->
                            val latestProducts = runCatching { supabase.fetchProducts(valid) }.getOrNull()
                            val latestVerification = runCatching { supabase.fetchVerification(valid) }.getOrNull()
                            _uiState.update { state ->
                                state.copy(
                                    products = latestProducts ?: state.products,
                                    verification = latestVerification ?: state.verification
                                )
                            }
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            NetworkMonitor.observeIsOnline(application.applicationContext)
                .catch { emit(true) }
                .collect { online ->
                    val prevOfflineMode = _uiState.value.isOfflineMode
                    _uiState.update { it.copy(isOnline = online) }
                    val activeSession = _uiState.value.session
                    if (online && prevOfflineMode && activeSession != null) {
                        runCatching {
                            withValidSession { valid -> loadSellerWorkspace(valid) }
                        }
                    }
                }
        }
        viewModelScope.launch {
            sessionStore.themeModeFlow
                .catch { emit(ThemeMode.LIGHT) }
                .collect { mode ->
                    _uiState.update { it.copy(themeMode = mode) }
                }
        }
        viewModelScope.launch {
            sessionStore.themePresetFlow
                .catch { emit(ThemePreset.SUNSET) }
                .collect { preset ->
                    _uiState.update { it.copy(themePreset = preset) }
                }
        }
        bootstrapSession()
    }

    override fun onCleared() {
        pendingSignupPassword = null
        pendingLoginEmailVerifyPassword = null
        heartbeatJob?.cancel()
        runCatching { realtimeSessions.disconnect() }
        super.onCleared()
    }

    private data class DeviceDescriptor(
        val deviceType: String,
        val os: String,
        val browser: String,
        val userAgent: String
    )

    private fun currentDeviceDescriptor(): DeviceDescriptor {
        val smallestDp = runCatching {
            getApplication<Application>().resources.configuration.smallestScreenWidthDp
        }.getOrDefault(360)
        val deviceType = if (smallestDp >= 600) "Tablet" else "Mobile"
        val releaseVer = Build.VERSION.RELEASE.orEmpty().ifBlank { "11" }
        val os = "Android $releaseVer"
        val model = listOf(Build.MANUFACTURER.orEmpty(), Build.MODEL.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()
        val browser = if (model.isNotBlank()) "ZULVAZA App · $model" else "ZULVAZA App"
        val userAgent = "ZulvazaSeller/${BuildConfig.VERSION_NAME} ($os; ${model.ifBlank { "Android" }})".take(500)
        return DeviceDescriptor(deviceType, os, browser, userAgent)
    }

    fun markPermissionsPromptCompleted() {
        viewModelScope.launch {
            sessionStore.setPermissionsPromptDone()
            _uiState.update { it.copy(permissionsPromptCompleted = true) }
        }
    }

    fun onNotificationPermissionGranted() {
        viewModelScope.launch {
            NotificationHelper.ensureChannel(getApplication())
            val active = _uiState.value.session ?: return@launch
            lastSyncedPushKey = null
            val deviceId = sessionStore.getOrCreateDeviceId()
            syncFcmRegistration(active, deviceId)
            val currentItems = _uiState.value.notifications
            if (currentItems.isNotEmpty()) {
                backgroundSyncScope.launch {
                    NotificationHelper.dispatchUnreadServerNotifications(
                        context = getApplication(),
                        sessionStore = sessionStore,
                        userId = active.userId,
                        items = currentItems,
                        fetchImages = true
                    )
                }
            }
            refreshServerNotifications(silent = true)
        }
    }

    fun consumeOpenNotificationsRequest() {
        _uiState.update { it.copy(openNotificationsRequest = false) }
    }

    fun consumeOpenSettingsRouteRequest() {
        _uiState.update { it.copy(openSettingsRouteRequest = null) }
    }

    fun handleNotificationPath(rawPath: String?) {
        val safePath = NotificationHelper.sanitizeAllowlistedPath(rawPath) ?: return
        val current = _uiState.value
        val isAuthenticated = current.session != null &&
            current.pendingMfaSession == null &&
            current.rootDestination != RootDestination.SPLASH
        if (!isAuthenticated) {
            pendingNotificationPath = safePath
            return
        }
        applyNotificationPath(safePath)
    }

    private fun applyNotificationPath(safePath: String) {
        val current = _uiState.value
        if (current.verification.status == VerificationStatus.UNSUBMITTED) {
            _uiState.update {
                it.copy(
                    rootDestination = RootDestination.VERIFICATION,
                    openNotificationsRequest = false,
                    openSettingsRouteRequest = null,
                    openStoreProfileRequest = false
                )
            }
            return
        }
        when (safePath) {
            "/products" -> _uiState.update {
                it.copy(rootDestination = RootDestination.MAIN, activeTab = MainTab.PRODUCTS)
            }
            "/settings/verification" -> _uiState.update {
                it.copy(
                    rootDestination = RootDestination.MAIN,
                    activeTab = MainTab.HOME,
                    openSettingsRouteRequest = "verification"
                )
            }
            "/settings/devices" -> _uiState.update {
                it.copy(
                    rootDestination = RootDestination.MAIN,
                    activeTab = MainTab.HOME,
                    openSettingsRouteRequest = "devices"
                )
            }
            "/notifications" -> {
                _uiState.update {
                    it.copy(
                        rootDestination = RootDestination.MAIN,
                        activeTab = MainTab.HOME,
                        openNotificationsRequest = true
                    )
                }
                refreshServerNotifications(silent = true)
            }
            "/app-update" -> {
                viewModelScope.launch {
                    apkUpdateManager.refreshMetadata(_uiState.value.session?.accessToken)
                }
                _uiState.update {
                    it.copy(
                        rootDestination = RootDestination.MAIN,
                        activeTab = MainTab.HOME,
                        openSettingsRouteRequest = "app_update"
                    )
                }
            }
        }
    }

    fun showToast(message: String, isError: Boolean = false) {
        _uiState.update { it.copy(toast = ToastBanner(message = message, isError = isError)) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toast = null) }
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch {
            sessionStore.setThemeMode(mode)
        }
    }

    fun setThemePreset(preset: ThemePreset) {
        _uiState.update { it.copy(themePreset = preset) }
        viewModelScope.launch {
            sessionStore.setThemePreset(preset)
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authErrorMessage = null) }
    }

    fun navigateRoot(dest: RootDestination) {
        val current = _uiState.value
        val safeDest = if (dest == RootDestination.MAIN &&
            current.session != null &&
            current.verification.status == VerificationStatus.UNSUBMITTED
        ) {
            RootDestination.VERIFICATION
        } else {
            dest
        }
        _uiState.update {
            it.copy(
                rootDestination = safeDest,
                authErrorMessage = null,
                openNotificationsRequest = if (safeDest == RootDestination.VERIFICATION) false else it.openNotificationsRequest,
                openSettingsRouteRequest = if (safeDest == RootDestination.VERIFICATION) null else it.openSettingsRouteRequest
            )
        }
    }

    fun selectTab(tab: MainTab) {
        if (!_uiState.value.isGuestMode && _uiState.value.verification.status == VerificationStatus.UNSUBMITTED) {
            _uiState.update {
                it.copy(
                    rootDestination = RootDestination.VERIFICATION,
                    openNotificationsRequest = false,
                    openSettingsRouteRequest = null,
                    openStoreProfileRequest = false
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                activeTab = tab,
                openStoreProfileRequest = false,
                openVerificationFromAccount = false
            )
        }
    }

    fun consumeStoreProfileRequest() {
        _uiState.update { it.copy(openStoreProfileRequest = false) }
    }

    fun handleDeepLink(destination: DeepLinkDestination?) {
        if (destination == null) return
        val current = _uiState.value
        if (current.rootDestination == RootDestination.SPLASH) {
            pendingDeepLink = destination
            return
        }
        applyDeepLink(destination)
    }

    private fun applyDeepLink(destination: DeepLinkDestination) {
        val current = _uiState.value
        val isAuthenticated = current.session != null && current.pendingMfaSession == null
        when (destination) {
            DeepLinkDestination.LOGIN -> {
                if (!isAuthenticated) navigateRoot(RootDestination.LOGIN)
            }
            DeepLinkDestination.SIGNUP -> {
                if (!isAuthenticated) navigateRoot(RootDestination.SIGNUP)
            }
            DeepLinkDestination.FORGOT_PASSWORD -> {
                if (!isAuthenticated) {
                    openForgotPassword("")
                    navigateRoot(RootDestination.LOGIN)
                }
            }
            DeepLinkDestination.ONBOARDING -> {
                if (isAuthenticated) {
                    navigateRoot(RootDestination.VERIFICATION)
                } else {
                    pendingDeepLink = destination
                    navigateRoot(RootDestination.LOGIN)
                }
            }
            DeepLinkDestination.DASHBOARD -> {
                if (isAuthenticated) {
                    if (current.verification.status == VerificationStatus.UNSUBMITTED) {
                        navigateRoot(RootDestination.VERIFICATION)
                    } else {
                        _uiState.update { it.copy(rootDestination = RootDestination.MAIN, activeTab = MainTab.HOME) }
                    }
                } else {
                    pendingDeepLink = destination
                    navigateRoot(RootDestination.LOGIN)
                }
            }
            DeepLinkDestination.PRODUCTS -> {
                if (isAuthenticated) {
                    if (current.verification.status == VerificationStatus.UNSUBMITTED) {
                        navigateRoot(RootDestination.VERIFICATION)
                    } else {
                        _uiState.update { it.copy(rootDestination = RootDestination.MAIN, activeTab = MainTab.PRODUCTS) }
                    }
                } else {
                    pendingDeepLink = destination
                    navigateRoot(RootDestination.LOGIN)
                }
            }
            DeepLinkDestination.STORE -> {
                if (isAuthenticated) {
                    if (current.verification.status == VerificationStatus.UNSUBMITTED) {
                        navigateRoot(RootDestination.VERIFICATION)
                    } else {
                        _uiState.update {
                            it.copy(
                                rootDestination = RootDestination.MAIN,
                                activeTab = MainTab.MY_STORE,
                                openStoreProfileRequest = false
                            )
                        }
                    }
                } else {
                    pendingDeepLink = destination
                    navigateRoot(RootDestination.LOGIN)
                }
            }
        }
    }

    fun bootstrapSession() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    rootDestination = RootDestination.SPLASH,
                    splashStep = 0,
                    splashStatusText = ""
                )
            }
            delay(850)

            val saved = runCatching { sessionStore.loadSession() }.getOrNull()
            if (saved == null) {
                val guestActive = runCatching { sessionStore.isGuestModeActive() }.getOrDefault(false)
                if (guestActive && pendingDeepLink == null) {
                    openGuestWorkspace(showToastOnEnter = false)
                    return@launch
                }
                val dl = pendingDeepLink
                pendingDeepLink = null
                when (dl) {
                    DeepLinkDestination.SIGNUP -> _uiState.update {
                        it.copy(rootDestination = RootDestination.SIGNUP)
                    }
                    DeepLinkDestination.FORGOT_PASSWORD -> _uiState.update {
                        it.copy(
                            rootDestination = RootDestination.LOGIN,
                            recoveryStep = RecoveryStep.EMAIL,
                            recoveryEmail = "",
                            recoveryAccessToken = null,
                            recoveryErrorMessage = null,
                            recoveryOtpErrorNonce = 0
                        )
                    }
                    else -> _uiState.update {
                        it.copy(rootDestination = RootDestination.LOGIN)
                    }
                }
                return@launch
            }

            val pinLocked = runCatching { sessionStore.isAppPinEnabled() }.getOrDefault(false)
            if (pinLocked) {
                val bioEnabled = runCatching { sessionStore.isAppBiometricEnabled() }.getOrDefault(false)
                val bioAvail = BiometricAuthHelper.checkAvailability(getApplication())
                _uiState.update {
                    it.copy(
                        isAppLocked = true,
                        hasAppPin = true,
                        isAppPinEnabled = true,
                        isAppBiometricEnabled = bioEnabled,
                        biometricAvailability = bioAvail
                    )
                }
            }

            val cached = runCatching { sessionStore.loadWorkspaceCache() }.getOrNull()

            val validSession = try {
                if (saved.isExpired()) {
                    val refreshed = supabase.refreshSession(saved.refreshToken)
                    sessionStore.saveSession(refreshed)
                    refreshed
                } else {
                    saved
                }
            } catch (e: SupabaseException) {
                if (e.statusCode in listOf(400, 401, 403)) {
                    runCatching { sessionStore.clearSession() }
                    _uiState.update { it.copy(rootDestination = RootDestination.LOGIN, session = null) }
                    return@launch
                }
                openOfflineCachedWorkspace(saved, cached)
                return@launch
            } catch (_: Exception) {
                openOfflineCachedWorkspace(saved, cached)
                return@launch
            }

            _uiState.update { it.copy(session = validSession) }

            val roleOk = verifySellerRoleOrSignOut(validSession, allowOfflineFallback = cached != null)
            if (!roleOk) return@launch

            loadSellerWorkspace(validSession)
        }
    }

    // ==================== GUEST MODE (LOCAL ONLY) ====================

    fun enterGuestMode() {
        pendingSignupPassword = null
        pendingLoginEmailVerifyPassword = null
        pendingRecoverySession = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        realtimeSessions.disconnect()
        viewModelScope.launch {
            runCatching { sessionStore.setGuestModeActive(true) }
            openGuestWorkspace(showToastOnEnter = true)
        }
    }

    private suspend fun openGuestWorkspace(showToastOnEnter: Boolean) {
        val data = guestStore.loadWorkspace()
        val usageBytes = guestStore.calculateStorageUsageBytes()
        val pinLocked = runCatching { sessionStore.isAppPinEnabled() }.getOrDefault(false)
        val bioEnabled = runCatching { sessionStore.isAppBiometricEnabled() }.getOrDefault(false)
        val bioAvail = BiometricAuthHelper.checkAvailability(getApplication())
        val hasPin = runCatching { sessionStore.hasAppPin() }.getOrDefault(false)
        _uiState.update {
            it.copy(
                rootDestination = RootDestination.MAIN,
                activeTab = MainTab.HOME,
                session = null,
                isGuestMode = true,
                guestStorageBytes = usageBytes,
                isOfflineMode = false,
                isBusy = false,
                isDataLoading = false,
                authErrorMessage = null,
                loginVerifyEmail = null,
                loginVerifyServerError = null,
                otpPendingEmail = null,
                pendingMfaSession = null,
                pendingMfaFactorId = null,
                verification = data.verification,
                verificationEvents = emptyList(),
                store = data.store,
                products = data.products,
                drafts = data.drafts,
                marketplaceCategories = guestStore.defaultCategories(),
                marketplaceSubcategories = guestStore.defaultSubcategories(),
                isCategoriesLoading = false,
                categoriesLoaded = true,
                categoriesError = null,
                notifications = emptyList(),
                notificationsError = null,
                mfaFactors = emptyList(),
                activeDevices = emptyList(),
                securityState = null,
                oneTimeBackupCodes = null,
                signedUrls = emptyMap(),
                localPreviewUrls = emptyMap(),
                openVerificationFromAccount = false,
                isAppLocked = pinLocked,
                hasAppPin = hasPin,
                isAppPinEnabled = pinLocked,
                isAppBiometricEnabled = bioEnabled,
                biometricAvailability = bioAvail
            )
        }
        if (showToastOnEnter) {
            showToast("Guest Mode • Everything is saved locally")
        }
    }

    fun exitGuestMode() {
        viewModelScope.launch {
            runCatching { sessionStore.setGuestModeActive(false) }
            _uiState.update {
                it.copy(
                    rootDestination = RootDestination.LOGIN,
                    activeTab = MainTab.HOME,
                    session = null,
                    isGuestMode = false,
                    isOfflineMode = false,
                    isBusy = false,
                    isDataLoading = false,
                    isAppLocked = false,
                    verification = SellerVerification(),
                    verificationEvents = emptyList(),
                    store = null,
                    products = emptyList(),
                    drafts = emptyList(),
                    marketplaceCategories = emptyList(),
                    marketplaceSubcategories = emptyList(),
                    categoriesLoaded = false,
                    categoriesError = null,
                    signedUrls = emptyMap(),
                    localPreviewUrls = emptyMap(),
                    notifications = emptyList(),
                    openVerificationFromAccount = false
                )
            }
            showToast("Exited Guest Mode. Local data remains saved on this device.")
        }
    }

    fun clearGuestDataAndReset() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            guestStore.clearAllGuestData()
            val fresh = guestStore.loadWorkspace()
            val usageBytes = guestStore.calculateStorageUsageBytes()
            _uiState.update {
                it.copy(
                    verification = fresh.verification,
                    store = fresh.store,
                    products = fresh.products,
                    drafts = fresh.drafts,
                    guestStorageBytes = usageBytes,
                    signedUrls = emptyMap(),
                    localPreviewUrls = emptyMap(),
                    isBusy = false
                )
            }
            showToast("Local guest data cleared")
        }
    }

    fun refreshGuestStorageUsage() {
        if (!_uiState.value.isGuestMode) return
        viewModelScope.launch {
            val bytes = guestStore.calculateStorageUsageBytes()
            _uiState.update { it.copy(guestStorageBytes = bytes) }
        }
    }

    private fun currentGuestWorkspace(): GuestWorkspaceData {
        val state = _uiState.value
        val store = state.store ?: SellerStore(
            sellerId = GuestLocalStore.GUEST_SELLER_ID,
            shopName = "Guest Store",
            slug = "guest-store",
            bio = "Saved locally on this device"
        )
        return GuestWorkspaceData(
            verification = state.verification,
            store = store,
            products = state.products,
            drafts = state.drafts
        )
    }

    private suspend fun persistGuestWorkspace(updated: GuestWorkspaceData) {
        guestStore.saveWorkspace(updated)
        val usageBytes = guestStore.calculateStorageUsageBytes()
        _uiState.update {
            it.copy(
                verification = updated.verification,
                store = updated.store,
                products = updated.products,
                drafts = updated.drafts,
                guestStorageBytes = usageBytes
            )
        }
    }

    private suspend fun cleanupOrphanedGuestMedia(
        candidates: Collection<String?>,
        activeWorkspace: GuestWorkspaceData
    ) {
        val stillUsed = buildSet {
            add(activeWorkspace.store.logoPath)
            add(activeWorkspace.store.bannerPath)
            add(activeWorkspace.verification.details.cnicFront)
            add(activeWorkspace.verification.details.cnicBack)
            add(activeWorkspace.verification.details.facePhoto)
            activeWorkspace.products.forEach { p ->
                addAll(p.imagePaths)
                add(p.videoPath)
            }
            activeWorkspace.drafts.forEach { d ->
                addAll(d.imagePaths)
                add(d.videoPath)
            }
        }
        candidates.filterNotNull().filter { it.isNotBlank() && it !in stillUsed }.forEach { path ->
            guestStore.deleteMediaIfOwned(path)
        }
    }

    private fun openOfflineCachedWorkspace(
        session: UserSession,
        cached: OfflineWorkspaceCache?
    ) {
        val ver = cached?.verification ?: SellerVerification(
            sellerId = session.userId,
            status = VerificationStatus.PENDING
        )
        val dest = if (cached != null && ver.status == VerificationStatus.UNSUBMITTED) {
            RootDestination.VERIFICATION
        } else {
            RootDestination.MAIN
        }
        _uiState.update {
            it.copy(
                session = session,
                verification = ver,
                store = cached?.store,
                products = cached?.products ?: emptyList(),
                isOfflineMode = true,
                rootDestination = dest,
                isDataLoading = false,
                isBusy = false
            )
        }
    }

    private suspend fun verifySellerRoleOrSignOut(
        session: UserSession,
        allowOfflineFallback: Boolean = false
    ): Boolean {
        return try {
            val role = supabase.fetchUserRole(session)
            if (role != null && !role.equals("seller", ignoreCase = true)) {
                supabase.signOut(session)
                sessionStore.clearSession()
                _uiState.update {
                    it.copy(
                        session = null,
                        rootDestination = RootDestination.LOGIN,
                        isBusy = false
                    )
                }
                showToast("This app is for sellers only", isError = true)
                false
            } else if (role == null) {
                delay(700)
                val retryRole = supabase.fetchUserRole(session)
                if (retryRole == null || !retryRole.equals("seller", ignoreCase = true)) {
                    supabase.signOut(session)
                    sessionStore.clearSession()
                    _uiState.update {
                        it.copy(session = null, rootDestination = RootDestination.LOGIN, isBusy = false)
                    }
                    showToast("This app is for sellers only", isError = true)
                    false
                } else {
                    true
                }
            } else {
                true
            }
        } catch (e: SupabaseException) {
            if (e.statusCode == 0 && allowOfflineFallback) {
                val cached = sessionStore.loadWorkspaceCache()
                openOfflineCachedWorkspace(session, cached)
                return false
            }
            showToast(e.message ?: "Unable to verify account role", isError = true)
            _uiState.update { it.copy(rootDestination = RootDestination.LOGIN, isBusy = false) }
            false
        } catch (e: Exception) {
            if (allowOfflineFallback) {
                val cached = sessionStore.loadWorkspaceCache()
                openOfflineCachedWorkspace(session, cached)
                return false
            }
            showToast(e.message ?: "Unable to verify account role", isError = true)
            _uiState.update { it.copy(rootDestination = RootDestination.LOGIN, isBusy = false) }
            false
        }
    }

    private suspend fun <T> withValidSession(block: suspend (UserSession) -> T): T {
        val current = _uiState.value.session ?: throw IllegalStateException("Not logged in")
        val usable = if (current.isExpired()) {
            val refreshed = supabase.refreshSession(current.refreshToken)
            sessionStore.saveSession(refreshed)
            realtimeSessions.updateAccessToken(refreshed.accessToken)
            _uiState.update { it.copy(session = refreshed) }
            refreshed
        } else {
            current
        }
        return try {
            block(usable)
        } catch (e: SupabaseException) {
            val msg = e.message.orEmpty().lowercase()
            val shouldRefresh = e.statusCode == 401 ||
                e.pgCode == "PGRST301" ||
                (e.statusCode == 403 && (msg.contains("jwt") || msg.contains("expired") || msg.contains("token")))
            if (shouldRefresh && usable.refreshToken.isNotBlank()) {
                val refreshed = supabase.refreshSession(usable.refreshToken)
                sessionStore.saveSession(refreshed)
                realtimeSessions.updateAccessToken(refreshed.accessToken)
                _uiState.update { it.copy(session = refreshed) }
                block(refreshed)
            } else {
                throw e
            }
        }
    }

    private suspend fun refreshSessionForApi(current: UserSession): UserSession? {
        if (current.refreshToken.isBlank()) return null
        return runCatching {
            val refreshed = supabase.refreshSession(current.refreshToken)
            sessionStore.saveSession(refreshed)
            realtimeSessions.updateAccessToken(refreshed.accessToken)
            _uiState.update { it.copy(session = refreshed) }
            refreshed
        }.getOrNull()
    }

    private fun syncFcmRegistration(session: UserSession, deviceId: String) {
        backgroundSyncScope.launch {
            if (!ensureFirebaseInitialized(getApplication())) return@launch
            val freshToken = runCatching {
                Tasks.await(FirebaseMessaging.getInstance().token, 15L, TimeUnit.SECONDS)
            }.getOrNull()?.trim()?.takeIf { it.isNotBlank() }

            val token = freshToken ?: sessionStore.loadPendingFcmToken()

            if (!token.isNullOrBlank()) {
                sessionStore.savePendingFcmToken(token)
                val expectedSyncKey = "${session.userId}:$deviceId:$token"
                if (lastSyncedPushKey != expectedSyncKey) {
                    runCatching {
                        val (updatedSession, registered) = dashboardApi.registerSellerPushToken(
                            session = session,
                            deviceId = deviceId,
                            fcmToken = token,
                            refreshSession = ::refreshSessionForApi
                        )
                        if (registered) {
                            lastSyncedPushKey = expectedSyncKey
                        }
                        if (updatedSession != session) {
                            sessionStore.saveSession(updatedSession)
                            _uiState.update { it.copy(session = updatedSession) }
                        }
                    }
                }
            }

            runCatching {
                Tasks.await(
                    FirebaseMessaging.getInstance().subscribeToTopic(NotificationHelper.TOPIC_SELLER_CENTER),
                    15L,
                    TimeUnit.SECONDS
                )
            }
        }
    }

    private suspend fun loadSellerWorkspace(session: UserSession) {
        _uiState.update { it.copy(isDataLoading = true) }
        try {
            val verification = supabase.fetchVerification(session)
            val events = runCatching { supabase.fetchVerificationEvents(session) }.getOrDefault(emptyList())
            val store = runCatching { supabase.fetchStore(session) }.getOrNull()
            val products = runCatching { supabase.fetchProducts(session) }.getOrDefault(emptyList())
            val drafts = runCatching { supabase.fetchDrafts(session) }.getOrDefault(emptyList())
            val factors = runCatching { supabase.getMfaFactors(session) }.getOrDefault(emptyList())
            val deviceId = sessionStore.getOrCreateDeviceId()
            val desc = currentDeviceDescriptor()

            var activeSession = session
            val deviceOutcome = runCatching {
                dashboardApi.registerSellerDevice(
                    session = activeSession,
                    deviceId = deviceId,
                    online = isAppInForeground,
                    deviceType = desc.deviceType,
                    os = desc.os,
                    browser = "ZULVAZA Seller Center App",
                    refreshSession = ::refreshSessionForApi
                )
            }.getOrElse { err ->
                if (err is DashboardApiException && err.requiresRelogin) throw err
                null
            }

            if (deviceOutcome != null) {
                activeSession = deviceOutcome.first
                if (deviceOutcome.second.revoked) {
                    handleRemoteDeviceRevokedLocked(activeSession)
                    return
                }
                sessionStore.setDeviceRegisteredForPush(true)
            } else {
                // Keep device-registration guard aligned cleanly without bypassing revocation check
                sessionStore.setDeviceRegisteredForPush(true)
            }

            val devices = runCatching {
                supabase.fetchSellerSessions(activeSession, deviceId)
            }.getOrDefault(emptyList())

            val dest = if (verification.status == VerificationStatus.UNSUBMITTED) {
                RootDestination.VERIFICATION
            } else {
                RootDestination.MAIN
            }

            sessionStore.saveWorkspaceCache(verification, store, products)
            val pinExists = sessionStore.hasAppPin()
            val pinEnabled = sessionStore.isAppPinEnabled()
            val bioEnabled = sessionStore.isAppBiometricEnabled()
            val bioAvail = BiometricAuthHelper.checkAvailability(getApplication())
            val pinOffered = sessionStore.wasPinSetupOffered(activeSession.userId)
            val shouldOfferPin = verification.status != VerificationStatus.UNSUBMITTED &&
                !pinExists &&
                !pinOffered

            _uiState.update {
                it.copy(
                    session = activeSession,
                    verification = verification,
                    verificationEvents = events,
                    store = store,
                    products = products,
                    drafts = drafts,
                    mfaFactors = factors,
                    activeDevices = devices,
                    hasAppPin = pinExists,
                    isAppPinEnabled = pinEnabled,
                    isAppBiometricEnabled = bioEnabled,
                    biometricAvailability = bioAvail,
                    showPinSetupPrompt = shouldOfferPin,
                    isOnline = true,
                    isOfflineMode = false,
                    authErrorMessage = null,
                    rootDestination = dest,
                    isDataLoading = false,
                    isBusy = false
                )
            }

            startForegroundSessionSync(activeSession, deviceId)
            syncFcmRegistration(activeSession, deviceId)
            refreshServerNotifications(silent = true)
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { ApkUpdateCheckWorker.schedulePeriodic(getApplication()) }
            }
            viewModelScope.launch {
                runCatching { apkUpdateManager.refreshMetadata(activeSession.accessToken) }
            }

            // Pre-sign ALL store, product, draft & KYC media in parallel for instant image rendering
            preSignWorkspaceMedia(activeSession, verification, store, products, drafts)

            val dl = pendingDeepLink
            if (dl != null) {
                pendingDeepLink = null
                applyDeepLink(dl)
            }
            val notifRoute = pendingNotificationPath
            if (notifRoute != null) {
                pendingNotificationPath = null
                applyNotificationPath(notifRoute)
            }
        } catch (e: DashboardApiException) {
            if (e.requiresRelogin) {
                performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                return
            }
            val cached = sessionStore.loadWorkspaceCache()
            if (cached != null) {
                openOfflineCachedWorkspace(session, cached)
            } else {
                _uiState.update { it.copy(isDataLoading = false, isBusy = false) }
                showToast(e.message ?: "Failed to load seller data", isError = true)
            }
        } catch (e: Exception) {
            val cached = sessionStore.loadWorkspaceCache()
            if (cached != null) {
                openOfflineCachedWorkspace(session, cached)
            } else {
                _uiState.update { it.copy(isDataLoading = false, isBusy = false) }
                showToast(e.message ?: "Failed to load seller data", isError = true)
            }
        }
    }

    private fun preSignWorkspaceMedia(
        session: UserSession,
        verification: SellerVerification,
        store: SellerStore?,
        products: List<ProductItem>,
        drafts: List<ProductDraft>
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val existingSigned = _uiState.value.signedUrls
            val requests = linkedSetOf<Pair<String, String>>()
            store?.logoPath?.takeIf { it.isNotBlank() }?.let { requests += SupabaseConfig.BUCKET_STORE_MEDIA to it }
            store?.bannerPath?.takeIf { it.isNotBlank() }?.let { requests += SupabaseConfig.BUCKET_STORE_MEDIA to it }
            products.forEach { product ->
                product.imagePaths.filter { it.isNotBlank() }.forEach { path ->
                    requests += SupabaseConfig.BUCKET_PRODUCT_IMAGES to path
                }
                product.videoPath?.takeIf { it.isNotBlank() }?.let { path ->
                    requests += SupabaseConfig.BUCKET_PRODUCT_VIDEOS to path
                }
            }
            drafts.forEach { draft ->
                draft.imagePaths.filter { it.isNotBlank() }.forEach { path ->
                    requests += SupabaseConfig.BUCKET_PRODUCT_IMAGES to path
                }
                draft.videoPath?.takeIf { it.isNotBlank() }?.let { path ->
                    requests += SupabaseConfig.BUCKET_PRODUCT_VIDEOS to path
                }
            }
            if (verification.details.cnicFront.isNotBlank()) {
                requests += SupabaseConfig.BUCKET_SELLER_KYC to verification.details.cnicFront
            }
            if (verification.details.cnicBack.isNotBlank()) {
                requests += SupabaseConfig.BUCKET_SELLER_KYC to verification.details.cnicBack
            }
            if (verification.details.facePhoto.isNotBlank()) {
                requests += SupabaseConfig.BUCKET_SELLER_FACES to verification.details.facePhoto
            }

            val missing = requests.filter { (bucket, path) ->
                !path.startsWith("http") &&
                    !path.startsWith("content://") &&
                    !path.startsWith("file://") &&
                    existingSigned["$bucket:$path"] == null
            }
            if (missing.isEmpty()) return@launch

            val signedPairs = coroutineScope {
                missing.map { (bucket, path) ->
                    async {
                        val url = runCatching {
                            supabase.createSignedUrl(session, bucket, path, expiresInSec = 3600)
                        }.getOrNull()
                        if (url != null) ("$bucket:$path" to url) else null
                    }
                }.awaitAll().filterNotNull()
            }
            if (signedPairs.isNotEmpty()) {
                _uiState.update { state ->
                    state.copy(signedUrls = state.signedUrls + signedPairs.toMap())
                }
            }
        }
    }

    private fun resolveMediaUrl(bucket: String, path: String?): String? {
        if (path.isNullOrBlank()) return null
        if (path.startsWith("http://") ||
            path.startsWith("https://") ||
            path.startsWith("content://") ||
            path.startsWith("file://")
        ) {
            return path
        }
        val state = _uiState.value
        if (state.isGuestMode) {
            return guestStore.resolveLocalMediaUriSync(path)
        }
        val key = "$bucket:$path"
        state.localPreviewUrls[key]?.let { return it }
        val existingSigned = state.signedUrls[key]
        if (existingSigned == null) {
            viewModelScope.launch {
                runCatching {
                    withValidSession { session ->
                        ensureSignedUrl(session, bucket, path)
                    }
                }
            }
        }
        return existingSigned
    }

    fun resolveProductImageUrl(path: String): String? =
        resolveMediaUrl(SupabaseConfig.BUCKET_PRODUCT_IMAGES, path)

    fun resolveProductVideoUrl(path: String): String? =
        resolveMediaUrl(SupabaseConfig.BUCKET_PRODUCT_VIDEOS, path)

    fun resolveStoreMediaUrl(path: String?): String? =
        resolveMediaUrl(SupabaseConfig.BUCKET_STORE_MEDIA, path)

    fun resolveVerificationDocUrl(path: String): String? =
        resolveMediaUrl(SupabaseConfig.BUCKET_SELLER_KYC, path)

    fun resolveFacePhotoUrl(path: String): String? =
        resolveMediaUrl(SupabaseConfig.BUCKET_SELLER_FACES, path)

    private suspend fun ensureSignedUrl(session: UserSession, bucket: String, path: String): String? {
        val key = "$bucket:$path"
        _uiState.value.signedUrls[key]?.let { return it }
        val signed = supabase.createSignedUrl(session, bucket, path, expiresInSec = 3600)
        if (signed != null) {
            cacheSignedUrl(bucket, path, signed)
        }
        return signed
    }

    private fun cacheSignedUrl(bucket: String, path: String, url: String) {
        _uiState.update { state ->
            state.copy(signedUrls = state.signedUrls + ("$bucket:$path" to url))
        }
    }

    private fun cacheLocalPreviewUrl(bucket: String, path: String, localUrl: String) {
        _uiState.update { state ->
            state.copy(localPreviewUrls = state.localPreviewUrls + ("$bucket:$path" to localUrl))
        }
    }

    // ==================== AUTH ACTIONS ====================

    fun signUp(email: String, password: String) {
        val cleanEmail = email.trim().lowercase(Locale.US)
        pendingSignupPassword = password
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, authErrorMessage = null) }
            when (val res = dashboardApi.sendSellerAuthCode(action = "signup", email = cleanEmail, password = password)) {
                is SellerAuthCodeResult.Success -> {
                    _uiState.update {
                        it.copy(
                            otpPendingEmail = cleanEmail,
                            otpErrorNonce = 0,
                            authErrorMessage = null,
                            isOnline = true,
                            isBusy = false
                        )
                    }
                    showToast("Confirmation code sent to $cleanEmail")
                }
                is SellerAuthCodeResult.ApiError -> {
                    _uiState.update { it.copy(isBusy = false, authErrorMessage = res.message) }
                    showToast(res.message, isError = true)
                }
                is SellerAuthCodeResult.NetworkError -> {
                    val msg = "Could not send the code. Please try again."
                    _uiState.update { it.copy(isBusy = false, authErrorMessage = msg) }
                    showToast(msg, isError = true)
                }
            }
        }
    }

    fun verifySignupOtp(email: String, code: String) {
        val cleanEmail = email.trim().lowercase(Locale.US)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, authErrorMessage = null) }
            try {
                val session = supabase.verifySignupOtp(cleanEmail, code)
                pendingSignupPassword = null
                sessionStore.saveSession(session)
                val ok = verifySellerRoleOrSignOut(session)
                if (ok) {
                    _uiState.update {
                        it.copy(
                            session = session,
                            otpPendingEmail = null,
                            otpErrorNonce = 0,
                            authErrorMessage = null,
                            isOnline = true,
                            isBusy = false
                        )
                    }
                    loadSellerWorkspace(session)
                    showToast("Email verified! Complete your seller identity.")
                }
            } catch (_: Exception) {
                val msg = "Invalid or expired code"
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        authErrorMessage = msg,
                        otpErrorNonce = it.otpErrorNonce + 1
                    )
                }
                showToast(msg, isError = true)
            }
        }
    }

    fun resendSignupOtp(email: String) {
        val cleanEmail = email.trim().lowercase(Locale.US)
        val password = pendingSignupPassword
        if (password.isNullOrEmpty()) {
            val msg = "Please re-enter your password to send a new code."
            _uiState.update {
                it.copy(
                    otpPendingEmail = null,
                    otpErrorNonce = 0,
                    authErrorMessage = msg
                )
            }
            showToast(msg, isError = true)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, authErrorMessage = null) }
            when (val res = dashboardApi.sendSellerAuthCode(action = "signup", email = cleanEmail, password = password)) {
                is SellerAuthCodeResult.Success -> {
                    _uiState.update {
                        it.copy(
                            otpPendingEmail = cleanEmail,
                            otpErrorNonce = 0,
                            authErrorMessage = null,
                            isOnline = true,
                            isBusy = false
                        )
                    }
                    showToast("Confirmation code sent to $cleanEmail")
                }
                is SellerAuthCodeResult.ApiError -> {
                    _uiState.update { it.copy(isBusy = false, authErrorMessage = res.message) }
                    showToast(res.message, isError = true)
                }
                is SellerAuthCodeResult.NetworkError -> {
                    val msg = "Could not send the code. Please try again."
                    _uiState.update { it.copy(isBusy = false, authErrorMessage = msg) }
                    showToast(msg, isError = true)
                }
            }
        }
    }

    fun clearOtpPending() {
        pendingSignupPassword = null
        _uiState.update {
            it.copy(
                otpPendingEmail = null,
                otpErrorNonce = 0,
                authErrorMessage = null
            )
        }
    }

    fun signIn(email: String, password: String) {
        val cleanEmail = email.trim().lowercase(Locale.US)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, authErrorMessage = null) }
            try {
                // Strictly route password login through /api/public/seller-login (NO direct fallback that bypasses lock)
                when (val apiResult = dashboardApi.sellerPasswordLogin(cleanEmail, password)) {
                    is SellerLoginApiResult.Success -> {
                        pendingLoginEmailVerifyPassword = null
                        val mfaResult = supabase.checkMfaChallengeForSession(apiResult.session)
                        if (mfaResult.requiresMfa && mfaResult.verifiedTotpFactorId != null) {
                            _uiState.update {
                                it.copy(
                                    pendingMfaSession = mfaResult.session,
                                    pendingMfaFactorId = mfaResult.verifiedTotpFactorId,
                                    loginVerifyEmail = null,
                                    loginVerifyServerError = null,
                                    loginLockedUntilEpochMs = 0L,
                                    authErrorMessage = null,
                                    isOnline = true,
                                    isBusy = false
                                )
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    loginVerifyEmail = null,
                                    loginVerifyServerError = null,
                                    loginLockedUntilEpochMs = 0L
                                )
                            }
                            completeSignIn(mfaResult.session)
                        }
                    }
                    is SellerLoginApiResult.EmailUnverified -> {
                        pendingLoginEmailVerifyPassword = password
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                loginLockedUntilEpochMs = 0L,
                                loginVerifyEmail = cleanEmail,
                                loginVerifyCodeSent = apiResult.codeSent,
                                loginVerifyServerError = if (!apiResult.codeSent) apiResult.message else null,
                                loginVerifyOtpErrorNonce = 0,
                                loginVerifyResendCooldownNonce = if (apiResult.codeSent) {
                                    it.loginVerifyResendCooldownNonce + 1
                                } else {
                                    it.loginVerifyResendCooldownNonce
                                },
                                authErrorMessage = null
                            )
                        }
                    }
                    is SellerLoginApiResult.WrongPassword -> {
                        pendingLoginEmailVerifyPassword = null
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                loginLockedUntilEpochMs = 0L,
                                authErrorMessage = apiResult.message
                            )
                        }
                        showToast(apiResult.message, isError = true)
                    }
                    is SellerLoginApiResult.Locked -> {
                        pendingLoginEmailVerifyPassword = null
                        val lockUntil = System.currentTimeMillis() + (apiResult.retryAfterSeconds.coerceAtLeast(1) * 1000L)
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                loginLockedUntilEpochMs = lockUntil,
                                authErrorMessage = apiResult.message
                            )
                        }
                        showToast(apiResult.message, isError = true)
                    }
                    is SellerLoginApiResult.ServerUnavailable -> {
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                authErrorMessage = apiResult.message
                            )
                        }
                        showToast(apiResult.message, isError = true)
                    }
                    is SellerLoginApiResult.Error -> {
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                authErrorMessage = apiResult.message
                            )
                        }
                        showToast(apiResult.message, isError = true)
                    }
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Login failed"
                _uiState.update { it.copy(isBusy = false, authErrorMessage = msg) }
                showToast(msg, isError = true)
            }
        }
    }

    fun verifyLoginEmailOtp(code: String) {
        val cleanEmail = _uiState.value.loginVerifyEmail?.trim()?.lowercase(Locale.US) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, authErrorMessage = null, loginVerifyServerError = null) }
            try {
                val session = supabase.verifySignupOtp(cleanEmail, code)
                pendingLoginEmailVerifyPassword = null
                val mfaResult = supabase.checkMfaChallengeForSession(session)
                if (mfaResult.requiresMfa && mfaResult.verifiedTotpFactorId != null) {
                    _uiState.update {
                        it.copy(
                            pendingMfaSession = mfaResult.session,
                            pendingMfaFactorId = mfaResult.verifiedTotpFactorId,
                            loginVerifyEmail = null,
                            loginVerifyCodeSent = true,
                            loginVerifyServerError = null,
                            loginVerifyOtpErrorNonce = 0,
                            authErrorMessage = null,
                            isOnline = true,
                            isBusy = false
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            loginVerifyEmail = null,
                            loginVerifyCodeSent = true,
                            loginVerifyServerError = null,
                            loginVerifyOtpErrorNonce = 0,
                            authErrorMessage = null
                        )
                    }
                    completeSignIn(mfaResult.session)
                }
            } catch (_: Exception) {
                val msg = "That code is not correct. Request a new code."
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        authErrorMessage = msg,
                        loginVerifyOtpErrorNonce = it.loginVerifyOtpErrorNonce + 1
                    )
                }
            }
        }
    }

    fun resendLoginEmailOtp() {
        val cleanEmail = _uiState.value.loginVerifyEmail?.trim()?.lowercase(Locale.US) ?: return
        val password = pendingLoginEmailVerifyPassword
        if (password.isNullOrEmpty()) {
            _uiState.update {
                it.copy(
                    loginVerifyEmail = null,
                    loginVerifyCodeSent = true,
                    loginVerifyServerError = null,
                    loginVerifyOtpErrorNonce = 0,
                    authErrorMessage = "Please enter your password again to request a new code."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, authErrorMessage = null) }
            when (val apiResult = dashboardApi.sellerPasswordLogin(cleanEmail, password)) {
                is SellerLoginApiResult.EmailUnverified -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            loginVerifyCodeSent = apiResult.codeSent,
                            loginVerifyServerError = if (!apiResult.codeSent) apiResult.message else null,
                            loginVerifyResendCooldownNonce = if (apiResult.codeSent) {
                                it.loginVerifyResendCooldownNonce + 1
                            } else {
                                it.loginVerifyResendCooldownNonce
                            }
                        )
                    }
                    if (apiResult.codeSent) {
                        showToast("Verification code sent to $cleanEmail")
                    }
                }
                is SellerLoginApiResult.Success -> {
                    pendingLoginEmailVerifyPassword = null
                    val mfaResult = supabase.checkMfaChallengeForSession(apiResult.session)
                    if (mfaResult.requiresMfa && mfaResult.verifiedTotpFactorId != null) {
                        _uiState.update {
                            it.copy(
                                pendingMfaSession = mfaResult.session,
                                pendingMfaFactorId = mfaResult.verifiedTotpFactorId,
                                loginVerifyEmail = null,
                                loginVerifyServerError = null,
                                authErrorMessage = null,
                                isOnline = true,
                                isBusy = false
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                loginVerifyEmail = null,
                                loginVerifyServerError = null,
                                authErrorMessage = null
                            )
                        }
                        completeSignIn(mfaResult.session)
                    }
                }
                is SellerLoginApiResult.Locked -> {
                    pendingLoginEmailVerifyPassword = null
                    val lockUntil = System.currentTimeMillis() + (apiResult.retryAfterSeconds.coerceAtLeast(1) * 1000L)
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            loginVerifyEmail = null,
                            loginVerifyServerError = null,
                            loginLockedUntilEpochMs = lockUntil,
                            authErrorMessage = apiResult.message
                        )
                    }
                }
                is SellerLoginApiResult.WrongPassword -> {
                    pendingLoginEmailVerifyPassword = null
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            loginVerifyEmail = null,
                            loginVerifyServerError = null,
                            authErrorMessage = apiResult.message
                        )
                    }
                }
                is SellerLoginApiResult.ServerUnavailable -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            loginVerifyCodeSent = false,
                            loginVerifyServerError = apiResult.message
                        )
                    }
                }
                is SellerLoginApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            loginVerifyCodeSent = false,
                            loginVerifyServerError = apiResult.message
                        )
                    }
                }
            }
        }
    }

    fun cancelLoginEmailVerification() {
        pendingLoginEmailVerifyPassword = null
        _uiState.update {
            it.copy(
                loginVerifyEmail = null,
                loginVerifyCodeSent = true,
                loginVerifyServerError = null,
                loginVerifyOtpErrorNonce = 0,
                authErrorMessage = null
            )
        }
    }

    fun verifyLoginMfa(code: String) {
        val tempSession = _uiState.value.pendingMfaSession ?: return
        val factorId = _uiState.value.pendingMfaFactorId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, authErrorMessage = null) }
            try {
                val elevated = supabase.mfaChallengeAndVerify(tempSession, factorId, code)
                _uiState.update {
                    it.copy(
                        pendingMfaSession = null,
                        pendingMfaFactorId = null,
                        authErrorMessage = null
                    )
                }
                completeSignIn(elevated)
            } catch (e: Exception) {
                val msg = e.message ?: "Invalid authenticator code"
                _uiState.update { it.copy(isBusy = false, authErrorMessage = msg) }
                showToast(msg, isError = true)
            }
        }
    }

    fun recoverWithBackupCode(code: String) {
        val tempSession = _uiState.value.pendingMfaSession ?: return
        val cleanCode = code.trim().uppercase(Locale.US)
        if (cleanCode.length < 6) {
            _uiState.update { it.copy(authErrorMessage = "Enter a valid backup code (e.g. XXXX-XXXX).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, authErrorMessage = null) }
            try {
                val recovery = dashboardApi.recoverWithBackupCode(tempSession, cleanCode)
                if (!recovery.recovered) {
                    val msg = "Backup code could not be verified."
                    _uiState.update { it.copy(isBusy = false, authErrorMessage = msg) }
                    showToast(msg, isError = true)
                    return@launch
                }
                // Refresh Auth session from server; never forge an aal2 token locally
                val refreshed = runCatching {
                    supabase.refreshSession(tempSession.refreshToken)
                }.getOrDefault(tempSession)
                val notice = if (recovery.authenticatorRemoved) {
                    "Your authenticator app was removed during recovery. Set up a new authenticator in Security settings to keep your account protected."
                } else null
                _uiState.update {
                    it.copy(
                        pendingMfaSession = null,
                        pendingMfaFactorId = null,
                        authErrorMessage = null,
                        recoveryNoticeMessage = notice
                    )
                }
                completeSignIn(refreshed)
                loadSellerSecurity(silent = true)
            } catch (e: DashboardApiException) {
                val msg = e.message ?: "Invalid or already used backup code."
                _uiState.update { it.copy(isBusy = false, authErrorMessage = msg) }
                showToast(msg, isError = true)
            } catch (e: Exception) {
                val msg = e.message ?: "Backup code recovery failed."
                _uiState.update { it.copy(isBusy = false, authErrorMessage = msg) }
                showToast(msg, isError = true)
            }
        }
    }

    fun dismissRecoveryNotice() {
        _uiState.update { it.copy(recoveryNoticeMessage = null) }
    }

    fun cancelLoginMfa() {
        _uiState.update {
            it.copy(
                pendingMfaSession = null,
                pendingMfaFactorId = null,
                authErrorMessage = null
            )
        }
    }

    fun sendEmailLoginOtp(email: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                supabase.sendEmailLoginOtp(email)
                _uiState.update { it.copy(loginOtpPendingEmail = email.trim(), isBusy = false) }
                showToast("6-digit sign-in code sent to ${email.trim()}")
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Could not send login code", isError = true)
            }
        }
    }

    fun verifyEmailLoginOtp(email: String, code: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val result = supabase.verifyEmailLoginOtp(email, code)
                _uiState.update { it.copy(loginOtpPendingEmail = null) }
                if (result.requiresMfa && result.verifiedTotpFactorId != null) {
                    _uiState.update {
                        it.copy(
                            pendingMfaSession = result.session,
                            pendingMfaFactorId = result.verifiedTotpFactorId,
                            isBusy = false
                        )
                    }
                } else {
                    completeSignIn(result.session)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Invalid or expired code", isError = true)
            }
        }
    }

    fun clearLoginOtpPending() {
        _uiState.update { it.copy(loginOtpPendingEmail = null) }
    }

    fun openForgotPassword(prefillEmail: String = "") {
        pendingRecoverySession = null
        _uiState.update {
            it.copy(
                recoveryStep = RecoveryStep.EMAIL,
                recoveryEmail = prefillEmail.trim(),
                recoveryAccessToken = null,
                recoveryErrorMessage = null,
                recoveryOtpErrorNonce = 0
            )
        }
    }

    fun sendPasswordResetOtp(email: String) {
        val cleanEmail = email.trim().lowercase(Locale.US)
        pendingRecoverySession = null
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, recoveryErrorMessage = null) }
            when (val res = dashboardApi.sendSellerAuthCode(action = "recovery", email = cleanEmail)) {
                is SellerAuthCodeResult.Success -> {
                    _uiState.update {
                        it.copy(
                            recoveryStep = RecoveryStep.OTP,
                            recoveryEmail = cleanEmail,
                            recoveryAccessToken = null,
                            recoveryErrorMessage = null,
                            recoveryOtpErrorNonce = 0,
                            isBusy = false
                        )
                    }
                    showToast("Password reset code sent to $cleanEmail")
                }
                is SellerAuthCodeResult.ApiError -> {
                    _uiState.update {
                        it.copy(
                            recoveryErrorMessage = res.message,
                            isBusy = false
                        )
                    }
                }
                is SellerAuthCodeResult.NetworkError -> {
                    _uiState.update {
                        it.copy(
                            recoveryErrorMessage = "Something went wrong. Please try again.",
                            isBusy = false
                        )
                    }
                }
            }
        }
    }

    fun resendPasswordResetOtp() {
        val targetEmail = _uiState.value.recoveryEmail.trim().lowercase(Locale.US)
        if (targetEmail.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, recoveryErrorMessage = null) }
            when (val res = dashboardApi.sendSellerAuthCode(action = "recovery", email = targetEmail)) {
                is SellerAuthCodeResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            recoveryErrorMessage = null
                        )
                    }
                    showToast("Password reset code sent to $targetEmail")
                }
                is SellerAuthCodeResult.ApiError -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            recoveryErrorMessage = res.message
                        )
                    }
                }
                is SellerAuthCodeResult.NetworkError -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            recoveryErrorMessage = "Something went wrong. Please try again."
                        )
                    }
                }
            }
        }
    }

    fun verifyRecoveryOtpCode(code: String) {
        val targetEmail = _uiState.value.recoveryEmail.trim().lowercase(Locale.US)
        val cleanCode = code.filter { it.isDigit() }
        if (targetEmail.isBlank() || cleanCode.length != 6) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, recoveryErrorMessage = null) }
            try {
                val verifiedSession = supabase.verifyRecoveryOtp(targetEmail, cleanCode)
                pendingRecoverySession = verifiedSession
                _uiState.update {
                    it.copy(
                        recoveryAccessToken = verifiedSession.accessToken,
                        recoveryStep = RecoveryStep.NEW_PASSWORD,
                        recoveryErrorMessage = null,
                        isBusy = false
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        recoveryErrorMessage = "Invalid or expired code",
                        recoveryOtpErrorNonce = it.recoveryOtpErrorNonce + 1,
                        isBusy = false
                    )
                }
            }
        }
    }

    fun saveRecoveredPassword(newPassword: String) {
        val token = _uiState.value.recoveryAccessToken
        if (token.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    recoveryStep = RecoveryStep.OTP,
                    recoveryErrorMessage = "Invalid or expired code",
                    recoveryOtpErrorNonce = it.recoveryOtpErrorNonce + 1
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, recoveryErrorMessage = null) }
            try {
                supabase.updatePasswordWithRecoveryToken(token, newPassword)
                pendingRecoverySession?.let { recoverySession ->
                    runCatching { supabase.signOutLocal(recoverySession) }
                }
                pendingRecoverySession = null
                _uiState.update {
                    it.copy(
                        recoveryAccessToken = null,
                        recoveryStep = RecoveryStep.SUCCESS,
                        recoveryErrorMessage = null,
                        recoveryOtpErrorNonce = 0,
                        isBusy = false
                    )
                }
            } catch (e: Exception) {
                val msg = (e as? SupabaseException)?.message?.takeIf { it.isNotBlank() }
                    ?: "Something went wrong. Please try again."
                _uiState.update {
                    it.copy(
                        recoveryErrorMessage = msg,
                        isBusy = false
                    )
                }
            }
        }
    }

    fun changeRecoveryEmail() {
        pendingRecoverySession = null
        _uiState.update {
            it.copy(
                recoveryStep = RecoveryStep.EMAIL,
                recoveryAccessToken = null,
                recoveryErrorMessage = null,
                recoveryOtpErrorNonce = 0
            )
        }
    }

    fun clearRecoveryPending() {
        pendingRecoverySession = null
        _uiState.update {
            it.copy(
                recoveryStep = RecoveryStep.NONE,
                recoveryEmail = "",
                recoveryAccessToken = null,
                recoveryErrorMessage = null,
                recoveryOtpErrorNonce = 0
            )
        }
    }

    private suspend fun completeSignIn(session: UserSession) {
        sessionStore.setGuestModeActive(false)
        _uiState.update { it.copy(isGuestMode = false) }
        sessionStore.saveSession(session)
        val ok = verifySellerRoleOrSignOut(session)
        if (ok) {
            loadSellerWorkspace(session)
        }
    }

    private suspend fun teardownPushOnSignOut(accessToken: String, deviceId: String) {
        withContext(Dispatchers.IO) {
            runCatching { dashboardApi.unregisterSellerPushToken(accessToken, deviceId) }
            if (ensureFirebaseInitialized(getApplication())) {
                runCatching {
                    Tasks.await(
                        FirebaseMessaging.getInstance().unsubscribeFromTopic(NotificationHelper.TOPIC_SELLER_CENTER),
                        5L,
                        TimeUnit.SECONDS
                    )
                }
                runCatching {
                    Tasks.await(FirebaseMessaging.getInstance().deleteToken(), 5L, TimeUnit.SECONDS)
                }
            }
        }
    }

    fun signOut() {
        pendingSignupPassword = null
        pendingLoginEmailVerifyPassword = null
        pendingRecoverySession = null
        cnicOcrJob?.cancel()
        heartbeatJob?.cancel()
        realtimeSessions.disconnect()
        viewModelScope.launch {
            val currentSession = _uiState.value.session
            if (currentSession != null) {
                val deviceId = sessionStore.getOrCreateDeviceId()
                val desc = currentDeviceDescriptor()
                teardownPushOnSignOut(currentSession.accessToken, deviceId)
                runCatching {
                    dashboardApi.registerSellerDevice(
                        session = currentSession,
                        deviceId = deviceId,
                        online = false,
                        deviceType = desc.deviceType,
                        os = desc.os,
                        browser = "ZULVAZA Seller Center App"
                    )
                }
                supabase.signOutLocal(currentSession)
            }
            performLocalLogoutStateReset("Logged out safely", isError = false)
        }
    }

    private fun handleRemoteDeviceRevoked() {
        val currentSession = _uiState.value.session ?: return
        viewModelScope.launch {
            handleRemoteDeviceRevokedLocked(currentSession)
        }
    }

    private suspend fun handleRemoteDeviceRevokedLocked(session: UserSession) {
        if (!sessionRevokeMutex.tryLock()) return
        try {
            if (_uiState.value.session == null && _uiState.value.rootDestination == RootDestination.LOGIN) {
                return
            }
            cnicOcrJob?.cancel()
            heartbeatJob?.cancel()
            realtimeSessions.disconnect()
            val deviceId = sessionStore.getOrCreateDeviceId()
            teardownPushOnSignOut(session.accessToken, deviceId)
            runCatching { supabase.signOutLocal(session) }
            performLocalLogoutStateReset("This device was logged out", isError = true)
        } finally {
            sessionRevokeMutex.unlock()
        }
    }

    private suspend fun performLocalLogoutStateReset(toastMessage: String, isError: Boolean) {
        withContext(Dispatchers.IO) {
            BiometricCryptoVault.secureDeleteAll(getApplication())
        }
        pendingSignupPassword = null
        pendingLoginEmailVerifyPassword = null
        pendingRecoverySession = null
        pendingNotificationPath = null
        lastSyncedPushKey = null
        sessionStore.clearSession()
        val pinExists = sessionStore.hasAppPin()
        val pinEnabled = sessionStore.isAppPinEnabled()
        val bioEnabled = sessionStore.isAppBiometricEnabled()
        val bioAvail = BiometricAuthHelper.checkAvailability(getApplication())
        _uiState.update {
            SellerUiState(
                rootDestination = RootDestination.LOGIN,
                isOnline = it.isOnline,
                themeMode = it.themeMode,
                themePreset = it.themePreset,
                permissionsPromptCompleted = it.permissionsPromptCompleted,
                hasAppPin = pinExists,
                isAppPinEnabled = pinEnabled,
                isAppBiometricEnabled = bioEnabled,
                biometricAvailability = bioAvail,
                isAppLocked = false
            )
        }
        showToast(toastMessage, isError = isError)
    }

    private fun startForegroundSessionSync(session: UserSession, deviceId: String) {
        if (!isAppInForeground) return
        realtimeSessions.connect(session.userId, session.accessToken, deviceId)
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch {
            var tickCount = 0
            while (isAppInForeground && _uiState.value.session != null) {
                kotlinx.coroutines.delay(20_000L)
                if (!isAppInForeground || _uiState.value.session == null) break
                tickCount++
                runCatching {
                    withValidSession { valid ->
                        val dId = sessionStore.getOrCreateDeviceId()
                        val desc = currentDeviceDescriptor()
                        val (updatedValid, res) = dashboardApi.registerSellerDevice(
                            session = valid,
                            deviceId = dId,
                            online = true,
                            deviceType = desc.deviceType,
                            os = desc.os,
                            browser = "ZULVAZA Seller Center App",
                            refreshSession = ::refreshSessionForApi
                        )
                        if (res.revoked) {
                            handleRemoteDeviceRevokedLocked(updatedValid)
                            return@withValidSession
                        }
                        val devices = supabase.fetchSellerSessions(updatedValid, dId)
                        _uiState.update { it.copy(activeDevices = devices, isOnline = true) }
                    }
                }.onFailure { err ->
                    if (err is DashboardApiException && err.requiresRelogin) {
                        performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                    }
                }
                if (isAppInForeground && _uiState.value.session != null) {
                    refreshServerNotifications(silent = true)
                }
            }
        }
    }

    fun onAppForegrounded() {
        isAppInForeground = true
        runCatching { NotificationHelper.ensureChannel(getApplication()) }
        runCatching { apkUpdateManager.refreshInstallPermissionState() }
        refreshBiometricAvailability()
        val activeSession = _uiState.value.session ?: return
        viewModelScope.launch {
            runCatching {
                val deviceId = sessionStore.getOrCreateDeviceId()
                startForegroundSessionSync(activeSession, deviceId)
                syncFcmRegistration(activeSession, deviceId)
                withValidSession { valid ->
                    val desc = currentDeviceDescriptor()
                    val (updatedValid, res) = dashboardApi.registerSellerDevice(
                        session = valid,
                        deviceId = deviceId,
                        online = true,
                        deviceType = desc.deviceType,
                        os = desc.os,
                        browser = "ZULVAZA Seller Center App",
                        refreshSession = ::refreshSessionForApi
                    )
                    if (res.revoked) {
                        handleRemoteDeviceRevokedLocked(updatedValid)
                        return@withValidSession
                    }
                    val devices = supabase.fetchSellerSessions(updatedValid, deviceId)
                    _uiState.update { it.copy(activeDevices = devices, isOnline = true) }
                }
            }.onFailure { err ->
                if (err is DashboardApiException && err.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                }
            }
        }
        refreshNotificationsAndStatusOnResume()
        viewModelScope.launch {
            runCatching { apkUpdateManager.refreshMetadata(_uiState.value.session?.accessToken) }
        }
    }

    fun onAppBackgrounded() {
        isAppInForeground = false
        heartbeatJob?.cancel()
        heartbeatJob = null
        val activeSession = _uiState.value.session ?: return
        runCatching { ApkUpdateCheckWorker.enqueueImmediateSync(getApplication()) }
        backgroundSyncScope.launch {
            runCatching {
                val deviceId = sessionStore.getOrCreateDeviceId()
                val desc = currentDeviceDescriptor()
                dashboardApi.registerSellerDevice(
                    session = activeSession,
                    deviceId = deviceId,
                    online = false,
                    deviceType = desc.deviceType,
                    os = desc.os,
                    browser = "ZULVAZA Seller Center App"
                )
            }
        }
    }

    // ==================== 5-DIGIT APP LOCK PIN & BIOMETRICS ====================

    fun refreshBiometricAvailability() {
        val bioAvail = BiometricAuthHelper.checkAvailability(getApplication())
        _uiState.update { it.copy(biometricAvailability = bioAvail) }
    }

    suspend fun verifyCurrentAppPin(pin: String): Boolean {
        return sessionStore.verifyAppPin(pin)
    }

    fun unlockAppWithPin(pin: String, onWrongPin: () -> Unit) {
        viewModelScope.launch {
            val ok = sessionStore.verifyAppPin(pin)
            if (ok) {
                _uiState.update { it.copy(isAppLocked = false) }
            } else {
                onWrongPin()
            }
        }
    }

    fun unlockAppWithBiometric() {
        _uiState.update { it.copy(isAppLocked = false) }
    }

    fun setupAppPin(
        pin: String,
        enableBiometric: Boolean = true,
        onDone: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            runCatching {
                val bioAvail = BiometricAuthHelper.checkAvailability(getApplication())
                val resolvedBio = enableBiometric && bioAvail == BiometricAvailability.READY
                sessionStore.setAppPin(pin, enabled = true, biometricEnabled = resolvedBio)
                _uiState.value.session?.userId?.let { sessionStore.markPinSetupOffered(it) }
                _uiState.update {
                    it.copy(
                        hasAppPin = true,
                        isAppPinEnabled = true,
                        isAppBiometricEnabled = resolvedBio,
                        biometricAvailability = bioAvail,
                        isAppLocked = false,
                        showPinSetupPrompt = false
                    )
                }
                showToast(
                    if (resolvedBio) "5-digit PIN & Fingerprint Unlock enabled"
                    else "5-digit App Lock PIN enabled"
                )
                onDone?.invoke()
            }.onFailure { e ->
                showToast(e.message ?: "Unable to save PIN", isError = true)
            }
        }
    }

    fun setAppBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val bioAvail = BiometricAuthHelper.checkAvailability(getApplication())
            if (enabled && bioAvail != BiometricAvailability.READY) {
                _uiState.update { it.copy(biometricAvailability = bioAvail, isAppBiometricEnabled = false) }
                showToast(
                    if (bioAvail == BiometricAvailability.NOT_ENROLLED) {
                        "Enroll a fingerprint or face lock in phone settings first"
                    } else {
                        "Biometric hardware is unavailable on this device"
                    },
                    isError = true
                )
                return@launch
            }
            if (!_uiState.value.hasAppPin) {
                showToast("Set a 5-digit PIN first", isError = true)
                return@launch
            }
            sessionStore.setAppBiometricEnabled(enabled)
            _uiState.update {
                it.copy(
                    biometricAvailability = bioAvail,
                    isAppBiometricEnabled = enabled
                )
            }
            showToast(if (enabled) "Fingerprint / Biometric unlock enabled" else "Fingerprint / Biometric unlock disabled")
        }
    }

    fun dismissPinSetupPrompt() {
        viewModelScope.launch {
            _uiState.value.session?.userId?.let { sessionStore.markPinSetupOffered(it) }
            _uiState.update { it.copy(showPinSetupPrompt = false) }
        }
    }

    fun toggleAppPinWithCurrentPin(
        currentPin: String,
        targetEnabled: Boolean,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val valid = sessionStore.verifyAppPin(currentPin)
            if (!valid) {
                onResult(false)
                return@launch
            }
            val wasEnabled = _uiState.value.isAppPinEnabled
            sessionStore.setAppPinEnabled(targetEnabled)
            _uiState.update { it.copy(isAppPinEnabled = targetEnabled) }
            if (wasEnabled != targetEnabled) {
                showToast(if (targetEnabled) "App Lock PIN enabled" else "App Lock PIN disabled")
            }
            onResult(true)
        }
    }

    fun deleteAppPinWithCurrentPin(
        currentPin: String,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val valid = sessionStore.verifyAppPin(currentPin)
            if (!valid) {
                onResult(false)
                return@launch
            }
            sessionStore.deleteAppPin()
            _uiState.update {
                it.copy(
                    hasAppPin = false,
                    isAppPinEnabled = false,
                    isAppBiometricEnabled = false,
                    isAppLocked = false
                )
            }
            showToast("App Lock PIN deleted")
            onResult(true)
        }
    }

    fun refreshNotificationsAndStatusOnResume() {
        if (_uiState.value.session == null) return
        viewModelScope.launch {
            if (!refreshResumeMutex.tryLock()) return@launch
            try {
                runCatching {
                    withValidSession { session ->
                        val verification = supabase.fetchVerification(session)
                        val events = runCatching { supabase.fetchVerificationEvents(session) }.getOrDefault(_uiState.value.verificationEvents)
                        _uiState.update {
                            it.copy(
                                verification = verification,
                                verificationEvents = events
                            )
                        }
                    }
                }
                refreshServerNotifications(silent = true)
            } finally {
                refreshResumeMutex.unlock()
            }
        }
    }

    fun refreshServerNotifications(silent: Boolean = false) {
        if (_uiState.value.session == null) return
        viewModelScope.launch {
            if (!silent || _uiState.value.notifications.isEmpty()) {
                _uiState.update { it.copy(isNotificationsLoading = true, notificationsError = null) }
            }
            try {
                withValidSession { valid ->
                    val (updatedSession, items) = dashboardApi.fetchSellerNotifications(
                        session = valid,
                        refreshSession = ::refreshSessionForApi
                    )
                    if (updatedSession != valid) {
                        sessionStore.saveSession(updatedSession)
                    }
                    val previousUnreadCount = _uiState.value.notifications.count { !it.isRead }
                    val newUnreadCount = items.count { !it.isRead }
                    _uiState.update {
                        it.copy(
                            session = updatedSession,
                            notifications = items,
                            isNotificationsLoading = false,
                            notificationsError = null
                        )
                    }
                    if (newUnreadCount > previousUnreadCount) {
                        backgroundSyncScope.launch {
                            runCatching {
                                val latestProducts = runCatching { supabase.fetchProducts(updatedSession) }.getOrNull()
                                val latestVerification = runCatching { supabase.fetchVerification(updatedSession) }.getOrNull()
                                _uiState.update { state ->
                                    state.copy(
                                        products = latestProducts ?: state.products,
                                        verification = latestVerification ?: state.verification
                                    )
                                }
                            }
                        }
                    }
                    backgroundSyncScope.launch {
                        NotificationHelper.dispatchUnreadServerNotifications(
                            context = getApplication(),
                            sessionStore = sessionStore,
                            userId = updatedSession.userId,
                            items = items,
                            fetchImages = true
                        )
                    }
                }
            } catch (e: DashboardApiException) {
                if (e.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                } else {
                    _uiState.update {
                        it.copy(
                            isNotificationsLoading = false,
                            notificationsError = e.message ?: "Unable to load notifications"
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isNotificationsLoading = false,
                        notificationsError = e.message ?: "Unable to load notifications"
                    )
                }
            }
        }
    }

    fun markServerNotificationRead(id: String) {
        if (id.isBlank()) return
        markNotificationsRead(listOf(id))
    }

    fun markNotificationsRead(ids: List<String>, onComplete: ((Boolean) -> Unit)? = null) {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) {
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isNotificationActionBusy = true, notificationsError = null) }
            try {
                withValidSession { valid ->
                    val (updatedSession, _) = dashboardApi.markNotificationsRead(
                        session = valid,
                        ids = cleanIds,
                        refreshSession = ::refreshSessionForApi
                    )
                    if (updatedSession != valid) {
                        sessionStore.saveSession(updatedSession)
                        _uiState.update { it.copy(session = updatedSession) }
                    }
                }
                _uiState.update { it.copy(isNotificationActionBusy = false) }
                refreshServerNotifications(silent = true)
                onComplete?.invoke(true)
            } catch (e: DashboardApiException) {
                if (e.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                } else {
                    _uiState.update { it.copy(isNotificationActionBusy = false) }
                    showToast(e.message ?: "Could not mark notifications as read", isError = true)
                }
                onComplete?.invoke(false)
            } catch (e: Exception) {
                _uiState.update { it.copy(isNotificationActionBusy = false) }
                showToast(e.message ?: "Could not mark notifications as read", isError = true)
                onComplete?.invoke(false)
            }
        }
    }

    fun markAllNotificationsRead(onComplete: ((Boolean) -> Unit)? = null) {
        if (_uiState.value.notifications.isEmpty()) {
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isNotificationActionBusy = true, notificationsError = null) }
            try {
                withValidSession { valid ->
                    val (updatedSession, _) = dashboardApi.markAllNotificationsRead(
                        session = valid,
                        refreshSession = ::refreshSessionForApi
                    )
                    if (updatedSession != valid) {
                        sessionStore.saveSession(updatedSession)
                        _uiState.update { it.copy(session = updatedSession) }
                    }
                }
                _uiState.update { it.copy(isNotificationActionBusy = false) }
                refreshServerNotifications(silent = true)
                showToast("All notifications marked as read")
                onComplete?.invoke(true)
            } catch (e: DashboardApiException) {
                if (e.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                } else {
                    _uiState.update { it.copy(isNotificationActionBusy = false) }
                    showToast(e.message ?: "Could not mark all notifications as read", isError = true)
                }
                onComplete?.invoke(false)
            } catch (e: Exception) {
                _uiState.update { it.copy(isNotificationActionBusy = false) }
                showToast(e.message ?: "Could not mark all notifications as read", isError = true)
                onComplete?.invoke(false)
            }
        }
    }

    fun deleteNotifications(ids: List<String>, onComplete: ((Boolean) -> Unit)? = null) {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) {
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isNotificationActionBusy = true, notificationsError = null) }
            try {
                withValidSession { valid ->
                    val (updatedSession, _) = dashboardApi.deleteNotifications(
                        session = valid,
                        ids = cleanIds,
                        refreshSession = ::refreshSessionForApi
                    )
                    if (updatedSession != valid) {
                        sessionStore.saveSession(updatedSession)
                        _uiState.update { it.copy(session = updatedSession) }
                    }
                }
                _uiState.update { it.copy(isNotificationActionBusy = false) }
                refreshServerNotifications(silent = true)
                showToast(if (cleanIds.size == 1) "Notification deleted" else "${cleanIds.size} notifications deleted")
                onComplete?.invoke(true)
            } catch (e: DashboardApiException) {
                if (e.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                } else {
                    _uiState.update { it.copy(isNotificationActionBusy = false) }
                    showToast(e.message ?: "Could not delete notifications", isError = true)
                }
                onComplete?.invoke(false)
            } catch (e: Exception) {
                _uiState.update { it.copy(isNotificationActionBusy = false) }
                showToast(e.message ?: "Could not delete notifications", isError = true)
                onComplete?.invoke(false)
            }
        }
    }

    fun clearAllNotifications(onComplete: ((Boolean) -> Unit)? = null) {
        if (_uiState.value.notifications.isEmpty()) {
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isNotificationActionBusy = true, notificationsError = null) }
            try {
                withValidSession { valid ->
                    val (updatedSession, _) = dashboardApi.deleteAllNotifications(
                        session = valid,
                        refreshSession = ::refreshSessionForApi
                    )
                    if (updatedSession != valid) {
                        sessionStore.saveSession(updatedSession)
                        _uiState.update { it.copy(session = updatedSession) }
                    }
                }
                _uiState.update { it.copy(isNotificationActionBusy = false) }
                refreshServerNotifications(silent = true)
                showToast("All notifications cleared")
                onComplete?.invoke(true)
            } catch (e: DashboardApiException) {
                if (e.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                } else {
                    _uiState.update { it.copy(isNotificationActionBusy = false) }
                    showToast(e.message ?: "Could not clear notifications", isError = true)
                }
                onComplete?.invoke(false)
            } catch (e: Exception) {
                _uiState.update { it.copy(isNotificationActionBusy = false) }
                showToast(e.message ?: "Could not clear notifications", isError = true)
                onComplete?.invoke(false)
            }
        }
    }

    // ==================== SECURITY (PASSWORD, TOTP, BACKUP CODES & ACTIVITY) ====================

    fun loadSellerSecurity(silent: Boolean = false) {
        if (_uiState.value.session == null) return
        viewModelScope.launch {
            if (!silent || _uiState.value.securityState == null) {
                _uiState.update { it.copy(isSecurityLoading = true, securityError = null) }
            }
            try {
                withValidSession { valid ->
                    val (updatedSession, secState) = dashboardApi.fetchSellerSecurity(
                        session = valid,
                        refreshSession = ::refreshSessionForApi
                    )
                    if (updatedSession != valid) {
                        sessionStore.saveSession(updatedSession)
                    }
                    _uiState.update {
                        it.copy(
                            session = updatedSession,
                            securityState = secState,
                            isSecurityLoading = false,
                            securityError = null
                        )
                    }
                }
            } catch (e: DashboardApiException) {
                if (e.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                } else {
                    _uiState.update {
                        it.copy(
                            isSecurityLoading = false,
                            securityError = e.message ?: "Unable to load security details"
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSecurityLoading = false,
                        securityError = e.message ?: "Unable to load security details"
                    )
                }
            }
        }
    }

    fun generateBackupCodes(onGenerated: (() -> Unit)? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, securityError = null) }
            try {
                val codes = withValidSession { valid ->
                    val (updatedSession, list) = dashboardApi.generateBackupCodes(
                        session = valid,
                        refreshSession = ::refreshSessionForApi
                    )
                    if (updatedSession != valid) {
                        sessionStore.saveSession(updatedSession)
                        _uiState.update { it.copy(session = updatedSession) }
                    }
                    list
                }
                _uiState.update {
                    it.copy(
                        oneTimeBackupCodes = codes,
                        isBusy = false
                    )
                }
                loadSellerSecurity(silent = true)
                onGenerated?.invoke()
            } catch (e: DashboardApiException) {
                if (e.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                } else {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Could not generate backup codes", isError = true)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Could not generate backup codes", isError = true)
            }
        }
    }

    fun clearOneTimeBackupCodes() {
        _uiState.update { it.copy(oneTimeBackupCodes = null) }
    }

    fun requestPasswordChangeOtp(
        currentPassword: String,
        onOtpSent: (PasswordChangeOtpMode, String) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                require(currentPassword.isNotEmpty()) { "Enter your current password" }
                val activeSession = withValidSession { it }
                val email = activeSession.email.trim()
                require(email.isNotBlank()) { "Account email unavailable" }

                // Verify current password via /api/public/seller-login so wrong-attempt lock rules apply consistently
                val verifiedSession = when (val loginRes = dashboardApi.sellerPasswordLogin(email, currentPassword)) {
                    is SellerLoginApiResult.Success -> loginRes.session
                    is SellerLoginApiResult.WrongPassword -> throw IllegalStateException("Current password is incorrect")
                    is SellerLoginApiResult.Locked -> throw IllegalStateException(loginRes.message)
                    is SellerLoginApiResult.ServerUnavailable -> throw IllegalStateException(loginRes.message)
                    is SellerLoginApiResult.EmailUnverified -> throw IllegalStateException(loginRes.message)
                    is SellerLoginApiResult.Error -> throw IllegalStateException(loginRes.message)
                }

                val currentAal = supabase.decodeJwtAal(activeSession.accessToken)
                val sessionForOtp = if (currentAal == "aal2") {
                    activeSession
                } else {
                    sessionStore.saveSession(verifiedSession)
                    _uiState.update { it.copy(session = verifiedSession) }
                    verifiedSession
                }

                val otpMode = supabase.sendReauthenticateNonce(sessionForOtp)
                _uiState.update { it.copy(isBusy = false) }
                showToast("6-digit verification code sent to $email")
                onOtpSent(otpMode, email)
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Failed to verify current password", isError = true)
            }
        }
    }

    fun confirmPasswordChangeWithOtp(
        newPassword: String,
        otpCode: String,
        mode: PasswordChangeOtpMode,
        email: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val cleanOtp = otpCode.filter { it.isDigit() }
                require(cleanOtp.length == 6) { "Enter the 6-digit verification code" }
                require(newPassword.length >= 8) { "New password must be at least 8 characters" }

                when (mode) {
                    PasswordChangeOtpMode.REAUTHENTICATE_NONCE -> {
                        withValidSession { session ->
                            supabase.updatePassword(session, newPassword, reauthNonce = cleanOtp)
                        }
                    }
                    PasswordChangeOtpMode.EMAIL_OTP -> {
                        val verified = supabase.verifyEmailLoginOtp(email, cleanOtp)
                        val activeAal = _uiState.value.session?.let { supabase.decodeJwtAal(it.accessToken) }
                        if (!verified.requiresMfa) {
                            supabase.updatePassword(verified.session, newPassword)
                            sessionStore.saveSession(verified.session)
                            _uiState.update { it.copy(session = verified.session) }
                        } else if (activeAal == "aal2") {
                            withValidSession { session ->
                                supabase.updatePassword(session, newPassword)
                            }
                        } else {
                            throw IllegalStateException("Please complete 2FA verification to update password")
                        }
                    }
                }

                // Best-effort audit activity record; never mark password change as failed if this fails
                runCatching {
                    withValidSession { session ->
                        dashboardApi.recordPasswordChangedActivity(
                            session = session,
                            refreshSession = ::refreshSessionForApi
                        )
                    }
                }

                _uiState.update { it.copy(isBusy = false) }
                showToast("Password updated successfully")
                loadSellerSecurity(silent = true)
                onSuccess()
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Failed to verify OTP or update password", isError = true)
            }
        }
    }

    fun startTotpEnrollment() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val enrollment = withValidSession { session -> supabase.mfaEnrollTotp(session) }
                _uiState.update { it.copy(mfaEnrollment = enrollment, isBusy = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Could not start authenticator setup", isError = true)
            }
        }
    }

    fun confirmTotpEnrollment(code: String) {
        val enroll = _uiState.value.mfaEnrollment ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val elevatedSession = withValidSession { session ->
                    supabase.mfaChallengeAndVerify(session, enroll.factorId, code)
                }
                sessionStore.saveSession(elevatedSession)
                val (syncedSession, _) = dashboardApi.sellerAuthenticatorAction(
                    session = elevatedSession,
                    action = "enable",
                    refreshSession = ::refreshSessionForApi
                )
                sessionStore.saveSession(syncedSession)
                val factors = supabase.getMfaFactors(syncedSession)
                _uiState.update {
                    it.copy(
                        session = syncedSession,
                        mfaFactors = factors,
                        mfaEnrollment = null,
                        recoveryNoticeMessage = null,
                        isBusy = false
                    )
                }
                loadSellerSecurity(silent = true)
                showToast("Authenticator enabled")
            } catch (e: DashboardApiException) {
                if (e.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                } else {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Could not enable authenticator on server", isError = true)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Invalid 6-digit code", isError = true)
            }
        }
    }

    fun cancelTotpEnrollment() {
        val enroll = _uiState.value.mfaEnrollment
        _uiState.update { it.copy(mfaEnrollment = null) }
        if (enroll != null) {
            viewModelScope.launch {
                runCatching {
                    withValidSession { session -> supabase.mfaUnenroll(session, enroll.factorId) }
                }
            }
        }
    }

    fun disableTotpWithCode(
        factorId: String,
        currentCode: String,
        action: String = "remove",
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val cleanCode = currentCode.filter { it.isDigit() }
                require(cleanCode.length == 6) { "Enter a valid 6-digit authenticator code" }
                val finalSession = withValidSession { session ->
                    // Verify fresh 6-digit TOTP code before calling server authenticator action
                    val verifiedSession = supabase.mfaChallengeAndVerify(session, factorId, cleanCode)
                    val (syncedSession, _) = dashboardApi.sellerAuthenticatorAction(
                        session = verifiedSession,
                        action = action,
                        code = cleanCode,
                        refreshSession = ::refreshSessionForApi
                    )
                    runCatching { supabase.mfaUnenroll(syncedSession, factorId) }
                    runCatching { supabase.refreshSession(syncedSession.refreshToken) }.getOrDefault(syncedSession)
                }
                sessionStore.saveSession(finalSession)
                val factors = runCatching { supabase.getMfaFactors(finalSession) }.getOrDefault(emptyList())
                _uiState.update {
                    it.copy(session = finalSession, mfaFactors = factors, isBusy = false)
                }
                loadSellerSecurity(silent = true)
                showToast(if (action == "disable") "Authenticator disabled" else "Authenticator removed")
                onDone()
            } catch (e: DashboardApiException) {
                if (e.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                } else {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Could not update authenticator setting", isError = true)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Invalid 6-digit authenticator code", isError = true)
            }
        }
    }

    private fun refreshActiveDevicesSilent() {
        if (_uiState.value.session == null) return
        viewModelScope.launch {
            runCatching {
                withValidSession { session ->
                    val deviceId = sessionStore.getOrCreateDeviceId()
                    val devices = supabase.fetchSellerSessions(session, deviceId)
                    _uiState.update { it.copy(activeDevices = devices) }
                }
            }
        }
    }

    fun refreshActiveDevices() {
        if (_uiState.value.session == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDevicesRefreshing = true) }
            try {
                withValidSession { session ->
                    val deviceId = sessionStore.getOrCreateDeviceId()
                    val desc = currentDeviceDescriptor()
                    val outcome = runCatching {
                        dashboardApi.registerSellerDevice(
                            session = session,
                            deviceId = deviceId,
                            online = isAppInForeground,
                            deviceType = desc.deviceType,
                            os = desc.os,
                            browser = "ZULVAZA Seller Center App",
                            refreshSession = ::refreshSessionForApi
                        )
                    }.getOrNull()
                    if (outcome?.second?.revoked == true) {
                        handleRemoteDeviceRevokedLocked(outcome.first)
                        return@withValidSession
                    }
                    val activeSess = outcome?.first ?: session
                    val devices = supabase.fetchSellerSessions(activeSess, deviceId)
                    _uiState.update { it.copy(activeDevices = devices, isDevicesRefreshing = false) }
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isDevicesRefreshing = false) }
            }
        }
    }

    fun logoutOtherDevices(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val localDeviceId = sessionStore.getOrCreateDeviceId()
                val (activeSession, removedCount) = withValidSession { valid ->
                    dashboardApi.logoutOtherDevices(
                        session = valid,
                        refreshSession = ::refreshSessionForApi
                    )
                }
                if (activeSession != _uiState.value.session) {
                    sessionStore.saveSession(activeSession)
                }
                val remaining = runCatching {
                    supabase.fetchSellerSessions(activeSession, localDeviceId)
                }.getOrDefault(_uiState.value.activeDevices.filter { it.isCurrentDevice || it.deviceId == localDeviceId })
                _uiState.update {
                    it.copy(
                        session = activeSession,
                        activeDevices = remaining,
                        isBusy = false
                    )
                }
                showToast(
                    if (removedCount == 1) "Signed out 1 other device"
                    else "Signed out $removedCount other devices"
                )
                loadSellerSecurity(silent = true)
                onDone()
            } catch (e: DashboardApiException) {
                if (e.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                } else {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Could not sign out other devices", isError = true)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Could not sign out other devices", isError = true)
            }
        }
    }

    fun removeDeviceSession(rowId: String, targetDeviceId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val localDeviceId = sessionStore.getOrCreateDeviceId()
                val session = withValidSession { valid ->
                    val targetRowId = rowId.ifBlank { targetDeviceId }
                    supabase.removeDeviceSessionById(valid, targetRowId)
                    valid
                }
                if (targetDeviceId == localDeviceId) {
                    cnicOcrJob?.cancel()
                    heartbeatJob?.cancel()
                    realtimeSessions.disconnect()
                    teardownPushOnSignOut(session.accessToken, localDeviceId)
                    runCatching { supabase.signOutLocal(session) }
                    performLocalLogoutStateReset("Device removed and logged out", isError = false)
                } else {
                    val remaining = runCatching {
                        supabase.fetchSellerSessions(session, localDeviceId)
                    }.getOrDefault(_uiState.value.activeDevices.filterNot { it.rowId == rowId || it.deviceId == targetDeviceId })
                    _uiState.update { it.copy(activeDevices = remaining, isBusy = false) }
                    showToast("Device removed and logged out")
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Could not remove device", isError = true)
            }
        }
    }

    // ==================== VERIFICATION ====================

    fun saveBiometricToVault(slotKey: String, bytes: ByteArray) {
        if (bytes.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>().applicationContext
            BiometricCryptoVault.saveEncrypted(ctx, slotKey, bytes)
            val count = BiometricCryptoVault.storedSlotCount(ctx)
            _uiState.update { st ->
                st.copy(cnicOcrState = st.cnicOcrState.copy(encryptedVaultCount = count))
            }
        }
    }

    fun secureDeleteLocalBiometrics() {
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            withContext(Dispatchers.IO) {
                BiometricCryptoVault.secureDeleteAll(ctx)
            }
            _uiState.update { st ->
                val filteredLocalPreviews = st.localPreviewUrls.filterKeys { key ->
                    !key.startsWith("${SupabaseConfig.BUCKET_SELLER_KYC}:") &&
                        !key.startsWith("${SupabaseConfig.BUCKET_SELLER_FACES}:")
                }
                st.copy(
                    localPreviewUrls = filteredLocalPreviews,
                    cnicOcrState = st.cnicOcrState.copy(encryptedVaultCount = 0)
                )
            }
            showToast("Encrypted biometric files securely wiped from device")
        }
    }

    fun processUploadedCnicOcrInBackground(
        frontBytes: ByteArray?,
        backBytes: ByteArray?,
        frontHasFace: Boolean,
        frontPathFallback: String = "",
        backPathFallback: String = ""
    ) {
        cnicOcrJob?.cancel()
        val prevState = _uiState.value.cnicOcrState
        cnicOcrJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    cnicOcrState = CnicOcrBackgroundState(
                        status = CnicOcrStatus.PROCESSING,
                        frontText = if (frontBytes == null) prevState.frontText else "",
                        backText = if (backBytes == null) prevState.backText else "",
                        frontFaceDetected = frontHasFace || prevState.frontFaceDetected,
                        encryptedVaultCount = prevState.encryptedVaultCount
                    )
                )
            }
            val resolvedFrontBytes = frontBytes ?: if (prevState.frontText.isBlank() && frontPathFallback.isNotBlank()) {
                runCatching {
                    withValidSession { session ->
                        supabase.downloadAuthenticatedStorageBytes(
                            session = session,
                            bucket = SupabaseConfig.BUCKET_SELLER_KYC,
                            objectPath = frontPathFallback
                        )
                    }
                }.getOrNull()
            } else null

            val resolvedBackBytes = backBytes ?: if (prevState.backText.isBlank() && backPathFallback.isNotBlank()) {
                runCatching {
                    withValidSession { session ->
                        supabase.downloadAuthenticatedStorageBytes(
                            session = session,
                            bucket = SupabaseConfig.BUCKET_SELLER_KYC,
                            objectPath = backPathFallback
                        )
                    }
                }.getOrNull()
            } else null

            val resultState = runCnicOcrOnBytes(
                frontBytes = resolvedFrontBytes,
                backBytes = resolvedBackBytes,
                existingFrontText = if (frontBytes == null) prevState.frontText else "",
                existingBackText = if (backBytes == null) prevState.backText else "",
                frontFaceAlreadyDetected = frontHasFace || (frontBytes == null && prevState.frontFaceDetected)
            )
            _uiState.update { st ->
                val cur = st.cnicOcrState
                st.copy(
                    cnicOcrState = resultState.copy(
                        encryptedVaultCount = cur.encryptedVaultCount
                    )
                )
            }
        }
    }

    suspend fun verifyIdentityMatchWithBackendOcr(
        fullName: String,
        cnicDigits: String,
        issueDateIso: String,
        expiryDateIso: String,
        cnicFrontPath: String,
        cnicBackPath: String
    ): CnicMatchValidationResult {
        _uiState.update { st ->
            st.copy(cnicOcrState = st.cnicOcrState.copy(isVerifyingMatch = true))
        }
        return try {
            cnicOcrJob?.join()
            var ocrState = _uiState.value.cnicOcrState

            // If OCR hasn't run locally (e.g., resuming verification after restarting app),
            // fetch the uploaded CNIC front & back from backend storage and run OCR now.
            if ((ocrState.frontText.isBlank() && ocrState.backText.isBlank()) &&
                cnicFrontPath.isNotBlank() && cnicBackPath.isNotBlank()
            ) {
                val downloadedOcr = runCatching {
                    if (_uiState.value.isGuestMode) {
                        val frontBytes = guestStore.readOwnedMediaBytes(cnicFrontPath)
                        val backBytes = guestStore.readOwnedMediaBytes(cnicBackPath)
                        runCnicOcrOnBytes(
                            frontBytes = frontBytes,
                            backBytes = backBytes,
                            frontFaceAlreadyDetected = false
                        )
                    } else {
                        withValidSession { session ->
                            val frontBytes = supabase.downloadAuthenticatedStorageBytes(
                                session = session,
                                bucket = SupabaseConfig.BUCKET_SELLER_KYC,
                                objectPath = cnicFrontPath
                            )
                            val backBytes = supabase.downloadAuthenticatedStorageBytes(
                                session = session,
                                bucket = SupabaseConfig.BUCKET_SELLER_KYC,
                                objectPath = cnicBackPath
                            )
                            runCnicOcrOnBytes(
                                frontBytes = frontBytes,
                                backBytes = backBytes,
                                frontFaceAlreadyDetected = false
                            )
                        }
                    }
                }.getOrNull()
                if (downloadedOcr != null) {
                    ocrState = downloadedOcr
                }
            }

            val validation = CnicMatchValidator.validateAgainstEnteredDetails(
                fullName = fullName,
                cnicDigits = cnicDigits,
                issueDateIso = issueDateIso,
                expiryDateIso = expiryDateIso,
                frontText = ocrState.frontText,
                backText = ocrState.backText
            )
            _uiState.update { st ->
                val cur = st.cnicOcrState
                st.copy(
                    cnicOcrState = ocrState.copy(
                        isVerifyingMatch = false,
                        matchResult = validation,
                        encryptedVaultCount = cur.encryptedVaultCount
                    )
                )
            }
            validation
        } catch (_: Exception) {
            _uiState.update { st ->
                st.copy(cnicOcrState = st.cnicOcrState.copy(isVerifyingMatch = false))
            }
            CnicMatchValidationResult(isMatch = true)
        }
    }

    private suspend fun runCnicOcrOnBytes(
        frontBytes: ByteArray?,
        backBytes: ByteArray?,
        existingFrontText: String = "",
        existingBackText: String = "",
        frontFaceAlreadyDetected: Boolean
    ): CnicOcrBackgroundState = coroutineScope {
        val geminiDeferred = if (frontBytes != null || backBytes != null) {
            async(Dispatchers.IO) {
                try {
                    GeminiAiService.analyzeCnicWithGemini(frontBytes, backBytes)
                } catch (c: CancellationException) {
                    throw c
                } catch (e: Exception) {
                    Log.w("SellerViewModel", "Gemini CNIC OCR unavailable, falling back to on-device OCR", e)
                    GeminiCnicExtractionResult()
                }
            }
        } else null

        val localResult = withContext(Dispatchers.Default) {
            val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val faceDetector = FaceDetection.getClient(
                FaceDetectorOptions.Builder()
                    .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                    .setMinFaceSize(0.08f)
                    .build()
            )
            try {
                val frontBmp = frontBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                val backBmp = backBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }

                val frontText = if (frontBmp != null) {
                    recognizeCnicTextMultiPass(textRecognizer, frontBmp)
                } else existingFrontText

                val backOcrText = if (backBmp != null) {
                    val rawBack = recognizeCnicTextMultiPass(textRecognizer, backBmp)
                    val barcodeDigits = decodeCnicBarcodeDigits(backBmp)
                    if (!barcodeDigits.isNullOrBlank() && !rawBack.contains(barcodeDigits)) {
                        "$rawBack\n$barcodeDigits".trim()
                    } else {
                        rawBack
                    }
                } else existingBackText

                val hasFace = frontFaceAlreadyDetected || if (frontBmp != null) {
                    runCatching {
                        Tasks.await(
                            faceDetector.process(InputImage.fromBitmap(frontBmp, 0)),
                            2500,
                            TimeUnit.MILLISECONDS
                        ).isNotEmpty()
                    }.getOrDefault(false)
                } else false

                Triple(frontText, backOcrText, hasFace)
            } finally {
                runCatching { textRecognizer.close() }
                runCatching { faceDetector.close() }
            }
        }

        val (localFrontText, localBackText, hasFace) = localResult
        val gemini = geminiDeferred?.await() ?: GeminiCnicExtractionResult()

        val mergedFrontText = buildString {
            if (localFrontText.isNotBlank()) append(localFrontText)
            if (gemini.rawText.isNotBlank() && !localFrontText.contains(gemini.rawText.take(24))) {
                if (isNotEmpty()) append('\n')
                append(gemini.rawText)
            }
        }.trim()

        val localExtracted = CnicMatchValidator.extractCnicDetails(
            frontText = mergedFrontText,
            backText = localBackText
        )

        val validGeminiCnic = gemini.cnicDigits
            .takeIf { CnicMatchValidator.isValidPakistaniCnicNumber(it) }
            .orEmpty()
        val finalCnic = validGeminiCnic.ifBlank {
            localExtracted.cnicDigits.takeIf { CnicMatchValidator.isValidPakistaniCnicNumber(it) }.orEmpty()
        }
        val finalName = gemini.fullName.ifBlank { localExtracted.fullName }
        val finalDob = gemini.dateOfBirth.ifBlank { localExtracted.dateOfBirth }
        val finalIssue = gemini.issueDate.ifBlank { localExtracted.issueDate }
        val finalExpiry = gemini.expiryDate.ifBlank { localExtracted.expiryDate }
        val finalGender = gemini.gender.ifBlank {
            when {
                finalCnic.length == 13 -> if ((finalCnic.last().digitToIntOrNull() ?: 1) % 2 == 0) "female" else "male"
                else -> localExtracted.gender
            }
        }

        val mergedExtracted = ExtractedCnicDetails(
            fullName = finalName,
            cnicDigits = finalCnic,
            dateOfBirth = finalDob,
            issueDate = finalIssue,
            expiryDate = finalExpiry,
            gender = finalGender,
            address = gemini.address.ifBlank { localExtracted.address }
        )

        CnicOcrBackgroundState(
            status = CnicOcrStatus.COMPLETED,
            frontText = mergedFrontText,
            backText = localBackText,
            extracted = mergedExtracted,
            frontFaceDetected = hasFace
        )
    }

    private fun recognizeCnicTextMultiPass(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        bitmap: Bitmap
    ): String {
        val rawText = runCatching {
            Tasks.await(
                recognizer.process(InputImage.fromBitmap(bitmap, 0)),
                6000,
                TimeUnit.MILLISECONDS
            ).text
        }.getOrDefault("")

        val enhancedBmp = buildHighContrastGrayscaleBitmap(bitmap)
        val enhancedText = if (enhancedBmp != null) {
            runCatching {
                Tasks.await(
                    recognizer.process(InputImage.fromBitmap(enhancedBmp, 0)),
                    6000,
                    TimeUnit.MILLISECONDS
                ).text
            }.getOrDefault("")
        } else ""

        val mergedLines = linkedSetOf<String>()
        rawText.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { mergedLines += it }
        enhancedText.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { mergedLines += it }

        var merged = mergedLines.joinToString("\n")
        val needsExtraPass = CnicMatchValidator.extractCnicDigits(merged) == null ||
            CnicMatchValidator.extractIsoDates(merged).isEmpty() ||
            mergedLines.size < 3

        if (needsExtraPass) {
            val adaptiveBmp = buildUpscaledAdaptiveBitmap(bitmap)
            if (adaptiveBmp != null) {
                val adaptiveText = runCatching {
                    Tasks.await(
                        recognizer.process(InputImage.fromBitmap(adaptiveBmp, 0)),
                        6000,
                        TimeUnit.MILLISECONDS
                    ).text
                }.getOrDefault("")
                adaptiveText.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { mergedLines += it }
                merged = mergedLines.joinToString("\n")
            }
        }

        // If card was captured upside down with very little readable text, retry rotated 180 degrees
        if (mergedLines.size < 2 && CnicMatchValidator.extractCnicDigits(merged) == null) {
            val rotatedBmp = runCatching {
                val m = android.graphics.Matrix().apply { postRotate(180f) }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
            }.getOrNull()
            if (rotatedBmp != null) {
                val rotatedText = runCatching {
                    Tasks.await(
                        recognizer.process(InputImage.fromBitmap(rotatedBmp, 0)),
                        6000,
                        TimeUnit.MILLISECONDS
                    ).text
                }.getOrDefault("")
                rotatedText.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { mergedLines += it }
                merged = mergedLines.joinToString("\n")
            }
        }

        return merged
    }

    private fun buildHighContrastGrayscaleBitmap(src: Bitmap): Bitmap? {
        return runCatching {
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val gray = ColorMatrix().apply { setSaturation(0f) }
            val contrast = 1.38f
            val shift = (-0.5f * contrast + 0.5f) * 255f
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, shift,
                    0f, contrast, 0f, 0f, shift,
                    0f, 0f, contrast, 0f, shift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            gray.postConcat(contrastMatrix)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(gray)
            }
            canvas.drawBitmap(src, 0f, 0f, paint)
            out
        }.getOrNull()
    }

    private fun buildUpscaledAdaptiveBitmap(src: Bitmap): Bitmap? {
        return runCatching {
            val targetW = if (src.width < 1200) (src.width * 1.45f).toInt().coerceAtMost(1800) else src.width
            val scale = targetW.toFloat() / src.width.coerceAtLeast(1)
            val targetH = (src.height * scale).toInt().coerceAtLeast(1)
            val scaled = if (targetW != src.width) Bitmap.createScaledBitmap(src, targetW, targetH, true) else src
            val out = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val gray = ColorMatrix().apply { setSaturation(0f) }
            val contrast = 1.72f
            val brightness = -18f
            val shift = (-0.5f * contrast + 0.5f) * 255f + brightness
            val matrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, shift,
                    0f, contrast, 0f, 0f, shift,
                    0f, 0f, contrast, 0f, shift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            gray.postConcat(matrix)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(gray)
            }
            canvas.drawBitmap(scaled, 0f, 0f, paint)
            out
        }.getOrNull()
    }

    private fun decodeCnicBarcodeDigits(bitmap: Bitmap): String? {
        return runCatching {
            val scaled = if (bitmap.width > 1200) {
                val h = (bitmap.height * (1200f / bitmap.width)).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bitmap, 1200, h, true)
            } else {
                bitmap
            }
            val intArray = IntArray(scaled.width * scaled.height)
            scaled.getPixels(intArray, 0, scaled.width, 0, 0, scaled.width, scaled.height)
            val source = RGBLuminanceSource(scaled.width, scaled.height, intArray)
            val binary = BinaryBitmap(HybridBinarizer(source))
            val reader = MultiFormatReader().apply {
                setHints(mapOf(DecodeHintType.TRY_HARDER to true))
            }
            val rawPayload = reader.decodeWithState(binary).text.orEmpty()
            CnicMatchValidator.extractCnicDigits(rawPayload)
                ?: Regex("(\\d{13})").find(rawPayload.filter { it.isDigit() })?.groupValues?.get(1)
        }.getOrNull()
    }

    suspend fun uploadCnicCapture(bytes: ByteArray, side: String): String {
        require(bytes.isNotEmpty()) { "Captured CNIC image is empty" }
        if (_uiState.value.isGuestMode) {
            return guestStore.saveMediaBytes(GuestLocalStore.CATEGORY_KYC_DOCS, bytes, "jpg")
        }
        val previewFile = withContext(Dispatchers.IO) {
            val file = File(getApplication<Application>().cacheDir, "kyc_preview_${side}_${System.currentTimeMillis()}.jpg")
            file.writeBytes(bytes)
            file
        }
        return withValidSession { session ->
            val authUserId = supabase.getAuthenticatedUserId(session)
            val authedSession = if (session.userId == authUserId) session else session.copy(userId = authUserId)
            val filePath = buildStoragePath(authUserId, "jpg")
            val savedPath = supabase.uploadVerificationDocument(authedSession, filePath, bytes, "image/jpeg")
            cacheLocalPreviewUrl(SupabaseConfig.BUCKET_SELLER_KYC, savedPath, Uri.fromFile(previewFile).toString())
            runCatching { ensureSignedUrl(authedSession, SupabaseConfig.BUCKET_SELLER_KYC, savedPath) }
            savedPath
        }
    }

    suspend fun uploadFacePhoto(bytes: ByteArray): String {
        require(bytes.isNotEmpty() && bytes.size <= 5 * 1024 * 1024) {
            "Captured face photo must be between 1 byte and 5 MB"
        }
        if (_uiState.value.isGuestMode) {
            return guestStore.saveMediaBytes(GuestLocalStore.CATEGORY_FACE_PHOTOS, bytes, "jpg")
        }
        val previewFile = withContext(Dispatchers.IO) {
            val file = File(getApplication<Application>().cacheDir, "face_preview_${System.currentTimeMillis()}.jpg")
            file.writeBytes(bytes)
            file
        }
        return withValidSession { session ->
            val authUserId = supabase.getAuthenticatedUserId(session)
            val authedSession = if (session.userId == authUserId) session else session.copy(userId = authUserId)
            val filePath = buildStoragePath(authUserId, "jpg")
            val savedPath = supabase.uploadFacePhoto(authedSession, filePath, bytes)
            cacheLocalPreviewUrl(SupabaseConfig.BUCKET_SELLER_FACES, savedPath, Uri.fromFile(previewFile).toString())
            runCatching { ensureSignedUrl(authedSession, SupabaseConfig.BUCKET_SELLER_FACES, savedPath) }
            savedPath
        }
    }

    private fun isDuplicateKeyError(e: Throwable): Boolean {
        if (e is SupabaseException && e.pgCode == "23505") return true
        val msg = e.message.orEmpty()
        return msg.contains("23505") ||
            msg.contains("duplicate key", ignoreCase = true) ||
            msg.contains("already taken", ignoreCase = true) ||
            msg.contains("seller_stores_slug", ignoreCase = true)
    }

    suspend fun checkStoreUsername(username: String): String {
        if (_uiState.value.isGuestMode) {
            return Formatters.generateStoreUsernameFromName(username).ifBlank { "guest-store" }
        }
        return withValidSession { session ->
            supabase.checkStoreUsername(session, username)
        }
    }

    fun submitVerification(details: SellerIdentityDetails, storeSetup: SellerStore? = null) {
        if (_uiState.value.isGuestMode) {
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true) }
                try {
                    val current = currentGuestWorkspace()
                    val oldMedia = listOf(
                        current.verification.details.cnicFront,
                        current.verification.details.cnicBack,
                        current.verification.details.facePhoto,
                        current.store.logoPath,
                        current.store.bannerPath
                    )
                    val updatedVerification = current.verification.copy(
                        sellerId = GuestLocalStore.GUEST_SELLER_ID,
                        status = VerificationStatus.APPROVED,
                        details = details,
                        submittedAt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                            .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                            .format(java.util.Date())
                    )
                    val updatedStore = if (storeSetup != null && storeSetup.shopName.isNotBlank()) {
                        storeSetup.copy(
                            sellerId = GuestLocalStore.GUEST_SELLER_ID,
                            slug = storeSetup.slug.trim().lowercase(Locale.US).ifBlank {
                                Formatters.generateStoreUsernameFromName(storeSetup.shopName).ifBlank { "guest-store" }
                            }
                        )
                    } else {
                        current.store
                    }
                    val updatedWorkspace = current.copy(verification = updatedVerification, store = updatedStore)
                    persistGuestWorkspace(updatedWorkspace)
                    cleanupOrphanedGuestMedia(oldMedia, updatedWorkspace)
                    _uiState.update {
                        it.copy(
                            rootDestination = RootDestination.MAIN,
                            activeTab = MainTab.HOME,
                            openVerificationFromAccount = false,
                            isBusy = false
                        )
                    }
                    showToast("Seller profile & photos saved locally")
                } catch (e: Exception) {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Could not save local profile", isError = true)
                }
            }
            return
        }
        if (!CnicMatchValidator.isAtLeast18YearsOld(details.dateOfBirth)) {
            showToast("You must be at least 18 years old based on your calendar date of birth.", isError = true)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                withValidSession { session ->
                    val activeSess = dashboardApi.submitSellerVerification(
                        session = session,
                        details = details,
                        refreshSession = ::refreshSessionForApi
                    )
                    if (storeSetup != null && storeSetup.shopName.isNotBlank()) {
                        val slugClean = storeSetup.slug.trim().lowercase().ifBlank {
                            Formatters.generateStoreUsernameFromName(storeSetup.shopName).ifBlank { "seller-store" }
                        }
                        val storeToSave = storeSetup.copy(
                            sellerId = activeSess.userId,
                            slug = slugClean
                        )
                        supabase.saveSellerStore(activeSess, storeToSave)
                    }
                    val refreshed = supabase.fetchVerification(activeSess)
                    val refreshedStore = runCatching { supabase.fetchStore(activeSess) }.getOrNull() ?: storeSetup ?: _uiState.value.store
                    val events = runCatching { supabase.fetchVerificationEvents(activeSess) }.getOrDefault(emptyList())
                    sessionStore.saveWorkspaceCache(refreshed, refreshedStore, _uiState.value.products)
                    val shouldOfferPin = !sessionStore.hasAppPin() && !sessionStore.wasPinSetupOffered(activeSess.userId)
                    _uiState.update {
                        it.copy(
                            session = activeSess,
                            verification = refreshed,
                            verificationEvents = events,
                            store = refreshedStore,
                            showPinSetupPrompt = shouldOfferPin,
                            rootDestination = RootDestination.MAIN,
                            activeTab = MainTab.HOME,
                            openVerificationFromAccount = false,
                            isBusy = false
                        )
                    }
                    refreshServerNotifications(silent = true)
                }
                showToast("Verification submitted! Status is now Under Review.")
            } catch (e: DashboardApiException) {
                if (e.requiresRelogin) {
                    performLocalLogoutStateReset("Session expired. Please sign in again.", isError = true)
                } else {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Verification submission failed", isError = true)
                }
            } catch (e: Exception) {
                if (isDuplicateKeyError(e)) {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            usernameConflictNonce = it.usernameConflictNonce + 1
                        )
                    }
                    showToast("This store username is already taken. Choose another username.", isError = true)
                } else {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Verification submission failed", isError = true)
                }
            }
        }
    }

    // ==================== APK UPDATES ====================

    fun checkForAppUpdate(force: Boolean = false) {
        viewModelScope.launch {
            apkUpdateManager.refreshMetadata(_uiState.value.session?.accessToken, force = force)
        }
    }

    fun startAppUpdateDownload() {
        val rel = apkUpdateManager.state.value.release ?: return
        apkUpdateManager.startDownload(rel, autoInstallWhenReady = true)
    }

    fun cancelAppUpdateDownload() {
        apkUpdateManager.cancelDownload()
    }

    fun retryAppUpdateDownload() {
        viewModelScope.launch {
            apkUpdateManager.retryDownload(_uiState.value.session?.accessToken)
        }
    }

    fun setAutoDownloadUpdates(enabled: Boolean) {
        viewModelScope.launch {
            apkUpdateManager.setAutoDownloadEnabled(enabled)
        }
    }

    fun refreshUpdateInstallPermission(activityContext: android.content.Context) {
        apkUpdateManager.refreshInstallPermissionState(activityContext)
    }

    fun consumeAutoInstallPrompt(activityContext: android.content.Context): Boolean {
        return apkUpdateManager.consumeAutoInstallPrompt(activityContext)
    }

    fun installDownloadedAppUpdate(activityContext: android.content.Context): Boolean {
        return apkUpdateManager.launchInstaller(activityContext)
    }

    fun openVerificationEditor() {
        _uiState.update {
            it.copy(
                rootDestination = RootDestination.VERIFICATION,
                openVerificationFromAccount = true
            )
        }
    }

    fun closeVerificationEditorToMain() {
        if (_uiState.value.isGuestMode || _uiState.value.verification.status != VerificationStatus.UNSUBMITTED) {
            _uiState.update {
                it.copy(
                    rootDestination = RootDestination.MAIN,
                    openVerificationFromAccount = false
                )
            }
        }
    }

    // ==================== STORE ====================

    suspend fun uploadStoreMedia(uri: Uri, prefix: String, onProgress: (Float) -> Unit): String {
        val media = readUriMedia(uri, isVideo = false)
        return uploadStoreMediaBytes(media.bytes, media.extension, media.mimeType, uri.toString(), onProgress)
    }

    suspend fun uploadStoreMediaBytes(
        bytes: ByteArray,
        extension: String = "jpg",
        mimeType: String = "image/jpeg",
        previewUriString: String? = null,
        onProgress: (Float) -> Unit = {}
    ): String {
        if (_uiState.value.isGuestMode) {
            onProgress(0.3f)
            val savedUri = guestStore.saveMediaBytes(GuestLocalStore.CATEGORY_STORE_MEDIA, bytes, extension)
            onProgress(1f)
            return savedUri
        }
        val localUrl = previewUriString ?: withContext(Dispatchers.IO) {
            val file = File(getApplication<Application>().cacheDir, "store_crop_${System.currentTimeMillis()}.$extension")
            file.writeBytes(bytes)
            Uri.fromFile(file).toString()
        }
        return withValidSession { session ->
            val authUserId = supabase.getAuthenticatedUserId(session)
            val authedSession = if (session.userId == authUserId) session else session.copy(userId = authUserId)
            val filePath = buildStoragePath(authUserId, extension)
            val uploaded = supabase.uploadBytesWithProgress(
                session = authedSession,
                bucket = SupabaseConfig.BUCKET_STORE_MEDIA,
                objectPath = filePath,
                bytes = bytes,
                mimeType = mimeType,
                onProgress = onProgress
            )
            cacheLocalPreviewUrl(SupabaseConfig.BUCKET_STORE_MEDIA, uploaded, localUrl)
            runCatching { ensureSignedUrl(authedSession, SupabaseConfig.BUCKET_STORE_MEDIA, uploaded) }
            uploaded
        }
    }

    fun saveStoreMediaOnly(isLogo: Boolean, uploadedPath: String) {
        val state = _uiState.value
        val sessionUserId = state.session?.userId.orEmpty()
        val currentStore = state.store
        val fallbackName = state.verification.details.fullName.takeIf { it.isNotBlank() }
            ?: state.session?.email?.substringBefore("@")
            ?: "My Store"
        val baseStore = currentStore ?: SellerStore(
            sellerId = sessionUserId,
            shopName = fallbackName,
            slug = Formatters.generateStoreUsernameFromName(fallbackName).ifBlank { "seller-store" }
        )
        val updated = if (isLogo) {
            baseStore.copy(logoPath = uploadedPath)
        } else {
            baseStore.copy(bannerPath = uploadedPath)
        }
        val oldPath = if (isLogo) currentStore?.logoPath else currentStore?.bannerPath
        if (state.isGuestMode) {
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true) }
                try {
                    val current = currentGuestWorkspace()
                    val localStore = updated.copy(sellerId = GuestLocalStore.GUEST_SELLER_ID)
                    val updatedWorkspace = current.copy(store = localStore)
                    persistGuestWorkspace(updatedWorkspace)
                    if (!oldPath.isNullOrBlank() && oldPath != uploadedPath) {
                        cleanupOrphanedGuestMedia(listOf(oldPath), updatedWorkspace)
                    }
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(if (isLogo) "Store logo saved locally" else "Cover banner saved locally")
                } catch (e: Exception) {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Failed to save store media", isError = true)
                }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(store = updated, isBusy = true) }
            try {
                withValidSession { session ->
                    if (!oldPath.isNullOrBlank() && oldPath != uploadedPath) {
                        runCatching { supabase.deleteStorageObject(session, SupabaseConfig.BUCKET_STORE_MEDIA, oldPath) }
                    }
                    supabase.saveSellerStore(session, updated)
                    val refreshed = supabase.fetchStore(session) ?: updated
                    sessionStore.saveWorkspaceCache(_uiState.value.verification, refreshed, _uiState.value.products)
                    _uiState.update { it.copy(store = refreshed, isBusy = false) }
                    refreshed.logoPath?.let { ensureSignedUrl(session, SupabaseConfig.BUCKET_STORE_MEDIA, it) }
                    refreshed.bannerPath?.let { ensureSignedUrl(session, SupabaseConfig.BUCKET_STORE_MEDIA, it) }
                }
                showToast(if (isLogo) "Store logo updated" else "Cover banner updated")
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Failed to save store media", isError = true)
            }
        }
    }

    fun removeStoreMedia(isLogo: Boolean) {
        val currentStore = _uiState.value.store ?: return
        val oldPath = if (isLogo) currentStore.logoPath else currentStore.bannerPath
        val updated = if (isLogo) currentStore.copy(logoPath = null) else currentStore.copy(bannerPath = null)
        if (_uiState.value.isGuestMode) {
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true) }
                try {
                    val current = currentGuestWorkspace()
                    val updatedWorkspace = current.copy(store = updated.copy(sellerId = GuestLocalStore.GUEST_SELLER_ID))
                    persistGuestWorkspace(updatedWorkspace)
                    cleanupOrphanedGuestMedia(listOf(oldPath), updatedWorkspace)
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(if (isLogo) "Store logo deleted" else "Cover banner deleted")
                } catch (e: Exception) {
                    _uiState.update { it.copy(store = currentStore, isBusy = false) }
                    showToast(e.message ?: "Failed to delete media", isError = true)
                }
            }
            return
        }
        val cacheKey = oldPath?.let { "${SupabaseConfig.BUCKET_STORE_MEDIA}:$it" }
        _uiState.update { st ->
            st.copy(
                store = updated,
                isBusy = true,
                localPreviewUrls = if (cacheKey != null) st.localPreviewUrls - cacheKey else st.localPreviewUrls,
                signedUrls = if (cacheKey != null) st.signedUrls - cacheKey else st.signedUrls
            )
        }
        viewModelScope.launch {
            try {
                withValidSession { session ->
                    if (!oldPath.isNullOrBlank()) {
                        runCatching { supabase.deleteStorageObject(session, SupabaseConfig.BUCKET_STORE_MEDIA, oldPath) }
                    }
                    runCatching { supabase.saveSellerStore(session, updated) }
                    runCatching { supabase.clearStoreMediaColumn(session, isLogo) }
                    val remote = runCatching { supabase.fetchStore(session) }.getOrNull()
                    val finalStore = (remote ?: updated).let { st ->
                        if (isLogo) st.copy(logoPath = null) else st.copy(bannerPath = null)
                    }
                    sessionStore.saveWorkspaceCache(_uiState.value.verification, finalStore, _uiState.value.products)
                    _uiState.update { it.copy(store = finalStore, isBusy = false) }
                }
                showToast(if (isLogo) "Store logo deleted" else "Cover banner deleted")
            } catch (e: Exception) {
                _uiState.update { it.copy(store = currentStore, isBusy = false) }
                showToast(e.message ?: "Failed to delete media", isError = true)
            }
        }
    }

    fun saveStore(store: SellerStore, onSuccess: () -> Unit) {
        if (_uiState.value.isGuestMode) {
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true) }
                try {
                    val current = currentGuestWorkspace()
                    val cleanSlug = store.slug.trim().lowercase(Locale.US).ifBlank {
                        Formatters.generateStoreUsernameFromName(store.shopName).ifBlank { "guest-store" }
                    }
                    val updatedStore = store.copy(
                        sellerId = GuestLocalStore.GUEST_SELLER_ID,
                        slug = cleanSlug
                    )
                    val updatedWorkspace = current.copy(store = updatedStore)
                    persistGuestWorkspace(updatedWorkspace)
                    cleanupOrphanedGuestMedia(listOf(current.store.logoPath, current.store.bannerPath), updatedWorkspace)
                    _uiState.update { it.copy(isBusy = false) }
                    showToast("Store profile saved locally")
                    onSuccess()
                } catch (e: Exception) {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Failed to save store", isError = true)
                }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                withValidSession { session ->
                    supabase.saveSellerStore(session, store)
                    val refreshed = supabase.fetchStore(session) ?: store.copy(sellerId = session.userId)
                    sessionStore.saveWorkspaceCache(_uiState.value.verification, refreshed, _uiState.value.products)
                    _uiState.update { it.copy(store = refreshed, isBusy = false) }
                    refreshed.logoPath?.let { ensureSignedUrl(session, SupabaseConfig.BUCKET_STORE_MEDIA, it) }
                    refreshed.bannerPath?.let { ensureSignedUrl(session, SupabaseConfig.BUCKET_STORE_MEDIA, it) }
                }
                showToast("Store profile saved")
                onSuccess()
            } catch (e: Exception) {
                if (isDuplicateKeyError(e)) {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            usernameConflictNonce = it.usernameConflictNonce + 1
                        )
                    }
                    showToast("This store username is already taken. Choose another username.", isError = true)
                } else {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Failed to save store", isError = true)
                }
            }
        }
    }

    // ==================== PRODUCTS & DRAFTS ====================

    fun refreshWorkspace() {
        if (_uiState.value.isGuestMode) {
            viewModelScope.launch {
                val data = guestStore.loadWorkspace()
                val usageBytes = guestStore.calculateStorageUsageBytes()
                _uiState.update {
                    it.copy(
                        verification = data.verification,
                        store = data.store,
                        products = data.products,
                        drafts = data.drafts,
                        guestStorageBytes = usageBytes
                    )
                }
            }
            return
        }
        viewModelScope.launch {
            try {
                withValidSession { session ->
                    loadSellerWorkspace(session)
                }
            } catch (e: Exception) {
                showToast(e.message ?: "Refresh failed", isError = true)
            }
        }
    }

    suspend fun uploadProductImage(uri: Uri, onProgress: (Float) -> Unit): String {
        if (_uiState.value.isGuestMode) {
            val ext = resolveUriExtension(uri, isVideo = false)
            return guestStore.copyUriToMedia(
                category = GuestLocalStore.CATEGORY_PRODUCT_IMAGES,
                uri = uri,
                extension = ext,
                maxBytes = 15L * 1024L * 1024L,
                onProgress = onProgress
            )
        }
        val media = readUriMedia(uri, isVideo = false)
        return withValidSession { session ->
            val authUserId = supabase.getAuthenticatedUserId(session)
            val authedSession = if (session.userId == authUserId) session else session.copy(userId = authUserId)
            val filePath = buildStoragePath(authUserId, media.extension)
            val uploaded = supabase.uploadBytesWithProgress(
                session = authedSession,
                bucket = SupabaseConfig.BUCKET_PRODUCT_IMAGES,
                objectPath = filePath,
                bytes = media.bytes,
                mimeType = media.mimeType,
                onProgress = onProgress
            )
            cacheLocalPreviewUrl(SupabaseConfig.BUCKET_PRODUCT_IMAGES, uploaded, uri.toString())
            runCatching { ensureSignedUrl(authedSession, SupabaseConfig.BUCKET_PRODUCT_IMAGES, uploaded) }
            uploaded
        }
    }

    suspend fun uploadProductVideo(uri: Uri, onProgress: (Float) -> Unit): String {
        if (_uiState.value.isGuestMode) {
            val ext = resolveUriExtension(uri, isVideo = true)
            return guestStore.copyUriToMedia(
                category = GuestLocalStore.CATEGORY_PRODUCT_VIDEOS,
                uri = uri,
                extension = ext,
                maxBytes = 60L * 1024L * 1024L,
                onProgress = onProgress
            )
        }
        val media = readUriMedia(uri, isVideo = true)
        return withValidSession { session ->
            val authUserId = supabase.getAuthenticatedUserId(session)
            val authedSession = if (session.userId == authUserId) session else session.copy(userId = authUserId)
            val filePath = buildStoragePath(authUserId, media.extension)
            val uploaded = supabase.uploadBytesWithProgress(
                session = authedSession,
                bucket = SupabaseConfig.BUCKET_PRODUCT_VIDEOS,
                objectPath = filePath,
                bytes = media.bytes,
                mimeType = media.mimeType,
                onProgress = onProgress
            )
            cacheLocalPreviewUrl(SupabaseConfig.BUCKET_PRODUCT_VIDEOS, uploaded, uri.toString())
            runCatching { ensureSignedUrl(authedSession, SupabaseConfig.BUCKET_PRODUCT_VIDEOS, uploaded) }
            uploaded
        }
    }

    fun loadMarketplaceCategories(forceRefresh: Boolean = false) {
        val current = _uiState.value
        if (current.isGuestMode) {
            if (!forceRefresh && current.categoriesLoaded && current.marketplaceCategories.isNotEmpty()) return
            _uiState.update {
                it.copy(
                    marketplaceCategories = guestStore.defaultCategories(),
                    marketplaceSubcategories = guestStore.defaultSubcategories(),
                    isCategoriesLoading = false,
                    categoriesLoaded = true,
                    categoriesError = null
                )
            }
            return
        }
        if (current.isCategoriesLoading) return
        if (!forceRefresh && current.categoriesLoaded && current.categoriesError == null) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCategoriesLoading = true, categoriesError = null) }
            try {
                val (cats, subs) = withValidSession { session ->
                    coroutineScope {
                        val catsDeferred = async { supabase.fetchMarketplaceCategories(session) }
                        val subsDeferred = async { supabase.fetchMarketplaceSubcategories(session) }
                        catsDeferred.await() to subsDeferred.await()
                    }
                }
                _uiState.update {
                    it.copy(
                        marketplaceCategories = cats,
                        marketplaceSubcategories = subs,
                        isCategoriesLoading = false,
                        categoriesLoaded = true,
                        categoriesError = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("SellerViewModel", "Failed to load marketplace categories: ${e.message}")
                _uiState.update {
                    it.copy(
                        isCategoriesLoading = false,
                        categoriesError = "Could not load categories"
                    )
                }
            }
        }
    }

    fun submitProduct(
        editingProduct: ProductItem?,
        name: String,
        category: String,
        subcategory: String = "",
        price: Double,
        stock: Int,
        description: String,
        imagePaths: List<String>,
        videoPath: String?,
        attributes: Map<String, String>,
        draftIdToDelete: String? = null,
        onSuccess: () -> Unit
    ) {
        val cleanCategory = category.trim()
        val cleanSubcategory = subcategory.trim()

        if (editingProduct != null) {
            val unchanged = editingProduct.name.trim() == name.trim() &&
                editingProduct.category.trim() == cleanCategory &&
                editingProduct.subcategory.trim() == cleanSubcategory &&
                editingProduct.price == price &&
                editingProduct.stock == stock &&
                editingProduct.description.trim() == description.trim() &&
                editingProduct.imagePaths == imagePaths &&
                editingProduct.videoPath == videoPath &&
                editingProduct.attributes == attributes
            if (unchanged) {
                showToast("No changes detected — product was not resubmitted")
                return
            }
        }

        if (_uiState.value.isGuestMode) {
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true) }
                try {
                    val current = currentGuestWorkspace()
                    val code = editingProduct?.productCode?.takeIf { it.length == 10 }
                        ?: Formatters.generateProductCode10()
                    val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                        .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                        .format(java.util.Date())
                    val item = ProductItem(
                        id = editingProduct?.id?.takeIf { it.isNotBlank() }
                            ?: "guest-prod-${UUID.randomUUID().toString().lowercase(Locale.US)}",
                        sellerId = GuestLocalStore.GUEST_SELLER_ID,
                        name = name.trim(),
                        description = description.trim(),
                        price = price,
                        stock = stock,
                        sales = editingProduct?.sales ?: 0,
                        status = ProductStatus.APPROVED,
                        imagePaths = imagePaths,
                        videoPath = videoPath,
                        productCode = code,
                        category = cleanCategory,
                        subcategory = cleanSubcategory,
                        attributes = attributes,
                        createdAt = editingProduct?.createdAt ?: nowIso
                    )
                    val updatedProducts = if (editingProduct == null) {
                        listOf(item) + current.products
                    } else {
                        current.products.map { if (it.id == editingProduct.id) item else it }
                    }
                    val updatedDrafts = if (!draftIdToDelete.isNullOrBlank()) {
                        current.drafts.filterNot { it.id == draftIdToDelete }
                    } else {
                        current.drafts
                    }
                    val removedMedia = buildList {
                        editingProduct?.let {
                            addAll(it.imagePaths)
                            add(it.videoPath)
                        }
                    }
                    val updatedWorkspace = current.copy(products = updatedProducts, drafts = updatedDrafts)
                    persistGuestWorkspace(updatedWorkspace)
                    if (removedMedia.isNotEmpty()) {
                        cleanupOrphanedGuestMedia(removedMedia, updatedWorkspace)
                    }
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(if (editingProduct == null) "Product saved locally" else "Product updated locally")
                    onSuccess()
                } catch (e: Exception) {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Failed to save product locally", isError = true)
                }
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                withValidSession { session ->
                    val authUserId = supabase.getAuthenticatedUserId(session)
                    val authedSession = if (session.userId == authUserId) session else session.copy(userId = authUserId)
                    val code = editingProduct?.productCode?.takeIf { it.length == 10 }
                        ?: Formatters.generateProductCode10()
                    val item = ProductItem(
                        id = editingProduct?.id ?: "",
                        sellerId = authUserId,
                        name = name,
                        description = description,
                        price = price,
                        stock = stock,
                        sales = editingProduct?.sales ?: 0,
                        status = editingProduct?.status ?: ProductStatus.PENDING,
                        imagePaths = imagePaths,
                        videoPath = videoPath,
                        productCode = code,
                        category = cleanCategory,
                        subcategory = cleanSubcategory,
                        attributes = attributes
                    )
                    if (editingProduct == null) {
                        supabase.insertProduct(authedSession, item)
                    } else {
                        supabase.updateProduct(authedSession, item)
                    }
                    if (!draftIdToDelete.isNullOrBlank()) {
                        runCatching { supabase.deleteDraft(authedSession, draftIdToDelete) }
                    }
                    val updatedList = supabase.fetchProducts(authedSession)
                    val updatedDrafts = runCatching { supabase.fetchDrafts(authedSession) }.getOrDefault(_uiState.value.drafts)
                    sessionStore.saveWorkspaceCache(_uiState.value.verification, _uiState.value.store, updatedList)
                    _uiState.update {
                        it.copy(products = updatedList, drafts = updatedDrafts, isBusy = false)
                    }
                }
                showToast(
                    if (editingProduct == null) "Product submitted for approval"
                    else "Product updated and queued for review"
                )
                onSuccess()
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                val rawMessage = e.message.orEmpty()
                val isCategoryRejected = rawMessage.contains("Choose an available category", ignoreCase = true) ||
                    rawMessage.contains("Choose an available sub-category", ignoreCase = true)
                if (isCategoryRejected) {
                    loadMarketplaceCategories(forceRefresh = true)
                }
                val message = when {
                    rawMessage.contains("Choose an available sub-category", ignoreCase = true) ->
                        "Choose an available sub-category"
                    rawMessage.contains("Choose an available category", ignoreCase = true) ->
                        "Choose an available category"
                    e is SupabaseException && (e.pgCode == "42501" || e.statusCode == 403) -> {
                        val verStatus = _uiState.value.verification.status
                        if (verStatus != VerificationStatus.APPROVED) {
                            "Verification must be approved to publish products (Current: ${verStatus.label})."
                        } else {
                            "Permission denied (${e.message ?: "RLS policy check failed"}). Please sign in again."
                        }
                    }
                    else -> e.message ?: "Failed to submit product"
                }
                showToast(message, isError = true)
            }
        }
    }

    fun deleteProduct(productId: String) {
        if (_uiState.value.isGuestMode) {
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true) }
                try {
                    val current = currentGuestWorkspace()
                    val target = current.products.firstOrNull { it.id == productId }
                    val updatedWorkspace = current.copy(
                        products = current.products.filterNot { it.id == productId }
                    )
                    persistGuestWorkspace(updatedWorkspace)
                    if (target != null) {
                        cleanupOrphanedGuestMedia(target.imagePaths + target.videoPath, updatedWorkspace)
                    }
                    _uiState.update { it.copy(isBusy = false) }
                    showToast("Product deleted")
                } catch (e: Exception) {
                    _uiState.update { it.copy(isBusy = false) }
                    showToast(e.message ?: "Failed to delete product", isError = true)
                }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                withValidSession { session ->
                    supabase.deleteProduct(session, productId)
                    val updated = supabase.fetchProducts(session)
                    sessionStore.saveWorkspaceCache(_uiState.value.verification, _uiState.value.store, updated)
                    _uiState.update { it.copy(products = updated, isBusy = false) }
                }
                showToast("Product deleted")
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                showToast(e.message ?: "Failed to delete product", isError = true)
            }
        }
    }

    fun quickAdjustStock(product: ProductItem, delta: Int) {
        val nextStock = (product.stock + delta).coerceAtLeast(0)
        if (nextStock == product.stock) return
        if (_uiState.value.isGuestMode) {
            viewModelScope.launch {
                val current = currentGuestWorkspace()
                val updatedWorkspace = current.copy(
                    products = current.products.map {
                        if (it.id == product.id) it.copy(stock = nextStock) else it
                    }
                )
                persistGuestWorkspace(updatedWorkspace)
                showToast("Stock updated to $nextStock")
            }
            return
        }
        viewModelScope.launch {
            // Optimistic update
            _uiState.update { state ->
                state.copy(
                    products = state.products.map {
                        if (it.id == product.id) it.copy(stock = nextStock) else it
                    }
                )
            }
            try {
                withValidSession { session ->
                    val updated = supabase.updateProductStock(session, product.id, nextStock)
                    if (updated != null) {
                        _uiState.update { state ->
                            state.copy(
                                products = state.products.map {
                                    if (it.id == updated.id) updated else it
                                }
                            )
                        }
                    }
                }
                showToast("Stock updated to $nextStock")
            } catch (e: Exception) {
                // Rollback on failure
                _uiState.update { state ->
                    state.copy(
                        products = state.products.map {
                            if (it.id == product.id) it.copy(stock = product.stock) else it
                        }
                    )
                }
                showToast(e.message ?: "Failed to update stock", isError = true)
            }
        }
    }

    suspend fun saveOrAutosaveDraft(draft: ProductDraft, silent: Boolean): ProductDraft? {
        if (_uiState.value.isGuestMode) {
            return try {
                val current = currentGuestWorkspace()
                val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                    .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                    .format(java.util.Date())
                val resolvedId = draft.id.takeIf { it.isNotBlank() }
                    ?: "guest-draft-${UUID.randomUUID().toString().lowercase(Locale.US)}"
                val savedDraft = draft.copy(
                    id = resolvedId,
                    sellerId = GuestLocalStore.GUEST_SELLER_ID,
                    updatedAt = nowIso,
                    createdAt = draft.createdAt ?: nowIso
                )
                val updatedDrafts = if (current.drafts.any { it.id == resolvedId }) {
                    current.drafts.map { if (it.id == resolvedId) savedDraft else it }
                } else {
                    listOf(savedDraft) + current.drafts
                }
                persistGuestWorkspace(current.copy(drafts = updatedDrafts))
                if (!silent) showToast("Draft saved locally")
                savedDraft
            } catch (e: Exception) {
                if (!silent) showToast(e.message ?: "Could not save draft", isError = true)
                null
            }
        }
        return try {
            val saved = withValidSession { session ->
                val authUserId = supabase.getAuthenticatedUserId(session)
                val authedSession = if (session.userId == authUserId) session else session.copy(userId = authUserId)
                val res = supabase.saveDraft(authedSession, draft.copy(sellerId = authUserId))
                val all = supabase.fetchDrafts(authedSession)
                _uiState.update { it.copy(drafts = all) }
                res
            }
            if (!silent) showToast("Draft saved")
            saved
        } catch (e: Exception) {
            if (!silent) showToast(e.message ?: "Could not save draft", isError = true)
            null
        }
    }

    fun deleteDraft(draftId: String) {
        if (_uiState.value.isGuestMode) {
            viewModelScope.launch {
                try {
                    val current = currentGuestWorkspace()
                    val target = current.drafts.firstOrNull { it.id == draftId }
                    val updatedWorkspace = current.copy(
                        drafts = current.drafts.filterNot { it.id == draftId }
                    )
                    persistGuestWorkspace(updatedWorkspace)
                    if (target != null) {
                        cleanupOrphanedGuestMedia(target.imagePaths + target.videoPath, updatedWorkspace)
                    }
                    showToast("Draft removed")
                } catch (e: Exception) {
                    showToast(e.message ?: "Failed to remove draft", isError = true)
                }
            }
            return
        }
        viewModelScope.launch {
            try {
                withValidSession { session ->
                    supabase.deleteDraft(session, draftId)
                    val all = supabase.fetchDrafts(session)
                    _uiState.update { it.copy(drafts = all) }
                }
                showToast("Draft removed")
            } catch (e: Exception) {
                showToast(e.message ?: "Failed to remove draft", isError = true)
            }
        }
    }

    private data class MediaPayload(
        val bytes: ByteArray,
        val extension: String,
        val mimeType: String
    )

    private fun buildStoragePath(userId: String, extension: String): String {
        val cleanUserId = userId.trim().trim('/')
        require(cleanUserId.isNotBlank()) { "Seller is not authenticated" }
        val ext = extension.lowercase(Locale.US).trimStart('.')
        val photoUuid = UUID.randomUUID().toString().lowercase(Locale.US)
        return "$cleanUserId/$photoUuid.$ext"
    }

    private fun resolveUriExtension(uri: Uri, isVideo: Boolean): String {
        val resolver = getApplication<Application>().contentResolver
        val detectedMime = resolver.getType(uri)?.lowercase(Locale.US).orEmpty()
        var displayName: String? = null
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) displayName = cursor.getString(idx)
                }
            }
        }
        val rawExt = (displayName ?: uri.lastPathSegment.orEmpty())
            .substringAfterLast('.', "")
            .lowercase(Locale.US)
        return if (isVideo) {
            when {
                rawExt in SupabaseConfig.ALLOWED_VIDEO_EXTENSIONS -> rawExt
                detectedMime.contains("webm") -> "webm"
                detectedMime.contains("quicktime") || detectedMime.contains("mov") -> "mov"
                else -> "mp4"
            }
        } else {
            when {
                rawExt in SupabaseConfig.ALLOWED_IMAGE_EXTENSIONS -> rawExt
                detectedMime.contains("png") -> "png"
                detectedMime.contains("webp") -> "webp"
                detectedMime.contains("jpeg") -> "jpeg"
                else -> "jpg"
            }
        }
    }

    private suspend fun readUriMedia(uri: Uri, isVideo: Boolean): MediaPayload =
        withContext(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
            val detectedMime = resolver.getType(uri)?.lowercase(Locale.US).orEmpty()
            var displayName: String? = null
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) displayName = cursor.getString(idx)
                }
            }
            val rawExt = (displayName ?: uri.lastPathSegment.orEmpty())
                .substringAfterLast('.', "")
                .lowercase(Locale.US)

            val (ext, mime) = if (isVideo) {
                val chosenExt = when {
                    rawExt in SupabaseConfig.ALLOWED_VIDEO_EXTENSIONS -> rawExt
                    detectedMime.contains("webm") -> "webm"
                    detectedMime.contains("quicktime") || detectedMime.contains("mov") -> "mov"
                    else -> "mp4"
                }
                val chosenMime = when (chosenExt) {
                    "webm" -> "video/webm"
                    "mov" -> "video/quicktime"
                    else -> "video/mp4"
                }
                chosenExt to chosenMime
            } else {
                val chosenExt = when {
                    rawExt in SupabaseConfig.ALLOWED_IMAGE_EXTENSIONS -> rawExt
                    detectedMime.contains("png") -> "png"
                    detectedMime.contains("webp") -> "webp"
                    detectedMime.contains("jpeg") -> "jpeg"
                    else -> "jpg"
                }
                val chosenMime = when (chosenExt) {
                    "png" -> "image/png"
                    "webp" -> "image/webp"
                    else -> "image/jpeg"
                }
                chosenExt to chosenMime
            }

            val declaredSize = resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (c.moveToFirst() && sizeIdx >= 0) c.getLong(sizeIdx) else -1L
            } ?: -1L
            val maxBytes = if (isVideo) 50L * 1024L * 1024L else 12L * 1024L * 1024L
            if (declaredSize > maxBytes) {
                throw IllegalStateException(
                    if (isVideo) "Product video must be under 50 MB" else "Image must be under 12 MB"
                )
            }

            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read selected file")
            if (bytes.isEmpty()) {
                throw IllegalStateException("Selected file is empty")
            }
            if (bytes.size.toLong() > maxBytes) {
                throw IllegalStateException(
                    if (isVideo) "Product video must be under 50 MB" else "Image must be under 12 MB"
                )
            }
            MediaPayload(bytes = bytes, extension = ext, mimeType = mime)
        }
}
