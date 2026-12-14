package com.example.viewmodel

import android.app.Application
import android.util.Base64
import androidx.lifecycle.viewModelScope
import com.example.ui.theme.translateText
import com.example.update.AppUpdateManager
import com.example.update.ReleaseUpdateInfo
import com.example.update.UpdateUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal class FluffySecurityAndUpdateDelegate(
    private val vm: FluffyViewModel
) {

    fun setBiometricEnabled(enabled: Boolean) {
        vm.applyPrefs { putBoolean("biometric_enabled", enabled) }
        vm.isBiometricEnabled.value = enabled
        if (!enabled) {
            vm.isAppLocked.value = false
        }
        vm.settingsDelegate.persistSettingsSnapshot(syncToCloud = true)
    }

    fun setScreenshotProtectionEnabled(enabled: Boolean) {
        vm.applyPrefs { putBoolean("non_screenshot_enabled", enabled) }
        vm.isScreenshotProtectionEnabled.value = enabled
        vm.settingsDelegate.persistSettingsSnapshot(syncToCloud = true)
        vm.showSnackbar(
            translateText(
                vm.appLanguage.value,
                ar = if (enabled) "تم تفعيل حماية منع لقطة الشاشة 🔒" else "تم إيقاف منع لقطة الشاشة",
                fr = if (enabled) "Protection anti-capture activée 🔒" else "Protection anti-capture désactivée",
                en = if (enabled) "Screenshot protection enabled 🔒" else "Screenshot protection disabled",
                tzm = if (enabled) "Ammesten mgal tuṭṭfa n ugdil yermed 🔒" else "Ammesten mgal tuṭṭfa n ugdil yensa"
            )
        )
    }

    private fun hashLegacySha256Passkey(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val salted = "fluffy_vault_passkey_v1::$raw"
        return digest.digest(salted.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private fun pbkdf2HashBytes(raw: String, salt: ByteArray, iterations: Int = FluffyViewModel.PBKDF2_ITERATIONS): ByteArray {
        val spec = PBEKeySpec(raw.toCharArray(), salt, iterations, FluffyViewModel.PBKDF2_KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun hashPasskey(raw: String): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val derived = pbkdf2HashBytes(raw, salt, FluffyViewModel.PBKDF2_ITERATIONS)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
        return "${FluffyViewModel.PBKDF2_V2_PREFIX}$saltB64:$hashB64"
    }

    private fun verifyStoredPasskey(rawInput: String, stored: String): Boolean {
        if (stored.startsWith(FluffyViewModel.PBKDF2_V2_PREFIX)) {
            val parts = stored.removePrefix(FluffyViewModel.PBKDF2_V2_PREFIX).split(":")
            if (parts.size != 2) return false
            val salt = runCatching {
                Base64.decode(parts[0], Base64.NO_WRAP)
            }.getOrNull() ?: return false
            val expected = runCatching {
                Base64.decode(parts[1], Base64.NO_WRAP)
            }.getOrNull() ?: return false
            val candidate = pbkdf2HashBytes(rawInput, salt, FluffyViewModel.PBKDF2_ITERATIONS)
            return MessageDigest.isEqual(candidate, expected)
        }
        val legacyExpected = stored.toByteArray(Charsets.UTF_8)
        val legacyCandidate = hashLegacySha256Passkey(rawInput).toByteArray(Charsets.UTF_8)
        val matched = MessageDigest.isEqual(legacyCandidate, legacyExpected)
        if (matched) {
            vm.applyPrefs { putString("vault_passkey_hash", hashPasskey(rawInput)) }
        }
        return matched
    }

    fun resetPasskeyRateLimit() {
        vm.applyPrefs {
            putInt("vault_passkey_fail_count", 0)
            putLong("vault_passkey_lockout_until_ms", 0L)
        }
        vm.vaultPasskeyLockoutUntilMs.value = 0L
    }

    fun setVaultPasskey(passkey: String) {
        val clean = passkey.trim()
        if (clean.length < 4) return
        val hashed = hashPasskey(clean)
        vm.applyPrefs {
            putString("vault_passkey_hash", hashed)
            putBoolean("vault_lock_enabled", true)
            putInt("vault_passkey_fail_count", 0)
            putLong("vault_passkey_lockout_until_ms", 0L)
        }
        vm.vaultPasskeyLockoutUntilMs.value = 0L
        vm.hasVaultPasskey.value = true
        vm.isVaultLockEnabled.value = true
        vm.settingsDelegate.persistSettingsSnapshot(syncToCloud = true)
        vm.showSnackbar(
            translateText(
                vm.appLanguage.value,
                ar = "تم تفعيل قفل الـ Vault بالبصمة و Passkey 🔐",
                fr = "Verrouillage Vault (Empreinte & Passkey) activé 🔐",
                en = "Vault Biometric & Passkey lock enabled 🔐",
                tzm = "Asekkeṛ n Vault s uḍad & Passkey yermed 🔐"
            )
        )
    }

    fun setVaultLockEnabled(enabled: Boolean) {
        vm.applyPrefs { putBoolean("vault_lock_enabled", enabled) }
        vm.isVaultLockEnabled.value = enabled
        if (!enabled) {
            vm.isVaultUnlockedForSession.value = true
        }
        vm.settingsDelegate.persistSettingsSnapshot(syncToCloud = true)
        vm.showSnackbar(
            translateText(
                vm.appLanguage.value,
                ar = if (enabled) "تم تفعيل قفل الـ Vault 🔐" else "تم إيقاف قفل الـ Vault",
                fr = if (enabled) "Verrouillage Vault activé 🔐" else "Verrouillage Vault désactivé",
                en = if (enabled) "Vault lock enabled 🔐" else "Vault lock disabled",
                tzm = if (enabled) "Asekkeṛ n Vault yermed 🔐" else "Asekkeṛ n Vault yensa"
            )
        )
    }

    fun verifyPasskeyInternal(input: String): Boolean {
        val now = System.currentTimeMillis()
        val lockedUntil = vm.prefs.getLong("vault_passkey_lockout_until_ms", 0L)
        if (lockedUntil > now) {
            vm.vaultPasskeyLockoutUntilMs.value = lockedUntil
            return false
        } else if (lockedUntil > 0L) {
            vm.applyPrefs {
                putInt("vault_passkey_fail_count", 0)
                putLong("vault_passkey_lockout_until_ms", 0L)
            }
            vm.vaultPasskeyLockoutUntilMs.value = 0L
        }

        val stored = vm.prefs.getString("vault_passkey_hash", "") ?: ""
        if (stored.isBlank()) return false
        val clean = input.trim()
        val matches = verifyStoredPasskey(clean, stored)
        if (matches) {
            resetPasskeyRateLimit()
        } else {
            val fails = vm.prefs.getInt("vault_passkey_fail_count", 0) + 1
            if (fails >= FluffyViewModel.MAX_PASSKEY_ATTEMPTS) {
                val until = System.currentTimeMillis() + FluffyViewModel.PASSKEY_LOCKOUT_DURATION_MS
                vm.applyPrefs {
                    putInt("vault_passkey_fail_count", 0)
                    putLong("vault_passkey_lockout_until_ms", until)
                }
                vm.vaultPasskeyLockoutUntilMs.value = until
            } else {
                vm.applyPrefs { putInt("vault_passkey_fail_count", fails) }
            }
        }
        return matches
    }

    fun openUpdateDialog() {
        val hasUpdate = when (val current = vm.updateState.value) {
            is UpdateUiState.Available,
            is UpdateUiState.Downloading,
            is UpdateUiState.ReadyToInstall,
            is UpdateUiState.NeedsInstallPermission -> true
            is UpdateUiState.Error -> current.info != null
            else -> false
        }
        if (hasUpdate) {
            vm.showUpdateDialog.value = true
        }
    }

    fun checkForUpdates(isManual: Boolean) {
        val current = vm.updateState.value
        if (current is UpdateUiState.Checking || current is UpdateUiState.Downloading) {
            if (isManual && current is UpdateUiState.Downloading) {
                vm.showUpdateDialog.value = true
                vm.closeSettingsDrawer()
            }
            return
        }
        if (isManual && (
                current is UpdateUiState.Available ||
                    current is UpdateUiState.ReadyToInstall ||
                    current is UpdateUiState.NeedsInstallPermission
                )
        ) {
            vm.showUpdateDialog.value = true
            vm.closeSettingsDrawer()
            return
        }

        vm.viewModelScope.launch {
            vm.updateState.value = UpdateUiState.Checking
            when (val result = AppUpdateManager.checkForUpdate()) {
                is AppUpdateManager.CheckResult.UpdateAvailable -> {
                    vm.updateState.value = UpdateUiState.Available(result.info)
                    if (isManual) {
                        vm.showUpdateDialog.value = true
                        vm.closeSettingsDrawer()
                    }
                }
                is AppUpdateManager.CheckResult.AlreadyLatest -> {
                    vm.updateState.value = UpdateUiState.UpToDate
                    if (isManual) {
                        vm.showSnackbar(
                            if (vm.isArabic.value) "أنت تستخدم أحدث إصدار بالفعل ✨"
                            else "You're already on the latest version ✨"
                        )
                    }
                }
                is AppUpdateManager.CheckResult.Failure -> {
                    vm.updateState.value = UpdateUiState.Idle
                    if (isManual) {
                        vm.showSnackbar(if (vm.isArabic.value) result.messageAr else result.messageEn)
                    }
                }
            }
        }
    }

    fun startUpdateDownload(info: ReleaseUpdateInfo) {
        if (vm.updateState.value is UpdateUiState.Downloading) return
        val appContext = vm.getApplication<Application>()

        vm.viewModelScope.launch {
            vm.updateState.value = UpdateUiState.Downloading(
                info = info,
                progress = 0f,
                downloadedBytes = 0L,
                totalBytes = info.apkSizeBytes
            )
            try {
                val apkFile = AppUpdateManager.downloadApk(
                    context = appContext,
                    info = info
                ) { progress, downloaded, total ->
                    vm.updateState.value = UpdateUiState.Downloading(
                        info = info,
                        progress = progress,
                        downloadedBytes = downloaded,
                        totalBytes = total
                    )
                }

                val verification = withContext(Dispatchers.IO) {
                    AppUpdateManager.verifyDownloadedApk(appContext, apkFile, info.expectedSha256)
                }
                if (verification != AppUpdateManager.ApkVerificationResult.Verified) {
                    runCatching { apkFile.delete() }
                    vm.updateState.value = UpdateUiState.Error(
                        messageAr = "تم رفض التحديث لأن التحقق من التوقيع أو البصمة فشل لحماية جهازك",
                        messageEn = "Update rejected: APK signature or checksum verification failed",
                        info = info
                    )
                    return@launch
                }

                if (AppUpdateManager.canInstallPackages(appContext)) {
                    vm.updateState.value = UpdateUiState.ReadyToInstall(info, apkFile)
                    val launched = AppUpdateManager.installApk(appContext, apkFile, info.expectedSha256)
                    if (!launched) {
                        vm.updateState.value = UpdateUiState.Error(
                            messageAr = "تعذر التحقق من ملف التحديث أو بدء التثبيت",
                            messageEn = "Could not verify or launch update installer",
                            info = info
                        )
                    }
                } else {
                    vm.updateState.value = UpdateUiState.NeedsInstallPermission(info, apkFile)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                vm.updateState.value = UpdateUiState.Error(
                    messageAr = "تعذر تحميل التحديث: تأكد من اتصال الإنترنت وحاول مرة أخرى",
                    messageEn = e.localizedMessage ?: "Failed to download update",
                    info = info
                )
            }
        }
    }

    fun installDownloadedUpdate() {
        val appContext = vm.getApplication<Application>()
        val currentState = vm.updateState.value
        val (info, file) = when (currentState) {
            is UpdateUiState.ReadyToInstall -> currentState.info to currentState.apkFile
            is UpdateUiState.NeedsInstallPermission -> currentState.info to currentState.apkFile
            else -> return
        }

        if (AppUpdateManager.canInstallPackages(appContext)) {
            if (AppUpdateManager.verifyDownloadedApk(appContext, file, info.expectedSha256) != AppUpdateManager.ApkVerificationResult.Verified) {
                runCatching { file.delete() }
                vm.updateState.value = UpdateUiState.Error(
                    messageAr = "تم رفض التحديث لأن التحقق من التوقيع أو البصمة فشل",
                    messageEn = "Update rejected: APK signature or checksum verification failed",
                    info = info
                )
                return
            }
            vm.updateState.value = UpdateUiState.ReadyToInstall(info, file)
            AppUpdateManager.installApk(appContext, file, info.expectedSha256)
        } else {
            vm.updateState.value = UpdateUiState.NeedsInstallPermission(info, file)
        }
    }

    fun retryInstallAfterPermissionIfReady() {
        val currentState = vm.updateState.value
        if (currentState is UpdateUiState.NeedsInstallPermission) {
            val appContext = vm.getApplication<Application>()
            if (AppUpdateManager.canInstallPackages(appContext)) {
                if (AppUpdateManager.verifyDownloadedApk(appContext, currentState.apkFile, currentState.info.expectedSha256) != AppUpdateManager.ApkVerificationResult.Verified) {
                    runCatching { currentState.apkFile.delete() }
                    vm.updateState.value = UpdateUiState.Error(
                        messageAr = "تم رفض التحديث لأن التحقق من التوقيع أو البصمة فشل",
                        messageEn = "Update rejected: APK signature or checksum verification failed",
                        info = currentState.info
                    )
                    return
                }
                vm.updateState.value = UpdateUiState.ReadyToInstall(currentState.info, currentState.apkFile)
                AppUpdateManager.installApk(appContext, currentState.apkFile, currentState.info.expectedSha256)
            }
        }
    }
}
