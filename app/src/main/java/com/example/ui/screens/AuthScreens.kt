package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PasswordStrength
import com.example.ui.components.OtpCodeBoxes
import com.example.ui.components.ZulvazaPillFieldShape
import com.example.ui.components.diagonalOrangeRibbon
import com.example.ui.components.zulvazaOutlinedFieldColors
import com.example.ui.state.RecoveryStep
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorRedSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.ZulvazaOrange
import com.example.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val RibbonOrangePrimary = Color(0xFFFF5500)
private val RibbonOrangeLink = Color(0xFFD9480F)
private val SheetSlateHeading = Color(0xFF374151)
private val SheetPlaceholderGray = Color(0xFF6B7280)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SignUpScreen(
    otpPendingEmail: String?,
    isBusy: Boolean,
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

    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var acceptedTerms by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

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

    val strength = remember(password) { Formatters.evaluatePasswordStrength(password) }
    val emailValid = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val passwordValid = password.length >= 8
    val hasLetterAndNumber = password.any { it.isDigit() } && password.any { it.isLetter() }
    val hasSymbol = password.any { !it.isLetterOrDigit() }
    val passwordsMatch = confirmPassword.isNotEmpty() && password == confirmPassword
    val canSubmit = emailValid && passwordValid && passwordsMatch && acceptedTerms && !isBusy

    AuthScaffoldShell(
        headerTitle = if (otpPendingEmail == null) "ZULVAZA Seller Center" else "Verify Your Inbox",
        subtitle = if (otpPendingEmail == null) null else "Enter the 6-digit code sent to $otpPendingEmail.",
        showBack = otpPendingEmail != null,
        onBackClick = { if (otpPendingEmail != null) onCancelOtp() else onGoToLogin() }
    ) {
        if (otpPendingEmail == null) {
            val emailBringer = remember { BringIntoViewRequester() }
            val passBringer = remember { BringIntoViewRequester() }
            val confirmBringer = remember { BringIntoViewRequester() }

            Text(
                text = "Start Selling Today",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = SheetSlateHeading,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(22.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                placeholder = { Text("Seller Email", color = SheetPlaceholderGray) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                singleLine = true,
                isError = email.isNotBlank() && !emailValid,
                shape = ZulvazaPillFieldShape,
                colors = zulvazaOutlinedFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(emailBringer)
                    .onFocusEvent { if (it.isFocused) scope.launch { emailBringer.bringIntoView() } }
                    .semantics { contentDescription = "Seller Email" }
                    .testTag("signup_email_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                placeholder = { Text("Password", color = SheetPlaceholderGray) },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        AnimatedContent(targetState = showPassword, label = "eye1") { visible ->
                            Icon(
                                imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (visible) "Hide password" else "Show password",
                                tint = Color(0xFF4B5563)
                            )
                        }
                    }
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                ),
                singleLine = true,
                shape = ZulvazaPillFieldShape,
                colors = zulvazaOutlinedFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(passBringer)
                    .onFocusEvent { if (it.isFocused) scope.launch { passBringer.bringIntoView() } }
                    .semantics { contentDescription = "Password" }
                    .testTag("signup_password_input")
            )

            if (password.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(modifier = Modifier.padding(horizontal = 6.dp)) {
                    PasswordStrengthMeter(strength = strength, lengthOk = passwordValid)
                    Spacer(modifier = Modifier.height(6.dp))
                    PasswordChecklistRow(label = "Minimum 8 characters", met = passwordValid)
                    PasswordChecklistRow(label = "Letters & numbers recommended", met = hasLetterAndNumber)
                    PasswordChecklistRow(label = "Special symbol (!@#$%^&*)", met = hasSymbol)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                placeholder = { Text("Confirm Password", color = SheetPlaceholderGray) },
                trailingIcon = {
                    IconButton(onClick = { showConfirm = !showConfirm }) {
                        AnimatedContent(targetState = showConfirm, label = "eye2") { visible ->
                            Icon(
                                imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (visible) "Hide confirm password" else "Show confirm password",
                                tint = Color(0xFF4B5563)
                            )
                        }
                    }
                },
                visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                singleLine = true,
                isError = confirmPassword.isNotEmpty() && !passwordsMatch,
                shape = ZulvazaPillFieldShape,
                colors = zulvazaOutlinedFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(confirmBringer)
                    .onFocusEvent { if (it.isFocused) scope.launch { confirmBringer.bringIntoView() } }
                    .semantics { contentDescription = "Confirm Password" }
                    .testTag("signup_confirm_password_input")
            )

            if (confirmPassword.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                    Icon(
                        imageVector = if (passwordsMatch) Icons.Default.CheckCircle else Icons.Default.Close,
                        contentDescription = null,
                        tint = if (passwordsMatch) SuccessGreen else ErrorRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (passwordsMatch) "Passwords match" else "Passwords do not match",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (passwordsMatch) SuccessGreen else ErrorRed
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { acceptedTerms = !acceptedTerms }
                    .padding(horizontal = 2.dp, vertical = 4.dp)
                    .testTag("signup_terms_checkbox"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = acceptedTerms,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(
                        checkedColor = RibbonOrangePrimary,
                        uncheckedColor = Color(0xFF9CA3AF),
                        checkmarkColor = Color.White
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "I agree to the ZULVAZA Terms & Conditions",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF4B5563)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = { onSignUp(email.trim(), password) },
                enabled = canSubmit,
                shape = ZulvazaPillFieldShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RibbonOrangePrimary,
                    contentColor = Color.White,
                    disabledContainerColor = RibbonOrangePrimary.copy(alpha = 0.45f),
                    disabledContentColor = Color.White.copy(alpha = 0.85f)
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 54.dp)
                    .testTag("signup_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Text(
                        text = "Create Account",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Already a seller?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SheetPlaceholderGray
                )
                TextButton(
                    onClick = onGoToLogin,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = "Sign In",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = RibbonOrangeLink
                    )
                }
            }
        } else {
            OtpVerifySection(
                helperNote = "Verifies automatically once all 6 digits are entered.",
                code = otpCode,
                resendSeconds = resendSeconds,
                isBusy = isBusy,
                onCodeChange = { otpCode = it },
                onVerify = { onVerifyOtp(otpPendingEmail, it) },
                onResend = {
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
    recoveryStep: RecoveryStep,
    recoveryEmail: String,
    recoveryErrorMessage: String?,
    isBusy: Boolean,
    onLogin: (email: String, password: String) -> Unit,
    onOpenForgotPassword: (String) -> Unit,
    onSendPasswordReset: (email: String) -> Unit,
    onVerifyRecoveryOtp: (code: String) -> Unit,
    onResendRecoveryOtp: () -> Unit,
    onSaveRecoveredPassword: (newPassword: String) -> Unit,
    onChangeRecoveryEmail: () -> Unit,
    onCancelRecovery: () -> Unit,
    onVerifyMfa: (code: String) -> Unit,
    onCancelMfa: () -> Unit,
    onGoToSignUp: () -> Unit,
    onBack: () -> Unit
) {
    val inSubFlow = requiresMfa || recoveryStep != RecoveryStep.NONE
    if (inSubFlow) {
        BackHandler {
            when {
                requiresMfa -> onCancelMfa()
                recoveryStep == RecoveryStep.OTP -> onChangeRecoveryEmail()
                else -> onCancelRecovery()
            }
        }
    }

    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var totpCode by remember { mutableStateOf("") }

    var emailInput by remember(recoveryStep, recoveryEmail) { mutableStateOf(recoveryEmail) }
    var recoveryOtp by remember(recoveryStep, recoveryEmail) { mutableStateOf("") }
    var recoveryResendSeconds by remember { mutableIntStateOf(60) }
    var newPassword by remember(recoveryStep) { mutableStateOf("") }
    var confirmNewPassword by remember(recoveryStep) { mutableStateOf("") }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmNewPassword by remember { mutableStateOf(false) }

    LaunchedEffect(recoveryErrorMessage) {
        if (recoveryErrorMessage != null && recoveryStep == RecoveryStep.OTP) {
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

    val headerTitle = when {
        requiresMfa -> "Two-Factor Check"
        recoveryStep == RecoveryStep.EMAIL -> "Reset Password"
        recoveryStep == RecoveryStep.OTP -> "Enter Reset Code"
        recoveryStep == RecoveryStep.NEW_PASSWORD -> "Set New Password"
        recoveryStep == RecoveryStep.SUCCESS -> "Password Updated"
        else -> "ZULVAZA Seller Center"
    }
    val headerSubtitle = when {
        requiresMfa -> "Enter the 6-digit code from your authenticator app."
        recoveryStep == RecoveryStep.EMAIL -> "Step 1 of 3 • Enter your seller email address."
        recoveryStep == RecoveryStep.OTP -> "Step 2 of 3 • Code sent to $recoveryEmail"
        recoveryStep == RecoveryStep.NEW_PASSWORD -> "Step 3 of 3 • Choose a new password for $recoveryEmail"
        recoveryStep == RecoveryStep.SUCCESS -> "Your seller password has been reset."
        else -> null
    }

    AuthScaffoldShell(
        headerTitle = headerTitle,
        subtitle = headerSubtitle,
        showBack = inSubFlow,
        onBackClick = {
            when {
                requiresMfa -> onCancelMfa()
                recoveryStep == RecoveryStep.OTP -> onChangeRecoveryEmail()
                else -> onCancelRecovery()
            }
        }
    ) {
        when {
            requiresMfa -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = RibbonOrangePrimary.copy(alpha = 0.12f),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = RibbonOrangePrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    OtpCodeBoxes(
                        code = totpCode,
                        onCodeChange = { totpCode = it },
                        onComplete = { code -> if (!isBusy) onVerifyMfa(code) },
                        enabled = !isBusy
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = { onVerifyMfa(totpCode) },
                        enabled = totpCode.length == 6 && !isBusy,
                        shape = ZulvazaPillFieldShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RibbonOrangePrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 54.dp)
                            .testTag("mfa_verify_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Text(
                                text = "Verify Authenticator",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            recoveryStep == RecoveryStep.EMAIL -> {
                val emailValid = Patterns.EMAIL_ADDRESS.matcher(emailInput.trim()).matches()
                RecoveryStepBar(activeStep = 1)
                Spacer(modifier = Modifier.height(18.dp))

                if (recoveryErrorMessage != null) {
                    AuthErrorCallout(recoveryErrorMessage)
                    Spacer(modifier = Modifier.height(14.dp))
                }

                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    placeholder = { Text("Seller Email", color = SheetPlaceholderGray) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    singleLine = true,
                    isError = emailInput.isNotBlank() && !emailValid,
                    shape = ZulvazaPillFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Seller Email" }
                        .testTag("recovery_email_input")
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = { onSendPasswordReset(emailInput.trim()) },
                    enabled = emailValid && !isBusy,
                    shape = ZulvazaPillFieldShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RibbonOrangePrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 54.dp)
                        .testTag("recovery_send_code_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text(
                            text = "Send Reset Code",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(
                    onClick = onCancelRecovery,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Back to Sign In", color = SheetPlaceholderGray)
                }
            }

            recoveryStep == RecoveryStep.OTP -> {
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
                            color = RibbonOrangePrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Verifying reset code...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RibbonOrangePrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Text(
                        text = "Verifies automatically when all 6 digits are entered.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SheetPlaceholderGray,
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
                        Text("Change email", color = SheetSlateHeading)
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
                            color = RibbonOrangeLink
                        )
                    }
                }
            }

            recoveryStep == RecoveryStep.NEW_PASSWORD -> {
                val recStrength = remember(newPassword) { Formatters.evaluatePasswordStrength(newPassword) }
                val lengthOk = newPassword.length >= 8
                val matchOk = confirmNewPassword.isNotEmpty() && newPassword == confirmNewPassword

                RecoveryStepBar(activeStep = 3)
                Spacer(modifier = Modifier.height(18.dp))

                if (recoveryErrorMessage != null) {
                    AuthErrorCallout(recoveryErrorMessage)
                    Spacer(modifier = Modifier.height(14.dp))
                }

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    placeholder = { Text("New Password", color = SheetPlaceholderGray) },
                    trailingIcon = {
                        IconButton(onClick = { showNewPassword = !showNewPassword }) {
                            Icon(
                                imageVector = if (showNewPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle password",
                                tint = Color(0xFF4B5563)
                            )
                        }
                    },
                    visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    shape = ZulvazaPillFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "New Password" }
                        .testTag("recovery_new_password_input")
                )
                if (newPassword.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(modifier = Modifier.padding(horizontal = 6.dp)) {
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
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = confirmNewPassword,
                    onValueChange = { confirmNewPassword = it },
                    placeholder = { Text("Confirm New Password", color = SheetPlaceholderGray) },
                    trailingIcon = {
                        IconButton(onClick = { showConfirmNewPassword = !showConfirmNewPassword }) {
                            Icon(
                                imageVector = if (showConfirmNewPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle confirm password",
                                tint = Color(0xFF4B5563)
                            )
                        }
                    },
                    visualTransformation = if (showConfirmNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    isError = confirmNewPassword.isNotEmpty() && !matchOk,
                    singleLine = true,
                    shape = ZulvazaPillFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Confirm New Password" }
                        .testTag("recovery_confirm_password_input")
                )
                if (confirmNewPassword.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (matchOk) Icons.Default.CheckCircle else Icons.Default.Close,
                            contentDescription = null,
                            tint = if (matchOk) SuccessGreen else ErrorRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (matchOk) "Passwords match" else "Passwords do not match",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (matchOk) SuccessGreen else ErrorRed
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { onSaveRecoveredPassword(newPassword) },
                    enabled = lengthOk && matchOk && !isBusy,
                    shape = ZulvazaPillFieldShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RibbonOrangePrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 54.dp)
                        .testTag("recovery_save_password_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text(
                            text = "Save New Password",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            recoveryStep == RecoveryStep.SUCCESS -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = SuccessGreen.copy(alpha = 0.14f),
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = SuccessGreen,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Your password has been changed.",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = SheetSlateHeading,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "You can now sign in with your new password.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SheetPlaceholderGray,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = onCancelRecovery,
                        shape = ZulvazaPillFieldShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RibbonOrangePrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 54.dp)
                            .testTag("recovery_login_button")
                    ) {
                        Text(
                            text = "Sign In",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            else -> {
                val emailBringer = remember { BringIntoViewRequester() }
                val passBringer = remember { BringIntoViewRequester() }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    placeholder = { Text("Seller Email", color = SheetPlaceholderGray) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    singleLine = true,
                    shape = ZulvazaPillFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(emailBringer)
                        .onFocusEvent { if (it.isFocused) scope.launch { emailBringer.bringIntoView() } }
                        .semantics { contentDescription = "Seller Email" }
                        .testTag("login_email_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = { Text("Password", color = SheetPlaceholderGray) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            AnimatedContent(targetState = showPassword, label = "loginEye") { visible ->
                                Icon(
                                    imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (visible) "Hide password" else "Show password",
                                    tint = Color(0xFF4B5563)
                                )
                            }
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    singleLine = true,
                    shape = ZulvazaPillFieldShape,
                    colors = zulvazaOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(passBringer)
                        .onFocusEvent { if (it.isFocused) scope.launch { passBringer.bringIntoView() } }
                        .semantics { contentDescription = "Password" }
                        .testTag("login_password_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { onOpenForgotPassword(email) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("forgot_password_button")
                    ) {
                        Text(
                            text = "Forgot Password?",
                            style = MaterialTheme.typography.labelLarge,
                            color = RibbonOrangeLink,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { onLogin(email.trim(), password) },
                    enabled = email.isNotBlank() && password.isNotBlank() && !isBusy,
                    shape = ZulvazaPillFieldShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RibbonOrangePrimary,
                        contentColor = Color.White,
                        disabledContainerColor = RibbonOrangePrimary.copy(alpha = 0.45f),
                        disabledContentColor = Color.White.copy(alpha = 0.85f)
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 54.dp)
                        .testTag("login_submit_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text(
                            text = "Sign In",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Need an account?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SheetPlaceholderGray
                    )
                    TextButton(
                        onClick = onGoToSignUp,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("login_create_seller_button")
                    ) {
                        Text(
                            text = "Sign Up",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = RibbonOrangeLink
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthScaffoldShell(
    headerTitle: String,
    subtitle: String?,
    showBack: Boolean,
    onBackClick: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .diagonalOrangeRibbon()
    ) {
        val isCompactHeight = maxHeight < 680.dp
        val badgeSize = if (isCompactHeight) 68.dp else 82.dp

        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                if (showBack) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 6.dp, top = 4.dp)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(
                            top = if (isCompactHeight) 16.dp else 28.dp,
                            bottom = if (isCompactHeight) 18.dp else 26.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(badgeSize)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_auth_logo),
                            contentDescription = "ZULVAZA Seller Center",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 14.dp))

                    Text(
                        text = headerTitle,
                        style = if (isCompactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )

                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = Color.White,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .padding(
                                top = if (isCompactHeight) 22.dp else 30.dp,
                                bottom = 24.dp
                            ),
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthErrorCallout(message: String) {
    Surface(
        color = ErrorRedSoft,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            color = ErrorRed,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun RecoveryStepBar(activeStep: Int) {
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
                        .background(if (active) RibbonOrangePrimary else Color(0xFFE5E7EB))
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (stepNum == activeStep) RibbonOrangeLink else SheetPlaceholderGray,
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
    verifyButtonTag: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = RibbonOrangePrimary.copy(alpha = 0.12f),
            modifier = Modifier.size(58.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.MarkEmailRead,
                    contentDescription = null,
                    tint = RibbonOrangePrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = helperNote,
            style = MaterialTheme.typography.bodySmall,
            color = SheetPlaceholderGray,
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
                    color = RibbonOrangePrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Verifying code...", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Button(
                onClick = { onVerify(code) },
                enabled = code.length == 6,
                shape = ZulvazaPillFieldShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RibbonOrangePrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 54.dp)
                    .testTag(verifyButtonTag)
            ) {
                Text(
                    text = "Verify & Continue",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Change email", color = SheetSlateHeading)
            }
            TextButton(
                onClick = onResend,
                enabled = resendSeconds == 0 && !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(
                    text = if (resendSeconds > 0) "Resend (${resendSeconds}s)" else "Resend code",
                    color = RibbonOrangeLink
                )
            }
        }
    }
}

@Composable
private fun PasswordChecklistRow(label: String, met: Boolean) {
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
            color = if (met) SuccessGreen else SheetPlaceholderGray
        )
    }
}

@Composable
private fun PasswordStrengthMeter(
    strength: PasswordStrength,
    lengthOk: Boolean
) {
    val activeColor = when (strength) {
        PasswordStrength.EMPTY -> Color(0xFFE5E7EB)
        PasswordStrength.WEAK -> ErrorRed
        PasswordStrength.MEDIUM -> WarningAmber
        PasswordStrength.STRONG -> SuccessGreen
    }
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
                        .background(if (filled) activeColor else Color(0xFFE5E7EB))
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
                color = if (lengthOk) SuccessGreen else ErrorRed
            )
        }
    }
}
