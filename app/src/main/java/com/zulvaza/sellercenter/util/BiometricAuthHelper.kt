package com.zulvaza.sellercenter.util

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class BiometricAvailability {
    READY,
    NOT_ENROLLED,
    UNAVAILABLE
}

object BiometricAuthHelper {

    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun checkAvailability(context: Context): BiometricAvailability {
        return runCatching {
            val manager = BiometricManager.from(context)
            when (manager.canAuthenticate(ALLOWED_AUTHENTICATORS)) {
                BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.READY
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NOT_ENROLLED
                else -> BiometricAvailability.UNAVAILABLE
            }
        }.getOrDefault(BiometricAvailability.UNAVAILABLE)
    }

    fun openBiometricEnrollSettings(context: Context) {
        val primaryIntent = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                    putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, ALLOWED_AUTHENTICATORS)
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                @Suppress("DEPRECATION")
                Intent(Settings.ACTION_FINGERPRINT_ENROLL)
            }
            else -> Intent(Settings.ACTION_SECURITY_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val launched = runCatching {
            context.startActivity(primaryIntent)
            true
        }.getOrDefault(false)

        if (!launched) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SECURITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun showUnlockPrompt(
        activity: FragmentActivity,
        title: String = "Unlock ZULVAZA Seller Center",
        subtitle: String = "Use fingerprint or biometrics, or cancel to enter your 5-digit PIN",
        negativeButtonText: String = "Use 5-Digit PIN",
        onSuccess: () -> Unit,
        onCancelOrUsePin: () -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        if (checkAvailability(activity) != BiometricAvailability.READY) {
            return false
        }
        return runCatching {
            val executor = ContextCompat.getMainExecutor(activity)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    when (errorCode) {
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED,
                        BiometricPrompt.ERROR_NO_BIOMETRICS,
                        BiometricPrompt.ERROR_HW_NOT_PRESENT,
                        BiometricPrompt.ERROR_HW_UNAVAILABLE -> onCancelOrUsePin()
                        else -> onError(
                            errString.toString().ifBlank {
                                "Biometric unavailable — enter your 5-digit PIN"
                            }
                        )
                    }
                }

                override fun onAuthenticationFailed() {
                    // System biometric dialog remains open for another finger/face retry.
                }
            }

            val prompt = BiometricPrompt(activity, executor, callback)
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(negativeButtonText)
                .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
                .setConfirmationRequired(false)
                .build()

            prompt.authenticate(promptInfo)
            true
        }.getOrDefault(false)
    }
}
