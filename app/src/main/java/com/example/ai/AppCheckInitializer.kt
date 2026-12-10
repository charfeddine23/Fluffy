package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.app
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import com.google.firebase.initialize

private const val TAG = "AppCheckInit"
private const val DEBUG_SECRET_PREF_NAME = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val EXTRA_DEBUG_TOKEN = "FIREBASE_APPCHECK_DEBUG_TOKEN"

/**
 * Configures Firebase and installs the Firebase App Check provider synchronously
 * in MainActivity.onCreate() before any Compose or ViewModel Firebase calls run.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val firebaseApp = Firebase.initialize(context) ?: Firebase.app
        if (BuildConfig.DEBUG) {
            val injectedToken = intent?.getStringExtra(EXTRA_DEBUG_TOKEN)?.trim()
            if (!injectedToken.isNullOrEmpty()) {
                val persistenceKey = firebaseApp.persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_SECRET_PREF_NAME$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit required so DebugAppCheckProviderFactory reads it immediately.
                prefs.edit().putString(DEBUG_SECRET_KEY, injectedToken).commit()
            }
            Firebase.appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        } else {
            val siteKeyResId = context.resources.getIdentifier(
                "recaptcha_site_key",
                "string",
                context.packageName
            )
            if (siteKeyResId != 0) {
                val siteKey = context.getString(siteKeyResId)
                if (siteKey.isNotBlank()) {
                    Firebase.appCheck.installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                } else {
                    Log.e(TAG, "recaptcha_site_key string resource is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource was not found.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
