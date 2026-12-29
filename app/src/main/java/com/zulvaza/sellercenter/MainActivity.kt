package com.zulvaza.sellercenter

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import com.zulvaza.sellercenter.ui.icons.Error
import com.zulvaza.sellercenter.ui.icons.Storefront
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.widthIn
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zulvaza.sellercenter.data.local.GuestLocalStore
import com.zulvaza.sellercenter.data.model.ProductDraft
import com.zulvaza.sellercenter.data.model.ProductItem
import com.zulvaza.sellercenter.data.model.VerificationStatus
import com.zulvaza.sellercenter.ui.components.AppLockPinOverlay
import com.zulvaza.sellercenter.ui.components.OfflineBanner
import com.zulvaza.sellercenter.ui.components.PinSetupModal
import com.zulvaza.sellercenter.ui.components.ShareProductBottomSheet
import com.zulvaza.sellercenter.ui.components.ShareStoreBottomSheet
import com.zulvaza.sellercenter.ui.components.SignedRemoteImage
import com.zulvaza.sellercenter.ui.components.copyToClipboard
import com.zulvaza.sellercenter.ui.components.diagonalOrangeRibbon
import com.zulvaza.sellercenter.ui.screens.AccountScreen
import com.zulvaza.sellercenter.ui.screens.AccountSubScreen
import com.zulvaza.sellercenter.ui.screens.AddEditProductScreen
import com.zulvaza.sellercenter.ui.screens.DashboardScreen
import com.zulvaza.sellercenter.ui.screens.EditStoreSheetContent
import com.zulvaza.sellercenter.ui.screens.LoginScreen
import com.zulvaza.sellercenter.ui.screens.NotificationsScreen
import com.zulvaza.sellercenter.ui.screens.ProductDetailView
import com.zulvaza.sellercenter.ui.screens.ProductsScreen
import com.zulvaza.sellercenter.ui.screens.SignUpScreen
import com.zulvaza.sellercenter.ui.screens.SplashScreen
import com.zulvaza.sellercenter.ui.screens.StoreProfileScreen
import com.zulvaza.sellercenter.ui.screens.VerificationScreen
import com.zulvaza.sellercenter.ui.state.MainTab
import com.zulvaza.sellercenter.ui.state.RootDestination
import com.zulvaza.sellercenter.ui.state.SellerUiState
import com.zulvaza.sellercenter.ui.state.SellerViewModel
import com.zulvaza.sellercenter.ui.theme.ErrorRed
import com.zulvaza.sellercenter.ui.theme.SuccessGreen
import com.zulvaza.sellercenter.ui.theme.ZulvazaOrange
import com.zulvaza.sellercenter.ui.theme.ZulvazaSellerTheme
import com.zulvaza.sellercenter.util.ApkUpdateUiState
import com.zulvaza.sellercenter.util.BiometricAuthHelper
import com.zulvaza.sellercenter.util.BiometricAvailability
import com.zulvaza.sellercenter.util.Formatters
import com.zulvaza.sellercenter.util.NotificationHelper
import com.zulvaza.sellercenter.util.configureAppCheck
import kotlinx.coroutines.delay

class MainActivity : FragmentActivity() {

