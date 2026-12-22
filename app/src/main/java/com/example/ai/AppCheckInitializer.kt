package com.example.ai

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.utils.CrashReporter
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"
private const val DEBUG_SECRET_PREF_NAME = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
internal const val EXTRA_APP_CHECK_DEBUG_TOKEN = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var isAppCheckProviderInstalled = false

@Volatile
private var lastAppCheckDiagnostic: String = "uninitialized"

@Volatile
private var firstAppCheckTokenError: String? = null

@Volatile
private var lastTokenRefreshAttemptMs: Long = 0L

private const val TOKEN_RETRY_COOLDOWN_MS = 60_000L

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
        val projectId = runCatching { firebaseApp.options.projectId.orEmpty() }.getOrDefault("")
        val appIdTail = runCatching { firebaseApp.options.applicationId.takeLast(8) }.getOrDefault("")

        if (BuildConfig.DEBUG) {
            val tokenChanged = persistDebugTokenIfPresent(context, firebaseApp, intent)
            if (!isAppCheckProviderInstalled || tokenChanged) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                isAppCheckProviderInstalled = true
                firstAppCheckTokenError = null
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }
            lastAppCheckDiagnostic =
                "mode=debug, provider=debug, installed=$isAppCheckProviderInstalled, project=$projectId, appTail=$appIdTail"
        } else {
            if (!isAppCheckProviderInstalled) {
                val siteKey = resolveRecaptchaSiteKey(context)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    isAppCheckProviderInstalled = true
                    lastAppCheckDiagnostic =
                        "mode=release, provider=recaptcha, keyLen=${siteKey.length}, keyTail=${siteKey.takeLast(4)}, installed=true, project=$projectId, appTail=$appIdTail"
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                    captureInitialReleaseTokenOutcome()
                } else {
                    lastAppCheckDiagnostic =
                        "mode=release, provider=none, reason=missing_or_blank_recaptcha_site_key, project=$projectId, appTail=$appIdTail"
                    Log.e(TAG, "recaptcha_site_key string resource is missing or blank.")
                    CrashReporter.reportNonFatal(
                        context = context,
                        throwable = IllegalStateException("recaptcha_site_key resource missing or blank"),
                        screenTag = "app_check_init",
                        customMessage = lastAppCheckDiagnostic
                    )
                }
            }
        }
    } catch (e: Exception) {
        lastAppCheckDiagnostic =
            "mode=${if (BuildConfig.DEBUG) "debug" else "release"}, initErr=${e::class.java.simpleName}: ${e.message.orEmpty().take(180)}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        CrashReporter.reportNonFatal(
            context = context,
            throwable = e,
            screenTag = "app_check_init",
            customMessage = lastAppCheckDiagnostic
        )
    }
}

private fun captureInitialReleaseTokenOutcome() {
    runCatching {
        lastTokenRefreshAttemptMs = System.currentTimeMillis()
        FirebaseAppCheck.getInstance().getAppCheckToken(false)
            .addOnSuccessListener { result ->
                val remainingMs = result.expireTimeMillis - System.currentTimeMillis()
                firstAppCheckTokenError = null
                Log.d(TAG, "Initial release App Check token obtained (ttlMs=$remainingMs).")
            }
            .addOnFailureListener { e ->
                val msg = formatTokenError(e)
                recordFirstTokenErrorIfEmpty(msg)
                Log.e(TAG, "Initial release App Check token failed: $msg", e)
            }
    }.onFailure { e ->
        val msg = "throw(${e::class.java.simpleName}: ${e.message.orEmpty().take(200)})"
        recordFirstTokenErrorIfEmpty(msg)
        Log.e(TAG, "Initial release App Check probe threw: $msg", e)
    }
}

private fun recordFirstTokenErrorIfEmpty(formatted: String) {
    val existing = firstAppCheckTokenError
    val incomingIsGenericBackoff = formatted.contains("Too many attempts", ignoreCase = true)
    val existingIsGenericBackoff = existing?.contains("Too many attempts", ignoreCase = true) == true
    if (existing == null || (existingIsGenericBackoff && !incomingIsGenericBackoff)) {
        firstAppCheckTokenError = formatted
    }
}

private fun formatTokenError(e: Throwable): String {
    val cause = e.cause?.let { " -> ${it::class.java.simpleName}: ${it.message.orEmpty().take(160)}" }.orEmpty()
    return "${e::class.java.simpleName}: ${e.message.orEmpty().take(320)}$cause"
}

/**
 * Updates the debug App Check secret if a singleTop relaunch delivers a fresh token extra.
 */
fun handleAppCheckDebugIntentIfPresent(context: Context, intent: Intent?) {
    if (!BuildConfig.DEBUG || intent?.hasExtra(EXTRA_APP_CHECK_DEBUG_TOKEN) != true) return
    configureAppCheck(context, intent)
}

/**
 * Collects secret-free App Check diagnostic info without hammering RetryManager.
 */
