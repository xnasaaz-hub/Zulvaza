package com.zulvaza.sellercenter.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.zulvaza.sellercenter.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val APP_CHECK_PREFS = "com.google.firebase.appcheck.debug.store"
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

internal fun ensureFirebaseInitialized(context: Context): Boolean {
    return runCatching {
        val appCtx = context.applicationContext ?: context
        if (FirebaseApp.getApps(appCtx).isNotEmpty()) return@runCatching true
        FirebaseApp.initializeApp(appCtx) != null || FirebaseApp.getApps(appCtx).isNotEmpty()
    }.getOrElse { err ->
        Log.w("FirebaseInit", "FirebaseApp initialization skipped cleanly", err)
        false
    }
}

internal fun configureAppCheck(context: Context, intent: Intent?) {
    if (!ensureFirebaseInitialized(context)) {
        Log.w("AppCheck", "FirebaseApp not configured; skipping App Check setup.")
        return
    }
    if (BuildConfig.DEBUG) {
        runCatching {
            val prefs = context.getSharedPreferences(APP_CHECK_PREFS, Context.MODE_PRIVATE)
            val fromIntent = intent?.getStringExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")
            val fromEnv = runCatching {
                BuildConfig::class.java.getField("FIREBASE_APPCHECK_DEBUG_TOKEN").get(null) as? String
            }.getOrNull()
            val token = fromIntent?.takeIf { it.isNotBlank() }
                ?: fromEnv?.takeIf { it.isNotBlank() }
            if (token != null) {
                prefs.edit().putString(DEBUG_SECRET_KEY, token).commit()
            }
        }
    }
    val recaptchaKey = runCatching {
        val siteKeyResId = context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)
        if (siteKeyResId != 0) context.getString(siteKeyResId) else ""
    }.getOrDefault("")
    runCatching {
        if (!BuildConfig.DEBUG && recaptchaKey.isNotBlank()) {
            Firebase.appCheck.installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(recaptchaKey)
            )
        } else if (BuildConfig.DEBUG) {
            val factoryClass = Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
            val factory = factoryClass.getMethod("getInstance").invoke(null) as? AppCheckProviderFactory
            if (factory != null) {
                Firebase.appCheck.installAppCheckProviderFactory(factory)
            }
        } else {
            Log.w("AppCheck", "recaptcha_site_key missing in release; App Check disabled.")
        }
    }.onFailure { err ->
        Log.w("AppCheck", "Unable to install App Check provider", err)
    }
}
