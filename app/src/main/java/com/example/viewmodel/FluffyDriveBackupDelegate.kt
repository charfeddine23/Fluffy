package com.example.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.viewModelScope
import com.example.data.repository.DriveTokenResult
import com.example.data.repository.DriveUnauthorizedException
import com.example.data.repository.FirebaseSyncRepository
import com.example.data.repository.GoogleDriveBackupRepository
import com.example.data.repository.GoogleDriveBackupUiState
import com.example.data.storage.LocalDeviceStorageManager
import com.example.reminders.NoteReminderScheduler
import com.example.ui.theme.translateText
import com.example.workers.GoogleDriveBackupScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

internal class FluffyDriveBackupDelegate(
    private val vm: FluffyViewModel
) {

    fun updateDriveState(transform: (GoogleDriveBackupUiState) -> GoogleDriveBackupUiState) {
        val next = transform(vm.driveBackupState.value)
        vm.driveBackupState.value = next
        GoogleDriveBackupRepository.saveStatusToPrefs(vm.prefs, next)
    }

    fun scheduleDebouncedDriveBackupIfEnabled() {
        val state = vm.driveBackupState.value
        if (state.autoBackupEnabled && state.isAuthorized) {
            GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(vm.getApplication())
        }
    }

    fun setDriveAutoBackupEnabled(enabled: Boolean) {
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

        vm.viewModelScope.launch {
            if (vm.driveBackupState.value.isAuthorized) {
                GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
                GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(app, delaySeconds = 4L)
                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = "تم تفعيل النسخ الاحتياطي التلقائي إلى Google Drive ☁️✨",
                        fr = "Sauvegarde automatique Google Drive activée ☁️✨",
                        en = "Google Drive auto backup enabled ☁️✨",
                        tzm = "Asekles awurman n Google Drive yermed ☁️✨"
                    )
                )
                return@launch
            }

            when (val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(app)) {
                is DriveTokenResult.Authorized -> {
                    updateDriveState {
                        it.copy(
                            autoBackupEnabled = true,
                            isAuthorized = true,
                            needsConsent = false,
                            lastError = null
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

    fun refreshGoogleDriveBackupStatus() {
        vm.viewModelScope.launch {
            val app = vm.getApplication<Application>()
            when (val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(app)) {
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
                            lastError = null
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

    fun backUpToGoogleDriveNow() {
        if (vm.driveBackupState.value.isBusy || vm.driveBackupState.value.isRestoring) return
        vm.viewModelScope.launch {
            val app = vm.getApplication<Application>()
            updateDriveState { it.copy(isBusy = true, isRestoring = false, lastError = null) }
            when (val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(app)) {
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
                    performDriveBackupWithToken(tokenResult.accessToken)
                }
            }
        }
    }

    fun restoreFromGoogleDriveNow() {
        if (vm.driveBackupState.value.isBusy || vm.driveBackupState.value.isRestoring) return
        vm.viewModelScope.launch {
            val app = vm.getApplication<Application>()
            updateDriveState { it.copy(isBusy = true, isRestoring = true, lastError = null) }
            when (val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(app)) {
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
        val tokenResult = GoogleDriveBackupRepository.extractTokenFromIntent(app, data)
        val token = tokenResult.getOrNull()
        if (token.isNullOrBlank()) {
            val msg = tokenResult.exceptionOrNull()?.localizedMessage ?: "Authorization failed"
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
                lastError = null
            )
        }
        if (vm.driveBackupState.value.autoBackupEnabled) {
            GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
        }

        vm.viewModelScope.launch {
            when (action) {
                FluffyViewModel.DrivePendingAction.RESTORE_NOW -> performDriveRestoreWithToken(token)
                FluffyViewModel.DrivePendingAction.BACKUP_NOW,
                FluffyViewModel.DrivePendingAction.ENABLE_AUTO,
                null -> performDriveBackupWithToken(token)
            }
        }
    }

    private suspend fun performDriveBackupWithToken(accessToken: String) {
        val app = vm.getApplication<Application>()
        updateDriveState { it.copy(isBusy = true, isRestoring = false, lastError = null) }
        try {
            val json = buildCurrentFullBackupJson()
            val info = GoogleDriveBackupRepository.uploadBackupJson(
                accessToken = accessToken,
                jsonContent = json
            ).getOrThrow()

            val now = info.modifiedTimeMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            val sizeBytes = info.sizeBytes.takeIf { it > 0L }
                ?: json.toByteArray(Charsets.UTF_8).size.toLong()
            updateDriveState {
                it.copy(
                    isAuthorized = true,
                    needsConsent = false,
                    isBusy = false,
                    isRestoring = false,
                    lastBackupAt = now,
                    lastBackupSizeBytes = sizeBytes,
                    lastError = null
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
        } catch (unauth: DriveUnauthorizedException) {
            updateDriveState {
                it.copy(
                    isAuthorized = false,
                    needsConsent = true,
                    isBusy = false,
                    isRestoring = false,
                    lastError = unauth.message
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
                    lastError = msg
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

    private suspend fun performDriveRestoreWithToken(accessToken: String) {
        updateDriveState { it.copy(isBusy = true, isRestoring = true, lastError = null) }
        try {
            val latest = GoogleDriveBackupRepository.findLatestBackup(accessToken).getOrThrow()
            if (latest == null || latest.fileId.isBlank()) {
                updateDriveState {
                    it.copy(
                        isAuthorized = true,
                        needsConsent = false,
                        isBusy = false,
                        isRestoring = false,
                        lastError = null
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

            val json = GoogleDriveBackupRepository.downloadBackupJson(
                accessToken = accessToken,
                fileId = latest.fileId
            ).getOrThrow()

            applyRestoredBackupBundle(json)
            updateDriveState { cur ->
                cur.copy(
                    isAuthorized = true,
                    needsConsent = false,
                    isBusy = false,
                    isRestoring = false,
                    lastBackupAt = maxOf(cur.lastBackupAt, latest.modifiedTimeMs),
                    lastBackupSizeBytes = latest.sizeBytes.takeIf { it > 0L } ?: cur.lastBackupSizeBytes,
                    lastError = null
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
        } catch (unauth: DriveUnauthorizedException) {
            updateDriveState {
                it.copy(
                    isAuthorized = false,
                    needsConsent = true,
                    isBusy = false,
                    isRestoring = false,
                    lastError = unauth.message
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
                    lastError = msg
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
