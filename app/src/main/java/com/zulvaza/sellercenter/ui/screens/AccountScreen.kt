package com.zulvaza.sellercenter.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.zulvaza.sellercenter.ui.icons.Logout
import com.zulvaza.sellercenter.ui.icons.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import com.zulvaza.sellercenter.ui.icons.ContentCopy
import com.zulvaza.sellercenter.ui.icons.DeleteOutline
import com.zulvaza.sellercenter.ui.icons.Devices
import com.zulvaza.sellercenter.ui.icons.Download
import com.zulvaza.sellercenter.ui.icons.ErrorOutline
import com.zulvaza.sellercenter.ui.icons.Fingerprint
import com.zulvaza.sellercenter.ui.icons.Key
import com.zulvaza.sellercenter.ui.icons.LaptopMac
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import com.zulvaza.sellercenter.ui.icons.LockReset
import com.zulvaza.sellercenter.ui.icons.MarkEmailRead
import com.zulvaza.sellercenter.ui.icons.Palette
import com.zulvaza.sellercenter.ui.icons.PhoneAndroid
import com.zulvaza.sellercenter.ui.icons.PhonelinkLock
import com.zulvaza.sellercenter.ui.icons.Public
import com.zulvaza.sellercenter.ui.icons.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import com.zulvaza.sellercenter.ui.icons.Save
import com.zulvaza.sellercenter.ui.icons.Security
import com.zulvaza.sellercenter.ui.icons.Storefront
import com.zulvaza.sellercenter.ui.icons.SystemUpdate
import com.zulvaza.sellercenter.ui.icons.TabletAndroid
import com.zulvaza.sellercenter.ui.icons.VerifiedUser
import com.zulvaza.sellercenter.ui.icons.Visibility
import com.zulvaza.sellercenter.ui.icons.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zulvaza.sellercenter.BuildConfig
import com.zulvaza.sellercenter.data.model.ActiveDeviceSession
import com.zulvaza.sellercenter.data.model.MfaFactor
import com.zulvaza.sellercenter.data.model.MfaTotpEnrollment
import com.zulvaza.sellercenter.data.model.PasswordStrength
import com.zulvaza.sellercenter.data.model.SecurityActivityEvent
import com.zulvaza.sellercenter.data.model.SellerSecurityState
import com.zulvaza.sellercenter.data.model.SellerStore
import com.zulvaza.sellercenter.data.model.SellerVerification
import com.zulvaza.sellercenter.data.model.UserSession
import com.zulvaza.sellercenter.data.model.VerificationStatus
import com.zulvaza.sellercenter.data.remote.PasswordChangeOtpMode
import com.zulvaza.sellercenter.ui.components.OtpCodeBoxes
import com.zulvaza.sellercenter.ui.components.PinSetupModal
import com.zulvaza.sellercenter.ui.components.QrCodeImage
import com.zulvaza.sellercenter.ui.components.SecureScreenEffect
import com.zulvaza.sellercenter.ui.components.SignedRemoteImage
import com.zulvaza.sellercenter.ui.components.StatusPill
import com.zulvaza.sellercenter.ui.components.VerifyCurrentPinModal
import com.zulvaza.sellercenter.ui.components.ZulvazaFieldShape
import com.zulvaza.sellercenter.ui.components.copyToClipboard
import com.zulvaza.sellercenter.ui.components.zulvazaOutlinedFieldColors
import com.zulvaza.sellercenter.ui.theme.ErrorRed
import com.zulvaza.sellercenter.ui.theme.ErrorRedLight
import com.zulvaza.sellercenter.ui.theme.ErrorRedSoft
import com.zulvaza.sellercenter.ui.theme.JetBrainsMonoFontFamily
import com.zulvaza.sellercenter.ui.theme.SuccessGreen
import com.zulvaza.sellercenter.ui.theme.SuccessGreenLight
import com.zulvaza.sellercenter.ui.theme.SuccessGreenSoft
import com.zulvaza.sellercenter.ui.theme.WarningAmber
import com.zulvaza.sellercenter.ui.theme.WarningAmberLight
import com.zulvaza.sellercenter.ui.theme.WarningAmberSoft
import com.zulvaza.sellercenter.ui.theme.statusForeground
import com.zulvaza.sellercenter.ui.theme.statusSoftContainer
import com.zulvaza.sellercenter.util.ApkDownloadStatus
import com.zulvaza.sellercenter.util.ApkUpdateUiState
import com.zulvaza.sellercenter.util.BiometricAuthHelper
import com.zulvaza.sellercenter.util.BiometricAvailability
import com.zulvaza.sellercenter.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AccountSubScreen {
    MENU,
    VERIFICATION,
    APPEARANCE,
    APP_UPDATE,
    SECURITY_HUB,
    SECURITY_PIN,
    SECURITY_TWO_FACTOR,
    SECURITY_PASSWORD,
    SECURITY_DEVICES,
    SECURITY_ACTIVITY
}

