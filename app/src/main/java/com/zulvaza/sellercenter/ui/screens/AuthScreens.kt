package com.zulvaza.sellercenter.ui.screens

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import com.zulvaza.sellercenter.ui.icons.ErrorOutline
import com.zulvaza.sellercenter.ui.icons.MarkEmailRead
import com.zulvaza.sellercenter.ui.icons.RadioButtonUnchecked
import com.zulvaza.sellercenter.ui.icons.Security
import com.zulvaza.sellercenter.ui.icons.Visibility
import com.zulvaza.sellercenter.ui.icons.VisibilityOff
import androidx.compose.material.icons.outlined.Email
import com.zulvaza.sellercenter.ui.icons.EnhancedEncryption
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import com.zulvaza.sellercenter.ui.icons.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zulvaza.sellercenter.R
import com.zulvaza.sellercenter.data.model.PasswordStrength
import com.zulvaza.sellercenter.ui.components.OtpCodeBoxes
import com.zulvaza.sellercenter.ui.components.SecureScreenEffect
import com.zulvaza.sellercenter.ui.components.ZulvazaFieldShape
import com.zulvaza.sellercenter.ui.components.zulvazaOutlinedFieldColors
import com.zulvaza.sellercenter.ui.state.RecoveryStep
import com.zulvaza.sellercenter.ui.theme.ErrorRed
import com.zulvaza.sellercenter.ui.theme.ErrorRedLight
import com.zulvaza.sellercenter.ui.theme.ErrorRedSoft
import com.zulvaza.sellercenter.ui.theme.LocalIsDarkTheme
import com.zulvaza.sellercenter.ui.theme.SuccessGreen
import com.zulvaza.sellercenter.ui.theme.SuccessGreenLight
import com.zulvaza.sellercenter.ui.theme.WarningAmber
import com.zulvaza.sellercenter.ui.theme.WarningAmberLight
import com.zulvaza.sellercenter.ui.theme.statusForeground
import com.zulvaza.sellercenter.ui.theme.statusSoftContainer
import com.zulvaza.sellercenter.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SellerCanvasBg: Color
    @Composable get() = MaterialTheme.colorScheme.background
private val SellerHeadingInk: Color
    @Composable get() = MaterialTheme.colorScheme.onBackground
