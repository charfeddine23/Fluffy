package com.example.ai

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.utils.CrashReporter
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProvider
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.AppCheckToken
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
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
private var firstPlayIntegrityError: String? = null

@Volatile
private var firstRecaptchaError: String? = null

@Volatile
private var activeReleaseProvider: String = "none"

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
                firstPlayIntegrityError = null
                firstRecaptchaError = null
                activeReleaseProvider = "debug"
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }
            lastAppCheckDiagnostic =
                "mode=debug, provider=debug, installed=$isAppCheckProviderInstalled, project=$projectId, appTail=$appIdTail"
        } else {
            if (!isAppCheckProviderInstalled) {
                val siteKey = resolveRecaptchaSiteKey(context)
                val factory = DualReleaseAppCheckProviderFactory(siteKey)
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)
                isAppCheckProviderInstalled = true
                val providerLabel = if (siteKey.isNotBlank()) "play_integrity+recaptcha" else "play_integrity"
                lastAppCheckDiagnostic =
                    "mode=release, provider=$providerLabel, keyLen=${siteKey.length}, keyTail=${siteKey.takeLast(4)}, installed=true, project=$projectId, appTail=$appIdTail"
                Log.d(TAG, "Installed release App Check factory ($providerLabel).")
                captureInitialReleaseTokenOutcome()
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

/**
 * Release App Check factory that attempts Play Integrity first and falls back
 * to reCAPTCHA Enterprise when Play Integrity fails (e.g. non-Play sideloads or
 * unlinked Play Integrity configs). Both provider outcomes are recorded for diagnostics.
 */
private class DualReleaseAppCheckProviderFactory(
    private val recaptchaSiteKey: String
) : AppCheckProviderFactory {
    @Volatile
    private var cachedProvider: AppCheckProvider? = null

    override fun create(firebaseApp: FirebaseApp): AppCheckProvider {
        cachedProvider?.let { return it }
        synchronized(this) {
            cachedProvider?.let { return it }
            val playIntegrity = runCatching {
                PlayIntegrityAppCheckProviderFactory.getInstance().create(firebaseApp)
            }.onFailure { e ->
                recordPlayIntegrityError(formatTokenError(e))
                Log.w(TAG, "PlayIntegrityAppCheckProviderFactory create failed", e)
            }.getOrNull()

            val recaptcha = if (recaptchaSiteKey.isNotBlank()) {
                runCatching {
                    RecaptchaAppCheckProviderFactory.getInstance(recaptchaSiteKey).create(firebaseApp)
                }.onFailure { e ->
                    recordRecaptchaError(formatTokenError(e))
                    Log.w(TAG, "RecaptchaAppCheckProviderFactory create failed", e)
                }.getOrNull()
            } else {
                null
            }

            val created = DualReleaseAppCheckProvider(playIntegrity, recaptcha)
            cachedProvider = created
            return created
        }
    }
}

private class DualReleaseAppCheckProvider(
    private val playIntegrity: AppCheckProvider?,
    private val recaptcha: AppCheckProvider?
) : AppCheckProvider {
    override fun getToken(): Task<AppCheckToken> =
        fetchWithFallback(useLimitedUse = false)

    override fun getLimitedUseToken(): Task<AppCheckToken> =
        fetchWithFallback(useLimitedUse = true)

    private fun fetchWithFallback(useLimitedUse: Boolean): Task<AppCheckToken> {
        val primary = playIntegrity
        val fallback = recaptcha

        if (primary == null && fallback == null) {
            val err = IllegalStateException(
                "No release App Check provider available (pi=${firstPlayIntegrityError.orEmpty()}, rc=${firstRecaptchaError.orEmpty()})"
            )
            recordFirstTokenErrorIfEmpty(formatTokenError(err))
            return Tasks.forException(err)
        }

        if (primary == null) {
            return invokeProvider(fallback!!, "recaptcha", useLimitedUse)
        }

        return invokeProvider(primary, "play_integrity", useLimitedUse)
            .continueWithTask { primaryTask ->
                if (primaryTask.isSuccessful) {
                    primaryTask
                } else if (fallback != null) {
                    invokeProvider(fallback, "recaptcha", useLimitedUse)
                } else {
                    primaryTask
                }
            }
    }

    private fun invokeProvider(
        provider: AppCheckProvider,
        label: String,
        useLimitedUse: Boolean
    ): Task<AppCheckToken> {
        val task = try {
            if (useLimitedUse) provider.limitedUseToken else provider.token
        } catch (e: Exception) {
            Tasks.forException(e)
        }
        return task.continueWithTask { completed ->
            if (completed.isSuccessful) {
                activeReleaseProvider = label
                if (label == "play_integrity") {
                    firstPlayIntegrityError = null
                } else {
                    firstRecaptchaError = null
                }
                firstAppCheckTokenError = null
                completed
            } else {
                val ex = completed.exception ?: IllegalStateException("$label token fetch failed")
                val formatted = formatTokenError(ex)
                if (label == "play_integrity") {
                    recordPlayIntegrityError(formatted)
                } else {
                    recordRecaptchaError(formatted)
                }
                recordFirstTokenErrorIfEmpty(formatted)
                completed
            }
        }
    }
}

private fun captureInitialReleaseTokenOutcome() {
    runCatching {
        lastTokenRefreshAttemptMs = System.currentTimeMillis()
        FirebaseAppCheck.getInstance().getAppCheckToken(false)
            .addOnSuccessListener { result ->
                val remainingMs = result.expireTimeMillis - System.currentTimeMillis()
                firstAppCheckTokenError = null
                Log.d(TAG, "Initial release App Check token obtained via $activeReleaseProvider (ttlMs=$remainingMs).")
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

private fun shouldReplaceError(existing: String?, incoming: String): Boolean {
    val incomingIsGenericBackoff = incoming.contains("Too many attempts", ignoreCase = true)
    val existingIsGenericBackoff = existing?.contains("Too many attempts", ignoreCase = true) == true
    return existing == null || (existingIsGenericBackoff && !incomingIsGenericBackoff)
}

private fun recordFirstTokenErrorIfEmpty(formatted: String) {
    if (shouldReplaceError(firstAppCheckTokenError, formatted)) {
        firstAppCheckTokenError = formatted
    }
}

private fun recordPlayIntegrityError(formatted: String) {
    if (shouldReplaceError(firstPlayIntegrityError, formatted)) {
        firstPlayIntegrityError = formatted
    }
}

private fun recordRecaptchaError(formatted: String) {
    if (shouldReplaceError(firstRecaptchaError, formatted)) {
        firstRecaptchaError = formatted
    }
}

private fun formatTokenError(e: Throwable): String {
    val cause = e.cause?.let { " -> ${it::class.java.simpleName}: ${it.message.orEmpty().take(160)}" }.orEmpty()
    return "${e::class.java.simpleName}: ${e.message.orEmpty().take(280)}$cause"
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
    if (activeReleaseProvider != "none") {
        parts.add("active=$activeReleaseProvider")
    }
    firstPlayIntegrityError?.let { parts.add("piErr=[$it]") }
    firstRecaptchaError?.let { parts.add("rcErr=[$it]") }
    if (firstPlayIntegrityError == null && firstRecaptchaError == null) {
        firstAppCheckTokenError?.let { parts.add("firstErr=[$it]") }
    }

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
    val piPermanent = firstPlayIntegrityError?.let {
        it.contains("Too many attempts", ignoreCase = true) ||
            it.contains("403", ignoreCase = true) ||
            it.contains("attestation failed", ignoreCase = true)
    } ?: false
    val rcPermanent = firstRecaptchaError?.let {
        it.contains("Too many attempts", ignoreCase = true) ||
            it.contains("403", ignoreCase = true) ||
            it.contains("attestation failed", ignoreCase = true)
    } ?: false
    val allKnownPermanent = (firstPlayIntegrityError != null && firstRecaptchaError != null && piPermanent && rcPermanent) ||
        (firstPlayIntegrityError == null && firstRecaptchaError == null && (
            firstErr.contains("Too many attempts", ignoreCase = true) ||
                firstErr.contains("403", ignoreCase = true) ||
                firstErr.contains("attestation failed", ignoreCase = true)
            ))
    if (allKnownPermanent) {
        return false
    }
    val now = System.currentTimeMillis()
    if ((now - lastTokenRefreshAttemptMs) < TOKEN_RETRY_COOLDOWN_MS) {
        return false
    }
    lastTokenRefreshAttemptMs = now
    return withTimeoutOrNull(8_000L) {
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