@Composable
fun AccountScreen(
    session: UserSession?,
    verification: SellerVerification,
    store: SellerStore?,
    mfaFactors: List<MfaFactor>,
    mfaEnrollment: MfaTotpEnrollment?,
    activeDevices: List<ActiveDeviceSession>,
    securityState: SellerSecurityState? = null,
    isSecurityLoading: Boolean = false,
    securityError: String? = null,
    oneTimeBackupCodes: List<String>? = null,
    recoveryNoticeMessage: String? = null,
    hasAppPin: Boolean,
    isAppPinEnabled: Boolean,
    isAppBiometricEnabled: Boolean = false,
    biometricAvailability: BiometricAvailability = BiometricAvailability.UNAVAILABLE,
    isBusy: Boolean,
    isDevicesRefreshing: Boolean = false,
    initialSubScreen: AccountSubScreen = AccountSubScreen.MENU,
    resolveStoreMedia: (String?) -> String?,
    resolveDocUrl: (String) -> String?,
    resolveFaceUrl: (String) -> String?,
    onOpenVerificationEditor: () -> Unit,
    onSetupAppPin: (String, Boolean, () -> Unit) -> Unit,
    onToggleAppPinWithCurrentPin: (String, Boolean, (Boolean) -> Unit) -> Unit,
    onToggleAppBiometric: (Boolean) -> Unit = {},
    onDeleteAppPinWithCurrentPin: (String, (Boolean) -> Unit) -> Unit,
    onRequestPasswordOtp: (String, (PasswordChangeOtpMode, String) -> Unit) -> Unit,
    onConfirmPasswordChange: (String, String, PasswordChangeOtpMode, String, () -> Unit) -> Unit,
    onStartTotpEnroll: () -> Unit,
    onConfirmTotpEnroll: (String) -> Unit,
    onCancelTotpEnroll: () -> Unit,
    onDisableTotp: (String, String, String, () -> Unit) -> Unit,
    onLoadSecurity: () -> Unit = {},
    onGenerateBackupCodes: () -> Unit = {},
    onClearBackupCodes: () -> Unit = {},
    onDismissRecoveryNotice: () -> Unit = {},
    onRefreshDevices: () -> Unit,
    onLogoutOtherDevices: () -> Unit = {},
    onRemoveDevice: (String, String) -> Unit,
    updateState: ApkUpdateUiState = ApkUpdateUiState(),
    onCheckForUpdate: (Boolean) -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onCancelUpdateDownload: () -> Unit = {},
    onRetryUpdateDownload: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onToggleAutoDownloadUpdates: (Boolean) -> Unit = {},
    themeMode: com.zulvaza.sellercenter.ui.theme.ThemeMode = com.zulvaza.sellercenter.ui.theme.ThemeMode.LIGHT,
    themePreset: com.zulvaza.sellercenter.ui.theme.ThemePreset = com.zulvaza.sellercenter.ui.theme.ThemePreset.SUNSET,
    onSetThemeMode: (com.zulvaza.sellercenter.ui.theme.ThemeMode) -> Unit = {},
    onSetThemePreset: (com.zulvaza.sellercenter.ui.theme.ThemePreset) -> Unit = {},
    isGuestMode: Boolean = false,
    guestStorageBytes: Long = 0L,
    onClearGuestData: () -> Unit = {},
    onSignOut: () -> Unit,
    onToast: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    var subScreen by remember(initialSubScreen) { mutableStateOf(initialSubScreen) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showClearGuestConfirm by remember { mutableStateOf(false) }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(if (isGuestMode) "Exit Guest Mode?" else "Log out?") },
            text = {
                Text(
                    if (isGuestMode) {
                        "Your products, images, and store info remain saved locally on this device. You can sign in to a seller account or return to Guest Mode anytime."
                    } else {
                        "You will need to sign in again to access your ZULVAZA Seller Center."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isGuestMode) MaterialTheme.colorScheme.primary else ErrorRed
                    )
                ) { Text(if (isGuestMode) "Exit & Sign In" else "Log out") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearGuestConfirm) {
        AlertDialog(
            onDismissRequest = { showClearGuestConfirm = false },
            title = { Text("Clear local guest data?") },
            text = {
                Text("This permanently removes all guest products, drafts, store images, and local profile saved on this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearGuestConfirm = false
                        onClearGuestData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Clear Data") }
            },
            dismissButton = {
                TextButton(onClick = { showClearGuestConfirm = false }) { Text("Cancel") }
            }
        )
    }

    val displayDevices = activeDevices

    val verifiedFactor = mfaFactors.firstOrNull {
        it.factorType.equals("totp", true) && it.status.equals("verified", true)
    }
    val effective2faActive = (securityState?.authenticator == true) || verifiedFactor != null

    when (subScreen) {
        AccountSubScreen.VERIFICATION -> VerificationDetailsPage(
            verification = verification,
            resolveDocUrl = resolveDocUrl,
            resolveFaceUrl = resolveFaceUrl,
            onOpenEditor = onOpenVerificationEditor,
            onBack = { subScreen = AccountSubScreen.MENU }
        )

        AccountSubScreen.APPEARANCE -> AppearancePage(
            themeMode = themeMode,
            themePreset = themePreset,
            onSetThemeMode = onSetThemeMode,
            onSetThemePreset = onSetThemePreset,
            onBack = { subScreen = AccountSubScreen.MENU }
        )

        AccountSubScreen.APP_UPDATE -> AppUpdatePage(
            updateState = updateState,
            onCheckForUpdate = onCheckForUpdate,
            onDownloadUpdate = onDownloadUpdate,
            onCancelDownload = onCancelUpdateDownload,
            onRetryDownload = onRetryUpdateDownload,
            onInstallUpdate = onInstallUpdate,
            onToggleAutoDownload = onToggleAutoDownloadUpdates,
            onBack = { subScreen = AccountSubScreen.MENU }
        )

        AccountSubScreen.SECURITY_HUB -> SecurityHubSubScreen(
            hasAppPin = hasAppPin,
            isAppPinEnabled = isAppPinEnabled,
            is2faActive = effective2faActive,
            deviceCount = displayDevices.size,
            activityCount = securityState?.events?.size,
            onOpenAppPin = { subScreen = AccountSubScreen.SECURITY_PIN },
            onOpenTwoFactor = { subScreen = AccountSubScreen.SECURITY_TWO_FACTOR },
            onOpenPassword = { subScreen = AccountSubScreen.SECURITY_PASSWORD },
            onOpenDevices = { subScreen = AccountSubScreen.SECURITY_DEVICES },
            onOpenActivity = { subScreen = AccountSubScreen.SECURITY_ACTIVITY },
            onBack = { subScreen = AccountSubScreen.MENU }
        )

        AccountSubScreen.SECURITY_PIN -> AppLockPinPage(
            hasAppPin = hasAppPin,
            isAppPinEnabled = isAppPinEnabled,
            isAppBiometricEnabled = isAppBiometricEnabled,
            biometricAvailability = biometricAvailability,
            onSetupAppPin = onSetupAppPin,
            onToggleAppPinWithCurrentPin = onToggleAppPinWithCurrentPin,
            onToggleAppBiometric = onToggleAppBiometric,
            onDeleteAppPinWithCurrentPin = onDeleteAppPinWithCurrentPin,
            onBack = { subScreen = if (isGuestMode) AccountSubScreen.MENU else AccountSubScreen.SECURITY_HUB }
        )

        AccountSubScreen.SECURITY_TWO_FACTOR -> TwoFactorSecurityPage(
            verifiedFactor = verifiedFactor,
            mfaEnrollment = mfaEnrollment,
            securityState = securityState,
            isSecurityLoading = isSecurityLoading,
            oneTimeBackupCodes = oneTimeBackupCodes,
            recoveryNoticeMessage = recoveryNoticeMessage,
            isBusy = isBusy,
            onLoadSecurity = onLoadSecurity,
            onStartTotpEnroll = onStartTotpEnroll,
            onConfirmTotpEnroll = onConfirmTotpEnroll,
            onCancelTotpEnroll = onCancelTotpEnroll,
            onDisableTotp = onDisableTotp,
            onGenerateBackupCodes = onGenerateBackupCodes,
            onClearBackupCodes = onClearBackupCodes,
            onDismissRecoveryNotice = onDismissRecoveryNotice,
            onToast = onToast,
            onBack = { subScreen = AccountSubScreen.SECURITY_HUB }
        )

        AccountSubScreen.SECURITY_PASSWORD -> ChangePasswordPage(
            isBusy = isBusy,
            onRequestPasswordOtp = onRequestPasswordOtp,
            onConfirmPasswordChange = onConfirmPasswordChange,
            onToast = onToast,
            onBack = { subScreen = AccountSubScreen.SECURITY_HUB }
        )

        AccountSubScreen.SECURITY_DEVICES -> DeviceLoginsPage(
            devices = displayDevices,
            isBusy = isBusy,
            isRefreshing = isDevicesRefreshing,
            onRefreshDevices = onRefreshDevices,
            onLogoutOtherDevices = onLogoutOtherDevices,
            onRemoveDevice = onRemoveDevice,
            onBack = { subScreen = AccountSubScreen.SECURITY_HUB }
        )

        AccountSubScreen.SECURITY_ACTIVITY -> SecurityActivityPage(
            events = securityState?.events.orEmpty(),
            isLoading = isSecurityLoading,
            errorMessage = securityError,
            onRefresh = onLoadSecurity,
            onBack = { subScreen = AccountSubScreen.SECURITY_HUB }
        )

        AccountSubScreen.MENU -> {
            BackHandler { onBack() }
            val accountName = store?.shopName?.takeIf { it.isNotBlank() }
                ?: verification.details.fullName.takeIf { it.isNotBlank() }
                ?: "ZULVAZA Seller"

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Settings", style = MaterialTheme.typography.headlineSmall)
                    }
                }

                // Account Info (No Seller ID, No Account Role)
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_account_info_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Account Info",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val logo = resolveStoreMedia(store?.logoPath)
                                    if (!logo.isNullOrBlank()) {
                                        SignedRemoteImage(
                                            url = logo,
                                            contentDescription = "Store logo",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Storefront,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = accountName,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (isGuestMode) "Guest Mode • Saved locally" else (session?.email ?: "—"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isGuestMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (isGuestMode) {
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_guest_storage_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Local Storage",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    val sizeLabel = formatLocalStorageBytes(guestStorageBytes)
                                    Text(
                                        text = "$sizeLabel used on this device",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                OutlinedButton(
                                    onClick = { showClearGuestConfirm = true },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("guest_clear_data_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Clear")
                                }
                            }
                        }
                    }
                }

                // Verification Entry (displays submitted KYC details & status)
                item {
                    SettingsMenuNavigationCard(
                        icon = Icons.Default.VerifiedUser,
                        iconTint = SuccessGreen,
                        title = if (isGuestMode) "Seller Profile (Local)" else "Verification",
                        subtitle = if (isGuestMode) {
                            "CNIC, name, contact & address saved locally"
                        } else {
                            "Submitted CNIC, legal name, contact & address info"
                        },
                        badgeText = if (isGuestMode) "Local" else verification.status.label,
                        badgePositive = isGuestMode || verification.status == VerificationStatus.APPROVED,
                        onClick = { subScreen = AccountSubScreen.VERIFICATION },
                        testTag = "account_verification"
                    )
                }

                // Security Hub Entry (direct App Lock PIN in Guest Mode)
                item {
                    SettingsMenuNavigationCard(
                        icon = Icons.Default.Security,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = if (isGuestMode) "App Lock PIN" else "Security",
                        subtitle = if (isGuestMode) {
                            "Lock your local guest workspace with a PIN or biometrics"
                        } else {
                            "App Lock PIN, Two-Factor, Password & Device logins"
                        },
                        onClick = {
                            subScreen = if (isGuestMode) {
                                AccountSubScreen.SECURITY_PIN
                            } else {
                                AccountSubScreen.SECURITY_HUB
                            }
                        },
                        testTag = "account_security"
                    )
                }

                // Appearance & Themes Entry
                item {
                    val modeLabel = when (themeMode) {
                        com.zulvaza.sellercenter.ui.theme.ThemeMode.DARK -> "Dark"
                        com.zulvaza.sellercenter.ui.theme.ThemeMode.LIGHT -> "Light"
                        com.zulvaza.sellercenter.ui.theme.ThemeMode.SYSTEM -> "System"
                    }
                    SettingsMenuNavigationCard(
                        icon = Icons.Default.Palette,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Appearance",
                        subtitle = "$modeLabel mode • ${themePreset.displayName} theme",
                        badgeText = modeLabel,
                        badgePositive = themeMode == com.zulvaza.sellercenter.ui.theme.ThemeMode.DARK,
                        onClick = { subScreen = AccountSubScreen.APPEARANCE },
                        testTag = "account_appearance"
                    )
                }

                // App Updates Entry (cloud signed-in mode only)
                if (!isGuestMode) {
                    item {
                        SettingsMenuNavigationCard(
                            icon = Icons.Default.SystemUpdate,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            title = "App Updates",
                            subtitle = "Check Seller Center releases & manage APK downloads",
                            badgeText = if (updateState.updateAvailable) "Update Ready" else "Up to date",
                            badgePositive = updateState.updateAvailable,
                            onClick = { subScreen = AccountSubScreen.APP_UPDATE },
                            testTag = "account_app_updates"
                        )
                    }
                }

                // Log Out / Exit Guest Mode
                item {
                    OutlinedButton(
                        onClick = { showLogoutConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isGuestMode) MaterialTheme.colorScheme.primary else ErrorRed
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isGuestMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            else ErrorRed.copy(alpha = 0.45f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("account_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (isGuestMode) "Exit Guest Mode / Sign In" else "Log Out",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "ZULVAZA Seller Center v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            }
        }
    }
}

private fun formatLocalStorageBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(java.util.Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    val mb = kb / 1024.0
    return String.format(java.util.Locale.US, "%.1f MB", mb)
}

@Composable
private fun SettingsMenuNavigationCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    badgePositive: Boolean = true,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = iconTint.copy(alpha = 0.12f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!badgeText.isNullOrBlank()) {
                        StatusPill(
                            text = badgeText,
                            bg = if (badgePositive) statusSoftContainer(SuccessGreenLight, SuccessGreenSoft) else MaterialTheme.colorScheme.surfaceVariant,
                            fg = if (badgePositive) statusForeground(SuccessGreen, SuccessGreenLight) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SecurityHubSubScreen(
    hasAppPin: Boolean,
    isAppPinEnabled: Boolean,
    is2faActive: Boolean,
    deviceCount: Int,
    activityCount: Int? = null,
    onOpenAppPin: () -> Unit,
    onOpenTwoFactor: () -> Unit,
    onOpenPassword: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenActivity: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("security_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Security", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Manage your account protection & sessions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

        // Security overview banner
        val okFg = statusForeground(SuccessGreen, SuccessGreenLight)
        val okSoft = statusSoftContainer(SuccessGreenLight, SuccessGreenSoft)
        val secAccent = if (is2faActive || isAppPinEnabled) okFg else MaterialTheme.colorScheme.primary
        Surface(
            color = if (is2faActive || isAppPinEnabled) okSoft else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, secAccent.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = secAccent.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = secAccent
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            is2faActive && isAppPinEnabled -> "PIN & 2FA Protection Active"
                            is2faActive -> "2FA Protection Active"
                            isAppPinEnabled -> "App Lock PIN Active"
                            else -> "Enhance Account Protection"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (is2faActive || isAppPinEnabled) okFg else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (is2faActive || isAppPinEnabled) {
                            "Your seller center is safeguarded with local & cloud security."
                        } else {
                            "Set a 5-digit App PIN or Two-Factor Authenticator for stronger security."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 4 Dedicated Security Pages
        SettingsMenuNavigationCard(
            icon = Icons.Default.Lock,
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "App Lock PIN",
            subtitle = "Require a 5-digit PIN when opening Seller Center",
            badgeText = when {
                isAppPinEnabled -> "On"
                hasAppPin -> "Off"
                else -> "Not Set"
            },
            badgePositive = isAppPinEnabled,
            onClick = onOpenAppPin,
            testTag = "security_open_app_pin"
        )

        SettingsMenuNavigationCard(
            icon = Icons.Default.PhonelinkLock,
            iconTint = MaterialTheme.colorScheme.primary,
            title = "Two-Factor Authenticator",
            subtitle = "Manage TOTP app verification, QR setup & backup",
            badgeText = if (is2faActive) "Active" else "Off",
            badgePositive = is2faActive,
            onClick = onOpenTwoFactor,
            testTag = "security_open_two_factor"
        )

        SettingsMenuNavigationCard(
            icon = Icons.Default.LockReset,
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "Change Password",
            subtitle = "Update your login password securely with email OTP",
            onClick = onOpenPassword,
            testTag = "security_open_password"
        )

            SettingsMenuNavigationCard(
                icon = Icons.Default.Devices,
                iconTint = SuccessGreen,
                title = "Device Logins",
                subtitle = "Inspect signed-in devices & revoke access",
                badgeText = "$deviceCount Active",
                badgePositive = deviceCount > 0,
                onClick = onOpenDevices,
                testTag = "security_open_devices"
            )

            SettingsMenuNavigationCard(
                icon = Icons.Default.AccessTime,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "Security Activity",
                subtitle = "Last 30 days of sign-ins, MFA & security events",
                badgeText = activityCount?.let { "$it Events" },
                badgePositive = true,
                onClick = onOpenActivity,
                testTag = "security_open_activity"
            )
        }
    }
}

@Composable
private fun AppLockPinPage(
    hasAppPin: Boolean,
    isAppPinEnabled: Boolean,
    isAppBiometricEnabled: Boolean,
    biometricAvailability: BiometricAvailability,
    onSetupAppPin: (String, Boolean, () -> Unit) -> Unit,
    onToggleAppPinWithCurrentPin: (String, Boolean, (Boolean) -> Unit) -> Unit,
    onToggleAppBiometric: (Boolean) -> Unit,
    onDeleteAppPinWithCurrentPin: (String, (Boolean) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var showSetupPinModal by remember { mutableStateOf(false) }
    var pendingToggleTarget by remember { mutableStateOf<Boolean?>(null) }
    var showVerifyForChangePin by remember { mutableStateOf(false) }
    var showVerifyForDeletePin by remember { mutableStateOf(false) }

    if (showSetupPinModal) {
        PinSetupModal(
            title = if (hasAppPin) "Set New 5-Digit PIN" else "Set 5-Digit Security PIN",
            subtitle = "Enter a 5-digit PIN to lock ZULVAZA Seller Center on launch.",
            allowSkip = false,
            biometricAvailability = biometricAvailability,
            initialBiometricEnabled = isAppBiometricEnabled || biometricAvailability == BiometricAvailability.READY,
            onOpenBiometricSettings = { BiometricAuthHelper.openBiometricEnrollSettings(context) },
            onCompleted = { newPin, bioEnabled ->
                onSetupAppPin(newPin, bioEnabled) {
                    showSetupPinModal = false
                }
            },
            onDismiss = { showSetupPinModal = false }
        )
    }

    val activeToggleTarget = pendingToggleTarget
    if (activeToggleTarget != null) {
        val turnOn = activeToggleTarget
        VerifyCurrentPinModal(
            title = if (turnOn) "Verify PIN to Enable Lock" else "Verify PIN to Disable Lock",
            subtitle = "Enter your current 5-digit security PIN to confirm.",
            onVerifyPin = { entered, onResult ->
                onToggleAppPinWithCurrentPin(entered, turnOn) { ok ->
                    onResult(ok)
                    if (ok) {
                        pendingToggleTarget = null
                    }
                }
            },
            onDismiss = { pendingToggleTarget = null }
        )
    }

    if (showVerifyForChangePin) {
        VerifyCurrentPinModal(
            title = "Verify Current PIN",
            subtitle = "Enter your existing 5-digit PIN before setting a new one.",
            onVerifyPin = { entered, onResult ->
                // Verify without altering enabled state (pass current state)
                onToggleAppPinWithCurrentPin(entered, isAppPinEnabled) { ok ->
                    onResult(ok)
                    if (ok) {
                        showVerifyForChangePin = false
                        showSetupPinModal = true
                    }
                }
            },
            onDismiss = { showVerifyForChangePin = false }
        )
    }

    if (showVerifyForDeletePin) {
        VerifyCurrentPinModal(
            title = "Verify PIN to Remove Lock",
            subtitle = "Enter your 5-digit security PIN to delete App Lock.",
            onVerifyPin = { entered, onResult ->
                onDeleteAppPinWithCurrentPin(entered) { ok ->
                    onResult(ok)
                    if (ok) {
                        showVerifyForDeletePin = false
                    }
                }
            },
            onDismiss = { showVerifyForDeletePin = false }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("pin_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text("App Lock PIN", style = MaterialTheme.typography.headlineSmall)
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = CircleShape,
                            color = (if (isAppPinEnabled) statusForeground(SuccessGreen, SuccessGreenLight) else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = if (isAppPinEnabled) statusForeground(SuccessGreen, SuccessGreenLight) else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("5-Digit Security PIN", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = when {
                                    isAppPinEnabled -> "Enabled on app launch"
                                    hasAppPin -> "PIN saved (Currently Off)"
                                    else -> "Not configured"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isAppPinEnabled) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (hasAppPin) {
                        Switch(
                            checked = isAppPinEnabled,
                            onCheckedChange = { turnOn ->
                                pendingToggleTarget = turnOn
                            },
                            modifier = Modifier.testTag("app_pin_toggle_switch")
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 14.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                )

                Text(
                    text = "Lock ZULVAZA Seller Center with a salted 5-digit PIN so nobody else using your phone can access orders or store settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (!hasAppPin) {
                    Button(
                        onClick = { showSetupPinModal = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("setup_app_pin_button")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Set 5-Digit Security PIN", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showVerifyForChangePin = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("change_app_pin_button")
                        ) {
                            Text("Change PIN", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        OutlinedButton(
                            onClick = { showVerifyForDeletePin = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("delete_app_pin_button")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete PIN", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        if (biometricAvailability != BiometricAvailability.UNAVAILABLE) {
            val bioActive = hasAppPin && isAppPinEnabled && isAppBiometricEnabled &&
                biometricAvailability == BiometricAvailability.READY
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = (if (bioActive) statusForeground(SuccessGreen, SuccessGreenLight) else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = null,
                                        tint = if (bioActive) statusForeground(SuccessGreen, SuccessGreenLight) else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Fingerprint & Biometrics",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = when {
                                        biometricAvailability == BiometricAvailability.NOT_ENROLLED ->
                                            "No fingerprint enrolled on this device"
                                        !hasAppPin ->
                                            "Set a 5-digit PIN first to enable"
                                        !isAppPinEnabled ->
                                            "Turn on 5-Digit PIN above to activate"
                                        bioActive ->
                                            "Auto-prompts on app open (PIN on cancel)"
                                        else ->
                                            "Off — use 5-digit PIN only"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (bioActive) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (biometricAvailability == BiometricAvailability.READY) {
                            Switch(
                                checked = bioActive,
                                enabled = hasAppPin && isAppPinEnabled,
                                onCheckedChange = onToggleAppBiometric,
                                modifier = Modifier.testTag("app_biometric_toggle_switch")
                            )
                        }
                    }

                    if (biometricAvailability == BiometricAvailability.NOT_ENROLLED) {
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = { BiometricAuthHelper.openBiometricEnrollSettings(context) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("enroll_biometric_settings_button")
                        ) {
                            Icon(
                                Icons.Default.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Fingerprint in Phone Settings")
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun TwoFactorSecurityPage(
    verifiedFactor: MfaFactor?,
    mfaEnrollment: MfaTotpEnrollment?,
    securityState: SellerSecurityState? = null,
    isSecurityLoading: Boolean = false,
    oneTimeBackupCodes: List<String>? = null,
    recoveryNoticeMessage: String? = null,
    isBusy: Boolean,
    onLoadSecurity: () -> Unit = {},
    onStartTotpEnroll: () -> Unit,
    onConfirmTotpEnroll: (String) -> Unit,
    onCancelTotpEnroll: () -> Unit,
    onDisableTotp: (String, String, String, () -> Unit) -> Unit,
    onGenerateBackupCodes: () -> Unit = {},
    onClearBackupCodes: () -> Unit = {},
    onDismissRecoveryNotice: () -> Unit = {},
    onToast: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    SecureScreenEffect()
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enrollCode by remember { mutableStateOf("") }
    var disableCode by remember { mutableStateOf("") }
    var totpVerifyModalTitle by remember { mutableStateOf<String?>(null) }
    var pendingTotpAction by remember { mutableStateOf("remove") }
    var showRegenerateConfirm by remember { mutableStateOf(false) }
    var isSavingQr by remember { mutableStateOf(false) }

    val saveCodesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val codesToSave = oneTimeBackupCodes
        if (uri != null && !codesToSave.isNullOrEmpty()) {
            val saved = runCatching {
                val content = buildString {
                    appendLine("ZULVAZA Seller Center — Backup Recovery Codes")
                    appendLine("Keep these codes somewhere safe. Each code can be used once.")
                    appendLine()
                    codesToSave.forEachIndexed { idx, code ->
                        appendLine("${idx + 1}. $code")
                    }
                }
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open file")
            }.isSuccess
            if (saved) {
                onToast("Backup codes saved to file", false)
            } else {
                onToast("Could not save backup codes file", true)
            }
        }
    }

    LaunchedEffect(Unit) {
        onLoadSecurity()
    }
    DisposableEffect(Unit) {
        onDispose { onClearBackupCodes() }
    }

    if (showRegenerateConfirm) {
        AlertDialog(
            onDismissRequest = { showRegenerateConfirm = false },
            title = { Text("Generate new backup codes?") },
            text = {
                Text("Creating a new list of 8 one-time backup codes immediately invalidates any unused previous codes. Save or copy them right away—they are shown only once.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRegenerateConfirm = false
                        onGenerateBackupCodes()
                    },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("confirm_generate_backup_codes_button")
                ) {
                    Text("Generate Codes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (!oneTimeBackupCodes.isNullOrEmpty()) {
        AlertDialog(
            onDismissRequest = { onClearBackupCodes() },
            title = { Text("Save Your 8 Backup Codes") },
            text = {
                SecureScreenEffect()
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = statusSoftContainer(WarningAmberLight, WarningAmberSoft),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, statusForeground(WarningAmber, WarningAmberLight).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Shown only once and never stored on this phone. Any old backup codes are now replaced.",
                            style = MaterialTheme.typography.bodySmall,
                            color = statusForeground(WarningAmber, WarningAmberLight),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            oneTimeBackupCodes.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    pair.forEach { code ->
                                        Text(
                                            text = code,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val text = oneTimeBackupCodes.joinToString("\n")
                                copyToClipboard(context, "ZULVAZA Backup Codes", text)
                                onToast("Backup codes copied", false)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("backup_codes_copy_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                saveCodesLauncher.launch("zulvaza-backup-codes.txt")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("backup_codes_save_txt_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save .txt", maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onClearBackupCodes() },
                    modifier = Modifier.testTag("backup_codes_done_button")
                ) {
                    Text("Done")
                }
            }
        )
    }

    val activeTotpTitle = totpVerifyModalTitle
    if (activeTotpTitle != null && verifiedFactor != null) {
        AlertDialog(
            onDismissRequest = {
                disableCode = ""
                totpVerifyModalTitle = null
            },
            title = { Text(activeTotpTitle) },
            text = {
                SecureScreenEffect()
                Column {
                    Text(
                        "Enter the current 6-digit code from your authenticator app to verify before turning off or removing 2FA.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OtpCodeBoxes(
                        code = disableCode,
                        onCodeChange = { disableCode = it },
                        onComplete = { entered ->
                            if (!isBusy) {
                                onDisableTotp(verifiedFactor.id, entered, pendingTotpAction) {
                                    disableCode = ""
                                    totpVerifyModalTitle = null
                                }
                            }
                        },
                        enabled = !isBusy
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDisableTotp(verifiedFactor.id, disableCode, pendingTotpAction) {
                            disableCode = ""
                            totpVerifyModalTitle = null
                        }
                    },
                    enabled = disableCode.length == 6 && !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text("Verify & Confirm")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        disableCode = ""
                        totpVerifyModalTitle = null
                    }
                ) { Text("Cancel") }
            }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("two_factor_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text("Two-Factor Authenticator", style = MaterialTheme.typography.headlineSmall)
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = CircleShape,
                            color = (if (verifiedFactor != null) statusForeground(SuccessGreen, SuccessGreenLight) else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.PhonelinkLock,
                                    contentDescription = null,
                                    tint = if (verifiedFactor != null) statusForeground(SuccessGreen, SuccessGreenLight) else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Authenticator App (TOTP)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = when {
                                    verifiedFactor != null -> "Active & Verified"
                                    mfaEnrollment != null -> "Setup in Progress"
                                    else -> "Currently Off"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (verifiedFactor != null) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = verifiedFactor != null || mfaEnrollment != null,
                        onCheckedChange = { turnOn ->
                            if (turnOn) {
                                if (verifiedFactor == null && mfaEnrollment == null && !isBusy) {
                                    onStartTotpEnroll()
                                }
                            } else {
                                if (verifiedFactor != null) {
                                    disableCode = ""
                                    pendingTotpAction = "disable"
                                    totpVerifyModalTitle = "Verify Code to Turn Off 2FA"
                                } else if (mfaEnrollment != null) {
                                    enrollCode = ""
                                    onCancelTotpEnroll()
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("totp_toggle_switch")
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 14.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                )
                Text(
                    "Use Google Authenticator, Authy, or 1Password for a 6-digit login code. Turning OFF or removing 2FA strictly requires entering a valid 6-digit code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (verifiedFactor != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        color = statusSoftContainer(SuccessGreenLight, SuccessGreenSoft),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, statusForeground(SuccessGreen, SuccessGreenLight).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Enabled",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = SuccessGreen
                                    )
                                    Text(
                                        text = "2FA protection is active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            OutlinedButton(
                                onClick = {
                                    disableCode = ""
                                    pendingTotpAction = "remove"
                                    totpVerifyModalTitle = "Verify Code to Remove Authenticator"
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                                border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("totp_remove_button")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Remove", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        if (mfaEnrollment != null) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Scan or Save QR Code",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Scan this QR in Google Authenticator or save it to your gallery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    QrCodeImage(content = mfaEnrollment.totpUri, sizeDp = 196.dp)

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "TOTP Secret", mfaEnrollment.secret)
                                onToast("Secret key copied", false)
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("totp_copy_secret_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Key", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        OutlinedButton(
                            onClick = {
                                if (!isSavingQr) {
                                    isSavingQr = true
                                    scope.launch {
                                        val saved = Formatters.saveQrToGallery(context, mfaEnrollment.totpUri)
                                        isSavingQr = false
                                        if (saved) {
                                            onToast("QR code saved to Gallery (Pictures/ZULVAZA)", false)
                                        } else {
                                            onToast("Could not save QR code to Gallery", true)
                                        }
                                    }
                                }
                            },
                            enabled = !isSavingQr,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("totp_save_qr_gallery_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (isSavingQr) "Saving..." else "Save QR",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Secret: ${mfaEnrollment.secret}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    copyToClipboard(context, "TOTP Secret", mfaEnrollment.secret)
                                    onToast("Secret key copied", false)
                                },
                                modifier = Modifier.testTag("totp_inline_copy_secret_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy TOTP secret",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Enter 6-digit code to activate", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(10.dp))
                    OtpCodeBoxes(
                        code = enrollCode,
                        onCodeChange = { enrollCode = it },
                        onComplete = { code -> if (!isBusy) onConfirmTotpEnroll(code) },
                        enabled = !isBusy
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                enrollCode = ""
                                onCancelTotpEnroll()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Cancel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { onConfirmTotpEnroll(enrollCode) },
                            enabled = enrollCode.length == 6 && !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Verify & Enable", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (!recoveryNoticeMessage.isNullOrBlank()) {
            val warnFg = statusForeground(WarningAmber, WarningAmberLight)
            Surface(
                color = statusSoftContainer(WarningAmberLight, WarningAmberSoft),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, warnFg.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = warnFg, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Re-setup recommended",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = warnFg
                        )
                        Text(
                            text = recoveryNoticeMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onDismissRecoveryNotice) { Text("Dismiss") }
                }
            }
        }

        // Backup Recovery Codes Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("backup_codes_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Backup Recovery Codes", style = MaterialTheme.typography.titleMedium)
                        val countText = when {
                            isSecurityLoading && securityState == null -> "Loading..."
                            securityState != null -> "${securityState.backupCodesLeft} of ${securityState.backupCodesTotal} unused"
                            else -> "8 one-time recovery codes"
                        }
                        Text(
                            text = countText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "Save 8 one-time codes in case you lose access to your authenticator app. Generating a new list immediately replaces any old codes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { showRegenerateConfirm = true },
                    enabled = (verifiedFactor != null || securityState?.authenticator == true) && !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("generate_backup_codes_button")
                ) {
                    Text(
                        text = if ((securityState?.backupCodesLeft ?: 0) > 0) "Regenerate 8 Backup Codes" else "Create 8 Backup Codes",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (verifiedFactor == null && securityState?.authenticator != true) {
                    Text(
                        text = "Turn on Two-Factor Authenticator first to generate backup codes.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChangePasswordPage(
    isBusy: Boolean,
    onRequestPasswordOtp: (String, (PasswordChangeOtpMode, String) -> Unit) -> Unit,
    onConfirmPasswordChange: (String, String, PasswordChangeOtpMode, String, () -> Unit) -> Unit,
    onToast: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    SecureScreenEffect()
    BackHandler { onBack() }

    val scope = rememberCoroutineScope()
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showCurrent by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

    var otpSent by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var otpMode by remember { mutableStateOf(PasswordChangeOtpMode.REAUTHENTICATE_NONCE) }
    var otpEmail by remember { mutableStateOf("") }
    var resendSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(otpSent, resendSeconds) {
        if (otpSent && resendSeconds > 0) {
            delay(1000)
            resendSeconds--
        }
    }

    val currentPwRequester = remember { BringIntoViewRequester() }
    val newPwRequester = remember { BringIntoViewRequester() }
    val confirmPwRequester = remember { BringIntoViewRequester() }
    val strength = Formatters.evaluatePasswordStrength(newPassword)
    val lengthOk = newPassword.length >= 8
    val hasLetterAndNumber = newPassword.any { it.isDigit() } && newPassword.any { it.isLetter() }
    val hasSymbol = newPassword.any { !it.isLetterOrDigit() }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("password_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text("Change Password", style = MaterialTheme.typography.headlineSmall)
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (otpSent) Icons.Default.MarkEmailRead else Icons.Default.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (otpSent) "Verify Email OTP" else "Update Password",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (otpSent) {
                                "Enter the 6-digit code sent to $otpEmail"
                            } else {
                                "Verify current password, choose a strong password, then confirm via Email OTP"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (!otpSent) {
                    OutlinedTextField(
                        value = currentPassword,
                        onValueChange = { currentPassword = it },
                        label = { Text("Current Password") },
                        visualTransformation = if (showCurrent) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Next
                        ),
                        trailingIcon = {
                            IconButton(onClick = { showCurrent = !showCurrent }) {
                                Icon(
                                    imageVector = if (showCurrent) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showCurrent) "Hide password" else "Show password"
                                )
                            }
                        },
                        singleLine = true,
                        shape = ZulvazaFieldShape,
                        colors = zulvazaOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(currentPwRequester)
                            .onFocusEvent { if (it.isFocused) scope.launch { delay(180); currentPwRequester.bringIntoView() } }
                            .testTag("current_password_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text("New Password") },
                        visualTransformation = if (showNew) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Next
                        ),
                        trailingIcon = {
                            IconButton(onClick = { showNew = !showNew }) {
                                Icon(
                                    imageVector = if (showNew) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showNew) "Hide password" else "Show password"
                                )
                            }
                        },
                        singleLine = true,
                        shape = ZulvazaFieldShape,
                        colors = zulvazaOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(newPwRequester)
                            .onFocusEvent { if (it.isFocused) scope.launch { delay(180); newPwRequester.bringIntoView() } }
                            .testTag("new_password_input")
                    )

                    if (newPassword.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val (label, color) = when (strength) {
                            PasswordStrength.STRONG -> "Strong password" to SuccessGreen
                            PasswordStrength.MEDIUM -> "Medium strength" to WarningAmber
                            else -> "Weak (min 8 chars)" to ErrorRed
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            repeat(3) { idx ->
                                val filled = idx < strength.level
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(if (filled) color else MaterialTheme.colorScheme.outline)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold)
                            Text("${newPassword.length} chars", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        PasswordRuleRow("Minimum 8 characters", lengthOk)
                        PasswordRuleRow("Letters & numbers", hasLetterAndNumber)
                        PasswordRuleRow("Special symbol (!@#$%^&*)", hasSymbol)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Confirm New Password") },
                        visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        trailingIcon = {
                            IconButton(onClick = { showConfirm = !showConfirm }) {
                                Icon(
                                    imageVector = if (showConfirm) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showConfirm) "Hide password" else "Show password"
                                )
                            }
                        },
                        singleLine = true,
                        shape = ZulvazaFieldShape,
                        colors = zulvazaOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(confirmPwRequester)
                            .onFocusEvent { if (it.isFocused) scope.launch { delay(180); confirmPwRequester.bringIntoView() } }
                            .testTag("confirm_password_input")
                    )

                    if (confirmPassword.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        val matched = newPassword == confirmPassword
                        Text(
                            text = if (matched) "Passwords match" else "Passwords do not match",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (matched) SuccessGreen else ErrorRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            when {
                                currentPassword.isEmpty() -> onToast("Enter your current password", true)
                                newPassword.length < 8 -> onToast("New password must be at least 8 characters", true)
                                newPassword != confirmPassword -> onToast("New passwords do not match", true)
                                currentPassword == newPassword -> onToast("New password must be different from current password", true)
                                else -> onRequestPasswordOtp(currentPassword) { mode, email ->
                                    otpMode = mode
                                    otpEmail = email
                                    otpCode = ""
                                    resendSeconds = 60
                                    otpSent = true
                                }
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("send_password_otp_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Text("Send Verification Code", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "A 6-digit security verification code has been sent to your registered email ($otpEmail). Enter it below to complete your password update.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    OtpCodeBoxes(
                        code = otpCode,
                        onCodeChange = { otpCode = it },
                        onComplete = { entered ->
                            if (!isBusy) {
                                onConfirmPasswordChange(newPassword, entered, otpMode, otpEmail) {
                                    currentPassword = ""
                                    newPassword = ""
                                    confirmPassword = ""
                                    otpCode = ""
                                    otpSent = false
                                }
                            }
                        },
                        enabled = !isBusy
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            onConfirmPasswordChange(newPassword, otpCode, otpMode, otpEmail) {
                                currentPassword = ""
                                newPassword = ""
                                confirmPassword = ""
                                otpCode = ""
                                otpSent = false
                            }
                        },
                        enabled = otpCode.length == 6 && !isBusy,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("confirm_password_otp_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Text("Verify OTP & Update Password", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                otpSent = false
                                otpCode = ""
                            },
                            enabled = !isBusy
                        ) {
                            Text("Change Details")
                        }
                        TextButton(
                            onClick = {
                                onRequestPasswordOtp(currentPassword) { mode, email ->
                                    otpMode = mode
                                    otpEmail = email
                                    resendSeconds = 60
                                }
                            },
                            enabled = resendSeconds == 0 && !isBusy
                        ) {
                            Text(if (resendSeconds > 0) "Resend (${resendSeconds}s)" else "Resend Code")
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun PasswordRuleRow(label: String, met: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Icon(
            imageVector = if (met) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (met) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (met) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DeviceLoginsPage(
    devices: List<ActiveDeviceSession>,
    isBusy: Boolean,
    isRefreshing: Boolean,
    onRefreshDevices: () -> Unit,
    onLogoutOtherDevices: () -> Unit = {},
    onRemoveDevice: (String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var pendingRemoveDevice by remember { mutableStateOf<ActiveDeviceSession?>(null) }
    var showLogoutOthersConfirm by remember { mutableStateOf(false) }
    val otherDeviceCount = remember(devices) { devices.count { !it.isCurrentDevice } }

    LaunchedEffect(Unit) {
        onRefreshDevices()
        while (true) {
            delay(20_000L)
            onRefreshDevices()
        }
    }

    if (showLogoutOthersConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutOthersConfirm = false },
            title = { Text("Sign out all other devices?") },
            text = {
                Text("This will sign out $otherDeviceCount other signed-in device(s). Your current phone stays signed in.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutOthersConfirm = false
                        onLogoutOtherDevices()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    modifier = Modifier.testTag("confirm_logout_other_devices_button")
                ) { Text("Sign Out Others") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLogoutOthersConfirm = false },
                    modifier = Modifier.testTag("cancel_logout_other_devices_button")
                ) { Text("Cancel") }
            }
        )
    }

    val activeRemoveTarget = pendingRemoveDevice
    if (activeRemoveTarget != null) {
        val target = activeRemoveTarget
        AlertDialog(
            onDismissRequest = { pendingRemoveDevice = null },
            title = { Text("Remove device?") },
            text = {
                Text(
                    if (target.isCurrentDevice) {
                        "Removing this device will immediately log you out of ZULVAZA Seller Center on this phone."
                    } else {
                        "This will end the session for ${target.os} · ${target.browser} and sign it out."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRemoveDevice = null
                        onRemoveDevice(target.rowId, target.deviceId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveDevice = null }) { Text("Cancel") }
            }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("devices_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Device Logins",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onRefreshDevices,
                    enabled = !isBusy && !isRefreshing,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("devices_sync_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sync", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefreshDevices,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (otherDeviceCount > 0) {
                        OutlinedButton(
                            onClick = { showLogoutOthersConfirm = true },
                            enabled = !isBusy && !isRefreshing,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("logout_other_devices_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign out all other devices ($otherDeviceCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (devices.isEmpty()) {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Devices,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = if (isRefreshing) "Syncing active devices..." else "No active device sessions",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Pull down or tap Sync to load signed-in phones and computers.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    devices.forEach { device ->
                        val isDeviceOnline = device.isCurrentlyOnline()
                        val deviceIcon = when {
                            device.deviceType.equals("Mobile", ignoreCase = true) -> Icons.Default.PhoneAndroid
                            device.deviceType.equals("Tablet", ignoreCase = true) -> Icons.Default.TabletAndroid
                            else -> Icons.Default.LaptopMac
                        }

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.dp,
                                if (device.isCurrentDevice) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("device_card_${device.deviceId}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = (if (isDeviceOnline) SuccessGreen else MaterialTheme.colorScheme.outline).copy(alpha = 0.14f),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = deviceIcon,
                                                contentDescription = device.deviceType,
                                                tint = if (isDeviceOnline) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.align(Alignment.CenterVertically)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isDeviceOnline) SuccessGreen else MaterialTheme.colorScheme.outline
                                                        )
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isDeviceOnline) "Online" else "Offline",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isDeviceOnline) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                                                StatusPill(
                                                    text = device.deviceType,
                                                    bg = MaterialTheme.colorScheme.surfaceVariant,
                                                    fg = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (device.isCurrentDevice) {
                                                Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                                                    StatusPill(
                                                        text = "This device",
                                                        bg = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                                        fg = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }

                                        Text(
                                            text = "${device.os} · ${device.browser}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }

                                    IconButton(
                                        onClick = { pendingRemoveDevice = device },
                                        enabled = !isBusy,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("remove_device_${device.deviceId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Remove device",
                                            tint = ErrorRed
                                        )
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = device.locationDisplay,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Public,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "IP: ${device.ipAddress}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(
                                        Icons.Default.AccessTime,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Last active: ${Formatters.formatSessionTimestamp(device.lastSeenEpochSec, device.lastSeenAtIso)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "First login: ${Formatters.formatSessionTimestamp(device.createdAtEpochSec, device.createdAtIso)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SecurityActivityPage(
    events: List<SecurityActivityEvent>,
    isLoading: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("security_activity_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "Security Activity",
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Last 30 days (up to 100 entries)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier.testTag("security_activity_refresh_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh activity")
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = isLoading,
                onRefresh = onRefresh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!errorMessage.isNullOrBlank()) {
                        val errFg = statusForeground(ErrorRed, ErrorRedLight)
                        Surface(
                            color = statusSoftContainer(ErrorRedLight, ErrorRedSoft),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, errFg.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = errFg, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = errFg,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onRefresh) {
                                    Text("Retry", color = errFg)
                                }
                            }
                        }
                    }

                    if (isLoading && events.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    } else if (events.isEmpty()) {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = "No security events yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Sign-in locks, password changes, authenticator updates, and device sign-outs from the last 30 days will appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    } else {
                        val warnFg = statusForeground(WarningAmber, WarningAmberLight)
                        val warnSoft = statusSoftContainer(WarningAmberLight, WarningAmberSoft)
                        events.forEach { ev ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (ev.isWarning) warnSoft else MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (ev.isWarning) warnFg.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("security_event_${ev.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = (if (ev.isWarning) warnFg else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (ev.isWarning) Icons.Default.Warning else Icons.Default.Security,
                                                contentDescription = null,
                                                tint = if (ev.isWarning) warnFg else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = ev.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (ev.isWarning) warnFg else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (ev.detail.isNotBlank()) {
                                            Text(
                                                text = ev.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        val metaParts = buildList {
                                            if (ev.device.isNotBlank()) add(ev.device)
                                            if (ev.ip.isNotBlank()) add("IP ${ev.ip}")
                                        }
                                        if (metaParts.isNotEmpty()) {
                                            Text(
                                                text = metaParts.joinToString(" · "),
                                                fontFamily = JetBrainsMonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (ev.createdAt.isNotBlank()) {
                                            Text(
                                                text = Formatters.formatIsoTimestamp(ev.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                }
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
private fun VerificationDetailsPage(
    verification: SellerVerification,
    resolveDocUrl: (String) -> String?,
    resolveFaceUrl: (String) -> String?,
    onOpenEditor: () -> Unit,
    onBack: () -> Unit
) {
    SecureScreenEffect()
    BackHandler { onBack() }

    val d = verification.details
    val statusColor = when (verification.status) {
        VerificationStatus.APPROVED -> SuccessGreen
        VerificationStatus.PENDING -> MaterialTheme.colorScheme.primary
        VerificationStatus.REJECTED, VerificationStatus.SUSPENDED -> ErrorRed
        VerificationStatus.UNSUBMITTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("verification_details_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text("Verification Details", style = MaterialTheme.typography.headlineSmall)
        }

        // Status Card
        Surface(
            color = statusColor.copy(alpha = 0.10f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = 0.18f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = statusColor)
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Status: ${verification.status.label}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    if (!verification.reason.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = verification.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorRed
                        )
                    } else if (!verification.submittedAt.isNullOrBlank()) {
                        Text(
                            text = "Submitted: ${Formatters.formatIsoTimestamp(verification.submittedAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Submitted Identity Info
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Identity Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                VerificationDetailRow("Full Name", d.fullName.ifBlank { "—" })
                VerificationDetailRow("CNIC Number", Formatters.formatCnicDisplay(d.cnic).ifBlank { "—" })
                VerificationDetailRow("Date of Birth", Formatters.formatIsoToDmyDisplay(d.dateOfBirth).ifBlank { "—" })
                VerificationDetailRow("Gender", d.gender.replaceFirstChar { it.uppercase() }.ifBlank { "—" })
                VerificationDetailRow("Issue Date", Formatters.formatIsoToDmyDisplay(d.issueDate).ifBlank { "—" })
                VerificationDetailRow("Expiry Date", Formatters.formatIsoToDmyDisplay(d.expiryDate).ifBlank { "—" })
                VerificationDetailRow("Mobile Phone", d.phone.ifBlank { "—" })
                VerificationDetailRow("WhatsApp", d.whatsapp.ifBlank { "—" })
            }
        }

        // Submitted Address Info
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Pickup & Business Address", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                VerificationDetailRow("City", d.city.ifBlank { "—" })
                VerificationDetailRow("Province / State", d.state.ifBlank { "—" })
                VerificationDetailRow("Street / Block", d.street.ifBlank { "—" })
                VerificationDetailRow("Address", d.address.ifBlank { "—" })
                if (d.address2.isNotBlank()) {
                    VerificationDetailRow("Address Line 2", d.address2)
                }
                VerificationDetailRow("Postal Code", d.zipCode.ifBlank { "—" })
            }
        }

        // Verified Face Photo Preview
        if (d.facePhoto.isNotBlank()) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SignedRemoteImage(
                        url = resolveFaceUrl(d.facePhoto),
                        contentDescription = "Verified face photo",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text("Live Face Liveness Photo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Verified 5-angle selfie submitted for KYC review.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // CNIC Photos Preview
        if (d.cnicFront.isNotBlank() || d.cnicBack.isNotBlank()) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Submitted CNIC Documents", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Front Side", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            SignedRemoteImage(
                                url = resolveDocUrl(d.cnicFront),
                                contentDescription = "CNIC Front",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Back Side", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            SignedRemoteImage(
                                url = resolveDocUrl(d.cnicBack),
                                contentDescription = "CNIC Back",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                        }
                    }
                }
            }
        }

        if (verification.status == VerificationStatus.REJECTED || verification.status == VerificationStatus.UNSUBMITTED) {
            Button(
                onClick = onOpenEditor,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("resubmit_verification_button")
            ) {
                Text("Update & Resubmit Verification", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun VerificationDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
private fun AppUpdatePage(
    updateState: ApkUpdateUiState,
    onCheckForUpdate: (Boolean) -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onInstallUpdate: () -> Unit,
    onToggleAutoDownload: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        onCheckForUpdate(false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("app_update_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "App Updates",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { onCheckForUpdate(true) },
                    enabled = !updateState.isChecking,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("check_app_update_button")
                ) {
                    if (updateState.isChecking) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Checking...")
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Check")
                    }
                }
            }

            // Hero Installed Version Card (Clean — Version Name Only, No Build Numbers)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (updateState.updateAvailable) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                ),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val okFg = statusForeground(SuccessGreen, SuccessGreenLight)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = (if (updateState.updateAvailable) MaterialTheme.colorScheme.primary else okFg).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, (if (updateState.updateAvailable) MaterialTheme.colorScheme.primary else okFg).copy(alpha = 0.28f)),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (updateState.updateAvailable) {
                                    Icons.Default.SystemUpdate
                                } else {
                                    Icons.Default.CheckCircle
                                },
                                contentDescription = null,
                                tint = if (updateState.updateAvailable) MaterialTheme.colorScheme.primary else okFg,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "ZULVAZA Seller Center",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    StatusPill(
                        text = when {
                            updateState.isChecking -> "Checking for updates..."
                            updateState.updateAvailable -> "New Version Available"
                            else -> "Up to date"
                        },
                        bg = when {
                            updateState.updateAvailable -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            updateState.isChecking -> MaterialTheme.colorScheme.surfaceVariant
                            else -> statusSoftContainer(SuccessGreenLight, SuccessGreenSoft)
                        },
                        fg = when {
                            updateState.updateAvailable -> MaterialTheme.colorScheme.primary
                            updateState.isChecking -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> okFg
                        }
                    )

                    if (updateState.lastCheckedAtMs > 0L) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val formattedTime = remember(updateState.lastCheckedAtMs) {
                            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                                .format(Date(updateState.lastCheckedAtMs))
                        }
                        Text(
                            text = "Last checked $formattedTime",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!updateState.checkError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = statusSoftContainer(ErrorRedLight, ErrorRedSoft),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, statusForeground(ErrorRed, ErrorRedLight).copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = statusForeground(ErrorRed, ErrorRedLight),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = updateState.checkError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = statusForeground(ErrorRed, ErrorRedLight)
                                )
                            }
                        }
                    }
                }
            }

            // Available Release & Live Download Progress Card
            val release = updateState.release
            if (updateState.updateAvailable && release != null) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Latest Release",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "v${release.versionName}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            StatusPill(
                                text = if (release.mandatory) "Required" else "Available",
                                bg = if (release.mandatory) statusSoftContainer(WarningAmberLight, WarningAmberSoft) else statusSoftContainer(SuccessGreenLight, SuccessGreenSoft),
                                fg = if (release.mandatory) statusForeground(WarningAmber, WarningAmberLight) else statusForeground(SuccessGreen, SuccessGreenLight)
                            )
                        }

                        if (release.releaseNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "What's New",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = release.releaseNotes,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        when (updateState.downloadStatus) {
                            ApkDownloadStatus.IDLE -> {
                                Button(
                                    onClick = onDownloadUpdate,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("download_app_update_button")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Download & Install",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            ApkDownloadStatus.DOWNLOADING,
                            ApkDownloadStatus.PAUSED -> {
                                val progressFraction = (updateState.progressPercent.coerceIn(0, 100)) / 100f
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (updateState.downloadStatus == ApkDownloadStatus.PAUSED) {
                                                    "Download paused"
                                                } else {
                                                    "Downloading new version"
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${updateState.progressPercent}%",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        LinearProgressIndicator(
                                            progress = { progressFraction },
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(CircleShape)
                                        )
                                        val dlMb = updateState.downloadedBytes / (1024.0 * 1024.0)
                                        val totalMb = updateState.totalBytes / (1024.0 * 1024.0)
                                        val speedLabel = when {
                                            updateState.speedBytesPerSec >= 1024L * 1024L ->
                                                String.format(
                                                    Locale.US,
                                                    "%.1f MB/s",
                                                    updateState.speedBytesPerSec / (1024.0 * 1024.0)
                                                )
                                            updateState.speedBytesPerSec >= 1024L ->
                                                String.format(
                                                    Locale.US,
                                                    "%d KB/s",
                                                    updateState.speedBytesPerSec / 1024L
                                                )
                                            else -> ""
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (updateState.totalBytes > 0L) {
                                                    String.format(Locale.US, "%.1f / %.1f MB", dlMb, totalMb)
                                                } else {
                                                    String.format(Locale.US, "%.1f MB", dlMb)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (speedLabel.isNotBlank()) {
                                                Text(
                                                    text = speedLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = onCancelDownload,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("cancel_app_update_button")
                                ) {
                                    Text("Cancel Download")
                                }
                            }

                            ApkDownloadStatus.VERIFYING -> {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.5.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "Verifying update signature & preparing installer...",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            ApkDownloadStatus.READY_TO_INSTALL -> {
                                if (updateState.needsUnknownSourcesPermission) {
                                    val warnFg = statusForeground(WarningAmber, WarningAmberLight)
                                    Surface(
                                        color = statusSoftContainer(WarningAmberLight, WarningAmberSoft),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, warnFg.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Warning,
                                                contentDescription = null,
                                                tint = warnFg,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Allow \"Install unknown apps\" once to let Seller Center install updates automatically.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                }

                                Button(
                                    onClick = onInstallUpdate,
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("install_app_update_button")
                                ) {
                                    Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (updateState.needsUnknownSourcesPermission) {
                                            "Allow & Install Update"
                                        } else {
                                            "Install Update"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            ApkDownloadStatus.FAILED -> {
                                val errFg = statusForeground(ErrorRed, ErrorRedLight)
                                if (!updateState.errorMessage.isNullOrBlank()) {
                                    Surface(
                                        color = statusSoftContainer(ErrorRedLight, ErrorRedSoft),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, errFg.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.ErrorOutline,
                                                contentDescription = null,
                                                tint = errFg,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = updateState.errorMessage,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = errFg
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                                Button(
                                    onClick = onRetryDownload,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("retry_app_update_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Retry Download",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (!updateState.isChecking && updateState.checkError == null) {
                val okFg = statusForeground(SuccessGreen, SuccessGreenLight)
                Surface(
                    color = statusSoftContainer(SuccessGreenLight, SuccessGreenSoft),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, okFg.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = okFg,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Everything is up to date",
                                style = MaterialTheme.typography.titleSmall,
                                color = okFg,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "You're running the latest verified ZULVAZA Seller Center release.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Auto-update Toggle Card (Default ON)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-update app",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Automatically download new releases silently and launch the installer when ready.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = updateState.autoDownloadEnabled,
                        onCheckedChange = onToggleAutoDownload,
                        modifier = Modifier.testTag("auto_download_updates_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AppearancePage(
    themeMode: com.zulvaza.sellercenter.ui.theme.ThemeMode,
    themePreset: com.zulvaza.sellercenter.ui.theme.ThemePreset,
    onSetThemeMode: (com.zulvaza.sellercenter.ui.theme.ThemeMode) -> Unit,
    onSetThemePreset: (com.zulvaza.sellercenter.ui.theme.ThemePreset) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val isDarkActive = when (themeMode) {
        com.zulvaza.sellercenter.ui.theme.ThemeMode.DARK -> true
        com.zulvaza.sellercenter.ui.theme.ThemeMode.LIGHT -> false
        com.zulvaza.sellercenter.ui.theme.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("appearance_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Appearance",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Dark Mode Switch Card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dark Mode",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isDarkActive) "Midnight surface active" else "Light surface active",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = themeMode == com.zulvaza.sellercenter.ui.theme.ThemeMode.DARK,
                            onCheckedChange = { enabled ->
                                onSetThemeMode(
                                    if (enabled) com.zulvaza.sellercenter.ui.theme.ThemeMode.DARK
                                    else com.zulvaza.sellercenter.ui.theme.ThemeMode.LIGHT
                                )
                            },
                            modifier = Modifier.testTag("dark_mode_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val modes = listOf(
                            com.zulvaza.sellercenter.ui.theme.ThemeMode.LIGHT to "Light",
                            com.zulvaza.sellercenter.ui.theme.ThemeMode.DARK to "Dark",
                            com.zulvaza.sellercenter.ui.theme.ThemeMode.SYSTEM to "System"
                        )
                        modes.forEach { (mode, label) ->
                            val selected = themeMode == mode
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSetThemeMode(mode) }
                                    .testTag("theme_mode_${mode.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Theme Designs 2x2 Grid
            Text(
                text = "Theme Design",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                com.zulvaza.sellercenter.ui.theme.ThemePreset.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { preset ->
                            val selected = themePreset == preset
                            val swatchPrimary = if (isDarkActive) preset.primaryOnDark else preset.primary
                            val swatchSoft = if (isDarkActive) preset.softDark else preset.softLight
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) swatchPrimary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onSetThemePreset(preset) }
                                    .testTag("theme_preset_${preset.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Mini preview bar (strictly single-family swatches)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchPrimary)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchSoft)
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Selected theme",
                                                tint = swatchPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(swatchPrimary.copy(alpha = 0.85f))
                                    )

                                    Column {
                                        Text(
                                            text = preset.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = preset.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

