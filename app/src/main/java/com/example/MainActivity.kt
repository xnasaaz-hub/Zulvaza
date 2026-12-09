package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ProductDraft
import com.example.data.model.ProductItem
import com.example.data.model.VerificationStatus
import com.example.ui.components.AppLockPinOverlay
import com.example.ui.components.OfflineBanner
import com.example.ui.components.PinSetupModal
import com.example.ui.components.ShareProductBottomSheet
import com.example.ui.components.ShareStoreBottomSheet
import com.example.ui.components.SignedRemoteImage
import com.example.ui.components.copyToClipboard
import com.example.ui.components.diagonalOrangeRibbon
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AccountSubScreen
import com.example.ui.screens.AddEditProductScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EditStoreSheetContent
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProductDetailView
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.SignUpScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StoreProfileScreen
import com.example.ui.screens.VerificationScreen
import com.example.ui.state.MainTab
import com.example.ui.state.RootDestination
import com.example.ui.state.SellerUiState
import com.example.ui.state.SellerViewModel
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.ZulvazaOrange
import com.example.ui.theme.ZulvazaSellerTheme
import com.example.util.ApkUpdateUiState
import com.example.util.Formatters
import com.example.util.NotificationHelper
import com.example.util.configureAppCheck
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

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
            var showNotificationRationaleDialog by remember { mutableStateOf(false) }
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

            LaunchedEffect(state.rootDestination, state.session, state.permissionsPromptCompleted) {
                if (!state.permissionsPromptCompleted &&
                    state.rootDestination != RootDestination.SPLASH &&
                    state.session != null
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
                            showNotificationRationaleDialog = true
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
                viewModel.onAppForegrounded()
                if (!prevReady && nowReady && state.session != null) {
                    viewModel.onNotificationPermissionGranted()
                }
            }

            LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
                viewModel.onAppBackgrounded()
            }

            var homeLightOverlayOpen by remember { mutableStateOf(false) }
            val darkStatusBarIcons = when {
                state.rootDestination == RootDestination.MAIN &&
                    state.activeTab == MainTab.HOME &&
                    !state.isAppLocked &&
                    !state.showPinSetupPrompt &&
                    !homeLightOverlayOpen -> false
                else -> true
            }

            ZulvazaSellerTheme(
                themeMode = state.themeMode,
                darkStatusBarIcons = darkStatusBarIcons
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OfflineBanner(isOnline = state.isOnline)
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

                    if (showNotificationRationaleDialog) {
                        AlertDialog(
                            onDismissRequest = {
                                showNotificationRationaleDialog = false
                                viewModel.markPermissionsPromptCompleted()
                            },
                            title = { Text("Enable Seller Notifications") },
                            text = {
                                Text(
                                    "Allow notifications so you receive real-time alerts for KYC verification decisions, product approvals or rejections, new device logins, and Seller Center app updates. Delivery depends on internet access, Google Play Services, and device battery settings; selecting Force Stop in Android Settings stops background delivery until reopened."
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showNotificationRationaleDialog = false
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            viewModel.markPermissionsPromptCompleted()
                                            viewModel.onNotificationPermissionGranted()
                                        }
                                    },
                                    modifier = Modifier.testTag("enable_notifications_button")
                                ) {
                                    Text("Allow Notifications")
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        showNotificationRationaleDialog = false
                                        viewModel.markPermissionsPromptCompleted()
                                    },
                                    modifier = Modifier.testTag("skip_notifications_button")
                                ) {
                                    Text("Not Now")
                                }
                            }
                        )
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
                recoveryStep = state.recoveryStep,
                recoveryEmail = state.recoveryEmail,
                recoveryErrorMessage = state.recoveryErrorMessage,
                authErrorMessage = state.authErrorMessage,
                isBusy = state.isBusy,
                onClearAuthError = viewModel::clearAuthError,
                onLogin = viewModel::signIn,
                onOpenForgotPassword = viewModel::openForgotPassword,
                onSendPasswordReset = viewModel::sendPasswordResetOtp,
                onVerifyRecoveryOtp = viewModel::verifyRecoveryOtpCode,
                onResendRecoveryOtp = viewModel::resendPasswordResetOtp,
                onSaveRecoveredPassword = viewModel::saveRecoveredPassword,
                onChangeRecoveryEmail = viewModel::changeRecoveryEmail,
                onCancelRecovery = viewModel::clearRecoveryPending,
                onVerifyMfa = viewModel::verifyLoginMfa,
                onCancelMfa = viewModel::cancelLoginMfa,
                onGoToSignUp = { viewModel.navigateRoot(RootDestination.SIGNUP) },
                onBack = {}
            )
        }
        RootDestination.VERIFICATION -> {
            VerificationScreen(
                verification = state.verification,
                store = state.store,
                cnicOcrState = state.cnicOcrState,
                canNavigateBack = state.openVerificationFromAccount &&
                    state.verification.status != VerificationStatus.UNSUBMITTED,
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
                onRunFaceMatch = viewModel::runFaceMatchingIfReady,
                onResetFaceMatch = viewModel::resetFaceMatchState,
                onSecureDeleteBiometrics = viewModel::secureDeleteLocalBiometrics,
                onUploadStoreMediaBytes = viewModel::uploadStoreMediaBytes,
                onCheckStoreUsername = viewModel::checkStoreUsername,
                onSubmit = viewModel::submitVerification,
                onToast = viewModel::showToast,
                onBack = viewModel::closeVerificationEditorToMain,
                onSignOut = viewModel::signOut
            )
        }
        RootDestination.MAIN -> {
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

    BackHandler(enabled = state.activeTab != MainTab.HOME) {
        viewModel.selectTab(MainTab.HOME)
    }

    if (state.isAppLocked) {
        AppLockPinOverlay(
            onVerifyPin = { entered, onResult ->
                viewModel.unlockAppWithPin(entered) { onResult(false) }
            },
            onSignOutFallback = viewModel::signOut
        )
        return
    }

    if (state.showPinSetupPrompt) {
        PinSetupModal(
            allowSkip = true,
            onCompleted = { pin -> viewModel.setupAppPin(pin) },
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
                errorMessage = state.notificationsError,
                systemNotificationsReady = systemNotificationsReady,
                onEnableSystemNotifications = onEnableSystemNotifications,
                onRefresh = { viewModel.refreshServerNotifications(silent = false) },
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
                hasAppPin = state.hasAppPin,
                isAppPinEnabled = state.isAppPinEnabled,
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
                onSetupAppPin = { pin, onDone -> viewModel.setupAppPin(pin, onDone) },
                onToggleAppPinWithCurrentPin = viewModel::toggleAppPinWithCurrentPin,
                onDeleteAppPinWithCurrentPin = viewModel::deleteAppPinWithCurrentPin,
                onRequestPasswordOtp = viewModel::requestPasswordChangeOtp,
                onConfirmPasswordChange = viewModel::confirmPasswordChangeWithOtp,
                onStartTotpEnroll = viewModel::startTotpEnrollment,
                onConfirmTotpEnroll = viewModel::confirmTotpEnrollment,
                onCancelTotpEnroll = viewModel::cancelTotpEnrollment,
                onDisableTotp = viewModel::disableTotpWithCode,
                onRefreshDevices = viewModel::refreshActiveDevices,
                onRemoveDevice = viewModel::removeDeviceSession,
                updateState = updateState,
                onCheckForUpdate = viewModel::checkForAppUpdate,
                onDownloadUpdate = viewModel::startAppUpdateDownload,
                onCancelUpdateDownload = viewModel::cancelAppUpdateDownload,
                onRetryUpdateDownload = viewModel::retryAppUpdateDownload,
                onInstallUpdate = { viewModel.installDownloadedAppUpdate(context) },
                onToggleAutoDownloadUpdates = viewModel::setAutoDownloadUpdates,
                onSignOut = viewModel::signOut,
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
                sellerId = state.session?.userId.orEmpty(),
                isBusy = state.isBusy,
                resolveImageUrl = viewModel::resolveProductImageUrl,
                resolveVideoUrl = viewModel::resolveProductVideoUrl,
                onUploadImage = viewModel::uploadProductImage,
                onUploadVideo = viewModel::uploadProductVideo,
                onSaveDraft = viewModel::saveOrAutosaveDraft,
                onSubmitProduct = { ep, name, cat, price, stock, desc, imgs, vid, attrs, draftId ->
                    viewModel.submitProduct(
                        editingProduct = ep,
                        name = name,
                        category = cat,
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
        ?: "Seller Store"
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
                    verificationStatus = state.verification.status,
                    productCount = state.products.size,
                    unreadNotificationCount = state.unreadNotificationCount,
                    onMyStoreClick = { viewModel.selectTab(MainTab.MY_STORE) },
                    onNotificationsClick = { showNotifications = true },
                    onSettingsClick = {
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
                color = if (isHome) Color(0xFFF9FAFB) else MaterialTheme.colorScheme.background,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val railItems = listOf(
                            Triple(MainTab.HOME, "Home", Pair(R.drawable.ic_nav_home_filled, R.drawable.ic_nav_home_outlined)),
                            Triple(MainTab.PRODUCTS, "All Products", Pair(R.drawable.ic_nav_products_filled, R.drawable.ic_nav_products_outlined)),
                            Triple(MainTab.ADD_PRODUCT, "Add Product", Pair(R.drawable.ic_nav_add_filled, R.drawable.ic_nav_add_outlined))
                        )
                        railItems.forEach { (tab, label, iconResPair) ->
                            val selected = state.activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        painter = painterResource(
                                            id = if (selected) iconResPair.first else iconResPair.second
                                        ),
                                        contentDescription = label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ZulvazaOrange,
                                    selectedTextColor = ZulvazaOrange,
                                    indicatorColor = ZulvazaOrange.copy(alpha = 0.14f)
                                )
                            )
                        }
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
                            sellerId = state.session?.userId.orEmpty(),
                            isBusy = state.isBusy,
                            formResetKey = productFormResetKey,
                            resolveImageUrl = viewModel::resolveProductImageUrl,
                            resolveVideoUrl = viewModel::resolveProductVideoUrl,
                            onUploadImage = viewModel::uploadProductImage,
                            onUploadVideo = viewModel::uploadProductVideo,
                            onSaveDraft = viewModel::saveOrAutosaveDraft,
                            onSubmitProduct = { ep, name, cat, price, stock, desc, imgs, vid, attrs, draftId ->
                                viewModel.submitProduct(
                                    editingProduct = ep,
                                    name = name,
                                    category = cat,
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
                            onToast = viewModel::showToast,
                            onBack = null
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
                }
            }
            }

            // Clean 3-Tab Bottom Navigation Bar (Home, All Products, Add Product)
            if (!useRail) {
                SellerBottomNavBar(
                    activeTab = state.activeTab,
                    onSelectTab = viewModel::selectTab
                )
            }
        }
    }
}