    private val viewModel: SellerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        viewModel.handleDeepLink(Formatters.parseDeepLink(intent?.data))
        viewModel.handleNotificationPath(intent?.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_PATH))

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val updateState by viewModel.updateState.collectAsStateWithLifecycle()
            val rootContext = LocalContext.current
            var initialPermissionRequested by remember { mutableStateOf(false) }
            var systemNotificationsReady by remember {
                mutableStateOf(NotificationHelper.areSystemNotificationsReady(rootContext))
            }
            var openSettingsIfDenied by remember { mutableStateOf(false) }

            val notificationPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                viewModel.markPermissionsPromptCompleted()
                systemNotificationsReady = NotificationHelper.areSystemNotificationsReady(rootContext)
                if (granted) {
                    openSettingsIfDenied = false
                    viewModel.onNotificationPermissionGranted()
                } else if (openSettingsIfDenied) {
                    openSettingsIfDenied = false
                    val canAskAgain = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ActivityCompat.shouldShowRequestPermissionRationale(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                    if (!canAskAgain) {
                        NotificationHelper.openAppNotificationSettings(rootContext)
                    }
                }
            }

            val requestEnableSystemNotifications: () -> Unit = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !NotificationHelper.hasNotificationPermission(rootContext)
                ) {
                    openSettingsIfDenied = true
                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    NotificationHelper.openAppNotificationSettings(rootContext)
                }
            }

            LaunchedEffect(state.rootDestination, state.permissionsPromptCompleted) {
                if (!state.permissionsPromptCompleted &&
                    !initialPermissionRequested &&
                    state.rootDestination != RootDestination.SPLASH
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val alreadyGranted = ContextCompat.checkSelfPermission(
                            rootContext,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (alreadyGranted) {
                            viewModel.markPermissionsPromptCompleted()
                            viewModel.onNotificationPermissionGranted()
                        } else {
                            initialPermissionRequested = true
                            openSettingsIfDenied = false
                            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    } else {
                        viewModel.markPermissionsPromptCompleted()
                        viewModel.onNotificationPermissionGranted()
                    }
                }
            }

            LaunchedEffect(state.toast?.id) {
                if (state.toast != null) {
                    delay(3200)
                    viewModel.clearToast()
                }
            }

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                val prevReady = systemNotificationsReady
                val nowReady = NotificationHelper.areSystemNotificationsReady(rootContext)
                systemNotificationsReady = nowReady
                viewModel.refreshUpdateInstallPermission(rootContext)
                viewModel.onAppForegrounded()
                if (!prevReady && nowReady && state.session != null) {
                    viewModel.onNotificationPermissionGranted()
                }
            }

            LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
                viewModel.onAppBackgrounded()
            }

            var homeLightOverlayOpen by remember { mutableStateOf(false) }
            val isAppDark = when (state.themeMode) {
                com.zulvaza.sellercenter.ui.theme.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                com.zulvaza.sellercenter.ui.theme.ThemeMode.LIGHT -> false
                com.zulvaza.sellercenter.ui.theme.ThemeMode.DARK -> true
            }
            val darkStatusBarIcons = when {
                isAppDark -> false
                state.rootDestination == RootDestination.MAIN &&
                    state.activeTab == MainTab.HOME &&
                    !state.isAppLocked &&
                    !state.showPinSetupPrompt &&
                    !homeLightOverlayOpen -> false
                else -> true
            }

            ZulvazaSellerTheme(
                themeMode = state.themeMode,
                themePreset = state.themePreset,
                darkStatusBarIcons = darkStatusBarIcons
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OfflineBanner(isOnline = if (state.isGuestMode) true else state.isOnline)
                        Box(modifier = Modifier.weight(1f)) {
                            ZulvazaRootContent(
                                state = state,
                                updateState = updateState,
                                viewModel = viewModel,
                                systemNotificationsReady = systemNotificationsReady,
                                onEnableSystemNotifications = requestEnableSystemNotifications,
                                onOverlayOpenChange = { homeLightOverlayOpen = it }
                            )
                        }
                    }

                    // Floating Toast Banner
                    AnimatedVisibility(
                        visible = state.toast != null,
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        val toast = state.toast
                        if (toast != null) {
                            Surface(
                                color = if (toast.isError) ErrorRed else SuccessGreen,
                                contentColor = Color.White,
                                shape = RoundedCornerShape(16.dp),
                                shadowElevation = 8.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (toast.isError) Icons.Default.Error else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = toast.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleDeepLink(Formatters.parseDeepLink(intent.data))
        viewModel.handleNotificationPath(intent.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_PATH))
    }
}

