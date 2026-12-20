package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_SECRET_PREF_NAME = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
internal const val EXTRA_APP_CHECK_DEBUG_TOKEN = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var isAppCheckProviderInstalled = false

/**
 * Configures Firebase and installs the Firebase App Check provider synchronously
 * in MainActivity.onCreate() before any Compose or ViewModel Firebase calls run.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val firebaseApp = FirebaseApp.getInstance()

        if (BuildConfig.DEBUG) {
            val tokenChanged = persistDebugTokenIfPresent(context, firebaseApp, intent)
            if (!isAppCheckProviderInstalled || tokenChanged) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                isAppCheckProviderInstalled = true
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }
        } else {
            if (!isAppCheckProviderInstalled) {
                val siteKeyResId = context.resources.getIdentifier(
                    RECAPTCHA_SITE_KEY_RES,
                    "string",
                    context.packageName
                )
                if (siteKeyResId != 0) {
                    val siteKey = context.getString(siteKeyResId)
                    if (siteKey.isNotBlank()) {
                        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                        )
                        isAppCheckProviderInstalled = true
                        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                    } else {
                        Log.e(TAG, "recaptcha_site_key string resource is blank.")
                    }
                } else {
                    Log.e(TAG, "recaptcha_site_key string resource was not found.")
                }
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Updates the debug App Check secret if a singleTop relaunch delivers a fresh token extra.
 */
fun handleAppCheckDebugIntentIfPresent(context: Context, intent: Intent?) {
    if (!BuildConfig.DEBUG || intent?.hasExtra(EXTRA_APP_CHECK_DEBUG_TOKEN) != true) return
    configureAppCheck(context, intent)
}

private fun persistDebugTokenIfPresent(
    context: Context,
    firebaseApp: FirebaseApp,
    intent: Intent?
): Boolean {
    val injectedToken = intent?.getStringExtra(EXTRA_APP_CHECK_DEBUG_TOKEN)?.trim()
    if (injectedToken.isNullOrEmpty()) {
        Log.w(TAG, "No debug token found in Intent extra.")
        return false
    }
    val persistenceKey = firebaseApp.persistenceKey
    val prefs = context.getSharedPreferences(
        "$DEBUG_SECRET_PREF_NAME$persistenceKey",
        Context.MODE_PRIVATE
    )
    val previousToken = prefs.getString(DEBUG_SECRET_KEY, null)
    // CRITICAL: MUST use commit() instead of apply() so the secret is written
    // synchronously before DebugAppCheckProviderFactory reads it.
    prefs.edit().putString(DEBUG_SECRET_KEY, injectedToken).commit()
    Log.d(TAG, "App Check debug secret configured successfully.")
    return previousToken != injectedToken
}

