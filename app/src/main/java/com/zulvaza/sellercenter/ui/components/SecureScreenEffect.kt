package com.zulvaza.sellercenter.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider

/**
 * Pure reference-counted state machine for WindowManager.LayoutParams.FLAG_SECURE.
 * Entering a sensitive screen enables FLAG_SECURE and remembers the prior state;
 * exiting the last active sensitive screen restores the exact prior state.
 */
class SecureScreenFlagController {
    private var activeCount: Int = 0
    private var savedPriorSecure: Boolean = false

    fun onEnter(currentlySecure: Boolean): Boolean {
        if (activeCount == 0) {
            savedPriorSecure = currentlySecure
        }
        activeCount++
        return true
    }

    fun onExit(): Boolean {
        if (activeCount <= 0) {
            activeCount = 0
            return savedPriorSecure
        }
        activeCount--
        return if (activeCount == 0) savedPriorSecure else true
    }

    fun activeScreenCount(): Int = activeCount
}

private val windowControllers = java.util.WeakHashMap<Window, SecureScreenFlagController>()

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Protects sensitive Android screens and dialogs (KYC documents, passwords, authenticator QR/secret,
 * backup codes, recovery) against screenshots, screen recording, and recent-apps thumbnails
 * using native WindowManager.LayoutParams.FLAG_SECURE. Restores prior window flag state on exit.
 */
@Composable
fun SecureScreenEffect(enabled: Boolean = true) {
    if (!enabled) return
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(context, view) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val activityWindow = context.findActivity()?.window
        val windows = listOfNotNull(dialogWindow, activityWindow).distinct()
        windows.forEach { window ->
            val controller = synchronized(windowControllers) {
                windowControllers.getOrPut(window) { SecureScreenFlagController() }
            }
            val currentlySecure = (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
            val shouldBeSecure = controller.onEnter(currentlySecure)
            if (shouldBeSecure) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        onDispose {
            windows.forEach { window ->
                val controller = synchronized(windowControllers) { windowControllers[window] }
                if (controller != null) {
                    val restoreSecure = controller.onExit()
                    if (restoreSecure) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                    if (controller.activeScreenCount() == 0) {
                        synchronized(windowControllers) { windowControllers.remove(window) }
                    }
                }
            }
        }
    }
}
