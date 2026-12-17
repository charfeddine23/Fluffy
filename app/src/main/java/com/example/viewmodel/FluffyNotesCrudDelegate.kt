package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.NoteTemplateOption
import com.example.data.repository.CloudSyncStatus
import com.example.data.repository.FirebaseSyncRepository
import com.example.data.repository.HeavyNoteDriveSyncManager
import com.example.data.storage.AudioCloudPolicy
import com.example.data.storage.AudioStorageManager
import com.example.data.storage.LocalDeviceStorageManager
import com.example.data.storage.NoteImageStorageManager
import com.example.reminders.NoteReminderScheduler
import com.example.ui.theme.translateText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

internal class FluffyNotesCrudDelegate(
    private val vm: FluffyViewModel
) {

    fun saveQuickScannedNote(title: String, content: String) {
        vm.viewModelScope.launch {
            val now = System.currentTimeMillis()
            val minOrder = withContext(Dispatchers.IO) { vm.repository.getMinSortOrder() }
            val note = NoteEntity(
                title = title.ifBlank { if (vm.isArabic.value) "ملاحظة ممسوحة ضوئياً" else "Scanned Note" },
                content = content,
                category = if (vm.isArabic.value) "شخصي" else "Personal",
                colorPreset = GlassTint.CYAN.id,
                createdAt = now,
                updatedAt = now,
                syncId = UUID.randomUUID().toString(),
                sortOrder = minOrder - 1000L
            )
            val id = vm.repository.insertOrUpdate(note)
            val saved = if (id > 0) note.copy(id = id) else note
            syncNoteUpsertIfSignedIn(saved)
            vm.showSnackbar(
                if (vm.isArabic.value) "تم حفظ النتيجة كملاحظة في Fluffy ✨" else "Saved as a Fluffy note ✨"
            )
        }
    }

    fun openNewNote(initialCategory: String = "أفكار", startWithChecklist: Boolean = false) {
        val emptyChecklist = if (startWithChecklist) {
            ChecklistItem.listToJson(listOf(ChecklistItem(text = "", isDone = false)))
        } else ""

        val defaultCat = if (vm.isArabic.value) {
            if (startWithChecklist) "مهام" else initialCategory
        } else {
            if (startWithChecklist) "Todo" else "Ideas"
        }

        val activeFolderId = vm.selectedFolderId.value?.takeIf { it > 0L }
        vm.editingNote.value = NoteEntity(
            title = "",
            content = "",
            category = defaultCat,
            colorPreset = GlassTint.FROST.id,
            checklistJson = emptyChecklist,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            syncId = UUID.randomUUID().toString(),
            folderId = activeFolderId
        )
        vm.isCreatingNew.value = true
    }

    fun openNewNoteWithInitialContent(
        initialTitle: String = "",
        initialContent: String = "",
        initialReminderAt: Long = 0L,
        initialFolderId: Long? = vm.selectedFolderId.value?.takeIf { it > 0L },
        initialCategory: String? = null
    ) {
        val defaultCat = initialCategory ?: if (vm.isArabic.value) "أفكار" else "Ideas"
        vm.isSettingsDrawerOpen.value = false
        vm.isThemesScreenOpen.value = false
        vm.isTrashScreenOpen.value = false
        vm.isArchiveScreenOpen.value = false
        vm.isScannerHubOpen.value = false
        vm.isVaultOpen.value = false
        val now = System.currentTimeMillis()
        vm.editingNote.value = NoteEntity(
            title = initialTitle,
            content = initialContent,
            category = defaultCat,
            colorPreset = GlassTint.FROST.id,
            createdAt = now,
            updatedAt = now,
            syncId = UUID.randomUUID().toString(),
            reminderAt = initialReminderAt,
            folderId = initialFolderId
        )
        vm.isCreatingNew.value = true
    }

    fun openNewNoteFromTemplate(template: NoteTemplateOption) {
        val lang = vm.appLanguage.value
        val checklist = template.localizedChecklist(lang)
        val activeFolderId = vm.selectedFolderId.value?.takeIf { it > 0L }
        vm.editingNote.value = NoteEntity(
            title = template.localizedTitle(lang),
            content = template.localizedBody(lang),
            category = template.category,
            colorPreset = template.tint.id,
            checklistJson = if (checklist.isNotEmpty()) ChecklistItem.listToJson(checklist) else "",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            syncId = UUID.randomUUID().toString(),
            folderId = activeFolderId
        )
        vm.isCreatingNew.value = true
    }

    fun openNoteById(noteId: Long) {
        if (noteId <= 0L) return
        vm.viewModelScope.launch {
            val found = withContext(Dispatchers.IO) { vm.repository.getNoteByIdOnce(noteId) }
            if (found != null && !found.isDeleted) {
                vm.isSettingsDrawerOpen.value = false
                vm.isThemesScreenOpen.value = false
                vm.isTrashScreenOpen.value = false
                vm.isArchiveScreenOpen.value = false
                vm.isScannerHubOpen.value = false
                vm.isVaultOpen.value = false
                vm.requestOpenNote(found)
            } else {
                vm.showSnackbar(
                    if (vm.isArabic.value) "المسودة غير متوفرة أو تم حذفها"
                    else "Draft is unavailable or was moved to Trash"
                )
            }
        }
    }

    fun setNoteReminder(note: NoteEntity, reminderAtMillis: Long) {
        vm.viewModelScope.launch {
            val cleanReminder = reminderAtMillis.coerceAtLeast(0L)
            val saved = withContext(Dispatchers.IO) {
                vm.noteSaveMutex.withLock {
                    val now = System.currentTimeMillis()
                    val ensuredSyncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    val targetSortOrder = if (note.id == 0L) vm.repository.getMinSortOrder() - 1000L else note.sortOrder
                    val updated = note.copy(
                        reminderAt = cleanReminder,
                        updatedAt = now,
                        sortOrder = targetSortOrder,
                        syncId = ensuredSyncId
                    )
                    val insertedId = vm.repository.insertOrUpdate(updated)
                    val persisted = if (updated.id == 0L && insertedId > 0L) updated.copy(id = insertedId) else updated
                    if (persisted.reminderAt > System.currentTimeMillis() && !persisted.isDeleted) {
                        NoteReminderScheduler.scheduleReminder(vm.getApplication(), persisted.id, persisted.reminderAt, persisted.syncId)
                    } else {
                        NoteReminderScheduler.cancelReminder(vm.getApplication(), persisted.id)
                    }
                    persisted
                }
            }
            if (vm.editingNote.value?.id == saved.id || vm.editingNote.value?.syncId == saved.syncId) {
                vm.editingNote.value = saved
            }
            syncNoteUpsertIfSignedIn(saved)
            vm.showSnackbar(
                if (cleanReminder > 0L) {
                    val formatted = NoteReminderScheduler.formatReminderBadgeText(cleanReminder, vm.isArabic.value)
                    translateText(
                        vm.appLanguage.value,
                        ar = "تم ضبط التذكير: $formatted 🔔",
                        fr = "Rappel défini : $formatted 🔔",
                        en = "Reminder set: $formatted 🔔",
                        tzm = "Asmekti yettusbadu: $formatted 🔔"
                    )
                } else {
                    translateText(
                        vm.appLanguage.value,
                        ar = "تم إلغاء التذكير",
                        fr = "Rappel supprimé",
                        en = "Reminder cleared",
                        tzm = "Asmekti yettwakkes"
                    )
                }
            )
        }
    }

    fun autoSaveNote(
        title: String,
        content: String,
        pagesJson: String = "",
        category: String,
        colorPreset: String,
        backgroundId: String = "none",
        customColorArgb: Long = 0L,
        isPinned: Boolean,
        isFavorite: Boolean,
        checklist: List<ChecklistItem>,
        audioDurationSec: Int,
        audioFilePath: String = "",
        audioByteSize: Long = 0L,
        reminderAt: Long = vm.editingNote.value?.reminderAt ?: 0L
    ) {
        if (vm.editingNote.value == null) return
        val activeChecklist = checklist.filter { it.text.isNotEmpty() }

        if (title.isEmpty() &&
            !NotePagesCodec.hasAnyContent(content, pagesJson) &&
            activeChecklist.isEmpty() &&
            audioDurationSec == 0 &&
            audioFilePath.isBlank() &&
            reminderAt <= 0L
        ) {
            return
        }

        vm.viewModelScope.launch {
            val saved = withContext(Dispatchers.IO + NonCancellable) {
                vm.noteSaveMutex.withLock {
                    val current = vm.editingNote.value ?: return@withContext null
                    val previousAudioPath = current.audioFilePath.trim()
                    val ensuredSyncId = current.syncId.ifBlank { UUID.randomUUID().toString() }
                    val targetSortOrder = if (current.id == 0L) {
                        vm.repository.getMinSortOrder() - 1000L
                    } else {
                        current.sortOrder
                    }
                    val resolvedAudioSize = AudioCloudPolicy.effectiveAudioByteSize(audioByteSize, audioFilePath)
                    val updatedNote = current.copy(
                        title = title,
                        content = content,
                        pagesJson = pagesJson,
                        category = category.ifBlank { if (vm.isArabic.value) "عام" else "General" },
                        colorPreset = colorPreset,
                        backgroundId = backgroundId,
                        customColorArgb = customColorArgb,
                        isPinned = isPinned,
                        isFavorite = isFavorite,
                        checklistJson = ChecklistItem.listToJson(activeChecklist),
                        audioDurationSec = audioDurationSec,
                        audioFilePath = audioFilePath,
                        audioByteSize = resolvedAudioSize,
                        reminderAt = reminderAt,
                        sortOrder = targetSortOrder,
                        updatedAt = System.currentTimeMillis(),
                        syncId = ensuredSyncId
                    )
                    val id = vm.repository.insertOrUpdate(updatedNote)
                    val persisted = if (current.id == 0L && id > 0) updatedNote.copy(id = id) else updatedNote
                    if (previousAudioPath.isNotEmpty() && previousAudioPath != audioFilePath.trim()) {
                        val app = vm.getApplication<Application>()
                        val remainingVaultMeta = vm.vaultDao.getAllVaultItemsOnce().mapNotNull {
                            LocalDeviceStorageManager.loadVaultNoteMetadata(app, it.id)
                        }
                        AudioStorageManager.cleanupOrphanedAudioFiles(
                            context = app,
                            candidatePaths = listOf(previousAudioPath),
                            remainingNotes = vm.repository.getAllNotesOnce(),
                            remainingVaultMetaNotes = remainingVaultMeta
                        )
                    }
                    if (persisted.reminderAt > System.currentTimeMillis() && !persisted.isDeleted) {
                        NoteReminderScheduler.scheduleReminder(vm.getApplication(), persisted.id, persisted.reminderAt, persisted.syncId)
                    } else if (persisted.reminderAt <= 0L && persisted.id > 0L) {
                        NoteReminderScheduler.cancelReminder(vm.getApplication(), persisted.id)
                    }
                    vm.foldersDelegate.captureVersionSnapshotIfMeaningful(persisted, isManual = false)
                    syncNoteUpsertIfSignedIn(persisted)
                    persisted
                }
            }
            if (saved != null && vm.editingNote.value != null) {
                vm.editingNote.value = saved
            }
        }
    }

    fun saveNote(
        title: String,
        content: String,
        pagesJson: String = "",
        category: String,
        colorPreset: String,
        backgroundId: String = "none",
        customColorArgb: Long = 0L,
        isPinned: Boolean,
        isFavorite: Boolean,
        checklist: List<ChecklistItem>,
        audioDurationSec: Int,
        audioFilePath: String = "",
        audioByteSize: Long = 0L,
        reminderAt: Long = vm.editingNote.value?.reminderAt ?: 0L
    ) {
        if (vm.editingNote.value == null) return
        val activeChecklist = checklist.filter { it.text.isNotEmpty() }

        if (title.isEmpty() &&
            !NotePagesCodec.hasAnyContent(content, pagesJson) &&
            activeChecklist.isEmpty() &&
            audioDurationSec == 0 &&
            audioFilePath.isBlank() &&
            reminderAt <= 0L
        ) {
            vm.closeEditor()
            return
        }

        vm.viewModelScope.launch {
            val saved = withContext(Dispatchers.IO + NonCancellable) {
                vm.noteSaveMutex.withLock {
                    val current = vm.editingNote.value ?: return@withContext null
                    val previousAudioPath = current.audioFilePath.trim()
                    val ensuredSyncId = current.syncId.ifBlank { UUID.randomUUID().toString() }
                    val targetSortOrder = if (current.id == 0L) {
                        vm.repository.getMinSortOrder() - 1000L
                    } else {
                        current.sortOrder
                    }
                    val resolvedAudioSize = AudioCloudPolicy.effectiveAudioByteSize(audioByteSize, audioFilePath)
                    val updatedNote = current.copy(
                        title = title,
                        content = content,
                        pagesJson = pagesJson,
                        category = category.ifBlank { if (vm.isArabic.value) "عام" else "General" },
                        colorPreset = colorPreset,
                        backgroundId = backgroundId,
                        customColorArgb = customColorArgb,
                        isPinned = isPinned,
                        isFavorite = isFavorite,
                        checklistJson = ChecklistItem.listToJson(activeChecklist),
                        audioDurationSec = audioDurationSec,
                        audioFilePath = audioFilePath,
                        audioByteSize = resolvedAudioSize,
                        reminderAt = reminderAt,
                        sortOrder = targetSortOrder,
                        updatedAt = System.currentTimeMillis(),
                        syncId = ensuredSyncId
                    )
                    val id = vm.repository.insertOrUpdate(updatedNote)
                    val persisted = if (current.id == 0L && id > 0) updatedNote.copy(id = id) else updatedNote
                    if (previousAudioPath.isNotEmpty() && previousAudioPath != audioFilePath.trim()) {
                        val app = vm.getApplication<Application>()
                        val remainingVaultMeta = vm.vaultDao.getAllVaultItemsOnce().mapNotNull {
                            LocalDeviceStorageManager.loadVaultNoteMetadata(app, it.id)
                        }
                        AudioStorageManager.cleanupOrphanedAudioFiles(
                            context = app,
                            candidatePaths = listOf(previousAudioPath),
                            remainingNotes = vm.repository.getAllNotesOnce(),
                            remainingVaultMetaNotes = remainingVaultMeta
                        )
                    }
                    if (persisted.reminderAt > System.currentTimeMillis() && !persisted.isDeleted) {
                        NoteReminderScheduler.scheduleReminder(vm.getApplication(), persisted.id, persisted.reminderAt, persisted.syncId)
                    } else if (persisted.reminderAt <= 0L && persisted.id > 0L) {
                        NoteReminderScheduler.cancelReminder(vm.getApplication(), persisted.id)
                    }
                    vm.foldersDelegate.captureVersionSnapshotIfMeaningful(persisted, isManual = false, forceSaveTrigger = true)
                    syncNoteUpsertIfSignedIn(persisted)
                    persisted
                }
            }
            if (saved != null) {
                if (NoteImageStorageManager.isNoteOverLocalLimit(saved)) {
                    vm.viewModelScope.launch(Dispatchers.IO) {
                        HeavyNoteDriveSyncManager.syncNoteOver900KbNowOrSchedule(
                            vm.getApplication(),
                            saved
                        )
                    }
                }
                vm.closeEditor()
                if (!AudioCloudPolicy.canStoreNoteAudioInCloud(saved)) {
                    vm.showSnackbar(
                        if (vm.isArabic.value) "حجم التسجيل يتعدى 900 م.ب — محفوظ محلياً فقط ولن يُخزَّن سحابياً"
                        else "Audio exceeds 900 MB — saved locally only, excluded from cloud"
                    )
                } else if (NoteImageStorageManager.isNoteOverLocalLimit(saved)) {
                    val driveActive = HeavyNoteDriveSyncManager.isDriveAutoSyncEnabled(vm.getApplication())
                    vm.showSnackbar(
                        if (driveActive) {
                            translateText(
                                vm.appLanguage.value,
                                ar = "حجم الملاحظة تخطى 900 ك.ب — محفوظة محلياً وتُخزَّن تلقائياً في Google Drive ☁️📱",
                                fr = "Taille > 900 Ko — enregistrée localement et stockée sur Google Drive ☁️📱",
                                en = "Note exceeds 900 KB — saved locally & auto-stored in Google Drive ☁️📱",
                                tzm = "Tazmilt tɛedda 900 KB — tettwaḥfeḍ deg tilifun d Google Drive ☁️📱"
                            )
                        } else {
                            translateText(
                                vm.appLanguage.value,
                                ar = "حجم الملاحظة تخطى 900 ك.ب — محفوظة محلياً وتُخزَّن تلقائياً في Google Drive عند تفعيله 📱☁️",
                                fr = "Taille > 900 Ko — locale; stockée auto sur Google Drive si activé 📱☁️",
                                en = "Note exceeds 900 KB — saved locally; auto-stored in Google Drive when enabled 📱☁️",
                                tzm = "Tazmilt tɛedda 900 KB — tettwaḥfeḍ deg tilifun d Google Drive mi ara yermed 📱☁️"
                            )
                        }
                    )
                } else {
                    vm.showSnackbar(if (vm.isArabic.value) "تم حفظ الملاحظة حرفياً بنجاح ✨" else "Note saved verbatim ✨")
                }
            }
        }
    }

    fun reorderNotes(reorderedVisibleNotes: List<NoteEntity>) {
        if (reorderedVisibleNotes.size <= 1) return
        vm.viewModelScope.launch(Dispatchers.IO) {
            val allNotes = vm.repository.getAllNotesOnce()
            if (allNotes.isEmpty()) return@launch

            val visibleIds = reorderedVisibleNotes.map { it.id }.toHashSet()
            val queue = ArrayDeque(reorderedVisibleNotes)
            val mergedGlobal = mutableListOf<NoteEntity>()

            for (note in allNotes) {
                if (note.id in visibleIds && queue.isNotEmpty()) {
                    mergedGlobal.add(queue.removeFirst())
                } else {
                    mergedGlobal.add(note)
                }
            }
            while (queue.isNotEmpty()) {
                mergedGlobal.add(queue.removeFirst())
            }

            val partitionedGlobal = mergedGlobal.filter { it.isPinned } +
                mergedGlobal.filter { !it.isPinned }

            val hasDuplicateSortOrders = allNotes.map { it.sortOrder }.distinct().size != allNotes.size
            val now = System.currentTimeMillis()
            val changedNotes = mutableListOf<NoteEntity>()
            partitionedGlobal.forEachIndexed { index, note ->
                val targetSortOrder = index * 1000L
                if (hasDuplicateSortOrders || note.sortOrder != targetSortOrder) {
                    changedNotes.add(
                        note.copy(
                            sortOrder = targetSortOrder,
                            updatedAt = now,
                            syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                        )
                    )
                }
            }

            if (changedNotes.isNotEmpty()) {
                vm.repository.updateSortOrders(changedNotes)
                changedNotes.forEach { changed ->
                    HeavyNoteDriveSyncManager.onNoteUpsertedOrModified(vm.getApplication(), changed)
                }
                val uid = vm.currentUser.value?.uid
                if (uid != null) {
                    changedNotes.forEach { changed ->
                        runCatching {
                            FirebaseSyncRepository.upsertNote(vm.getApplication(), uid, changed)
                        }
                    }
                }
            }
        }
    }

    fun deleteCurrentNote() {
        val current = vm.editingNote.value ?: return
        vm.viewModelScope.launch {
            if (current.id != 0L) {
                val trashed = withContext(Dispatchers.IO) {
                    NoteReminderScheduler.cancelReminder(vm.getApplication(), current.id)
                    val now = System.currentTimeMillis()
                    val updated = current.copy(
                        isDeleted = true,
                        deletedAt = now,
                        isArchived = false,
                        isPinned = false,
                        reminderAt = 0L,
                        updatedAt = now,
                        syncId = current.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    vm.repository.insertOrUpdate(updated)
                    updated
                }
                syncNoteUpsertIfSignedIn(trashed)
                vm.showSnackbar(
                    if (vm.isArabic.value) "تم النقل إلى سلة المهملات (يُحذف تلقائياً خلال 30 يوم)"
                    else "Moved to Trash (auto-deletes in 30 days)"
                )
            }
            vm.closeEditor()
        }
    }

    fun deleteNoteDirectly(note: NoteEntity) {
        vm.viewModelScope.launch {
            val trashed = withContext(Dispatchers.IO) {
                NoteReminderScheduler.cancelReminder(vm.getApplication(), note.id)
                val now = System.currentTimeMillis()
                val updated = note.copy(
                    isDeleted = true,
                    deletedAt = now,
                    isArchived = false,
                    isPinned = false,
                    reminderAt = 0L,
                    updatedAt = now,
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                vm.repository.insertOrUpdate(updated)
                updated
            }
            syncNoteUpsertIfSignedIn(trashed)
            vm.showSnackbar(
                if (vm.isArabic.value) "تم النقل إلى سلة المهملات (يُحذف تلقائياً خلال 30 يوم)"
                else "Moved to Trash (auto-deletes in 30 days)"
            )
        }
    }

    fun restoreFromTrash(note: NoteEntity) {
        vm.viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                val updated = note.copy(
                    isDeleted = false,
                    deletedAt = 0L,
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                vm.repository.insertOrUpdate(updated)
                updated
            }
            syncNoteUpsertIfSignedIn(restored)
            vm.showSnackbar(if (vm.isArabic.value) "تمت استعادة الملاحظة ✨" else "Note restored ✨")
        }
    }

    fun deletePermanentlyFromTrash(note: NoteEntity) {
        vm.viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val app = vm.getApplication<Application>()
                val candidateImages = NoteImageStorageManager.extractImagePaths(note)
                val candidateAudio = note.audioFilePath.trim().takeIf { it.isNotEmpty() }?.let(::listOf).orEmpty()
                NoteReminderScheduler.cancelReminder(app, note.id)
                vm.repository.deleteNote(note)
                if (note.syncId.isNotBlank()) {
                    vm.noteVersionDao.deleteVersionsForSyncId(note.syncId)
                }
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
            }
            syncNoteDeleteIfSignedIn(note.syncId)
            vm.showSnackbar(if (vm.isArabic.value) "تم الحذف النهائي" else "Permanently deleted")
        }
    }

    fun emptyTrash() {
        vm.viewModelScope.launch {
            val trashed = withContext(Dispatchers.IO) {
                val app = vm.getApplication<Application>()
                val items = vm.repository.getTrashedNotesOnce()
                val candidateImages = items.flatMap { NoteImageStorageManager.extractImagePaths(it) }.distinct()
                val candidateAudio = items.mapNotNull { it.audioFilePath.trim().takeIf { p -> p.isNotEmpty() } }.distinct()
                items.forEach {
                    NoteReminderScheduler.cancelReminder(app, it.id)
                    if (it.syncId.isNotBlank()) {
                        vm.noteVersionDao.deleteVersionsForSyncId(it.syncId)
                    }
                }
                vm.repository.emptyTrash()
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
                items
            }
            val trashedSyncIds = trashed.mapNotNull { it.syncId.takeIf { s -> s.isNotBlank() } }
            if (trashedSyncIds.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    HeavyNoteDriveSyncManager.deleteHeavyNotesFromDriveNowOrSchedule(
                        vm.getApplication(),
                        trashedSyncIds
                    )
                }
            }
            val uid = vm.currentUser.value?.uid
            if (uid != null) {
                withContext(Dispatchers.IO) {
                    trashed.forEach { item ->
                        if (item.syncId.isNotBlank()) {
                            runCatching {
                                FirebaseSyncRepository.deleteNote(vm.getApplication(), uid, item.syncId)
                            }
                        }
                    }
                }
            }
            vm.showSnackbar(if (vm.isArabic.value) "تم تفريغ سلة المهملات نهائياً" else "Trash emptied")
        }
    }

    fun toggleArchive(note: NoteEntity) {
        val nextArchived = !note.isArchived
        vm.viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                val next = note.copy(
                    isArchived = nextArchived,
                    isDeleted = false,
                    deletedAt = 0L,
                    isPinned = if (nextArchived) false else note.isPinned,
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                vm.repository.insertOrUpdate(next)
                next
            }
            syncNoteUpsertIfSignedIn(updated)
            if (vm.editingNote.value?.id == note.id) {
                vm.closeEditor()
            }
            vm.showSnackbar(
                if (nextArchived) {
                    if (vm.isArabic.value) "تمت أرشفة الملاحظة 📦" else "Note archived 📦"
                } else {
                    if (vm.isArabic.value) "تم إلغاء أرشفة الملاحظة ✨" else "Note unarchived ✨"
                }
            )
        }
    }

    fun togglePin(note: NoteEntity) {
        vm.viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                val next = note.copy(
                    isPinned = !note.isPinned,
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                vm.repository.insertOrUpdate(next)
                next
            }
            syncNoteUpsertIfSignedIn(updated)
        }
    }

    fun toggleFavorite(note: NoteEntity) {
        vm.viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                val next = note.copy(
                    isFavorite = !note.isFavorite,
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                vm.repository.insertOrUpdate(next)
                next
            }
            syncNoteUpsertIfSignedIn(updated)
        }
    }

    fun toggleChecklistItem(note: NoteEntity, itemIndex: Int) {
        vm.viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                val items = ChecklistItem.jsonToList(note.checklistJson).toMutableList()
                if (itemIndex !in items.indices) return@withContext null
                val item = items[itemIndex]
                items[itemIndex] = item.copy(isDone = !item.isDone)
                val next = note.copy(
                    checklistJson = ChecklistItem.listToJson(items),
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                vm.repository.insertOrUpdate(next)
                next
            }
            if (updated != null) {
                syncNoteUpsertIfSignedIn(updated)
            }
        }
    }

    fun changeNoteCategory(note: NoteEntity, category: String) {
        val cleanCategory = category.trim().ifBlank { return }
        if (note.category.equals(cleanCategory, ignoreCase = false)) return
        vm.viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                val next = note.copy(
                    category = cleanCategory,
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                vm.repository.insertOrUpdate(next)
                next
            }
            syncNoteUpsertIfSignedIn(updated)
        }
    }

    fun pinNotesBatch(notes: List<NoteEntity>, pinned: Boolean) {
        if (notes.isEmpty()) return
        vm.viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updatedList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    val next = note.copy(
                        isPinned = pinned,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    vm.repository.insertOrUpdate(next)
                    next
                }
            }
            updatedList.forEach { syncNoteUpsertIfSignedIn(it) }
            vm.showSnackbar(
                if (pinned) {
                    if (vm.isArabic.value) "تم تثبيت ${notes.size} عناصر 📌" else "Pinned ${notes.size} notes 📌"
                } else {
                    if (vm.isArabic.value) "تم إلغاء تثبيت ${notes.size} عناصر" else "Unpinned ${notes.size} notes"
                }
            )
        }
    }

    fun favoriteNotesBatch(notes: List<NoteEntity>, favorite: Boolean) {
        if (notes.isEmpty()) return
        vm.viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updatedList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    val next = note.copy(
                        isFavorite = favorite,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    vm.repository.insertOrUpdate(next)
                    next
                }
            }
            updatedList.forEach { syncNoteUpsertIfSignedIn(it) }
            vm.showSnackbar(
                if (favorite) {
                    if (vm.isArabic.value) "تمت إضافة ${notes.size} إلى المفضلة ⭐" else "Added ${notes.size} to favorites ⭐"
                } else {
                    if (vm.isArabic.value) "تمت إزالة ${notes.size} من المفضلة" else "Removed ${notes.size} from favorites"
                }
            )
        }
    }

    fun changeNotesCategoryBatch(notes: List<NoteEntity>, category: String) {
        val clean = category.trim().ifBlank { return }
        if (notes.isEmpty()) return
        vm.viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updatedList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    val next = note.copy(
                        category = clean,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    vm.repository.insertOrUpdate(next)
                    next
                }
            }
            updatedList.forEach { syncNoteUpsertIfSignedIn(it) }
            vm.showSnackbar(
                if (vm.isArabic.value) "تم نقل ${notes.size} إلى تصنيف $clean" else "Moved ${notes.size} to $clean"
            )
        }
    }

    fun archiveNotesBatch(notes: List<NoteEntity>, archived: Boolean) {
        if (notes.isEmpty()) return
        vm.viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updatedList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    val next = note.copy(
                        isArchived = archived,
                        isDeleted = false,
                        deletedAt = 0L,
                        isPinned = if (archived) false else note.isPinned,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    vm.repository.insertOrUpdate(next)
                    next
                }
            }
            updatedList.forEach { syncNoteUpsertIfSignedIn(it) }
            vm.showSnackbar(
                if (archived) {
                    if (vm.isArabic.value) "تمت أرشفة ${notes.size} عناصر 📦" else "Archived ${notes.size} notes 📦"
                } else {
                    if (vm.isArabic.value) "تمت استعادة ${notes.size} من الأرشيف ✨" else "Unarchived ${notes.size} notes ✨"
                }
            )
        }
    }

    fun deleteNotesBatch(notes: List<NoteEntity>) {
        if (notes.isEmpty()) return
        vm.viewModelScope.launch {
            val now = System.currentTimeMillis()
            val trashedList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    NoteReminderScheduler.cancelReminder(vm.getApplication(), note.id)
                    val next = note.copy(
                        isDeleted = true,
                        deletedAt = now,
                        isArchived = false,
                        isPinned = false,
                        reminderAt = 0L,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    vm.repository.insertOrUpdate(next)
                    next
                }
            }
            trashedList.forEach { syncNoteUpsertIfSignedIn(it) }
            vm.showSnackbar(
                if (vm.isArabic.value) "تم نقل ${notes.size} إلى سلة المهملات 🗑️" else "Moved ${notes.size} notes to Trash 🗑️"
            )
        }
    }

    fun restoreNotesBatch(notes: List<NoteEntity>) {
        if (notes.isEmpty()) return
        vm.viewModelScope.launch {
            val now = System.currentTimeMillis()
            val restoredList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    val next = note.copy(
                        isDeleted = false,
                        deletedAt = 0L,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    vm.repository.insertOrUpdate(next)
                    next
                }
            }
            restoredList.forEach { syncNoteUpsertIfSignedIn(it) }
            vm.showSnackbar(
                if (vm.isArabic.value) "تمت استعادة ${notes.size} عناصر ✨" else "Restored ${notes.size} notes ✨"
            )
        }
    }

    fun deleteNotesForeverBatch(notes: List<NoteEntity>) {
        if (notes.isEmpty()) return
        vm.viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val app = vm.getApplication<Application>()
                val candidateImages = notes.flatMap { NoteImageStorageManager.extractImagePaths(it) }.distinct()
                val candidateAudio = notes.mapNotNull { it.audioFilePath.trim().takeIf { p -> p.isNotEmpty() } }.distinct()
                notes.forEach { note ->
                    NoteReminderScheduler.cancelReminder(app, note.id)
                    if (note.syncId.isNotBlank()) {
                        vm.noteVersionDao.deleteVersionsForSyncId(note.syncId)
                    }
                    vm.repository.deleteNote(note)
                }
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
            }
            val syncIds = notes.mapNotNull { it.syncId.takeIf { s -> s.isNotBlank() } }
            if (syncIds.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    HeavyNoteDriveSyncManager.deleteHeavyNotesFromDriveNowOrSchedule(
                        vm.getApplication(),
                        syncIds
                    )
                }
            }
            val uid = vm.currentUser.value?.uid
            if (uid != null) {
                vm.viewModelScope.launch(Dispatchers.IO) {
                    syncIds.forEach { sid ->
                        runCatching {
                            FirebaseSyncRepository.deleteNote(vm.getApplication(), uid, sid)
                        }
                    }
                }
            }
            vm.showSnackbar(
                if (vm.isArabic.value) "تم الحذف النهائي لـ ${notes.size} عناصر" else "Permanently deleted ${notes.size} notes"
            )
        }
    }

    fun syncNoteUpsertIfSignedIn(note: NoteEntity) {
        HeavyNoteDriveSyncManager.onNoteUpsertedOrModified(vm.getApplication(), note)
        val uid = vm.currentUser.value?.uid ?: return
        vm.viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                FirebaseSyncRepository.upsertNote(vm.getApplication(), uid, note)
            }.onFailure { e ->
                vm.cloudSyncStatus.value = CloudSyncStatus.Error(
                    messageAr = "تعذر رفع الملاحظة: ${e.localizedMessage ?: "خطأ"}",
                    messageEn = "Upload error: ${e.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun syncNoteDeleteIfSignedIn(syncId: String) {
        if (syncId.isBlank()) return
        vm.viewModelScope.launch(Dispatchers.IO) {
            HeavyNoteDriveSyncManager.deleteHeavyNotesFromDriveNowOrSchedule(
                vm.getApplication(),
                listOf(syncId)
            )
            val uid = vm.currentUser.value?.uid ?: return@launch
            runCatching {
                FirebaseSyncRepository.deleteNote(vm.getApplication(), uid, syncId)
            }
        }
    }
}