@Composable
private fun SellerTopAppBar(
    storeName: String,
    storeLogoUrl: String?,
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
                    color = Color.White,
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
                                tint = Color(0xFFFF5500),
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
                        text = "My Store ›",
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
                                            contentColor = Color(0xFFD9480F)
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
    onSelectTab: (MainTab) -> Unit
) {
    val navItems = listOf(
        Triple(MainTab.HOME, "Home", Pair(R.drawable.ic_nav_home_filled, R.drawable.ic_nav_home_outlined)),
        Triple(MainTab.PRODUCTS, "All Products", Pair(R.drawable.ic_nav_products_filled, R.drawable.ic_nav_products_outlined)),
        Triple(MainTab.ADD_PRODUCT, "Add Product", Pair(R.drawable.ic_nav_add_filled, R.drawable.ic_nav_add_outlined))
    )
    val navTags = mapOf(
        MainTab.HOME to "nav_home",
        MainTab.PRODUCTS to "nav_products",
        MainTab.ADD_PRODUCT to "nav_add_product"
    )

    Surface(
        color = Color.White,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f))
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 0.dp,
                modifier = Modifier.height(66.dp)
            ) {
                navItems.forEach { (tab, label, iconResPair) ->
                    val selected = activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        alwaysShowLabel = true,
                        icon = {
                            Icon(
                                painter = painterResource(
                                    id = if (selected) iconResPair.first else iconResPair.second
                                ),
                                contentDescription = label,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ZulvazaOrange,
                            selectedTextColor = ZulvazaOrange,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = ZulvazaOrange.copy(alpha = 0.12f)
                        ),
                        modifier = Modifier.testTag(navTags[tab] ?: tab.name)
                    )
                }
            }
        }
    }
}