private val SellerMutedInk: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val SellerCardBorder: Color
    @Composable get() = MaterialTheme.colorScheme.outline

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SignUpScreen(
    otpPendingEmail: String?,
    authErrorMessage: String?,
    otpErrorNonce: Int = 0,
    isBusy: Boolean,
    onClearAuthError: () -> Unit,
    onSignUp: (email: String, password: String) -> Unit,
    onVerifyOtp: (email: String, code: String) -> Unit,
    onResendOtp: (email: String) -> Unit,
    onCancelOtp: () -> Unit,
    onGoToLogin: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler {
        if (otpPendingEmail != null) onCancelOtp() else onGoToLogin()
    }
    if (otpPendingEmail == null) {
        SecureScreenEffect()
    }

    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var acceptedTerms by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var otpCode by remember { mutableStateOf("") }
    var resendSeconds by remember { mutableIntStateOf(60) }

    LaunchedEffect(otpPendingEmail) {
        if (otpPendingEmail != null) {
            otpCode = ""
            resendSeconds = 60
            while (resendSeconds > 0) {
                delay(1000)
                resendSeconds--
            }
        }
    }

    LaunchedEffect(otpErrorNonce) {
        if (otpErrorNonce > 0) {
            otpCode = ""
        }
    }

    val strength = remember(password) { Formatters.evaluatePasswordStrength(password) }
    val emailValid = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val passwordValid = password.length >= 8
    val hasLetterAndNumber = password.any { it.isDigit() } && password.any { it.isLetter() }
    val hasSymbol = password.any { !it.isLetterOrDigit() }
    val passwordsMatch = confirmPassword.isNotEmpty() && password == confirmPassword

    fun submitSignUp() {
        when {
            !emailValid -> validationError = "Please enter a valid seller email address."
            !passwordValid -> validationError = "Password must be at least 8 characters."
            !passwordsMatch -> validationError = "Passwords do not match."
            !acceptedTerms -> validationError = "Please agree to the ZULVAZA Terms & Conditions."
            else -> {
                validationError = null
                onClearAuthError()
                onSignUp(email.trim(), password)
            }
        }
    }

    val displayError = validationError ?: authErrorMessage

    SellerAuthWorkspaceShell(
        showBack = true,
        onBackClick = { if (otpPendingEmail != null) onCancelOtp() else onGoToLogin() },
        headerSubtitle = if (otpPendingEmail == null) {
            "Open your ZULVAZA Seller Store"
        } else {
            "Enter the 6-digit code sent to $otpPendingEmail"
        },
        bottomSwitchContent = if (otpPendingEmail == null) {
            {
                AuthPageSwitchFooter(
                    prompt = "Already have a seller account?",
                    buttonText = "Sign In",
                    onClick = {
                        validationError = null
                        onClearAuthError()
                        onGoToLogin()
                    }
                )
            }
        } else null
    ) {
        if (otpPendingEmail == null) {
            val emailBringer = remember { BringIntoViewRequester() }
            val passBringer = remember { BringIntoViewRequester() }
            val confirmBringer = remember { BringIntoViewRequester() }

            Text(
                text = "Create Seller Account",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = SellerHeadingInk
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Register your store to start selling on ZULVAZA.",
                style = MaterialTheme.typography.bodySmall,
                color = SellerMutedInk
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (!displayError.isNullOrBlank()) {
                AuthErrorCallout(displayError)
                Spacer(modifier = Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    validationError = null
                    onClearAuthError()
                },
                label = { Text("Seller Email", maxLines = 1) },
                placeholder = { Text("seller@store.com", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Email,
                        contentDescription = null,
                        tint = SellerMutedInk,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (email.isNotEmpty()) {
                    {
                        IconButton(onClick = { email = ""; validationError = null; onClearAuthError() }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear email", tint = SellerMutedInk, modifier = Modifier.size(18.dp))
                        }
                    }
                } else null,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    letterSpacing = (-0.1).sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                singleLine = true,
                isError = email.isNotBlank() && !emailValid,
                shape = ZulvazaFieldShape,
                colors = zulvazaOutlinedFieldColors(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(emailBringer)
                    .onFocusChanged { if (it.isFocused) scope.launch { emailBringer.bringIntoView() } }
                    .testTag("signup_email_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    validationError = null
                    onClearAuthError()
                },
                label = { Text("Password") },
                placeholder = { Text("Minimum 8 characters") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = SellerMutedInk
                    )
                },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        AnimatedContent(targetState = showPassword, label = "signupEye1") { visible ->
                            Icon(
                                imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (visible) "Hide password" else "Show password",
                                tint = SellerMutedInk
                            )
                        }
                    }
                },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                shape = ZulvazaFieldShape,
                colors = zulvazaOutlinedFieldColors(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(passBringer)
                    .onFocusChanged { if (it.isFocused) scope.launch { passBringer.bringIntoView() } }
                    .testTag("signup_password_input")
            )

            if (password.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                    PasswordStrengthMeter(strength = strength, lengthOk = passwordValid)
                    Spacer(modifier = Modifier.height(4.dp))
                    PasswordChecklistRow(label = "Minimum 8 characters", met = passwordValid)
                    PasswordChecklistRow(label = "Letters & numbers recommended", met = hasLetterAndNumber)
                    PasswordChecklistRow(label = "Special symbol (!@#$%^&*)", met = hasSymbol)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it
                    validationError = null
                    onClearAuthError()
                },
                label = { Text("Confirm Password") },
                placeholder = { Text("Re-enter password") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.EnhancedEncryption,
                        contentDescription = null,
                        tint = SellerMutedInk
                    )
                },
                trailingIcon = {
                    IconButton(onClick = { showConfirm = !showConfirm }) {
                        AnimatedContent(targetState = showConfirm, label = "signupEye2") { visible ->
                            Icon(
                                imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (visible) "Hide confirm password" else "Show confirm password",
                                tint = SellerMutedInk
                            )
                        }
                    }
                },
                singleLine = true,
                isError = confirmPassword.isNotEmpty() && !passwordsMatch,
                visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
                shape = ZulvazaFieldShape,
                colors = zulvazaOutlinedFieldColors(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submitSignUp() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(confirmBringer)
                    .onFocusChanged { if (it.isFocused) scope.launch { confirmBringer.bringIntoView() } }
                    .testTag("signup_confirm_password_input")
            )

            if (confirmPassword.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = if (passwordsMatch) Icons.Default.CheckCircle else Icons.Default.Close,
                        contentDescription = null,
                        tint = if (passwordsMatch) SuccessGreen else ErrorRed,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (passwordsMatch) "Passwords match" else "Passwords do not match",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (passwordsMatch) SuccessGreen else ErrorRed
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        acceptedTerms = !acceptedTerms
                        validationError = null
                        onClearAuthError()
                    }
                    .padding(horizontal = 2.dp, vertical = 4.dp)
                    .testTag("signup_terms_checkbox"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = acceptedTerms,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.primary,
                        uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        checkmarkColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "I agree to the ZULVAZA Seller Terms & Conditions",
                    style = MaterialTheme.typography.bodySmall,
                    color = SellerMutedInk
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            SellerPrimaryButton(
                text = "Create Seller Account",
                isBusy = isBusy,
                onClick = ::submitSignUp,
                testTag = "signup_submit_button"
            )
        } else {
            if (!authErrorMessage.isNullOrBlank()) {
                AuthErrorCallout(authErrorMessage)
                Spacer(modifier = Modifier.height(14.dp))
            }
            OtpVerifySection(
                helperNote = "Enter the 6-digit verification code sent to your inbox.",
                code = otpCode,
                resendSeconds = resendSeconds,
                isBusy = isBusy,
                onCodeChange = {
                    otpCode = it
                    onClearAuthError()
                },
                onVerify = { onVerifyOtp(otpPendingEmail, it) },
                onResend = {
                    onClearAuthError()
                    onResendOtp(otpPendingEmail)
                    resendSeconds = 60
                },
                onCancel = onCancelOtp,
                verifyButtonTag = "otp_verify_button"
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LoginScreen(
    requiresMfa: Boolean,
    loginVerifyEmail: String? = null,
    loginVerifyCodeSent: Boolean = true,
    loginVerifyServerError: String? = null,
    loginVerifyOtpErrorNonce: Int = 0,
    loginVerifyResendCooldownNonce: Int = 0,
    loginLockedUntilEpochMs: Long = 0L,
    recoveryStep: RecoveryStep,
    recoveryEmail: String,
    recoveryErrorMessage: String?,
    recoveryOtpErrorNonce: Int = 0,
    authErrorMessage: String?,
    isBusy: Boolean,
    onClearAuthError: () -> Unit,
    onLogin: (email: String, password: String) -> Unit,
    onVerifyLoginEmailOtp: (code: String) -> Unit = {},
    onResendLoginEmailOtp: () -> Unit = {},
    onCancelLoginEmailVerify: () -> Unit = {},
    onOpenForgotPassword: (String) -> Unit,
    onSendPasswordReset: (email: String) -> Unit,
    onVerifyRecoveryOtp: (code: String) -> Unit,
    onResendRecoveryOtp: () -> Unit,
    onSaveRecoveredPassword: (newPassword: String) -> Unit,
    onChangeRecoveryEmail: () -> Unit,
    onCancelRecovery: () -> Unit,
    onVerifyMfa: (code: String) -> Unit,
    onRecoverWithBackupCode: (code: String) -> Unit = {},
    onCancelMfa: () -> Unit,
    onGoToSignUp: () -> Unit,
    onContinueAsGuest: () -> Unit = {},
    onBack: () -> Unit
) {
    val isVerifyingLoginEmail = !loginVerifyEmail.isNullOrBlank()
    val inSubFlow = requiresMfa || isVerifyingLoginEmail || recoveryStep != RecoveryStep.NONE
    val needsSecureScreen = requiresMfa ||
        isVerifyingLoginEmail ||
        recoveryStep == RecoveryStep.NONE ||
        recoveryStep == RecoveryStep.NEW_PASSWORD
    if (needsSecureScreen) {
        SecureScreenEffect()
    }

    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var loginValidationError by remember { mutableStateOf<String?>(null) }
    var totpCode by remember { mutableStateOf("") }
    var loginVerifyOtpCode by remember(loginVerifyEmail) { mutableStateOf("") }
    var loginVerifyResendSeconds by remember(loginVerifyEmail) { mutableIntStateOf(0) }
    var useBackupCodeMode by remember(requiresMfa) { mutableStateOf(false) }
    var backupCodeInput by remember(requiresMfa) { mutableStateOf("") }
    var remainingLockSeconds by remember(loginLockedUntilEpochMs) {
        val diff = ((loginLockedUntilEpochMs - System.currentTimeMillis()) / 1000L).toInt()
        mutableIntStateOf(diff.coerceAtLeast(0))
    }

    fun exitLoginEmailVerify() {
        password = ""
        loginVerifyOtpCode = ""
        loginValidationError = null
        onCancelLoginEmailVerify()
    }

    if (inSubFlow) {
        BackHandler {
            when {
                isVerifyingLoginEmail -> exitLoginEmailVerify()
                requiresMfa -> onCancelMfa()
                recoveryStep == RecoveryStep.OTP -> onChangeRecoveryEmail()
                else -> onCancelRecovery()
            }
        }
    }

    var emailInput by remember(recoveryStep, recoveryEmail) { mutableStateOf(recoveryEmail) }
    var recoveryOtp by remember(recoveryStep, recoveryEmail) { mutableStateOf("") }
    var recoveryResendSeconds by remember { mutableIntStateOf(60) }
    var newPassword by remember(recoveryStep) { mutableStateOf("") }
    var confirmNewPassword by remember(recoveryStep) { mutableStateOf("") }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmNewPassword by remember { mutableStateOf(false) }

    LaunchedEffect(loginVerifyOtpErrorNonce) {
        if (loginVerifyOtpErrorNonce > 0 && isVerifyingLoginEmail) {
            loginVerifyOtpCode = ""
        }
    }

    LaunchedEffect(loginVerifyEmail, loginVerifyResendCooldownNonce) {
        if (!loginVerifyEmail.isNullOrBlank() && loginVerifyResendCooldownNonce > 0) {
            loginVerifyResendSeconds = 60
            while (loginVerifyResendSeconds > 0) {
                delay(1000)
                loginVerifyResendSeconds--
            }
        } else {
            loginVerifyResendSeconds = 0
        }
    }

    LaunchedEffect(loginLockedUntilEpochMs) {
        if (loginLockedUntilEpochMs > System.currentTimeMillis()) {
            while (true) {
                val left = ((loginLockedUntilEpochMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
                remainingLockSeconds = left
                if (left <= 0) break
                delay(1000)
            }
        } else {
            remainingLockSeconds = 0
        }
    }

    LaunchedEffect(recoveryOtpErrorNonce) {
        if (recoveryOtpErrorNonce > 0 && recoveryStep == RecoveryStep.OTP) {
            recoveryOtp = ""
        }
    }

    LaunchedEffect(recoveryStep, recoveryEmail) {
        if (recoveryStep == RecoveryStep.OTP) {
            recoveryResendSeconds = 60
            while (recoveryResendSeconds > 0) {
                delay(1000)
                recoveryResendSeconds--
            }
        }
    }

    fun submitLogin() {
        val trimmedEmail = email.trim()
        when {
            trimmedEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> {
                loginValidationError = "Please enter a valid seller email address."
            }
            password.isBlank() -> {
                loginValidationError = "Please enter your password."
            }
            else -> {
                loginValidationError = null
                onClearAuthError()
                onLogin(trimmedEmail, password)
            }
        }
    }

    val headerSubtitle = when {
        isVerifyingLoginEmail -> "Verify your seller email to finish signing in"
        requiresMfa -> "Enter the 6-digit code from your authenticator app"
        recoveryStep == RecoveryStep.EMAIL -> "Step 1 of 3 • Enter your seller email"
        recoveryStep == RecoveryStep.OTP -> "Step 2 of 3 • Code sent to $recoveryEmail"
        recoveryStep == RecoveryStep.NEW_PASSWORD -> "Step 3 of 3 • Set a new password"
        recoveryStep == RecoveryStep.SUCCESS -> "Your seller password has been reset"
        else -> "Manage products, orders & store growth"
    }

    val displayLoginError = loginValidationError ?: authErrorMessage

    SellerAuthWorkspaceShell(
        showBack = inSubFlow,
        onBackClick = {
            when {
                isVerifyingLoginEmail -> exitLoginEmailVerify()
                requiresMfa -> onCancelMfa()
                recoveryStep == RecoveryStep.OTP -> onChangeRecoveryEmail()
                else -> onCancelRecovery()
            }
        },
        headerSubtitle = headerSubtitle,
        bottomSwitchContent = if (!inSubFlow) {
            {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AuthPageSwitchFooter(
                        prompt = "New to ZULVAZA?",
                        buttonText = "Create Seller Account",
                        testTag = "login_create_seller_button",
                        onClick = {
                            loginValidationError = null
                            onClearAuthError()
                            onGoToSignUp()
                        }
                    )
                    OutlinedButton(
                        onClick = {
                            loginValidationError = null
                            onClearAuthError()
                            onContinueAsGuest()
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            contentColor = SellerHeadingInk
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("login_guest_mode_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Continue as Guest",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Guest mode saves products, images & store locally on this device",
                        style = MaterialTheme.typography.bodySmall,
                        color = SellerMutedInk,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else null
    ) {
        when {
            isVerifyingLoginEmail -> {
                val topError = when {
                    !authErrorMessage.isNullOrBlank() -> authErrorMessage
                    !loginVerifyCodeSent && !loginVerifyServerError.isNullOrBlank() -> loginVerifyServerError
                    else -> null
                }
                if (!topError.isNullOrBlank()) {
                    AuthErrorCallout(topError)
                    Spacer(modifier = Modifier.height(14.dp))
                }
                OtpVerifySection(
                    title = "Verify your email",
                    helperNote = "Your account is not verified yet. Enter the code we sent to $loginVerifyEmail.",
                    code = loginVerifyOtpCode,
                    resendSeconds = loginVerifyResendSeconds,
                    isBusy = isBusy,
                    onCodeChange = {
                        loginVerifyOtpCode = it
                        onClearAuthError()
                    },
                    onVerify = { onVerifyLoginEmailOtp(it) },
                    onResend = {
                        onClearAuthError()
                        onResendLoginEmailOtp()
                    },
                    onCancel = ::exitLoginEmailVerify,
                    verifyButtonTag = "login_email_otp_verify_button",
                    cancelButtonText = "Back to login"
                )
            }

            requiresMfa -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (useBackupCodeMode) "Use a Backup Code" else "Two-Factor Verification",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = SellerHeadingInk
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (useBackupCodeMode) {
                            "Enter one of your 8 one-time recovery codes (XXXX-XXXX). This removes your authenticator so you can set up a new one."
                        } else {
                            "Enter the 6-digit code from your authenticator app."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SellerMutedInk,
                        textAlign = TextAlign.Center
                    )
                    if (!authErrorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AuthErrorCallout(authErrorMessage)
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    if (useBackupCodeMode) {
                        OutlinedTextField(
                            value = backupCodeInput,
                            onValueChange = { raw ->
                                backupCodeInput = raw.uppercase().take(12)
                                onClearAuthError()
                            },
                            label = { Text("Backup Code") },
                            placeholder = { Text("XXXX-XXXX") },
                            singleLine = true,
                            enabled = !isBusy,
                            shape = ZulvazaFieldShape,
                            colors = zulvazaOutlinedFieldColors(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (backupCodeInput.trim().length >= 6 && !isBusy) {
                                        onRecoverWithBackupCode(backupCodeInput.trim())
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_code_recovery_input")
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        SellerPrimaryButton(
                            text = "Recover Account",
                            busyText = "Verifying code...",
                            isBusy = isBusy,
                            enabled = backupCodeInput.trim().length >= 6 && !isBusy,
                            onClick = { onRecoverWithBackupCode(backupCodeInput.trim()) },
                            testTag = "backup_code_recovery_submit_button"
                        )
                    } else {
                        OtpCodeBoxes(
                            code = totpCode,
                            onCodeChange = {
                                totpCode = it
                                onClearAuthError()
                            },
                            onComplete = { code -> if (!isBusy) onVerifyMfa(code) },
                            enabled = !isBusy
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        SellerPrimaryButton(
                            text = "Verify Authenticator",
                            isBusy = isBusy,
                            enabled = totpCode.length == 6 && !isBusy,
                            onClick = { onVerifyMfa(totpCode) },
                            testTag = "mfa_verify_button"
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            useBackupCodeMode = !useBackupCodeMode
                            onClearAuthError()
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mfa_backup_code_toggle_button")
                    ) {
                        Text(
                            text = if (useBackupCodeMode) "Use authenticator app instead" else "Use a backup code",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            recoveryStep == RecoveryStep.EMAIL -> {
                val emailValid = Patterns.EMAIL_ADDRESS.matcher(emailInput.trim()).matches()
                Text(
                    text = "Reset Seller Password",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = SellerHeadingInk
                )
                Spacer(modifier = Modifier.height(12.dp))
                RecoveryStepBar(activeStep = 1)
                Spacer(modifier = Modifier.height(18.dp))

                if (recoveryErrorMessage != null) {
                    AuthErrorCallout(recoveryErrorMessage)
                    Spacer(modifier = Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text("Seller Email") },
                    placeholder = { Text("seller@store.com") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Email,
                            contentDescription = null,
                            tint = SellerMutedInk
                        )
                    },
                    singleLine = true,
                    isError = emailInput.isNotBlank() && !emailValid,
                    shape = ZulvazaFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (emailValid && !isBusy) onSendPasswordReset(emailInput.trim()) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_email_input")
                )
                Spacer(modifier = Modifier.height(18.dp))
                SellerPrimaryButton(
                    text = "Send Reset Code",
                    isBusy = isBusy,
                    enabled = emailValid && !isBusy,
                    onClick = { onSendPasswordReset(emailInput.trim()) },
                    testTag = "recovery_send_code_button"
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onCancelRecovery,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Back to Sign In", color = SellerMutedInk)
                }
            }

            recoveryStep == RecoveryStep.OTP -> {
                Text(
                    text = "Enter Reset Code",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = SellerHeadingInk
                )
                Spacer(modifier = Modifier.height(12.dp))
                RecoveryStepBar(activeStep = 2)
                Spacer(modifier = Modifier.height(18.dp))

                if (recoveryErrorMessage != null) {
                    AuthErrorCallout(recoveryErrorMessage)
                    Spacer(modifier = Modifier.height(14.dp))
                }

                OtpCodeBoxes(
                    code = recoveryOtp,
                    onCodeChange = { recoveryOtp = it },
                    onComplete = { entered -> if (!isBusy) onVerifyRecoveryOtp(entered) },
                    enabled = !isBusy,
                    isError = recoveryErrorMessage != null
                )
                Spacer(modifier = Modifier.height(18.dp))
                if (isBusy) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Verifying reset code...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Text(
                        text = "Verifies automatically when all 6 digits are entered.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SellerMutedInk,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onChangeRecoveryEmail,
                        enabled = !isBusy,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Change email address", color = SellerHeadingInk)
                    }
                    TextButton(
                        onClick = {
                            onResendRecoveryOtp()
                            recoveryResendSeconds = 60
                        },
                        enabled = recoveryResendSeconds == 0 && !isBusy,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = if (recoveryResendSeconds > 0) "Resend (${recoveryResendSeconds}s)" else "Resend code",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            recoveryStep == RecoveryStep.NEW_PASSWORD -> {
                val recStrength = remember(newPassword) { Formatters.evaluatePasswordStrength(newPassword) }
                val lengthOk = newPassword.length >= 8
                val matchOk = confirmNewPassword.isNotEmpty() && newPassword == confirmNewPassword

                Text(
                    text = "Set New Password",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = SellerHeadingInk
                )
                Spacer(modifier = Modifier.height(12.dp))
                RecoveryStepBar(activeStep = 3)
                Spacer(modifier = Modifier.height(18.dp))

                if (recoveryErrorMessage != null) {
                    AuthErrorCallout(recoveryErrorMessage)
                    Spacer(modifier = Modifier.height(14.dp))
                }

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("New Password") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = SellerMutedInk
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { showNewPassword = !showNewPassword }) {
                            Icon(
                                imageVector = if (showNewPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle password",
                                tint = SellerMutedInk
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = ZulvazaFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_new_password_input")
                )
                if (newPassword.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                        PasswordStrengthMeter(strength = recStrength, lengthOk = lengthOk)
                        Spacer(modifier = Modifier.height(6.dp))
                        PasswordChecklistRow(label = "Minimum 8 characters", met = lengthOk)
                        PasswordChecklistRow(
                            label = "Letters & numbers recommended",
                            met = newPassword.any { it.isDigit() } && newPassword.any { it.isLetter() }
                        )
                        PasswordChecklistRow(
                            label = "Special symbol (!@#$%^&*)",
                            met = newPassword.any { !it.isLetterOrDigit() }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = confirmNewPassword,
                    onValueChange = { confirmNewPassword = it },
                    label = { Text("Confirm New Password") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.EnhancedEncryption,
                            contentDescription = null,
                            tint = SellerMutedInk
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { showConfirmNewPassword = !showConfirmNewPassword }) {
                            Icon(
                                imageVector = if (showConfirmNewPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle confirm password",
                                tint = SellerMutedInk
                            )
                        }
                    },
                    singleLine = true,
                    isError = confirmNewPassword.isNotEmpty() && !matchOk,
                    visualTransformation = if (showConfirmNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = ZulvazaFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_confirm_password_input")
                )
                if (confirmNewPassword.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (matchOk) Icons.Default.CheckCircle else Icons.Default.Close,
                            contentDescription = null,
                            tint = if (matchOk) SuccessGreen else ErrorRed,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (matchOk) "Passwords match" else "Passwords do not match",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (matchOk) SuccessGreen else ErrorRed
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                SellerPrimaryButton(
                    text = "Save New Password",
                    isBusy = isBusy,
                    enabled = lengthOk && matchOk && !isBusy,
                    onClick = { onSaveRecoveredPassword(newPassword) },
                    testTag = "recovery_save_password_button"
                )
            }

            recoveryStep == RecoveryStep.SUCCESS -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = SuccessGreen.copy(alpha = 0.14f),
                        modifier = Modifier.size(70.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = SuccessGreen,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Password Updated",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = SellerHeadingInk,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Your password has been changed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SellerMutedInk,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    SellerPrimaryButton(
                        text = "Log in",
                        isBusy = false,
                        onClick = onCancelRecovery,
                        testTag = "recovery_login_button"
                    )
                }
            }

            else -> {
                val emailBringer = remember { BringIntoViewRequester() }
                val passBringer = remember { BringIntoViewRequester() }

                Text(
                    text = "Sign In to Seller Center",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SellerHeadingInk
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Access your ZULVAZA dashboard, inventory & verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SellerMutedInk
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (remainingLockSeconds > 0) {
                    val mins = remainingLockSeconds / 60
                    val secs = remainingLockSeconds % 60
                    val countdownText = String.format("%02d:%02d", mins, secs)
                    val warnFg = statusForeground(WarningAmber, WarningAmberLight)
                    Surface(
                        color = statusSoftContainer(WarningAmberLight, WarningAmber.copy(alpha = 0.16f)),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, warnFg.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_locked_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = "Login locked",
                                tint = warnFg,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Too many wrong attempts — locked ($countdownText)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = warnFg
                                )
                                Text(
                                    text = "Temporary lock is enforced by the server. Existing signed-in devices stay active.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                } else if (!displayLoginError.isNullOrBlank()) {
                    AuthErrorCallout(displayLoginError)
                    Spacer(modifier = Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        loginValidationError = null
                        onClearAuthError()
                    },
                    label = { Text("Seller Email", maxLines = 1) },
                    placeholder = { Text("seller@store.com", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Email,
                            contentDescription = null,
                            tint = SellerMutedInk,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = if (email.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = {
                                    email = ""
                                    loginValidationError = null
                                    onClearAuthError()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear email",
                                    tint = SellerMutedInk,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else null,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        letterSpacing = (-0.1).sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    singleLine = true,
                    shape = ZulvazaFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(emailBringer)
                        .onFocusChanged { if (it.isFocused) scope.launch { emailBringer.bringIntoView() } }
                        .testTag("login_email_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        loginValidationError = null
                        onClearAuthError()
                    },
                    label = { Text("Password", maxLines = 1) },
                    placeholder = { Text("Enter password", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = SellerMutedInk,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            AnimatedContent(targetState = showPassword, label = "loginEye") { visible ->
                                Icon(
                                    imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (visible) "Hide password" else "Show password",
                                    tint = SellerMutedInk,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = ZulvazaFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitLogin() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(passBringer)
                        .onFocusChanged { if (it.isFocused) scope.launch { passBringer.bringIntoView() } }
                        .testTag("login_password_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            onClearAuthError()
                            onOpenForgotPassword(email)
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("forgot_password_button")
                    ) {
                        Text(
                            text = "Forgot Password?",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                SellerPrimaryButton(
                    text = if (remainingLockSeconds > 0) {
                        String.format("Locked (%02d:%02d)", remainingLockSeconds / 60, remainingLockSeconds % 60)
                    } else {
                        "Sign In"
                    },
                    busyText = "Signing in...",
                    isBusy = isBusy,
                    enabled = remainingLockSeconds == 0 && !isBusy,
                    onClick = ::submitLogin,
                    testTag = "login_submit_button"
                )
            }
        }
    }
}

@Composable
private fun SellerAuthWorkspaceShell(
    showBack: Boolean,
    onBackClick: () -> Unit,
    headerSubtitle: String,
    bottomSwitchContent: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.background
    val cardSurface = MaterialTheme.colorScheme.surface
    val border = MaterialTheme.colorScheme.outline
    val isDark = LocalIsDarkTheme.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primary.copy(alpha = if (isDark) 0.16f else 0.11f),
                            primary.copy(alpha = if (isDark) 0.05f else 0.03f),
                            bg,
                            bg
                        )
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = if (isDark) 0.22f else 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.05f),
                        radius = size.width * 0.72f
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.05f),
                    radius = size.width * 0.72f
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        val isCompactHeight = maxHeight < 680.dp
        val viewportMinHeight = maxHeight

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .defaultMinSize(minHeight = viewportMinHeight)
                .padding(horizontal = 16.dp, vertical = if (isCompactHeight) 14.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
            ) {
                if (showBack) {
                    Surface(
                        shape = CircleShape,
                        color = cardSurface,
                        border = BorderStroke(1.dp, border),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBackClick)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = SellerHeadingInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        border = BorderStroke(1.5.dp, primary.copy(alpha = 0.35f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(if (isCompactHeight) 56.dp else 64.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_auth_logo),
                            contentDescription = "ZULVAZA Seller Center",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(7.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "ZULVAZA",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = if (isCompactHeight) 22.sp else 25.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            ),
                            color = SellerHeadingInk,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = primary
                        ) {
                            Text(
                                text = "SELLER",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.9.sp
                                ),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = SellerMutedInk,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 16.dp else 22.dp))

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = cardSurface,
                border = BorderStroke(1.dp, border),
                shadowElevation = if (isDark) 0.dp else 4.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = if (isCompactHeight) 18.dp else 24.dp),
                    content = content
                )
            }

            if (bottomSwitchContent != null) {
                Spacer(modifier = Modifier.height(if (isCompactHeight) 14.dp else 16.dp))
                Box(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                ) {
                    bottomSwitchContent()
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = cardSurface.copy(alpha = if (isDark) 0.85f else 0.78f),
                border = BorderStroke(1.dp, border)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = statusForeground(SuccessGreen, SuccessGreenLight),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Protected by ZULVAZA Security • PIN & Biometrics",
                        style = MaterialTheme.typography.labelSmall,
                        color = SellerMutedInk,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthPageSwitchFooter(
    prompt: String,
    buttonText: String,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = prompt,
            style = MaterialTheme.typography.bodySmall,
            color = SellerMutedInk
        )
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.25.dp, primary.copy(alpha = 0.55f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = primary
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        ) {
            Text(
                text = buttonText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SellerPrimaryButton(
    text: String,
    busyText: String = "Please wait...",
    isBusy: Boolean,
    onClick: () -> Unit,
    testTag: String,
    enabled: Boolean = !isBusy
) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Button(
        onClick = { if (!isBusy) onClick() },
        enabled = enabled || isBusy,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = primary,
            contentColor = onPrimary,
            disabledContainerColor = primary.copy(alpha = 0.4f),
            disabledContentColor = onPrimary.copy(alpha = 0.7f)
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = if (isBusy) 0.dp else 2.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .testTag(testTag)
    ) {
        if (isBusy) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = onPrimary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = busyText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = onPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AuthErrorCallout(message: String) {
    val fg = statusForeground(ErrorRed, ErrorRedLight)
    Surface(
        color = statusSoftContainer(ErrorRedLight, ErrorRedSoft),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                color = fg,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RecoveryStepBar(activeStep: Int) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val labels = listOf("1. Email", "2. Code", "3. Password")
        labels.forEachIndexed { idx, label ->
            val stepNum = idx + 1
            val active = stepNum <= activeStep
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (active) primary else MaterialTheme.colorScheme.outline)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (stepNum == activeStep) primary else SellerMutedInk,
                    fontWeight = if (stepNum == activeStep) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun OtpVerifySection(
    helperNote: String,
    code: String,
    resendSeconds: Int,
    isBusy: Boolean,
    onCodeChange: (String) -> Unit,
    onVerify: (String) -> Unit,
    onResend: () -> Unit,
    onCancel: () -> Unit,
    verifyButtonTag: String,
    title: String = "Verify Your Inbox",
    cancelButtonText: String = "Change email"
) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = primary.copy(alpha = 0.14f),
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.MarkEmailRead,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = SellerHeadingInk
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = helperNote,
            style = MaterialTheme.typography.bodySmall,
            color = SellerMutedInk,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))

        OtpCodeBoxes(
            code = code,
            onCodeChange = onCodeChange,
            onComplete = { entered -> if (!isBusy) onVerify(entered) },
            enabled = !isBusy
        )

        Spacer(modifier = Modifier.height(22.dp))

        if (isBusy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Verifying code...", style = MaterialTheme.typography.bodyMedium, color = SellerHeadingInk)
            }
        } else {
            SellerPrimaryButton(
                text = "Verify & Continue",
                isBusy = false,
                enabled = code.length == 6,
                onClick = { onVerify(code) },
                testTag = verifyButtonTag
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("otp_cancel_button")
            ) {
                Text(cancelButtonText, color = SellerHeadingInk)
            }
            TextButton(
                onClick = onResend,
                enabled = resendSeconds == 0 && !isBusy,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("otp_resend_button")
            ) {
                Text(
                    text = if (resendSeconds > 0) "Resend (${resendSeconds}s)" else "Resend code",
                    color = primary
                )
            }
        }
    }
}

@Composable
private fun PasswordChecklistRow(label: String, met: Boolean) {
    val ok = statusForeground(SuccessGreen, SuccessGreenLight)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Icon(
            imageVector = if (met) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (met) ok else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (met) ok else SellerMutedInk
        )
    }
}

@Composable
private fun PasswordStrengthMeter(
    strength: PasswordStrength,
    lengthOk: Boolean
) {
    val trackColor = MaterialTheme.colorScheme.outline
    val activeColor = when (strength) {
        PasswordStrength.EMPTY -> trackColor
        PasswordStrength.WEAK -> statusForeground(ErrorRed, ErrorRedLight)
        PasswordStrength.MEDIUM -> statusForeground(WarningAmber, WarningAmberLight)
        PasswordStrength.STRONG -> statusForeground(SuccessGreen, SuccessGreenLight)
    }
    val okColor = statusForeground(SuccessGreen, SuccessGreenLight)
    val badColor = statusForeground(ErrorRed, ErrorRedLight)
    Column(modifier = Modifier.fillMaxWidth()) {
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
                        .background(if (filled) activeColor else trackColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Strength: ${strength.label}",
                style = MaterialTheme.typography.labelSmall,
                color = activeColor
            )
            Text(
                text = if (lengthOk) "8+ chars ✓" else "Min 8 chars",
                style = MaterialTheme.typography.labelSmall,
                color = if (lengthOk) okColor else badColor
            )
        }
    }
}