suspend fun buildAppCheckFailureDiagnostics(context: Context?, originalMessage: String?): String {
    val parts = mutableListOf<String>()
    parts.add(originalMessage?.takeIf { it.isNotBlank() } ?: "Firebase App Check token is invalid.")
    parts.add("init=[$lastAppCheckDiagnostic]")
    firstAppCheckTokenError?.let { parts.add("firstErr=[$it]") }

    val appCtx = context?.applicationContext ?: context
    if (appCtx != null) {
        parts.add("pkg=${appCtx.packageName}")
        parts.add("debug=${BuildConfig.DEBUG}")
        parts.add(resolveSigningCertFingerprints(appCtx))

        val now = System.currentTimeMillis()
        val alreadyBackedOff = firstAppCheckTokenError?.contains("Too many attempts", ignoreCase = true) == true
        if (firstAppCheckTokenError == null && (now - lastTokenRefreshAttemptMs) >= TOKEN_RETRY_COOLDOWN_MS) {
            val tokenOutcome = withTimeoutOrNull(4_000L) {
                probeAppCheckTokenStatus()
            } ?: "tokenProbe=timeout"
            parts.add(tokenOutcome)
        } else if (alreadyBackedOff) {
            parts.add("tokenProbe=skipped_backoff")
        }
    } else {
        parts.add("ctx=null")
    }
    return parts.joinToString(" | ").take(1950)
}

/**
 * Attempts a single App Check token refresh only when not in RetryManager backoff
 * and outside the cooldown window, preventing repeated calls from extending lockouts.
 */
suspend fun refreshAppCheckTokenOnce(): Boolean {
    val firstErr = firstAppCheckTokenError.orEmpty()
    if (firstErr.contains("Too many attempts", ignoreCase = true) ||
        firstErr.contains("403", ignoreCase = true) ||
        firstErr.contains("attestation failed", ignoreCase = true)
    ) {
        return false
    }
    val now = System.currentTimeMillis()
    if ((now - lastTokenRefreshAttemptMs) < TOKEN_RETRY_COOLDOWN_MS) {
        return false
    }
    lastTokenRefreshAttemptMs = now
    return withTimeoutOrNull(6_000L) {
        suspendCancellableCoroutine { cont ->
            try {
                FirebaseAppCheck.getInstance().getAppCheckToken(true)
                    .addOnSuccessListener { result ->
                        if (result.token.isNotBlank()) {
                            firstAppCheckTokenError = null
                        }
                        if (cont.isActive) cont.resume(result.token.isNotBlank())
                    }
                    .addOnFailureListener { e ->
                        recordFirstTokenErrorIfEmpty(formatTokenError(e))
                        Log.w(TAG, "Force refresh of App Check token failed", e)
                        if (cont.isActive) cont.resume(false)
                    }
            } catch (e: Exception) {
                recordFirstTokenErrorIfEmpty(formatTokenError(e))
                Log.w(TAG, "Force refresh of App Check token threw", e)
                if (cont.isActive) cont.resume(false)
            }
        }
    } ?: false
}

private suspend fun probeAppCheckTokenStatus(): String = suspendCancellableCoroutine { cont ->
    try {
        lastTokenRefreshAttemptMs = System.currentTimeMillis()
        FirebaseAppCheck.getInstance().getAppCheckToken(false)
            .addOnSuccessListener { result ->
                val remainingMs = result.expireTimeMillis - System.currentTimeMillis()
                if (cont.isActive) {
                    cont.resume("tokenProbe=ok(len=${result.token.length},ttlMs=$remainingMs)")
                }
            }
            .addOnFailureListener { e ->
                val formatted = formatTokenError(e)
                recordFirstTokenErrorIfEmpty(formatted)
                if (cont.isActive) {
                    cont.resume("tokenProbe=err($formatted)")
                }
            }
    } catch (e: Exception) {
        val formatted = formatTokenError(e)
        recordFirstTokenErrorIfEmpty(formatted)
        if (cont.isActive) {
            cont.resume("tokenProbe=throw($formatted)")
        }
    }
}

private fun resolveRecaptchaSiteKey(context: Context): String {
    val appCtx = context.applicationContext ?: context
    val res = appCtx.resources
    val candidatePackages = listOf(appCtx.packageName, context.packageName, "com.example").distinct()
    for (pkg in candidatePackages) {
        val resId = runCatching { res.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", pkg) }.getOrDefault(0)
        if (resId != 0) {
            val value = runCatching { res.getString(resId).trim() }.getOrNull().orEmpty()
            if (value.isNotEmpty()) return value
        }
    }
    return runCatching { appCtx.getString(R.string.recaptcha_site_key).trim() }.getOrDefault("")
}

@Suppress("DEPRECATION")
private fun resolveSigningCertFingerprints(context: Context): String {
    return runCatching {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            if (signingInfo == null) emptyArray()
            else if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
            else signingInfo.signingCertificateHistory
        } else {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures ?: emptyArray()
        }
        val certBytes = signatures.firstOrNull()?.toByteArray() ?: return@runCatching "cert=none"
        val sha1 = digestHex("SHA-1", certBytes)
        val sha256 = digestHex("SHA-256", certBytes)
        "certSha1=$sha1, certSha256=$sha256"
    }.getOrElse { e ->
        "certErr=${e::class.java.simpleName}"
    }
}

private fun digestHex(algorithm: String, bytes: ByteArray): String {
    val digest = MessageDigest.getInstance(algorithm).digest(bytes)
    return digest.joinToString(":") { "%02X".format(it) }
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


