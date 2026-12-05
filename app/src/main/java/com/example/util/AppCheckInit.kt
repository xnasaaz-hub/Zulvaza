package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import com.google.firebase.initialize

private const val APP_CHECK_PREFS = "com.google.firebase.appcheck.debug.store"
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

internal fun configureAppCheck(context: Context, intent: Intent?) {
    if (BuildConfig.DEBUG) {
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
    Firebase.initialize(context)
    val siteKeyResId = context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)
    val recaptchaKey = if (siteKeyResId != 0) context.getString(siteKeyResId) else ""
    if (!BuildConfig.DEBUG && recaptchaKey.isNotBlank()) {
        Firebase.appCheck.installAppCheckProviderFactory(
            RecaptchaAppCheckProviderFactory.getInstance(recaptchaKey)
        )
    } else if (BuildConfig.DEBUG) {
        Firebase.appCheck.installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
    } else {
        Log.w("AppCheck", "recaptcha_site_key missing in release; App Check disabled.")
    }
}