@Composable
private fun ZulvazaRootContent(
    state: SellerUiState,
    updateState: ApkUpdateUiState,
    viewModel: SellerViewModel,
    systemNotificationsReady: Boolean,
    onEnableSystemNotifications: () -> Unit,
    onOverlayOpenChange: (Boolean) -> Unit
) {
    when (state.rootDestination) {
        RootDestination.SPLASH -> {
            SplashScreen(
                currentStep = state.splashStep,
                statusText = state.splashStatusText
            )
        }
        RootDestination.SIGNUP -> {
            SignUpScreen(
                otpPendingEmail = state.otpPendingEmail,
                authErrorMessage = state.authErrorMessage,
                otpErrorNonce = state.otpErrorNonce,
                isBusy = state.isBusy,
                onClearAuthError = viewModel::clearAuthError,
                onSignUp = viewModel::signUp,
                onVerifyOtp = viewModel::verifySignupOtp,
                onResendOtp = viewModel::resendSignupOtp,
                onCancelOtp = viewModel::clearOtpPending,
                onGoToLogin = { viewModel.navigateRoot(RootDestination.LOGIN) },
                onBack = { viewModel.navigateRoot(RootDestination.LOGIN) }
            )
        }
        RootDestination.WELCOME, RootDestination.LOGIN -> {
            LoginScreen(
                requiresMfa = state.pendingMfaSession != null,
                loginVerifyEmail = state.loginVerifyEmail,
                loginVerifyCodeSent = state.loginVerifyCodeSent,
                loginVerifyServerError = state.loginVerifyServerError,
                loginVerifyOtpErrorNonce = state.loginVerifyOtpErrorNonce,
                loginVerifyResendCooldownNonce = state.loginVerifyResendCooldownNonce,
                loginLockedUntilEpochMs = state.loginLockedUntilEpochMs,
                recoveryStep = state.recoveryStep,
                recoveryEmail = state.recoveryEmail,
                recoveryErrorMessage = state.recoveryErrorMessage,
                recoveryOtpErrorNonce = state.recoveryOtpErrorNonce,
                authErrorMessage = state.authErrorMessage,
                isBusy = state.isBusy,
                onClearAuthError = viewModel::clearAuthError,
                onLogin = viewModel::signIn,
                onVerifyLoginEmailOtp = viewModel::verifyLoginEmailOtp,
                onResendLoginEmailOtp = viewModel::resendLoginEmailOtp,
                onCancelLoginEmailVerify = viewModel::cancelLoginEmailVerification,
                onOpenForgotPassword = viewModel::openForgotPassword,
                onSendPasswordReset = viewModel::sendPasswordResetOtp,
                onVerifyRecoveryOtp = viewModel::verifyRecoveryOtpCode,
                onResendRecoveryOtp = viewModel::resendPasswordResetOtp,
                onSaveRecoveredPassword = viewModel::saveRecoveredPassword,
                onChangeRecoveryEmail = viewModel::changeRecoveryEmail,
                onCancelRecovery = viewModel::clearRecoveryPending,
                onVerifyMfa = viewModel::verifyLoginMfa,
                onRecoverWithBackupCode = viewModel::recoverWithBackupCode,
                onCancelMfa = viewModel::cancelLoginMfa,
                onGoToSignUp = { viewModel.navigateRoot(RootDestination.SIGNUP) },
                onContinueAsGuest = viewModel::enterGuestMode,
                onBack = {}
            )
        }
        RootDestination.VERIFICATION -> {
            VerificationScreen(
                verification = state.verification,
                store = state.store,
                cnicOcrState = state.cnicOcrState,
                canNavigateBack = state.isGuestMode || (state.openVerificationFromAccount &&
                    state.verification.status != VerificationStatus.UNSUBMITTED),
                isBusy = state.isBusy,
                usernameConflictNonce = state.usernameConflictNonce,
                resolveDocUrl = viewModel::resolveVerificationDocUrl,
                resolveFaceUrl = viewModel::resolveFacePhotoUrl,
                resolveStoreMedia = viewModel::resolveStoreMediaUrl,
                onUploadCnic = viewModel::uploadCnicCapture,
                onProcessCnicOcrBackground = viewModel::processUploadedCnicOcrInBackground,
                onVerifyCnicMatchWithBackend = viewModel::verifyIdentityMatchWithBackendOcr,
                onUploadFacePhoto = viewModel::uploadFacePhoto,
                onSaveBiometricToVault = viewModel::saveBiometricToVault,
                onSecureDeleteBiometrics = viewModel::secureDeleteLocalBiometrics,
                onUploadStoreMediaBytes = viewModel::uploadStoreMediaBytes,
                onCheckStoreUsername = viewModel::checkStoreUsername,
                onSubmit = viewModel::submitVerification,
                onToast = viewModel::showToast,
                onBack = viewModel::closeVerificationEditorToMain,
                onSignOut = if (state.isGuestMode) viewModel::exitGuestMode else viewModel::signOut
            )
        }
        RootDestination.MAIN -> {
            if (state.session != null && state.verification.status == VerificationStatus.UNSUBMITTED) {
                VerificationScreen(
                    verification = state.verification,
                    store = state.store,
                    cnicOcrState = state.cnicOcrState,
                    canNavigateBack = false,
                    isBusy = state.isBusy,
                    usernameConflictNonce = state.usernameConflictNonce,
                    resolveDocUrl = viewModel::resolveVerificationDocUrl,
                    resolveFaceUrl = viewModel::resolveFacePhotoUrl,
                    resolveStoreMedia = viewModel::resolveStoreMediaUrl,
                    onUploadCnic = viewModel::uploadCnicCapture,
                    onProcessCnicOcrBackground = viewModel::processUploadedCnicOcrInBackground,
                    onVerifyCnicMatchWithBackend = viewModel::verifyIdentityMatchWithBackendOcr,
                    onUploadFacePhoto = viewModel::uploadFacePhoto,
                    onSaveBiometricToVault = viewModel::saveBiometricToVault,
                    onSecureDeleteBiometrics = viewModel::secureDeleteLocalBiometrics,
                    onUploadStoreMediaBytes = viewModel::uploadStoreMediaBytes,
                    onCheckStoreUsername = viewModel::checkStoreUsername,
                    onSubmit = viewModel::submitVerification,
                    onToast = viewModel::showToast,
                    onBack = {},
                    onSignOut = viewModel::signOut
                )
            } else {
                MainSellerShell(
                    state = state,
                    updateState = updateState,
                    viewModel = viewModel,
                    systemNotificationsReady = systemNotificationsReady,
                    onEnableSystemNotifications = onEnableSystemNotifications,
                    onOverlayOpenChange = onOverlayOpenChange
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainSellerShell(
    state: SellerUiState,
    updateState: ApkUpdateUiState,
    viewModel: SellerViewModel,
    systemNotificationsReady: Boolean = true,
    onEnableSystemNotifications: () -> Unit = {},
    onOverlayOpenChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current

    var editingProduct by remember { mutableStateOf<ProductItem?>(null) }
    var resumingDraft by remember { mutableStateOf<ProductDraft?>(null) }
    var productFormResetKey by remember { mutableIntStateOf(0) }
    var dashboardDetailProduct by remember { mutableStateOf<ProductItem?>(null) }
    var sharingProduct by remember { mutableStateOf<ProductItem?>(null) }
    var showShareStoreSheet by remember { mutableStateOf(false) }
    var showEditStoreSheet by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var settingsInitialSubScreen by remember { mutableStateOf(AccountSubScreen.MENU) }

    val hasWhiteOverlay = showNotifications ||
        showSettings ||
        editingProduct != null ||
        resumingDraft != null ||
        dashboardDetailProduct != null

    LaunchedEffect(hasWhiteOverlay) {
        onOverlayOpenChange(hasWhiteOverlay)
    }

    DisposableEffect(Unit) {
        onDispose { onOverlayOpenChange(false) }
    }

    LaunchedEffect(state.openStoreProfileRequest) {
        if (state.openStoreProfileRequest) {
            viewModel.selectTab(MainTab.MY_STORE)
            viewModel.consumeStoreProfileRequest()
        }
    }

    LaunchedEffect(state.openNotificationsRequest) {
        if (state.openNotificationsRequest) {
            showSettings = false
            showNotifications = true
            viewModel.consumeOpenNotificationsRequest()
        }
    }

    LaunchedEffect(state.openSettingsRouteRequest) {
        when (state.openSettingsRouteRequest) {
            "verification" -> {
                showNotifications = false
                settingsInitialSubScreen = AccountSubScreen.VERIFICATION
                showSettings = true
                viewModel.consumeOpenSettingsRouteRequest()
            }
            "devices" -> {
                showNotifications = false
                settingsInitialSubScreen = AccountSubScreen.SECURITY_DEVICES
                showSettings = true
                viewModel.consumeOpenSettingsRouteRequest()
            }
            "app_update" -> {
                showNotifications = false
                settingsInitialSubScreen = AccountSubScreen.APP_UPDATE
                showSettings = true
                viewModel.consumeOpenSettingsRouteRequest()
            }
        }
    }

    LaunchedEffect(updateState.pendingAutoInstallPrompt) {
        if (updateState.pendingAutoInstallPrompt) {
            viewModel.consumeAutoInstallPrompt(context)
        }
    }

    BackHandler(enabled = state.activeTab != MainTab.HOME) {
        if (state.activeTab == MainTab.ADD_PRODUCT) {
            viewModel.selectTab(MainTab.PRODUCTS)
        } else {
            viewModel.selectTab(MainTab.HOME)
        }
    }

    if (state.isAppLocked) {
        AppLockPinOverlay(
            isBiometricEnabled = state.isAppBiometricEnabled,
            biometricAvailability = state.biometricAvailability,
            onVerifyPin = { entered, onResult ->
                viewModel.unlockAppWithPin(entered) { onResult(false) }
            },
            onBiometricUnlock = viewModel::unlockAppWithBiometric,
            onSignOutFallback = if (state.isGuestMode) viewModel::exitGuestMode else viewModel::signOut
        )
        return
    }

    if (state.showPinSetupPrompt) {
        PinSetupModal(
            allowSkip = true,
            biometricAvailability = state.biometricAvailability,
            initialBiometricEnabled = state.biometricAvailability == BiometricAvailability.READY,
            onOpenBiometricSettings = { BiometricAuthHelper.openBiometricEnrollSettings(context) },
            onCompleted = { pin, bioEnabled -> viewModel.setupAppPin(pin, enableBiometric = bioEnabled) },
            onDismiss = viewModel::dismissPinSetupPrompt
        )
    }

    val activeSharingProduct = sharingProduct
    if (activeSharingProduct != null) {
        ShareProductBottomSheet(
            product = activeSharingProduct,
            onDismiss = { sharingProduct = null },
            onCopied = { msg -> viewModel.showToast(msg) }
        )
    }

    if (showShareStoreSheet) {
        ShareStoreBottomSheet(
            store = state.store,
            onDismiss = { showShareStoreSheet = false },
            onCopied = { msg -> viewModel.showToast(msg) }
        )
    }

    if (showEditStoreSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEditStoreSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            containerColor = MaterialTheme.colorScheme.background
        ) {
            EditStoreSheetContent(
                initialStore = state.store,
                isBusy = state.isBusy,
                usernameConflictNonce = state.usernameConflictNonce,
                onCheckStoreUsername = viewModel::checkStoreUsername,
                onSaveStore = { updated, onDone ->
                    viewModel.saveStore(updated) {
                        onDone()
                        showEditStoreSheet = false
                    }
                },
                onToast = viewModel::showToast,
                onDismiss = { showEditStoreSheet = false }
            )
        }
    }

    if (!state.recoveryNoticeMessage.isNullOrBlank() && !showSettings) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = viewModel::dismissRecoveryNotice,
            title = { Text("Authenticator Removed") },
            text = { Text(state.recoveryNoticeMessage) },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = {
                        viewModel.dismissRecoveryNotice()
                        settingsInitialSubScreen = AccountSubScreen.SECURITY_TWO_FACTOR
                        showSettings = true
                    }
                ) {
                    Text("Set Up Authenticator")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = viewModel::dismissRecoveryNotice
                ) {
                    Text("Later")
                }
            }
        )
    }

    // Full-screen Notifications Center overlay
    if (showNotifications) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            NotificationsScreen(
                notifications = state.notifications,
                isLoading = state.isNotificationsLoading,
                isActionBusy = state.isNotificationActionBusy,
                errorMessage = state.notificationsError,
                systemNotificationsReady = systemNotificationsReady,
                onEnableSystemNotifications = onEnableSystemNotifications,
                onRefresh = { viewModel.refreshServerNotifications(silent = false) },
                onMarkRead = { ids -> viewModel.markNotificationsRead(ids) },
                onMarkAllRead = { viewModel.markAllNotificationsRead() },
                onDeleteNotifications = { ids -> viewModel.deleteNotifications(ids) },
                onClearAll = { viewModel.clearAllNotifications() },
                onNotificationClick = { item ->
                    viewModel.markServerNotificationRead(item.id)
                    val safePath = NotificationHelper.sanitizeAllowlistedPath(item.path)
                    when (safePath) {
                        "/products" -> {
                            showNotifications = false
                            viewModel.selectTab(MainTab.PRODUCTS)
                        }
                        "/settings/verification" -> {
                            showNotifications = false
                            settingsInitialSubScreen = AccountSubScreen.VERIFICATION
                            showSettings = true
                        }
                        "/settings/devices" -> {
                            showNotifications = false
                            settingsInitialSubScreen = AccountSubScreen.SECURITY_DEVICES
                            showSettings = true
                        }
                        "/app-update" -> {
                            showNotifications = false
                            viewModel.handleNotificationPath("/app-update")
                        }
                        else -> Unit
                    }
                },
                onBack = { showNotifications = false }
            )
        }
        return
    }

    // Full-screen Settings overlay
    if (showSettings) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            AccountScreen(
                session = state.session,
                verification = state.verification,
                store = state.store,
                mfaFactors = state.mfaFactors,
                mfaEnrollment = state.mfaEnrollment,
                activeDevices = state.activeDevices,
                securityState = state.securityState,
                isSecurityLoading = state.isSecurityLoading,
                securityError = state.securityError,
                oneTimeBackupCodes = state.oneTimeBackupCodes,
                recoveryNoticeMessage = state.recoveryNoticeMessage,
                hasAppPin = state.hasAppPin,
                isAppPinEnabled = state.isAppPinEnabled,
                isAppBiometricEnabled = state.isAppBiometricEnabled,
                biometricAvailability = state.biometricAvailability,
                isBusy = state.isBusy,
                isDevicesRefreshing = state.isDevicesRefreshing,
                initialSubScreen = settingsInitialSubScreen,
                resolveStoreMedia = viewModel::resolveStoreMediaUrl,
                resolveDocUrl = viewModel::resolveVerificationDocUrl,
                resolveFaceUrl = viewModel::resolveFacePhotoUrl,
                onOpenVerificationEditor = {
                    showSettings = false
                    viewModel.openVerificationEditor()
                },
                onSetupAppPin = { pin, bioEnabled, onDone ->
                    viewModel.setupAppPin(pin, enableBiometric = bioEnabled, onDone = onDone)
                },
                onToggleAppPinWithCurrentPin = viewModel::toggleAppPinWithCurrentPin,
                onToggleAppBiometric = viewModel::setAppBiometricEnabled,
                onDeleteAppPinWithCurrentPin = viewModel::deleteAppPinWithCurrentPin,
                onRequestPasswordOtp = viewModel::requestPasswordChangeOtp,
                onConfirmPasswordChange = viewModel::confirmPasswordChangeWithOtp,
                onStartTotpEnroll = viewModel::startTotpEnrollment,
                onConfirmTotpEnroll = viewModel::confirmTotpEnrollment,
                onCancelTotpEnroll = viewModel::cancelTotpEnrollment,
                onDisableTotp = viewModel::disableTotpWithCode,
                onLoadSecurity = { viewModel.loadSellerSecurity(silent = false) },
                onGenerateBackupCodes = { viewModel.generateBackupCodes() },
                onClearBackupCodes = viewModel::clearOneTimeBackupCodes,
                onDismissRecoveryNotice = viewModel::dismissRecoveryNotice,
                onRefreshDevices = viewModel::refreshActiveDevices,
                onLogoutOtherDevices = { viewModel.logoutOtherDevices() },
                onRemoveDevice = viewModel::removeDeviceSession,
                updateState = updateState,
                onCheckForUpdate = { force -> viewModel.checkForAppUpdate(force) },
                onDownloadUpdate = viewModel::startAppUpdateDownload,
                onCancelUpdateDownload = viewModel::cancelAppUpdateDownload,
                onRetryUpdateDownload = viewModel::retryAppUpdateDownload,
                onInstallUpdate = { viewModel.installDownloadedAppUpdate(context) },
                onToggleAutoDownloadUpdates = viewModel::setAutoDownloadUpdates,
                themeMode = state.themeMode,
                themePreset = state.themePreset,
                onSetThemeMode = viewModel::setThemeMode,
                onSetThemePreset = viewModel::setThemePreset,
                isGuestMode = state.isGuestMode,
                guestStorageBytes = state.guestStorageBytes,
                onClearGuestData = viewModel::clearGuestDataAndReset,
                onSignOut = if (state.isGuestMode) viewModel::exitGuestMode else viewModel::signOut,
                onToast = viewModel::showToast,
                onBack = {
                    showSettings = false
                    settingsInitialSubScreen = AccountSubScreen.MENU
                }
            )
        }
        return
    }

    // Full-screen overlay editors/views inside authenticated shell
    if (editingProduct != null || resumingDraft != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            AddEditProductScreen(
                editingProduct = editingProduct,
                resumingDraft = resumingDraft,
                sellerId = if (state.isGuestMode) GuestLocalStore.GUEST_SELLER_ID else state.session?.userId.orEmpty(),
                verificationStatus = if (state.isGuestMode) VerificationStatus.APPROVED else state.verification.status,
                isBusy = state.isBusy,
                categories = state.marketplaceCategories,
                subcategories = state.marketplaceSubcategories,
                isCategoriesLoading = state.isCategoriesLoading,
                categoriesLoaded = state.categoriesLoaded,
                categoriesError = state.categoriesError,
                onLoadCategories = viewModel::loadMarketplaceCategories,
                resolveImageUrl = viewModel::resolveProductImageUrl,
                resolveVideoUrl = viewModel::resolveProductVideoUrl,
                onUploadImage = viewModel::uploadProductImage,
                onUploadVideo = viewModel::uploadProductVideo,
                onSaveDraft = viewModel::saveOrAutosaveDraft,
                onSubmitProduct = { ep, name, cat, subcat, price, stock, desc, imgs, vid, attrs, draftId ->
                    viewModel.submitProduct(
                        editingProduct = ep,
                        name = name,
                        category = cat,
                        subcategory = subcat,
                        price = price,
                        stock = stock,
                        description = desc,
                        imagePaths = imgs,
                        videoPath = vid,
                        attributes = attrs,
                        draftIdToDelete = draftId
                    ) {
                        editingProduct = null
                        resumingDraft = null
                        viewModel.selectTab(MainTab.PRODUCTS)
                    }
                },
                onOpenVerification = {
                    editingProduct = null
                    resumingDraft = null
                    viewModel.openVerificationEditor()
                },
                onToast = viewModel::showToast,
                onBack = {
                    editingProduct = null
                    resumingDraft = null
                }
            )
        }
        return
    }

    val activeDashboardDetail = dashboardDetailProduct
    if (activeDashboardDetail != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            ProductDetailView(
                product = activeDashboardDetail,
                resolveImageUrl = viewModel::resolveProductImageUrl,
                resolveVideoUrl = viewModel::resolveProductVideoUrl,
                onBack = { dashboardDetailProduct = null },
                onEdit = {
                    editingProduct = activeDashboardDetail
                    dashboardDetailProduct = null
                },
                onShare = { sharingProduct = activeDashboardDetail },
                onCopyCode = { code ->
                    copyToClipboard(context, "Product ID", code)
                    viewModel.showToast("Product ID $code copied")
                }
            )
        }
        return
    }

    val storeDisplayName = state.store?.shopName?.takeIf { it.isNotBlank() }
        ?: state.verification.details.fullName.takeIf { it.isNotBlank() }
        ?: state.session?.email?.substringBefore("@")
        ?: if (state.isGuestMode) "Guest Store" else "Seller Store"
    val storeLogoUrl = viewModel.resolveStoreMediaUrl(state.store?.logoPath)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (state.activeTab == MainTab.HOME) {
                    Modifier.diagonalOrangeRibbon()
                } else {
                    Modifier.background(MaterialTheme.colorScheme.background)
                }
            )
    ) {
        val useRail = maxWidth >= 720.dp
        val isHome = state.activeTab == MainTab.HOME

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isHome) Modifier else Modifier.statusBarsPadding())
        ) {
            // Show Top App Bar ONLY on Home tab (Design 4 Orange Diagonal Ribbon header)
            if (isHome) {
                SellerTopAppBar(
                    storeName = storeDisplayName,
                    storeLogoUrl = storeLogoUrl,
                    isGuestMode = state.isGuestMode,
                    verificationStatus = state.verification.status,
                    productCount = state.products.size,
                    unreadNotificationCount = state.unreadNotificationCount,
                    onMyStoreClick = { viewModel.selectTab(MainTab.MY_STORE) },
                    onNotificationsClick = {
                        if (state.isGuestMode) {
                            viewModel.showToast("Guest Mode is offline — sign in for notifications")
                        } else {
                            showNotifications = true
                        }
                    },
                    onSettingsClick = {
                        viewModel.refreshGuestStorageUsage()
                        settingsInitialSubScreen = AccountSubScreen.MENU
                        showSettings = true
                    }
                )
            }

            Surface(
                shape = if (isHome) {
                    RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                } else {
                    RoundedCornerShape(0.dp)
                },
                color = MaterialTheme.colorScheme.background,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        Row(modifier = Modifier.fillMaxHeight()) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Spacer(modifier = Modifier.height(16.dp))
                                val railColors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val homeSelected = state.activeTab == MainTab.HOME
                                NavigationRailItem(
                                    selected = homeSelected,
                                    onClick = { viewModel.selectTab(MainTab.HOME) },
                                    icon = {
                                        Icon(
                                            painter = painterResource(
                                                id = if (homeSelected) R.drawable.ic_nav_home_filled else R.drawable.ic_nav_home_outlined
                                            ),
                                            contentDescription = "Home",
                                            modifier = Modifier.size(24.dp)
                                        )
                                    },
                                    alwaysShowLabel = false,
                                    colors = railColors,
                                    modifier = Modifier.testTag("rail_home")
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                val productsSelected = state.activeTab == MainTab.PRODUCTS || state.activeTab == MainTab.ADD_PRODUCT
                                NavigationRailItem(
                                    selected = productsSelected,
                                    onClick = { viewModel.selectTab(MainTab.PRODUCTS) },
                                    icon = {
                                        Icon(
                                            painter = painterResource(
                                                id = if (productsSelected) R.drawable.ic_nav_products_filled else R.drawable.ic_nav_products_outlined
                                            ),
                                            contentDescription = "Products",
                                            modifier = Modifier.size(24.dp)
                                        )
                                    },
                                    alwaysShowLabel = false,
                                    colors = railColors,
                                    modifier = Modifier.testTag("rail_products")
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(1.dp)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (state.activeTab) {
                            MainTab.HOME -> DashboardScreen(
                                verification = state.verification,
                                products = state.products,
                                isDataLoading = state.isDataLoading,
                                resolveProductImage = viewModel::resolveProductImageUrl,
                                onAddProduct = { viewModel.selectTab(MainTab.ADD_PRODUCT) },
                                onOpenProducts = { viewModel.selectTab(MainTab.PRODUCTS) },
                                onFixVerification = viewModel::openVerificationEditor,
                                onOpenProductDetail = { p -> dashboardDetailProduct = p },
                                onQuickRestock = viewModel::quickAdjustStock,
                                onOpenStore = { viewModel.selectTab(MainTab.MY_STORE) },
                                onOpenSettings = {
                                    settingsInitialSubScreen = AccountSubScreen.MENU
                                    showSettings = true
                                },
                                updateState = updateState,
                                onOpenAppUpdates = {
                                    settingsInitialSubScreen = AccountSubScreen.APP_UPDATE
                                    showSettings = true
                                    viewModel.checkForAppUpdate()
                                }
                            )
                            MainTab.PRODUCTS -> ProductsScreen(
                                products = state.products,
                                drafts = state.drafts,
                                resolveImageUrl = viewModel::resolveProductImageUrl,
                                resolveVideoUrl = viewModel::resolveProductVideoUrl,
                                onAddProduct = { viewModel.selectTab(MainTab.ADD_PRODUCT) },
                                onEditProduct = { p -> editingProduct = p },
                                onAdjustStock = viewModel::quickAdjustStock,
                                onDeleteProduct = viewModel::deleteProduct,
                                onResumeDraft = { d -> resumingDraft = d },
                                onDeleteDraft = viewModel::deleteDraft,
                                onToast = { msg -> viewModel.showToast(msg) }
                            )
                            MainTab.ADD_PRODUCT -> AddEditProductScreen(
                                editingProduct = null,
                                resumingDraft = null,
                                sellerId = if (state.isGuestMode) GuestLocalStore.GUEST_SELLER_ID else state.session?.userId.orEmpty(),
                                verificationStatus = if (state.isGuestMode) VerificationStatus.APPROVED else state.verification.status,
                                isBusy = state.isBusy,
                                formResetKey = productFormResetKey,
                                categories = state.marketplaceCategories,
                                subcategories = state.marketplaceSubcategories,
                                isCategoriesLoading = state.isCategoriesLoading,
                                categoriesLoaded = state.categoriesLoaded,
                                categoriesError = state.categoriesError,
                                onLoadCategories = viewModel::loadMarketplaceCategories,
                                resolveImageUrl = viewModel::resolveProductImageUrl,
                                resolveVideoUrl = viewModel::resolveProductVideoUrl,
                                onUploadImage = viewModel::uploadProductImage,
                                onUploadVideo = viewModel::uploadProductVideo,
                                onSaveDraft = viewModel::saveOrAutosaveDraft,
                                onSubmitProduct = { ep, name, cat, subcat, price, stock, desc, imgs, vid, attrs, draftId ->
                                    viewModel.submitProduct(
                                        editingProduct = ep,
                                        name = name,
                                        category = cat,
                                        subcategory = subcat,
                                        price = price,
                                        stock = stock,
                                        description = desc,
                                        imagePaths = imgs,
                                        videoPath = vid,
                                        attributes = attrs,
                                        draftIdToDelete = draftId
                                    ) {
                                        productFormResetKey++
                                        viewModel.selectTab(MainTab.PRODUCTS)
                                    }
                                },
                                onOpenVerification = viewModel::openVerificationEditor,
                                onToast = viewModel::showToast,
                                onBack = { viewModel.selectTab(MainTab.PRODUCTS) }
                            )
                            MainTab.MY_STORE -> StoreProfileScreen(
                                store = state.store,
                                verification = state.verification,
                                products = state.products,
                                resolveStoreMedia = viewModel::resolveStoreMediaUrl,
                                resolveProductImage = viewModel::resolveProductImageUrl,
                                onUploadStoreMediaBytes = viewModel::uploadStoreMediaBytes,
                                onSaveStoreMedia = viewModel::saveStoreMediaOnly,
                                onDeleteStoreMedia = viewModel::removeStoreMedia,
                                onEditStore = { showEditStoreSheet = true },
                                onShareStore = { showShareStoreSheet = true },
                                onOpenProductDetail = { p -> dashboardDetailProduct = p },
                                onBack = { viewModel.selectTab(MainTab.HOME) },
                                onToast = viewModel::showToast
                            )
                        }

                        // Floating transparent pill Bottom Navigation (Home & Products — icons only)
                        if (!useRail && state.activeTab != MainTab.MY_STORE && state.activeTab != MainTab.ADD_PRODUCT) {
                            SellerBottomNavBar(
                                activeTab = state.activeTab,
                                onSelectTab = viewModel::selectTab,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 14.dp, start = 24.dp, end = 24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerTopAppBar(
    storeName: String,
    storeLogoUrl: String?,
    isGuestMode: Boolean = false,
    verificationStatus: VerificationStatus,
    productCount: Int,
    unreadNotificationCount: Int,
    onMyStoreClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onMyStoreClick)
                    .padding(vertical = 4.dp, horizontal = 2.dp)
                    .testTag("topbar_logo")
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(46.dp)
                ) {
                    if (!storeLogoUrl.isNullOrBlank()) {
                        SignedRemoteImage(
                            url = storeLogoUrl,
                            contentDescription = "My Store",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = "My Store",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = storeName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("topbar_title")
                    )
                    Text(
                        text = if (isGuestMode) "Guest • Local Store ›" else "My Store ›",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("topbar_notifications_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotificationCount > 0) {
                                        Badge(
                                            containerColor = Color.White,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        ) {
                                            Text(
                                                text = if (unreadNotificationCount > 99) "99+" else unreadNotificationCount.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = "Notifications",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("topbar_settings_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerBottomNavBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outline
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        color = surface.copy(alpha = 0.78f),
        shape = CircleShape,
        border = BorderStroke(1.dp, outline.copy(alpha = 0.42f)),
        shadowElevation = 14.dp,
        tonalElevation = 0.dp,
        modifier = modifier.widthIn(min = 188.dp, max = 240.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SellerBottomNavItem(
                contentDescription = "Home",
                selected = activeTab == MainTab.HOME,
                primary = primary,
                muted = muted,
                testTag = "nav_home",
                onClick = { onSelectTab(MainTab.HOME) },
                icon = { selected, tint ->
                    Icon(
                        painter = painterResource(
                            id = if (selected) R.drawable.ic_nav_home_filled else R.drawable.ic_nav_home_outlined
                        ),
                        contentDescription = "Home",
                        tint = tint,
                        modifier = Modifier.size(25.dp)
                    )
                },
                modifier = Modifier.weight(1f)
            )

            SellerBottomNavItem(
                contentDescription = "Products",
                selected = activeTab == MainTab.PRODUCTS || activeTab == MainTab.ADD_PRODUCT,
                primary = primary,
                muted = muted,
                testTag = "nav_products",
                onClick = { onSelectTab(MainTab.PRODUCTS) },
                icon = { selected, tint ->
                    Icon(
                        painter = painterResource(
                            id = if (selected) R.drawable.ic_nav_products_filled else R.drawable.ic_nav_products_outlined
                        ),
                        contentDescription = "Products",
                        tint = tint,
                        modifier = Modifier.size(25.dp)
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SellerBottomNavItem(
    contentDescription: String,
    selected: Boolean,
    primary: Color,
    muted: Color,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable (Boolean, Color) -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) primary else muted,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_icon_color_$contentDescription"
    )
    val pillColor by animateColorAsState(
        targetValue = if (selected) primary.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_pill_color_$contentDescription"
    )
    val pillBorderColor by animateColorAsState(
        targetValue = if (selected) primary.copy(alpha = 0.28f) else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_pill_border_$contentDescription"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 16.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_dot_width_$contentDescription"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 76.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .background(pillColor)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color.Transparent,
            shape = CircleShape,
            border = BorderStroke(1.dp, pillBorderColor),
            modifier = Modifier.matchParentSize()
        ) {}
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            icon(selected, contentColor)
            if (indicatorWidth > 0.dp) {
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(indicatorWidth)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(primary)
                )
            }
        }
    }
}

