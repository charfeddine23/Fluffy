package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.data.repository.CloudSyncStatus
import com.example.data.repository.FirebaseSyncRepository
import com.example.data.repository.GoogleDriveBackupRepository
import com.example.data.repository.HeavyNoteDriveSyncManager
import com.example.data.repository.ScannerDriveSyncManager
import com.example.data.storage.AudioCloudPolicy
import com.example.data.storage.AudioStorageManager
import com.example.data.storage.LocalDeviceStorageManager
import com.example.data.storage.NoteImageStorageManager
import com.example.reminders.NoteReminderScheduler
import com.example.widget.FluffyWidgetCache
import com.example.workers.GoogleDriveBackupScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

internal class FluffyAuthCloudSyncDelegate(
    private val vm: FluffyViewModel
) {

    suspend fun purgeExpiredTrashNotes() = withContext(Dispatchers.IO) {
        val app = vm.getApplication<Application>()
        val cutoff = System.currentTimeMillis() - FluffyViewModel.TRASH_RETENTION_MILLIS
        val expired = vm.repository.getExpiredTrashNotes(cutoff)
        if (expired.isNotEmpty()) {
            val candidateImages = expired.flatMap { NoteImageStorageManager.extractImagePaths(it) }.distinct()
            val candidateAudio = expired.mapNotNull { it.audioFilePath.trim().takeIf { p -> p.isNotEmpty() } }.distinct()
            expired.forEach {
                NoteReminderScheduler.cancelReminder(app, it.id)
                if (it.syncId.isNotBlank()) {
                    vm.noteVersionDao.deleteVersionsForSyncId(it.syncId)
                }
            }
            vm.repository.deleteExpiredTrash(cutoff)
            if (candidateImages.isNotEmpty() || candidateAudio.isNotEmpty()) {
                val remainingNotes = vm.repository.getAllNotesOnce()
                val remainingVaultMeta = vm.vaultDao.getAllVaultItemsOnce().mapNotNull {
                    LocalDeviceStorageManager.loadVaultNoteMetadata(app, it.id)
                }
                if (candidateImages.isNotEmpty()) {
                    NoteImageStorageManager.cleanupOrphanedImages(
                        context = app,
                        candidatePaths = candidateImages,
                        remainingNotes = remainingNotes,
                        remainingVaultMetaNotes = remainingVaultMeta
                    )
                }
                if (candidateAudio.isNotEmpty()) {
                    AudioStorageManager.cleanupOrphanedAudioFiles(
                        context = app,
                        candidatePaths = candidateAudio,
                        remainingNotes = remainingNotes,
                        remainingVaultMetaNotes = remainingVaultMeta
                    )
                }
            }
            val expiredSyncIds = expired.mapNotNull { it.syncId.takeIf { s -> s.isNotBlank() } }
            if (expiredSyncIds.isNotEmpty()) {
                HeavyNoteDriveSyncManager.deleteHeavyNotesFromDriveNowOrSchedule(
                    app,
                    expiredSyncIds
                )
            }
            val uid = vm.currentUser.value?.uid
            if (uid != null) {
                expired.forEach { note ->
                    if (note.syncId.isNotBlank()) {
                        runCatching { FirebaseSyncRepository.deleteNote(app, uid, note.syncId) }
                    }
                }
            }
        }
    }

    suspend fun recoverLiteralStorageIfNeeded() = withContext(Dispatchers.IO) {
        val app = vm.getApplication<Application>()
        val existingNotes = vm.db.noteDao().getAllNotesOnce()
        if (existingNotes.isEmpty()) {
            val savedNotes = LocalDeviceStorageManager.loadNotesLiteralSnapshot(app)
            savedNotes.forEach { note ->
                vm.db.noteDao().insertNoteIfAbsent(note)
            }
        }

        val deletedVaultIds = vm.vaultDelegate.getDeletedVaultIds()
        val diskVaultItems = LocalDeviceStorageManager.loadAllLiteralVaultItemsFromDisk(app)
        diskVaultItems.forEach { item ->
            if (item.id !in deletedVaultIds) {
                vm.vaultDao.insertImmutableItem(item)
            }
        }

        if (!vm.prefs.contains("is_dark_mode") && !vm.prefs.contains("selected_theme_id")) {
            val restored = LocalDeviceStorageManager.loadSettingsSnapshot(app)
            if (restored != null) {
                withContext(Dispatchers.Main) {
                    vm.settingsDelegate.applyRestoredSettings(restored, fromRemote = false)
                    if (restored.isBiometricEnabled) {
                        vm.isAppLocked.value = true
                    }
                }
            }
        }
    }

    suspend fun backfillMissingSyncIds() = withContext(Dispatchers.IO) {
        val notes = vm.repository.getAllNotesOnce()
        notes.filter { it.syncId.isBlank() }.forEach { note ->
            vm.repository.insertOrUpdate(note.copy(syncId = UUID.randomUUID().toString()))
        }
    }

    suspend fun backfillSortOrderIfNeeded() = withContext(Dispatchers.IO) {
        val notes = vm.repository.getAllNotesOnce()
        if (notes.size > 1 && notes.all { it.sortOrder == 0L }) {
            val indexed = notes.mapIndexed { idx, note ->
                note.copy(sortOrder = idx * 1000L)
            }
            vm.repository.updateSortOrders(indexed)
        }
    }

    fun toFriendlySyncError(error: Throwable, isInitial: Boolean): CloudSyncStatus.Error {
        val fsEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val msg = fsEx?.message ?: error.message.orEmpty()
        return when {
            fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                msg.contains("PERMISSION_DENIED", ignoreCase = true) -> {
                CloudSyncStatus.Error(
                    messageAr = "تعذر الوصول إلى المزامنة السحابية: يرجى التأكد من تسجيل الدخول بحساب Google ثم إعادة المحاولة.",
                    messageEn = "Cloud sync access denied. Please verify your Google sign-in session and tap Sync Now."
                )
            }
            msg.contains("Quota exceeded", ignoreCase = true) ||
                fsEx?.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> {
                CloudSyncStatus.Error(
                    messageAr = "تم تجاوز الحد اليومي للمزامنة السحابية اليوم، ستعود المزامنة تلقائياً غداً.",
                    messageEn = "Daily cloud sync quota reached. Quota resets tomorrow; notes remain saved locally."
                )
            }
            fsEx?.code == FirebaseFirestoreException.Code.UNAVAILABLE -> {
                CloudSyncStatus.Error(
                    messageAr = "الاتصال بالسحابة غير متاح حالياً، ملاحظاتك محفوظة محلياً.",
                    messageEn = "Cloud service temporarily unavailable. Your notes are safely saved locally."
                )
            }
            else -> {
                val detail = error.localizedMessage?.take(120) ?: if (vm.isArabic.value) "خطأ غير متوقع" else "Unexpected error"
                CloudSyncStatus.Error(
                    messageAr = if (isInitial) "تعذر المزامنة الأولية: $detail" else "توقفت المزامنة الفورية: $detail",
                    messageEn = if (isInitial) "Initial sync failed: $detail" else "Realtime sync interrupted: $detail"
                )
            }
        }
    }

    fun startRealTimeCloudSync(uid: String) {
        if (uid.isBlank()) return
        vm.cloudSyncJob?.cancel()
        vm.cloudSyncJob = vm.viewModelScope.launch {
            if (vm.refreshConnectivity()) {
                vm.cloudSyncStatus.value = CloudSyncStatus.Syncing
                try {
                    reconcileLocalAndCloud(uid)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    vm.cloudSyncStatus.value = toFriendlySyncError(e, isInitial = true)
                }
            } else {
                vm.cloudSyncStatus.value = CloudSyncStatus.Disconnected
            }

            launch {
                FirebaseSyncRepository.observeNotes(vm.getApplication(), uid)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        vm.cloudSyncStatus.value = toFriendlySyncError(e, isInitial = false)
                    }
                    .collect { remoteSnapshot ->
                        withContext(Dispatchers.IO) {
                            remoteSnapshot.upserted.forEach { remoteNote ->
                                val existing = vm.repository.getNoteBySyncId(remoteNote.syncId)
                                val savedId = if (existing == null) {
                                    vm.repository.insertOrUpdate(remoteNote.copy(id = 0L))
                                } else if (!NoteImageStorageManager.canSyncNoteToCloud(existing)) {
                                    existing.id
                                } else if (remoteNote.updatedAt > existing.updatedAt) {
                                    val keepLocalAudio = existing.audioFilePath.isNotBlank() &&
                                        (remoteNote.audioFilePath.isBlank() || !AudioCloudPolicy.canStoreNoteAudioInCloud(existing))
                                    val merged = if (keepLocalAudio) {
                                        remoteNote.copy(
                                            id = existing.id,
                                            audioFilePath = existing.audioFilePath,
                                            audioByteSize = existing.audioByteSize,
                                            audioDurationSec = maxOf(existing.audioDurationSec, remoteNote.audioDurationSec)
                                        )
                                    } else {
                                        remoteNote.copy(id = existing.id)
                                    }
                                    vm.repository.insertOrUpdate(merged)
                                    existing.id
                                } else {
                                    existing.id
                                }
                                if (savedId > 0L && (existing == null || NoteImageStorageManager.canSyncNoteToCloud(existing))) {
                                    if (!remoteNote.isDeleted && remoteNote.reminderAt > System.currentTimeMillis()) {
                                        NoteReminderScheduler.scheduleReminder(vm.getApplication(), savedId, remoteNote.reminderAt, remoteNote.syncId)
                                    } else if (remoteNote.isDeleted || remoteNote.reminderAt <= 0L) {
                                        NoteReminderScheduler.cancelReminder(vm.getApplication(), savedId)
                                    }
                                }
                            }

                            if (!remoteSnapshot.hasPendingWrites) {
                                remoteSnapshot.removedSyncIds.forEach { sid ->
                                    if (vm.editingNote.value?.syncId != sid) {
                                        val toRemove = vm.repository.getNoteBySyncId(sid)
                                        if (toRemove == null || NoteImageStorageManager.canSyncNoteToCloud(toRemove)) {
                                            if (toRemove != null) {
                                                NoteReminderScheduler.cancelReminder(vm.getApplication(), toRemove.id)
                                            }
                                            vm.repository.deleteBySyncId(sid)
                                        }
                                    }
                                }
                            }
                        }
                        val count = withContext(Dispatchers.IO) {
                            vm.repository.getAllNotesOnce().size
                        }
                        vm.cloudSyncStatus.value = CloudSyncStatus.Synced(
                            lastSyncAt = System.currentTimeMillis(),
                            syncedCount = count
                        )
                    }
            }

            launch {
                FirebaseSyncRepository.observeSettings(vm.getApplication(), uid)
                    .catch { /* logged inside repository */ }
                    .collect { payload ->
                        if (payload != null) {
                            val localUpdatedAt = vm.prefs.getLong("local_settings_updated_at", 0L)
                            if (payload.updatedAt > vm.lastAppliedRemoteSettingsAt && payload.updatedAt > localUpdatedAt) {
                                vm.lastAppliedRemoteSettingsAt = payload.updatedAt
                                vm.settingsDelegate.applyRestoredSettings(
                                    payload.snapshot,
                                    fromRemote = true,
                                    remoteUpdatedAt = payload.updatedAt
                                )
                            }
                        }
                    }
            }

            launch {
                FirebaseSyncRepository.observeVaultItems(vm.getApplication(), uid)
                    .catch { /* logged inside repository */ }
                    .collect { remotePayloads ->
                        val deletedVaultIds = vm.vaultDelegate.getDeletedVaultIds()
                        withContext(Dispatchers.IO) {
                            remotePayloads.forEach { payload ->
                                if (payload.item.id !in deletedVaultIds) {
                                    val materialized = LocalDeviceStorageManager.restoreVaultRawFileFromBase64WriteOnce(
                                        context = vm.getApplication(),
                                        item = payload.item,
                                        base64Data = payload.rawFileBase64,
                                        noteMetaJson = payload.noteMetaJson
                                    )
                                    vm.vaultDao.insertImmutableItem(materialized)
                                }
                            }
                        }
                    }
            }
        }
    }

    suspend fun reconcileLocalAndCloud(uid: String) = withContext(Dispatchers.IO) {
        val app = vm.getApplication<Application>()
        backfillMissingSyncIds()

        val localNotes = vm.repository.getAllNotesOnce()
        val remoteNotes = FirebaseSyncRepository.fetchNotesOnce(app, uid)
        val localBySync = localNotes.associateBy { it.syncId }
        val remoteBySync = remoteNotes.associateBy { it.syncId }

        for (local in localNotes) {
            if (!NoteImageStorageManager.canSyncNoteToCloud(local)) continue
            val remote = remoteBySync[local.syncId]
            if (remote == null || local.updatedAt > remote.updatedAt) {
                FirebaseSyncRepository.upsertNote(app, uid, local)
            }
        }
        for (remote in remoteNotes) {
            val local = localBySync[remote.syncId]
            if (local == null) {
                vm.repository.insertOrUpdate(remote.copy(id = 0L))
            } else if (!NoteImageStorageManager.canSyncNoteToCloud(local)) {
                continue
            } else if (remote.updatedAt > local.updatedAt) {
                val keepLocalAudio = local.audioFilePath.isNotBlank() &&
                    (remote.audioFilePath.isBlank() || !AudioCloudPolicy.canStoreNoteAudioInCloud(local))
                val merged = if (keepLocalAudio) {
                    remote.copy(
                        id = local.id,
                        audioFilePath = local.audioFilePath,
                        audioByteSize = local.audioByteSize,
                        audioDurationSec = maxOf(local.audioDurationSec, remote.audioDurationSec)
                    )
                } else {
                    remote.copy(id = local.id)
                }
                vm.repository.insertOrUpdate(merged)
            }
        }

        val remoteSettings = FirebaseSyncRepository.fetchSettingsOnce(app, uid)
        val localSettingsAt = vm.prefs.getLong("local_settings_updated_at", 0L)
        if (remoteSettings == null || localSettingsAt > remoteSettings.updatedAt) {
            FirebaseSyncRepository.upsertSettings(
                context = app,
                userId = uid,
                settings = vm.settingsDelegate.currentSettingsSnapshot(),
                updatedAt = localSettingsAt.takeIf { it > 0L } ?: System.currentTimeMillis()
            )
        } else if (remoteSettings.updatedAt > localSettingsAt) {
            vm.lastAppliedRemoteSettingsAt = remoteSettings.updatedAt
            withContext(Dispatchers.Main) {
                vm.settingsDelegate.applyRestoredSettings(
                    remoteSettings.snapshot,
                    fromRemote = true,
                    remoteUpdatedAt = remoteSettings.updatedAt
                )
            }
        }

        val deletedVaultIds = vm.vaultDelegate.getDeletedVaultIds()
        val localVault = vm.vaultDao.getAllVaultItemsOnce()
        val remoteVault = FirebaseSyncRepository.fetchVaultItemsOnce(app, uid)
        val localVaultIds = localVault.map { it.id }.toHashSet()
        val remoteVaultIds = remoteVault.map { it.item.id }.toHashSet()

        localVault.forEach { item ->
            if (item.id !in remoteVaultIds && item.id !in deletedVaultIds && AudioCloudPolicy.canStoreVaultItemInCloud(item)) {
                FirebaseSyncRepository.upsertVaultItemIfAbsent(app, uid, item)
            }
        }
        remoteVault.forEach { payload ->
            if (payload.item.id !in localVaultIds && payload.item.id !in deletedVaultIds) {
                val materialized = LocalDeviceStorageManager.restoreVaultRawFileFromBase64WriteOnce(
                    context = app,
                    item = payload.item,
                    base64Data = payload.rawFileBase64,
                    noteMetaJson = payload.noteMetaJson
                )
                vm.vaultDao.insertImmutableItem(materialized)
            }
        }

        val finalCount = vm.repository.getAllNotesOnce().size
        vm.cloudSyncStatus.value = CloudSyncStatus.Synced(
            lastSyncAt = System.currentTimeMillis(),
            syncedCount = finalCount
        )
    }

    fun enterGuestMode(guestName: String = "") {
        val cleanName = guestName.trim()
        if (cleanName.isNotEmpty()) {
            vm.useGoogleAccountName.value = false
            vm.profileFirstName.value = cleanName
            vm.profileLastName.value = ""
            vm.applyPrefs {
                putBoolean("use_google_account_name", false)
                putString("profile_first_name", cleanName)
                putString("profile_last_name", "")
            }
        }
        vm.isGuestMode.value = true
        vm.applyPrefs { putBoolean("is_guest_mode", true) }
        vm.settingsDelegate.persistSettingsSnapshot(syncToCloud = false)
        vm.showAuthDialog.value = false
        vm.showSnackbar(
            if (vm.isArabic.value) {
                if (cleanName.isNotEmpty()) "مرحباً $cleanName — بياناتك محفوظة محلياً على هاتفك 👤"
                else "تم الدخول بوضع الضيف — بياناتك محفوظة محلياً على هاتفك 👤"
            } else {
                if (cleanName.isNotEmpty()) "Welcome $cleanName — notes saved locally on your device 👤"
                else "Guest Mode active — notes saved locally on your device 👤"
            }
        )
    }

    fun signInWithGoogleIdToken(idToken: String) {
        vm.viewModelScope.launch {
            vm.authErrorMessage.value = null
            vm.authInfoMessage.value = null
            vm.isAuthBusy.value = true
            val result = FirebaseSyncRepository.signInWithGoogleIdToken(vm.getApplication(), idToken)
            vm.isAuthBusy.value = false
            result.onSuccess { user ->
                switchAccountDataOwnerIfNeeded(user.uid)
                vm.isGuestMode.value = false
                vm.useGoogleAccountName.value = true
                vm.applyPrefs {
                    putBoolean("is_guest_mode", false)
                    putBoolean("use_google_account_name", true)
                }
                vm.settingsDelegate.syncProfileNameFromUser(user.displayName, forceIfGoogleNaming = true)
                vm.currentUser.value = user
                vm.showAuthDialog.value = false
                if (vm.driveBackupState.value.autoBackupEnabled) {
                    vm.refreshGoogleDriveBackupStatus()
                }
                vm.showSnackbar(
                    if (vm.isArabic.value) "تم إنشاء/ربط حساب Google وتفعيل المزامنة ☁️✨"
                    else "Google account connected — Cloud sync active ☁️✨"
                )
            }.onFailure { err ->
                val msg = if (vm.isArabic.value) {
                    "فشل الدخول عبر Google: ${err.localizedMessage ?: "خطأ غير متوقع"}"
                } else {
                    "Google Sign-In failed: ${err.localizedMessage ?: "Unexpected error"}"
                }
                vm.authErrorMessage.value = msg
                vm.showSnackbar(msg)
            }
        }
    }

    fun signInWithEmailPassword(email: String, password: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            vm.authErrorMessage.value = if (vm.isArabic.value) {
                "يرجى إدخال بريد إلكتروني صحيح"
            } else {
                "Please enter a valid email address"
            }
            return
        }
        if (password.length < 6) {
            vm.authErrorMessage.value = if (vm.isArabic.value) {
                "كلمة المرور يجب أن تكون 6 أحرف على الأقل"
            } else {
                "Password must be at least 6 characters"
            }
            return
        }

        vm.viewModelScope.launch {
            vm.authErrorMessage.value = null
            vm.authInfoMessage.value = null
            vm.isAuthBusy.value = true
            val result = FirebaseSyncRepository.signInWithEmailPassword(vm.getApplication(), trimmedEmail, password)
            vm.isAuthBusy.value = false
            result.onSuccess { user ->
                switchAccountDataOwnerIfNeeded(user.uid)
                vm.isGuestMode.value = false
                vm.applyPrefs { putBoolean("is_guest_mode", false) }
                vm.currentUser.value = user
                vm.showAuthDialog.value = false
                vm.showSnackbar(
                    if (vm.isArabic.value) "تم تسجيل الدخول ومزامنة السحابة بنجاح ✨"
                    else "Signed in & Cloud sync active ✨"
                )
            }.onFailure { err ->
                vm.authErrorMessage.value = mapFirebaseAuthError(err)
            }
        }
    }

    fun signUpWithEmailPassword(
        username: String,
        email: String,
        password: String,
        confirmPassword: String
    ) {
        val trimmedUsername = username.trim()
        if (trimmedUsername.isEmpty()) {
            vm.authErrorMessage.value = if (vm.isArabic.value) {
                "يرجى كتابة اسم المستخدم (حقل إجباري لإنشاء الحساب)"
            } else {
                "Username is required to create an account"
            }
            return
        }
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            vm.authErrorMessage.value = if (vm.isArabic.value) {
                "يرجى إدخال بريد إلكتروني صحيح"
            } else {
                "Please enter a valid email address"
            }
            return
        }
        if (password.length < 6) {
            vm.authErrorMessage.value = if (vm.isArabic.value) {
                "كلمة المرور يجب أن تتكون من 6 أحرف على الأقل"
            } else {
                "Password must be at least 6 characters"
            }
            return
        }
        if (password != confirmPassword) {
            vm.authErrorMessage.value = if (vm.isArabic.value) {
                "كلمتا المرور غير متطابقتين"
            } else {
                "Passwords do not match"
            }
            return
        }

        vm.viewModelScope.launch {
            vm.authErrorMessage.value = null
            vm.authInfoMessage.value = null
            vm.isAuthBusy.value = true
            val result = FirebaseSyncRepository.signUpWithEmailPassword(vm.getApplication(), trimmedEmail, password)
            val createdUser = result.getOrNull()
            if (result.isSuccess && createdUser != null) {
                switchAccountDataOwnerIfNeeded(createdUser.uid)
                vm.useGoogleAccountName.value = false
                vm.applyPrefs {
                    putBoolean("is_guest_mode", false)
                    putBoolean("use_google_account_name", false)
                }
                vm.settingsDelegate.syncProfileNameFromUser(trimmedUsername, forceIfGoogleNaming = true)

                val renamedUser = FirebaseSyncRepository.updateUserDisplayName(vm.getApplication(), trimmedUsername)
                    .getOrElse { createdUser }

                vm.isAuthBusy.value = false
                vm.isGuestMode.value = false
                vm.currentUser.value = renamedUser
                vm.showAuthDialog.value = false
                vm.showSnackbar(
                    if (vm.isArabic.value) "تم إنشاء الحساب وتفعيل المزامنة السحابية ✨"
                    else "Account created & Cloud sync enabled ✨"
                )
            } else {
                vm.isAuthBusy.value = false
                val err = result.exceptionOrNull() ?: Exception("Sign-up failed")
                vm.authErrorMessage.value = mapFirebaseAuthError(err)
            }
        }
    }

    fun sendPasswordResetEmail(email: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            vm.authErrorMessage.value = if (vm.isArabic.value) {
                "أدخل بريدك الإلكتروني لإرسال رابط استعادة كلمة المرور"
            } else {
                "Enter a valid email to receive a password reset link"
            }
            return
        }

        vm.viewModelScope.launch {
            vm.authErrorMessage.value = null
            vm.authInfoMessage.value = null
            vm.isAuthBusy.value = true
            val result = FirebaseSyncRepository.sendPasswordResetEmail(vm.getApplication(), trimmedEmail)
            vm.isAuthBusy.value = false
            result.onSuccess {
                vm.authInfoMessage.value = if (vm.isArabic.value) {
                    "تم إرسال رابط إعادة تعيين كلمة المرور إلى $trimmedEmail 📩"
                } else {
                    "Password reset link sent to $trimmedEmail 📩"
                }
            }.onFailure { err ->
                vm.authErrorMessage.value = mapFirebaseAuthError(err)
            }
        }
    }

    private fun mapFirebaseAuthError(error: Throwable): String {
        val msg = error.message.orEmpty()
        return when {
            msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                msg.contains("wrong password", ignoreCase = true) ||
                msg.contains("credential is incorrect", ignoreCase = true) ||
                msg.contains("no user record", ignoreCase = true) ->
                if (vm.isArabic.value) "البريد الإلكتروني أو كلمة المرور غير صحيحة" else "Incorrect email or password"
            msg.contains("email address is already in use", ignoreCase = true) ||
                msg.contains("EMAIL_EXISTS", ignoreCase = true) ->
                if (vm.isArabic.value) "هذا البريد الإلكتروني مسجل مسبقاً، يمكنك تسجيل الدخول مباشرة" else "Email is already registered"
            msg.contains("badly formatted", ignoreCase = true) ||
                msg.contains("INVALID_EMAIL", ignoreCase = true) ->
                if (vm.isArabic.value) "صيغة البريد الإلكتروني غير صالحة" else "Invalid email format"
            msg.contains("network", ignoreCase = true) ->
                if (vm.isArabic.value) "تحقق من اتصالك بالإنترنت وحاول مجدداً" else "Network error, please check your connection"
            msg.contains("WEAK_PASSWORD", ignoreCase = true) ->
                if (vm.isArabic.value) "كلمة المرور ضعيفة جداً، اختر كلمة مرور أقوى" else "Password is too weak"
            else ->
                if (vm.isArabic.value) "تعذر إتمام العملية: ${error.localizedMessage ?: "خطأ غير متوقع"}"
                else error.localizedMessage ?: "Authentication error"
        }
    }

    fun syncCloudNow() {
        val uid = vm.currentUser.value?.uid
        if (uid.isNullOrBlank()) {
            vm.showAuthDialog.value = true
            return
        }
        vm.viewModelScope.launch {
            vm.cloudSyncStatus.value = CloudSyncStatus.Syncing
            try {
                reconcileLocalAndCloud(uid)
                if (vm.cloudSyncJob == null || vm.cloudSyncJob?.isActive != true) {
                    startRealTimeCloudSync(uid)
                }
                vm.showSnackbar(
                    if (vm.isArabic.value) "تمت المزامنة السحابية الفورية بنجاح ☁️✨"
                    else "Cloud Firestore sync complete ☁️✨"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                vm.cloudSyncStatus.value = toFriendlySyncError(e, isInitial = false)
            }
        }
    }

    suspend fun switchAccountDataOwnerIfNeeded(newUid: String) {
        if (newUid.isBlank()) return
        vm.accountSwitchMutex.withLock {
            val lastOwnerUid = vm.prefs.getString(FluffyViewModel.PREF_ACTIVE_DATA_OWNER_UID, "").orEmpty()
            if (lastOwnerUid.isNotBlank() && lastOwnerUid != newUid) {
                runCatching { vm.cloudSyncJob?.cancelAndJoin() }
                vm.cloudSyncJob = null
                runCatching { vm.premiumSyncJob?.cancelAndJoin() }
                vm.premiumSyncJob = null
                runCatching { vm.adminDataSyncJob?.cancelAndJoin() }
                vm.adminDataSyncJob = null
                clearLocalAccountWorkspace(targetNewUid = newUid)
            } else if (lastOwnerUid != newUid) {
                vm.applyPrefs { putString(FluffyViewModel.PREF_ACTIVE_DATA_OWNER_UID, newUid) }
            }
        }
    }

    suspend fun clearLocalAccountWorkspace(targetNewUid: String? = null) = withContext(NonCancellable) {
        val app = vm.getApplication<Application>()
        withContext(Dispatchers.IO) {
            vm.noteSaveMutex.withLock {
                runCatching {
                    vm.repository.getAllNotesOnce().forEach { note ->
                        NoteReminderScheduler.cancelReminder(app, note.id)
                    }
                }
                vm.repository.deleteAllNotes()
                vm.noteFolderDao.deleteAllFolders()
                vm.vaultDao.deleteAllVaultItems()
                vm.noteVersionDao.deleteAllVersions()
                LocalDeviceStorageManager.clearAccountWorkspaceData(app)
                com.charfeddine.fluffy.scanner.data.repository.ScannerRepository.clearAllWorkspaceData(app)
                GoogleDriveBackupScheduler.cancelAll(app)
                GoogleDriveBackupRepository.clearAccountDrivePrefs(vm.prefs)
                ScannerDriveSyncManager.clearAllSyncState(app)
                HeavyNoteDriveSyncManager.clearAllSyncState(app)
                runCatching { FluffyWidgetCache.syncFromNotes(app, emptyList()) }
                vm.lastAppliedRemoteSettingsAt = 0L
                vm.commitPrefsIo {
                    remove("deleted_vault_item_ids")
                    remove("vault_sort_order_ids")
                    remove("local_settings_updated_at")
                    remove("last_remote_settings_at")
                    remove("selected_category")
                    remove("profile_first_name")
                    remove("profile_last_name")
                    remove("profile_avatar_choice")
                    remove("use_google_account_name")
                    remove("cached_admin_emails")
                    remove("is_premium")
                    remove(FluffyViewModel.PREF_HAS_SYNCED_ONCE)
                    putBoolean("is_guest_mode", false)
                    if (!targetNewUid.isNullOrBlank()) {
                        putString(FluffyViewModel.PREF_ACTIVE_DATA_OWNER_UID, targetNewUid)
                    } else {
                        remove(FluffyViewModel.PREF_ACTIVE_DATA_OWNER_UID)
                    }
                }
            }
        }
        vm.hasSyncedCache.value = false
        vm.editingNote.value = null
        vm.isCreatingNew.value = false
        vm.selectedFolderId.value = null
        vm.selectedCategory.value = "ALL"
        vm.searchQuery.value = ""
        vm.isVaultOpen.value = false
        vm.isVaultUnlockedForSession.value = false
        vm.vaultSessionId.value += 1L
        vm.pendingLockedNoteUnlock.value = null
        vm.pendingLockedNoteRemovesLock.value = false
        vm.vaultSortOrderIds.value = emptyList()
        vm.vaultMetaRevision.value += 1L
        vm.profileFirstName.value = ""
        vm.profileLastName.value = ""
        vm.profileAvatarChoice.value = ""
        vm.useGoogleAccountName.value = false
        vm.pendingDriveConsentIntent.value = null
        vm.pendingDriveAction = null
        vm.driveBackupState.value = GoogleDriveBackupRepository.loadStatusFromPrefs(vm.prefs)
        vm.cloudSyncStatus.value = CloudSyncStatus.Disconnected
    }

    suspend fun performSignOut() {
        vm.accountSwitchMutex.withLock {
            withContext(NonCancellable) {
                runCatching { vm.cloudSyncJob?.cancelAndJoin() }
                vm.cloudSyncJob = null
                runCatching { vm.premiumSyncJob?.cancelAndJoin() }
                vm.premiumSyncJob = null
                runCatching { vm.adminDataSyncJob?.cancelAndJoin() }
                vm.adminDataSyncJob = null
                clearLocalAccountWorkspace(targetNewUid = null)
                runCatching { FirebaseSyncRepository.signOut(vm.getApplication()) }
            }
        }
        vm.currentUser.value = null
        vm.ownPremiumRequest.value = null
        vm.adminPremiumRequests.value = emptyList()
        vm.ownDriveAccessRequest.value = null
        vm.adminDriveAccessRequests.value = emptyList()
        vm.secondaryAdmins.value = emptyList()
        vm.isPrimaryAdminUser.value = false
        vm.isAdminUser.value = false
        vm.isPremium.value = false
        vm.remainingFreeAiQuota.value = com.example.data.model.AiDailyQuotaTracker.getRemainingToday(
            vm.prefs,
            false
        )
        vm.isGuestMode.value = false
        vm.cloudSyncStatus.value = CloudSyncStatus.Disconnected
        vm.pendingDriveConsentIntent.value = null
        vm.pendingDriveAction = null
        vm.driveBackupState.value = GoogleDriveBackupRepository.loadStatusFromPrefs(vm.prefs)
        vm.showAuthDialog.value = false
        vm.isSettingsDrawerOpen.value = false
        vm.showSnackbar(
            if (vm.isArabic.value) "تم تسجيل الخروج من حساب Google"
            else "Signed out from Google account"
        )
    }
}
