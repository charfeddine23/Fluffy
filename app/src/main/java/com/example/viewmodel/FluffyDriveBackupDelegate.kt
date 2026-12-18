package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.example.data.model.PremiumRequestStatus
import com.example.data.repository.DriveApiDisabledException
import com.example.data.repository.DriveTokenResult
import com.example.data.repository.DriveUnauthorizedException
import com.example.data.repository.FirebaseSyncRepository
import com.example.data.repository.GoogleDriveBackupRepository
import com.example.data.repository.GoogleDriveBackupUiState
import com.example.data.repository.HeavyNoteDriveSyncManager
import com.example.data.repository.LocalFileBackupUiState
import com.example.data.repository.ScannerDriveSyncManager
import com.example.data.storage.FluffyBackupBundle
import com.example.data.storage.LocalDeviceStorageManager
import com.example.reminders.NoteReminderScheduler
import com.example.ui.theme.translateText
import com.example.workers.GoogleDriveBackupScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

internal class FluffyDriveBackupDelegate(
    private val vm: FluffyViewModel
) {

    private fun preferredDriveAccountEmail(): String? =
        vm.driveBackupState.value.linkedAccountEmail?.trim()?.takeIf { it.isNotEmpty() }

    private fun isDriveAccessApproved(): Boolean {
        return vm.isAdminUser.value ||
            vm.ownDriveAccessRequest.value?.parsedStatus == PremiumRequestStatus.APPROVED
    }

    private fun requireDriveAccessApprovedOrNotify(): Boolean {
        if (isDriveAccessApproved()) return true
        val msg = translateText(
            vm.appLanguage.value,
            ar = "خدمة Google Drive متاحة بدعوة فقط — أرسل طلب وصول إلى المشرف أولاً",
            fr = "Google Drive est sur invitation uniquement — envoyez d'abord une demande à l'administrateur",
            en = "Google Drive is Invite only — please send an access request to the administrator first",
            tzm = "Google Drive yella s usnebgi kan — azen asuter i unebdad"
        )
        updateDriveState { it.copy(autoBackupEnabled = false, isBusy = false, isRestoring = false, lastError = msg) }
        vm.showSnackbar(msg)
        return false
    }

    fun updateDriveState(transform: (GoogleDriveBackupUiState) -> GoogleDriveBackupUiState) {
        val next = transform(vm.driveBackupState.value)
        vm.driveBackupState.value = next
        GoogleDriveBackupRepository.saveStatusToPrefs(vm.prefs, next)
    }

    fun updateLocalBackupState(transform: (LocalFileBackupUiState) -> LocalFileBackupUiState) {
        val next = transform(vm.localBackupState.value)
        vm.localBackupState.value = next
        GoogleDriveBackupRepository.saveLocalBackupStatusToPrefs(vm.prefs, next)
    }

    fun suggestedManualBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
        return "Fluffy_Backup_$stamp.json"
    }

    fun exportManualBackupToUri(destUri: Uri) {
        val current = vm.localBackupState.value
        if (current.isExporting || current.isImporting) return
        val app = vm.getApplication<Application>()
        updateLocalBackupState { it.copy(isExporting = true, isImporting = false, lastError = null) }
        vm.viewModelScope.launch {
            try {
                val json = buildCurrentFullBackupJson()
                LocalDeviceStorageManager.exportJsonToUri(app, json, destUri)
                val sizeBytes = json.toByteArray(Charsets.UTF_8).size.toLong()
                updateLocalBackupState {
                    it.copy(
                        isExporting = false,
                        isImporting = false,
                        lastBackupAt = System.currentTimeMillis(),
                        lastBackupSizeBytes = sizeBytes,
                        lastError = null
                    )
                }
                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = "تم حفظ ملف النسخة الاحتياطية بنجاح 📁✨",
                        fr = "Fichier de sauvegarde enregistré avec succès 📁✨",
                        en = "Backup file saved successfully 📁✨",
                        tzm = "Afaylu n usekles yettwasekles akken iwata 📁✨"
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.utils.CrashReporter.reportNonFatal(app, e, screenTag = "backup_export")
                val msg = e.localizedMessage ?: "Failed to export backup file"
                updateLocalBackupState {
                    it.copy(
                        isExporting = false,
                        isImporting = false,
                        lastError = msg
                    )
                }
                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = "تعذر حفظ ملف النسخة الاحتياطية: $msg",
                        fr = "Échec de l'exportation : $msg",
                        en = "Failed to export backup: $msg",
                        tzm = "Yella wugur deg usekles n ufaylu: $msg"
                    )
                )
            }
        }
    }

    fun importManualBackupFromUri(srcUri: Uri) {
        val current = vm.localBackupState.value
        if (current.isExporting || current.isImporting) return
        val app = vm.getApplication<Application>()
        updateLocalBackupState { it.copy(isExporting = false, isImporting = true, lastError = null) }
        vm.viewModelScope.launch {
            try {
                val bundle = withContext(Dispatchers.IO) {
                    val rawJson = LocalDeviceStorageManager.readUtf8FromUri(app, srcUri)
                    validateAndParseManualBackupJson(rawJson)
                }
                applyRestoredBackupBundle(bundle)
                updateLocalBackupState {
                    it.copy(
                        isExporting = false,
                        isImporting = false,
                        lastRestoreAt = System.currentTimeMillis(),
                        lastError = null
                    )
                }
                val noteCount = bundle.notes.size
                val vaultCount = bundle.vaultItems.size
                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = "تمت استعادة النسخة بنجاح ✨ ($noteCount ملاحظة، $vaultCount في الخزنة)",
                        fr = "Sauvegarde restaurée ✨ ($noteCount notes, $vaultCount coffre)",
                        en = "Backup restored successfully ✨ ($noteCount notes, $vaultCount vault)",
                        tzm = "Tririt tedda akken iwata ✨ ($noteCount tizmilin, $vaultCount Vault)"
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: IllegalArgumentException) {
                val invalidMsg = translateText(
                    vm.appLanguage.value,
                    ar = "الملف المختار ليس نسخة احتياطية صالحة لتطبيق Fluffy",
                    fr = "Le fichier sélectionné n'est pas une sauvegarde Fluffy valide",
                    en = "Selected file is not a valid Fluffy backup",
                    tzm = "Afaylu yettwafernen mačči d asekles ameɣtu n Fluffy"
                )
                updateLocalBackupState {
                    it.copy(
                        isExporting = false,
                        isImporting = false,
                        lastError = invalidMsg
                    )
                }
                vm.showSnackbar(invalidMsg)
            } catch (e: Exception) {
                com.example.utils.CrashReporter.reportNonFatal(app, e, screenTag = "backup_restore")
                val msg = e.localizedMessage ?: "Failed to restore backup file"
                updateLocalBackupState {
                    it.copy(
                        isExporting = false,
                        isImporting = false,
                        lastError = msg
                    )
                }
                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = "تعذرت استعادة الملف: $msg",
                        fr = "Échec de la restauration : $msg",
                        en = "Failed to restore backup: $msg",
                        tzm = "Yella wugur deg tririt n ufaylu: $msg"
                    )
                )
            }
        }
    }

    internal fun validateAndParseManualBackupJson(rawJson: String): FluffyBackupBundle {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Backup file is empty" }
        val root = try {
            JSONObject(trimmed)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid JSON format", e)
        }
        val hasFluffyKeys = root.has("notes") ||
            root.has("folders") ||
            root.has("vaultItems") ||
            root.has("settings") ||
            root.has("schemaVersion")
        require(hasFluffyKeys) { "Unrecognized backup format" }
        return LocalDeviceStorageManager.parseFullBackupBundle(trimmed)
    }

    fun scheduleDebouncedDriveBackupIfEnabled() {
        val state = vm.driveBackupState.value
        if (state.autoBackupEnabled && state.isAuthorized) {
            GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(vm.getApplication())
        }
    }

    fun setDriveAutoBackupEnabled(enabled: Boolean) {
        if (enabled && !requireDriveAccessApprovedOrNotify()) {
            return
        }
        updateDriveState {
            it.copy(
                autoBackupEnabled = enabled,
                lastError = null
            )
        }
        val app = vm.getApplication<Application>()
        if (!enabled) {
            GoogleDriveBackupScheduler.cancelAll(app)
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تم إيقاف النسخ التلقائي إلى Google Drive",
                    fr = "Sauvegarde automatique Google Drive désactivée",
                    en = "Google Drive auto backup disabled",
                    tzm = "Asekles awurman n Google Drive yensa"
                )
            )
            return
        }

        val wasAlreadyAuthorized = vm.driveBackupState.value.isAuthorized
        vm.viewModelScope.launch {
            when (
                val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(
                    context = app,
                    accountEmail = preferredDriveAccountEmail()
                )
            ) {
                is DriveTokenResult.Authorized -> {
                    updateDriveState {
                        it.copy(
                            autoBackupEnabled = true,
                            isAuthorized = true,
                            needsConsent = false,
                            lastError = null,
                            linkedAccountEmail = tokenResult.accountEmail ?: it.linkedAccountEmail
                        )
                    }
                    GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
                    performDriveBackupWithToken(tokenResult.accessToken)
                }
                is DriveTokenResult.NeedsConsent -> {
                    vm.pendingDriveAction = FluffyViewModel.DrivePendingAction.ENABLE_AUTO
                    updateDriveState {
                        it.copy(
                            autoBackupEnabled = true,
                            isAuthorized = false,
                            needsConsent = true,
                            lastError = null
                        )
                    }
                    vm.pendingDriveConsentIntent.value = tokenResult.pendingIntent
                }
                is DriveTokenResult.Failed -> {
                    if (wasAlreadyAuthorized) {
                        GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
                        GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(app, delaySeconds = 4L)
                        vm.showSnackbar(
                            translateText(
                                vm.appLanguage.value,
                                ar = "تم تفعيل النسخ التلقائي إلى Google Drive (سيبدأ الرفع عند توفر الشبكة) ☁️",
                                fr = "Sauvegarde auto Google Drive activée (synchronisation dès la connexion) ☁️",
                                en = "Google Drive auto backup enabled (will sync when online) ☁️",
                                tzm = "Asekles awurman n Google Drive yermed ☁️"
                            )
                        )
                    } else {
                        updateDriveState {
                            it.copy(
                                autoBackupEnabled = false,
                                lastError = tokenResult.message
                            )
                        }
                        vm.showSnackbar(
                            translateText(
                                vm.appLanguage.value,
                                ar = "تعذر تفعيل النسخ التلقائي إلى Google Drive: ${tokenResult.message}",
                                fr = "Activation de la sauvegarde auto impossible : ${tokenResult.message}",
                                en = "Unable to enable Google Drive auto backup: ${tokenResult.message}",
                                tzm = "Yella wugur deg ussermed n Google Drive: ${tokenResult.message}"
                            )
                        )
                    }
                }
            }
        }
    }

    fun refreshGoogleDriveBackupStatus() {
        vm.viewModelScope.launch {
            val app = vm.getApplication<Application>()
            when (
                val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(
                    context = app,
                    accountEmail = preferredDriveAccountEmail()
                )
            ) {
                is DriveTokenResult.Authorized -> {
                    val info = GoogleDriveBackupRepository.findLatestBackup(tokenResult.accessToken).getOrNull()
                    updateDriveState { cur ->
                        val bestTime = maxOf(cur.lastBackupAt, info?.modifiedTimeMs ?: 0L)
                        val bestSize = info?.sizeBytes?.takeIf { it > 0L } ?: cur.lastBackupSizeBytes
                        cur.copy(
                            isAuthorized = true,
                            needsConsent = false,
                            lastBackupAt = bestTime,
                            lastBackupSizeBytes = bestSize,
                            lastError = null,
                            linkedAccountEmail = tokenResult.accountEmail ?: cur.linkedAccountEmail
                        )
                    }
                    if (vm.driveBackupState.value.autoBackupEnabled) {
                        GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
                    }
                }
                is DriveTokenResult.NeedsConsent -> {
                    updateDriveState {
                        it.copy(isAuthorized = false, needsConsent = true)
                    }
                }
                is DriveTokenResult.Failed -> Unit
            }
        }
    }

    fun changeGoogleDriveAccount() {
        if (vm.driveBackupState.value.isBusy || vm.driveBackupState.value.isRestoring) return
        vm.pendingDriveAccountPicker.value = true
    }

    fun onGoogleDriveAccountPickerCancelled() {
        vm.pendingDriveAccountPicker.value = false
    }

    fun onGoogleDriveAccountPickerLaunchFailed(errorMessage: String?) {
        vm.pendingDriveAccountPicker.value = false
        val msg = errorMessage?.takeIf { it.isNotBlank() } ?: translateText(
            vm.appLanguage.value,
            ar = "تعذر فتح قائمة حسابات Google",
            fr = "Impossible d'ouvrir le sélecteur de compte Google",
            en = "Unable to open Google account picker",
            tzm = "Yella wugur deg ufran n umiḍan Google"
        )
        updateDriveState { it.copy(lastError = msg) }
        vm.showSnackbar(msg)
    }

    fun onGoogleDriveAccountSelected(email: String?) {
        vm.pendingDriveAccountPicker.value = false
        val cleanEmail = email?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val previousEmail = vm.driveBackupState.value.linkedAccountEmail?.trim()
        val isDifferentAccount = !cleanEmail.equals(previousEmail, ignoreCase = true)
        if (isDifferentAccount) {
            ScannerDriveSyncManager.clearAllSyncState(vm.getApplication())
            HeavyNoteDriveSyncManager.clearAllSyncState(vm.getApplication())
        }

        updateDriveState { cur ->
            cur.copy(
                linkedAccountEmail = cleanEmail,
                isAuthorized = false,
                needsConsent = false,
                isBusy = isDriveAccessApproved(),
                isRestoring = false,
                lastBackupAt = if (isDifferentAccount) 0L else cur.lastBackupAt,
                lastBackupSizeBytes = if (isDifferentAccount) 0L else cur.lastBackupSizeBytes,
                lastError = null
            )
        }

        if (!isDriveAccessApproved()) {
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تم اختيار الحساب ($cleanEmail) — أرسل طلب دعوة للمشرف لتفعيل Google Drive",
                    fr = "Compte sélectionné ($cleanEmail) — envoyez une demande d'invitation à l'administrateur",
                    en = "Account selected ($cleanEmail) — request an administrator invite to enable Google Drive",
                    tzm = "Amiḍan yettwafren ($cleanEmail) — azen asuter i unebdad"
                )
            )
            return
        }

        vm.viewModelScope.launch {
            val app = vm.getApplication<Application>()
            when (
                val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(
                    context = app,
                    accountEmail = cleanEmail
                )
            ) {
                is DriveTokenResult.Authorized -> {
                    val resolvedEmail = tokenResult.accountEmail ?: cleanEmail
                    refreshAuthorizedDriveAccount(
                        accessToken = tokenResult.accessToken,
                        resolvedEmail = resolvedEmail,
                        showConnectedSnackbar = true
                    )
                }
                is DriveTokenResult.NeedsConsent -> {
                    vm.pendingDriveAction = FluffyViewModel.DrivePendingAction.SWITCH_ACCOUNT
                    updateDriveState {
                        it.copy(
                            linkedAccountEmail = cleanEmail,
                            isAuthorized = false,
                            needsConsent = true,
                            isBusy = false,
                            isRestoring = false,
                            lastError = null
                        )
                    }
                    vm.pendingDriveConsentIntent.value = tokenResult.pendingIntent
                }
                is DriveTokenResult.Failed -> {
                    updateDriveState {
                        it.copy(
                            linkedAccountEmail = cleanEmail,
                            isAuthorized = false,
                            isBusy = false,
                            isRestoring = false,
                            lastError = tokenResult.message
                        )
                    }
                    vm.showSnackbar(
                        translateText(
                            vm.appLanguage.value,
                            ar = "تعذر ربط حساب Google Drive ($cleanEmail): ${tokenResult.message}",
                            fr = "Impossible de lier Google Drive ($cleanEmail) : ${tokenResult.message}",
                            en = "Unable to connect Drive account ($cleanEmail): ${tokenResult.message}",
                            tzm = "Ur yezmir ara ad yeqqen ɣer Google Drive ($cleanEmail) : ${tokenResult.message}"
                        )
                    )
                }
            }
        }
    }

    private suspend fun refreshTokenAfterCacheClear(oldToken: String): String? {
        val app = vm.getApplication<Application>()
        GoogleDriveBackupRepository.clearCachedAccessToken(app, oldToken)
        return when (
            val refreshed = GoogleDriveBackupRepository.requestSilentAccessToken(
                context = app,
                accountEmail = preferredDriveAccountEmail()
            )
        ) {
            is DriveTokenResult.Authorized -> refreshed.accessToken.takeIf { it.isNotBlank() && it != oldToken }
            else -> null
        }
    }

    private fun handleDriveApiDisabled(err: DriveApiDisabledException) {
        val projectRef = err.projectIdOrNumber?.takeIf { it.isNotBlank() }
        val url = err.activationUrl?.takeIf { it.isNotBlank() }
            ?: projectRef?.let { "https://console.developers.google.com/apis/api/drive.googleapis.com/overview?project=$it" }
        val localized = if (projectRef != null) {
            translateText(
                vm.appLanguage.value,
                ar = "Google Drive API غير مفعّل في المشروع رقم $projectRef أو ما زال قيد الانتشار. فعّله عبر الرابط ثم أعد المحاولة.",
                fr = "Google Drive API désactivée dans le projet $projectRef (ou en cours d'activation).",
                en = "Google Drive API is disabled or still propagating in project $projectRef.",
                tzm = "Google Drive API ur yermid ara deg usenfar $projectRef."
            )
        } else {
            err.message ?: "Google Drive API is disabled"
        }
        updateDriveState {
            it.copy(
                isBusy = false,
                isRestoring = false,
                lastError = localized,
                disabledProjectUrl = url
            )
        }
        vm.showSnackbar(localized)
    }

    private suspend fun refreshAuthorizedDriveAccount(
        accessToken: String,
        resolvedEmail: String?,
        showConnectedSnackbar: Boolean,
        allowCacheRetry: Boolean = true
    ) {
        val app = vm.getApplication<Application>()
        try {
            val info = GoogleDriveBackupRepository.findLatestBackup(accessToken).getOrThrow()
            updateDriveState { cur ->
                cur.copy(
                    isAuthorized = true,
                    needsConsent = false,
                    isBusy = false,
                    isRestoring = false,
                    lastBackupAt = info?.modifiedTimeMs ?: 0L,
                    lastBackupSizeBytes = info?.sizeBytes ?: 0L,
                    lastError = null,
                    disabledProjectUrl = null,
                    linkedAccountEmail = resolvedEmail ?: cur.linkedAccountEmail
                )
            }
            if (vm.driveBackupState.value.autoBackupEnabled) {
                GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
                GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(app, delaySeconds = 2L)
            }
            if (showConnectedSnackbar) {
                val label = resolvedEmail ?: vm.driveBackupState.value.linkedAccountEmail.orEmpty()
                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = if (label.isNotBlank()) "تم ربط Google Drive بحساب $label ☁️✨" else "تم تغيير حساب Google Drive بنجاح ☁️✨",
                        fr = if (label.isNotBlank()) "Google Drive lié à $label ☁️✨" else "Compte Google Drive modifié ☁️✨",
                        en = if (label.isNotBlank()) "Google Drive linked to $label ☁️✨" else "Google Drive account updated ☁️✨",
                        tzm = if (label.isNotBlank()) "Google Drive yeqqen ɣer $label ☁️✨" else "Amiḍan Google Drive yettubeddel ☁️✨"
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (disabled: DriveApiDisabledException) {
            if (allowCacheRetry) {
                val refreshed = refreshTokenAfterCacheClear(accessToken)
                if (refreshed != null) {
                    refreshAuthorizedDriveAccount(refreshed, resolvedEmail, showConnectedSnackbar, allowCacheRetry = false)
                    return
                }
            }
            handleDriveApiDisabled(disabled)
        } catch (unauth: DriveUnauthorizedException) {
            GoogleDriveBackupRepository.clearCachedAccessToken(app, accessToken)
            updateDriveState {
                it.copy(
                    isAuthorized = false,
                    needsConsent = true,
                    isBusy = false,
                    isRestoring = false,
                    lastError = unauth.message,
                    disabledProjectUrl = null,
                    linkedAccountEmail = resolvedEmail ?: it.linkedAccountEmail
                )
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Drive connection failed"
            updateDriveState {
                it.copy(
                    isAuthorized = true,
                    needsConsent = false,
                    isBusy = false,
                    isRestoring = false,
                    lastError = msg,
                    disabledProjectUrl = null,
                    linkedAccountEmail = resolvedEmail ?: it.linkedAccountEmail
                )
            }
            vm.showSnackbar(msg)
        }
    }

    fun backUpToGoogleDriveNow() {
        if (vm.driveBackupState.value.isBusy || vm.driveBackupState.value.isRestoring) return
        if (!requireDriveAccessApprovedOrNotify()) return
        vm.viewModelScope.launch {
            val app = vm.getApplication<Application>()
            updateDriveState { it.copy(isBusy = true, isRestoring = false, lastError = null) }
            when (
                val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(
                    context = app,
                    accountEmail = preferredDriveAccountEmail()
                )
            ) {
                is DriveTokenResult.NeedsConsent -> {
                    vm.pendingDriveAction = FluffyViewModel.DrivePendingAction.BACKUP_NOW
                    updateDriveState {
                        it.copy(isBusy = false, isAuthorized = false, needsConsent = true)
                    }
                    vm.pendingDriveConsentIntent.value = tokenResult.pendingIntent
                }
                is DriveTokenResult.Failed -> {
                    updateDriveState { it.copy(isBusy = false, lastError = tokenResult.message) }
                    vm.showSnackbar(
                        translateText(
                            vm.appLanguage.value,
                            ar = "تعذر الاتصال بـ Google Drive: ${tokenResult.message}",
                            fr = "Connexion Google Drive impossible : ${tokenResult.message}",
                            en = "Google Drive authorization failed: ${tokenResult.message}",
                            tzm = "Yella wugur deg Google Drive: ${tokenResult.message}"
                        )
                    )
                }
                is DriveTokenResult.Authorized -> {
                    if (!tokenResult.accountEmail.isNullOrBlank()) {
                        updateDriveState { it.copy(linkedAccountEmail = tokenResult.accountEmail) }
                    }
                    performDriveBackupWithToken(tokenResult.accessToken)
                }
            }
        }
    }

    fun restoreFromGoogleDriveNow() {
        if (vm.driveBackupState.value.isBusy || vm.driveBackupState.value.isRestoring) return
        if (!requireDriveAccessApprovedOrNotify()) return
        vm.viewModelScope.launch {
            val app = vm.getApplication<Application>()
            updateDriveState { it.copy(isBusy = true, isRestoring = true, lastError = null) }
            when (
                val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(
                    context = app,
                    accountEmail = preferredDriveAccountEmail()
                )
            ) {
                is DriveTokenResult.NeedsConsent -> {
                    vm.pendingDriveAction = FluffyViewModel.DrivePendingAction.RESTORE_NOW
                    updateDriveState {
                        it.copy(isBusy = false, isRestoring = false, isAuthorized = false, needsConsent = true)
                    }
                    vm.pendingDriveConsentIntent.value = tokenResult.pendingIntent
                }
                is DriveTokenResult.Failed -> {
                    updateDriveState {
                        it.copy(isBusy = false, isRestoring = false, lastError = tokenResult.message)
                    }
                    vm.showSnackbar(
                        translateText(
                            vm.appLanguage.value,
                            ar = "تعذر الاتصال بـ Google Drive: ${tokenResult.message}",
                            fr = "Connexion Google Drive impossible : ${tokenResult.message}",
                            en = "Google Drive authorization failed: ${tokenResult.message}",
                            tzm = "Yella wugur deg Google Drive: ${tokenResult.message}"
                        )
                    )
                }
                is DriveTokenResult.Authorized -> {
                    if (!tokenResult.accountEmail.isNullOrBlank()) {
                        updateDriveState { it.copy(linkedAccountEmail = tokenResult.accountEmail) }
                    }
                    performDriveRestoreWithToken(tokenResult.accessToken)
                }
            }
        }
    }

    fun onGoogleDriveConsentLaunchFailed(errorMessage: String?) {
        val action = vm.pendingDriveAction
        vm.pendingDriveAction = null
        updateDriveState {
            it.copy(
                autoBackupEnabled = if (action == FluffyViewModel.DrivePendingAction.ENABLE_AUTO) false else it.autoBackupEnabled,
                isBusy = false,
                isRestoring = false,
                lastError = errorMessage ?: "Unable to launch Google Drive consent"
            )
        }
    }

    fun onGoogleDriveConsentResult(data: Intent?, isCancelled: Boolean) {
        val action = vm.pendingDriveAction
        vm.pendingDriveAction = null
        if (isCancelled || data == null) {
            updateDriveState {
                it.copy(
                    autoBackupEnabled = if (action == FluffyViewModel.DrivePendingAction.ENABLE_AUTO) false else it.autoBackupEnabled,
                    isBusy = false,
                    isRestoring = false
                )
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تم إلغاء إذن Google Drive",
                    fr = "Autorisation Google Drive annulée",
                    en = "Google Drive permission cancelled",
                    tzm = "Tasiregt n Google Drive tettwasefsex"
                )
            )
            return
        }

        val app = vm.getApplication<Application>()
        val authDetailsResult = GoogleDriveBackupRepository.extractAuthDetailsFromIntent(app, data)
        val details = authDetailsResult.getOrNull()
        val token = details?.first
        val resolvedEmail = details?.second ?: vm.driveBackupState.value.linkedAccountEmail
        if (token.isNullOrBlank()) {
            val msg = authDetailsResult.exceptionOrNull()?.localizedMessage ?: "Authorization failed"
            updateDriveState {
                it.copy(
                    autoBackupEnabled = if (action == FluffyViewModel.DrivePendingAction.ENABLE_AUTO) false else it.autoBackupEnabled,
                    isBusy = false,
                    isRestoring = false,
                    lastError = msg
                )
            }
            vm.showSnackbar(msg)
            return
        }

        updateDriveState {
            it.copy(
                isAuthorized = true,
                needsConsent = false,
                lastError = null,
                linkedAccountEmail = resolvedEmail ?: it.linkedAccountEmail
            )
        }
        if (vm.driveBackupState.value.autoBackupEnabled) {
            GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
        }

        vm.viewModelScope.launch {
            when (action) {
                FluffyViewModel.DrivePendingAction.SWITCH_ACCOUNT -> {
                    refreshAuthorizedDriveAccount(
                        accessToken = token,
                        resolvedEmail = resolvedEmail,
                        showConnectedSnackbar = true
                    )
                }
                FluffyViewModel.DrivePendingAction.RESTORE_NOW -> performDriveRestoreWithToken(token)
                FluffyViewModel.DrivePendingAction.BACKUP_NOW,
                FluffyViewModel.DrivePendingAction.ENABLE_AUTO,
                null -> performDriveBackupWithToken(token)
            }
        }
    }

    private suspend fun performDriveBackupWithToken(
        accessToken: String,
        allowCacheRetry: Boolean = true
    ) {
        val app = vm.getApplication<Application>()
        updateDriveState { it.copy(isBusy = true, isRestoring = false, lastError = null, disabledProjectUrl = null) }
        try {
            val json = buildCurrentFullBackupJson()
            val info = GoogleDriveBackupRepository.uploadBackupJson(
                accessToken = accessToken,
                jsonContent = json
            ).getOrThrow()

            val scannerSummary = ScannerDriveSyncManager.syncAllScannerDocsWithDrive(
                context = app,
                accessToken = accessToken
            )

            val heavyNoteSummary = HeavyNoteDriveSyncManager.syncAllHeavyNotesWithDrive(
                context = app,
                accessToken = accessToken
            )

            val now = info.modifiedTimeMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            val jsonBytes = info.sizeBytes.takeIf { it > 0L }
                ?: json.toByteArray(Charsets.UTF_8).size.toLong()
            val sizeBytes = jsonBytes + scannerSummary.totalRemoteBytes + heavyNoteSummary.totalRemoteBytes
            updateDriveState {
                it.copy(
                    isAuthorized = true,
                    needsConsent = false,
                    isBusy = false,
                    isRestoring = false,
                    lastBackupAt = now,
                    lastBackupSizeBytes = sizeBytes,
                    lastError = null,
                    disabledProjectUrl = null
                )
            }
            if (vm.driveBackupState.value.autoBackupEnabled) {
                GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تم حفظ النسخة الاحتياطية في Google Drive ☁️✨",
                    fr = "Sauvegarde enregistrée sur Google Drive ☁️✨",
                    en = "Backup saved to Google Drive ☁️✨",
                    tzm = "Asekles yettwasekles deg Google Drive ☁️✨"
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (disabled: DriveApiDisabledException) {
            if (allowCacheRetry) {
                val refreshed = refreshTokenAfterCacheClear(accessToken)
                if (refreshed != null) {
                    performDriveBackupWithToken(refreshed, allowCacheRetry = false)
                    return
                }
            }
            handleDriveApiDisabled(disabled)
        } catch (unauth: DriveUnauthorizedException) {
            GoogleDriveBackupRepository.clearCachedAccessToken(app, accessToken)
            updateDriveState {
                it.copy(
                    isAuthorized = false,
                    needsConsent = true,
                    isBusy = false,
                    isRestoring = false,
                    lastError = unauth.message,
                    disabledProjectUrl = null
                )
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "انتهت صلاحية إذن Google Drive — أعد الضغط للموافقة",
                    fr = "Autorisation Google Drive expirée — appuyez à nouveau",
                    en = "Google Drive authorization expired — tap again to reconnect",
                    tzm = "Tasiregt n Google Drive tfuk — senned tikkelt-nniḍen"
                )
            )
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Drive backup failed"
            updateDriveState {
                it.copy(
                    isAuthorized = true,
                    isBusy = false,
                    isRestoring = false,
                    lastError = msg,
                    disabledProjectUrl = null
                )
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تعذر النسخ إلى Google Drive: $msg",
                    fr = "Échec de sauvegarde Drive : $msg",
                    en = "Drive backup failed: $msg",
                    tzm = "Yella wugur deg usekles Drive: $msg"
                )
            )
        }
    }

    private suspend fun performDriveRestoreWithToken(
        accessToken: String,
        allowCacheRetry: Boolean = true
    ) {
        val app = vm.getApplication<Application>()
        updateDriveState { it.copy(isBusy = true, isRestoring = true, lastError = null, disabledProjectUrl = null) }
        try {
            val latest = GoogleDriveBackupRepository.findLatestBackup(accessToken).getOrThrow()
            val restoredScannerCount = ScannerDriveSyncManager.restoreMissingScannerDocsFromDrive(
                context = app,
                accessToken = accessToken
            )
            if (latest != null && latest.fileId.isNotBlank()) {
                val json = GoogleDriveBackupRepository.downloadBackupJson(
                    accessToken = accessToken,
                    fileId = latest.fileId
                ).getOrThrow()

                applyRestoredBackupBundle(json)
            }
            val restoredHeavyCount = HeavyNoteDriveSyncManager.restoreMissingHeavyNotesFromDrive(
                context = app,
                accessToken = accessToken
            )
            if ((latest == null || latest.fileId.isBlank()) && restoredScannerCount == 0 && restoredHeavyCount == 0) {
                updateDriveState {
                    it.copy(
                        isAuthorized = true,
                        needsConsent = false,
                        isBusy = false,
                        isRestoring = false,
                        lastError = null,
                        disabledProjectUrl = null
                    )
                }
                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = "لا توجد نسخة احتياطية في Google Drive بعد",
                        fr = "Aucune sauvegarde trouvée sur Google Drive",
                        en = "No backup found in Google Drive yet",
                        tzm = "Ulac asekles deg Google Drive ar tura"
                    )
                )
                return
            }
            updateDriveState { cur ->
                cur.copy(
                    isAuthorized = true,
                    needsConsent = false,
                    isBusy = false,
                    isRestoring = false,
                    lastBackupAt = maxOf(cur.lastBackupAt, latest?.modifiedTimeMs ?: 0L),
                    lastBackupSizeBytes = latest?.sizeBytes?.takeIf { it > 0L } ?: cur.lastBackupSizeBytes,
                    lastError = null,
                    disabledProjectUrl = null
                )
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تمت استعادة النسخة الاحتياطية من Google Drive بنجاح ✨",
                    fr = "Sauvegarde restaurée depuis Google Drive ✨",
                    en = "Restored backup from Google Drive ✨",
                    tzm = "Tririt seg Google Drive tedda akken iwata ✨"
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (disabled: DriveApiDisabledException) {
            if (allowCacheRetry) {
                val refreshed = refreshTokenAfterCacheClear(accessToken)
                if (refreshed != null) {
                    performDriveRestoreWithToken(refreshed, allowCacheRetry = false)
                    return
                }
            }
            handleDriveApiDisabled(disabled)
        } catch (unauth: DriveUnauthorizedException) {
            GoogleDriveBackupRepository.clearCachedAccessToken(app, accessToken)
            updateDriveState {
                it.copy(
                    isAuthorized = false,
                    needsConsent = true,
                    isBusy = false,
                    isRestoring = false,
                    lastError = unauth.message,
                    disabledProjectUrl = null
                )
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "انتهت صلاحية إذن Google Drive — أعد الضغط للموافقة",
                    fr = "Autorisation Google Drive expirée — appuyez à nouveau",
                    en = "Google Drive authorization expired — tap again to reconnect",
                    tzm = "Tasiregt n Google Drive tfuk — senned tikkelt-nniḍen"
                )
            )
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Drive restore failed"
            updateDriveState {
                it.copy(
                    isBusy = false,
                    isRestoring = false,
                    lastError = msg,
                    disabledProjectUrl = null
                )
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تعذرت الاستعادة من Google Drive: $msg",
                    fr = "Échec de restauration Drive : $msg",
                    en = "Drive restore failed: $msg",
                    tzm = "Yella wugur deg tririt Drive: $msg"
                )
            )
        }
    }

    suspend fun buildCurrentFullBackupJson(): String = withContext(Dispatchers.IO) {
        val notes = vm.db.noteDao().getAllNotesOnce()
        val vault = vm.vaultDao.getAllVaultItemsOnce()
        val folders = vm.noteFolderDao.getAllFoldersOnce()
        LocalDeviceStorageManager.buildAndPersistFullBackupJson(
            context = vm.getApplication(),
            settings = vm.settingsDelegate.currentSettingsSnapshot(),
            notes = notes,
            vaultItems = vault,
            folders = folders
        )
    }

    suspend fun applyRestoredBackupBundle(jsonString: String) = withContext(Dispatchers.IO) {
        val bundle = LocalDeviceStorageManager.parseFullBackupBundle(jsonString)
        applyRestoredBackupBundle(bundle)
    }

    suspend fun applyRestoredBackupBundle(bundle: FluffyBackupBundle) = withContext(Dispatchers.IO) {

        bundle.settings?.let { restoredSettings ->
            vm.settingsDelegate.applyRestoredSettings(restoredSettings, fromRemote = false)
        }

        val existingFolders = vm.noteFolderDao.getAllFoldersOnce().toMutableList()
        val folderIdRemap = HashMap<Long, Long>()
        val remainingFolders = bundle.folders.toMutableList()
        val bundleFolderIds = bundle.folders.map { it.id }.toHashSet()
        var madeProgress = true
        while (remainingFolders.isNotEmpty() && madeProgress) {
            madeProgress = false
            val iterator = remainingFolders.iterator()
            while (iterator.hasNext()) {
                val folder = iterator.next()
                val parentId = folder.parentFolderId
                val canPlace = parentId == null ||
                    folderIdRemap.containsKey(parentId) ||
                    (parentId !in bundleFolderIds)
                if (canPlace) {
                    val mappedParentId = when {
                        parentId == null -> null
                        folderIdRemap.containsKey(parentId) -> folderIdRemap[parentId]
                        else -> null
                    }
                    val existingMatch = existingFolders.firstOrNull {
                        it.name == folder.name && it.parentFolderId == mappedParentId
                    }
                    val targetId = if (existingMatch != null) {
                        existingMatch.id
                    } else {
                        val toInsert = folder.copy(id = 0L, parentFolderId = mappedParentId)
                        val newId = vm.noteFolderDao.insertFolder(toInsert)
                        if (newId > 0L) {
                            existingFolders.add(toInsert.copy(id = newId))
                        }
                        newId
                    }
                    if (folder.id > 0L && targetId > 0L) {
                        folderIdRemap[folder.id] = targetId
                    }
                    iterator.remove()
                    madeProgress = true
                }
            }
        }
        remainingFolders.forEach { folder ->
            val existingMatch = existingFolders.firstOrNull {
                it.name == folder.name && it.parentFolderId == null
            }
            val targetId = if (existingMatch != null) {
                existingMatch.id
            } else {
                val toInsert = folder.copy(id = 0L, parentFolderId = null)
                val newId = vm.noteFolderDao.insertFolder(toInsert)
                if (newId > 0L) {
                    existingFolders.add(toInsert.copy(id = newId))
                }
                newId
            }
            if (folder.id > 0L && targetId > 0L) {
                folderIdRemap[folder.id] = targetId
            }
        }

        val existingNotes = vm.db.noteDao().getAllNotesOnce()
        val existingKeys = existingNotes.map { "${it.createdAt}|${it.title}|${it.content}" }.toHashSet()
        val existingBySyncId = existingNotes
            .filter { it.syncId.isNotBlank() }
            .associateBy { it.syncId }
            .toMutableMap()
        val uid = vm.currentUser.value?.uid

        var nextFallbackSortOrder = (existingNotes.maxOfOrNull { it.sortOrder } ?: 0L) + 1000L
        val allBundleSortOrdersZero = bundle.notes.size > 1 && bundle.notes.all { it.sortOrder == 0L }

        bundle.notes.forEach { note ->
            val remappedFolderId = note.folderId?.let { origId ->
                folderIdRemap[origId] ?: origId.takeIf { id -> existingFolders.any { it.id == id } }
            }
            val existingMatch = note.syncId.takeIf { it.isNotBlank() }?.let { existingBySyncId[it] }
            if (existingMatch != null) {
                if (note.updatedAt > existingMatch.updatedAt) {
                    val resolvedSortOrder = if (note.sortOrder != 0L) note.sortOrder else existingMatch.sortOrder
                    val updatedNote = note.copy(
                        id = existingMatch.id,
                        folderId = remappedFolderId ?: existingMatch.folderId,
                        sortOrder = resolvedSortOrder
                    )
                    vm.db.noteDao().updateNote(updatedNote)
                    existingBySyncId[updatedNote.syncId] = updatedNote
                    existingKeys.add("${updatedNote.createdAt}|${updatedNote.title}|${updatedNote.content}")
                    if (updatedNote.reminderAt > System.currentTimeMillis() && !updatedNote.isDeleted) {
                        NoteReminderScheduler.scheduleReminder(
                            vm.getApplication(),
                            updatedNote.id,
                            updatedNote.reminderAt,
                            updatedNote.syncId
                        )
                    } else {
                        NoteReminderScheduler.cancelReminder(vm.getApplication(), updatedNote.id)
                    }
                    if (uid != null) {
                        runCatching { FirebaseSyncRepository.upsertNote(vm.getApplication(), uid, updatedNote) }
                    }
                }
            } else {
                val key = "${note.createdAt}|${note.title}|${note.content}"
                if (key !in existingKeys) {
                    val resolvedSortOrder = if (allBundleSortOrdersZero || (note.sortOrder == 0L && existingNotes.isNotEmpty())) {
                        nextFallbackSortOrder.also { nextFallbackSortOrder += 1000L }
                    } else {
                        note.sortOrder
                    }
                    val prepared = note.copy(
                        id = 0L,
                        folderId = remappedFolderId,
                        sortOrder = resolvedSortOrder,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    val insertedId = vm.db.noteDao().insertNote(prepared)
                    if (prepared.reminderAt > System.currentTimeMillis() && !prepared.isDeleted && insertedId > 0L) {
                        NoteReminderScheduler.scheduleReminder(
                            vm.getApplication(),
                            insertedId,
                            prepared.reminderAt,
                            prepared.syncId
                        )
                    }
                    existingKeys.add(key)
                    existingBySyncId[prepared.syncId] = if (insertedId > 0L) prepared.copy(id = insertedId) else prepared
                    if (uid != null) {
                        runCatching { FirebaseSyncRepository.upsertNote(vm.getApplication(), uid, prepared) }
                    }
                }
            }
        }

        bundle.vaultItems.forEach { restorable ->
            val materialized = LocalDeviceStorageManager.restoreVaultRawFileFromBase64WriteOnce(
                context = vm.getApplication(),
                item = restorable.entity,
                base64Data = restorable.rawFileBase64,
                noteMetaJson = restorable.noteMetaJson
            )
            vm.vaultDao.insertImmutableItem(materialized)
            if (uid != null) {
                runCatching { FirebaseSyncRepository.upsertVaultItemIfAbsent(vm.getApplication(), uid, materialized) }
            }
        }
        vm.vaultMetaRevision.value += 1L
    }
}
