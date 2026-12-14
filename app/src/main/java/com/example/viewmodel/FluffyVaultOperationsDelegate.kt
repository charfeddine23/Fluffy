package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.VaultItemEntity
import com.example.data.repository.FirebaseSyncRepository
import com.example.data.storage.AudioCloudPolicy
import com.example.data.storage.AudioStorageManager
import com.example.data.storage.LocalDeviceStorageManager
import com.example.data.storage.NoteImageStorageManager
import com.example.reminders.NoteReminderScheduler
import com.example.ui.theme.translateText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

internal class FluffyVaultOperationsDelegate(
    private val vm: FluffyViewModel
) {

    fun getDeletedVaultIds(): Set<String> =
        vm.prefs.getStringSet("deleted_vault_item_ids", emptySet())?.toSet() ?: emptySet()

    private fun markVaultIdDeleted(itemId: String) {
        val updated = getDeletedVaultIds().toMutableSet().apply { add(itemId) }
        vm.applyPrefs { putStringSet("deleted_vault_item_ids", updated) }
    }

    fun loadVaultSortOrderIds(): List<String> {
        val raw = vm.prefs.getString("vault_sort_order_ids", "") ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i, "")
                    if (id.isNotBlank()) add(id)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveVaultSortOrderIds(ids: List<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        vm.applyPrefs { putString("vault_sort_order_ids", arr.toString()) }
    }

    fun saveLiteralTextToVault(title: String, literalContent: String) {
        if (title.isEmpty() && literalContent.isEmpty()) return
        vm.viewModelScope.launch {
            val item = withContext(Dispatchers.IO) {
                val saved = LocalDeviceStorageManager.saveLiteralTextToVault(
                    context = vm.getApplication(),
                    title = title,
                    literalContent = literalContent
                )
                vm.vaultDao.insertImmutableItem(saved)
                saved
            }
            vm.vaultMetaRevision.value += 1L
            vm.currentUser.value?.uid?.let { uid ->
                launch(Dispatchers.IO) {
                    FirebaseSyncRepository.upsertVaultItemIfAbsent(vm.getApplication(), uid, item)
                }
            }
            vm.scheduleDebouncedDriveBackupIfEnabled()
            vm.showSnackbar(
                if (vm.isArabic.value) "تم الحفظ حرفياً في الـ Vault وذاكرة الهاتف 🔒"
                else "Saved verbatim in Vault & phone storage 🔒"
            )
        }
    }

    fun createRichNoteInVault(
        title: String,
        content: String,
        pagesJson: String,
        category: String,
        colorPreset: String,
        backgroundId: String,
        customColorArgb: Long,
        isPinned: Boolean,
        checklist: List<ChecklistItem>,
        audioDurationSec: Int,
        audioFilePath: String,
        audioByteSize: Long
    ) {
        vm.viewModelScope.launch {
            try {
                val app = vm.getApplication<Application>()
                val (savedVaultItem, isOver900KbLocal) = withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    val rawNote = NoteEntity(
                        title = title,
                        content = content,
                        pagesJson = pagesJson,
                        category = category,
                        colorPreset = colorPreset,
                        backgroundId = backgroundId,
                        customColorArgb = customColorArgb,
                        isPinned = isPinned,
                        checklistJson = ChecklistItem.listToJson(checklist),
                        audioDurationSec = audioDurationSec,
                        audioFilePath = audioFilePath,
                        audioByteSize = audioByteSize,
                        createdAt = now,
                        updatedAt = now,
                        syncId = java.util.UUID.randomUUID().toString()
                    )
                    val over900Kb = NoteImageStorageManager.isNoteOverLocalLimit(rawNote)
                    val saved = LocalDeviceStorageManager.saveNoteAsVaultItem(app, rawNote)
                    vm.vaultDao.insertImmutableItem(saved)
                    if (audioFilePath.isNotBlank() && !audioFilePath.startsWith("content://")) {
                        val oldAudio = File(audioFilePath)
                        val audioDir = AudioStorageManager.audioDir(app)
                        if (oldAudio.exists() && oldAudio.parentFile?.absolutePath == audioDir.absolutePath) {
                            oldAudio.delete()
                        }
                    }
                    saved to over900Kb
                }
                vm.vaultMetaRevision.value += 1L

                val allowedInCloud = AudioCloudPolicy.canStoreVaultItemInCloud(savedVaultItem) && !isOver900KbLocal
                if (allowedInCloud) {
                    vm.currentUser.value?.uid?.let { uid ->
                        launch(Dispatchers.IO) {
                            FirebaseSyncRepository.upsertVaultItem(app, uid, savedVaultItem)
                        }
                    }
                }
                vm.scheduleDebouncedDriveBackupIfEnabled()
                val isAudio = audioDurationSec > 0 || audioFilePath.isNotBlank()
                vm.showSnackbar(
                    if (isOver900KbLocal) {
                        translateText(
                            vm.appLanguage.value,
                            ar = "حجم الملاحظة تخطى 900 ك.ب — تم حفظها محلياً في الهاتف فقط 🔒📱",
                            fr = "Taille > 900 Ko — enregistrée localement sur le téléphone uniquement 🔒📱",
                            en = "Note exceeds 900 KB — saved locally on your phone only 🔒📱",
                            tzm = "Tazmilt tɛedda 900 KB — tettwaḥfeḍ deg tilifun-ik kan 🔒📱"
                        )
                    } else {
                        translateText(
                            vm.appLanguage.value,
                            ar = if (isAudio) "تم حفظ التسجيل الصوتي في الـ Vault 🎙️🔒" else "تم حفظ المدونة في الـ Vault 📝🔒",
                            fr = if (isAudio) "Note vocale enregistrée dans le Vault 🎙️🔒" else "Note enregistrée dans le Vault 📝🔒",
                            en = if (isAudio) "Voice note saved in Vault 🎙️🔒" else "Note saved in Vault 📝🔒",
                            tzm = if (isAudio) "Tira n yimesli tekles deg Vault 🎙️🔒" else "Tira tekles deg Vault 📝🔒"
                        )
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر الحفظ في الـ Vault: ${e.localizedMessage}"
                    else "Unable to save in Vault: ${e.localizedMessage}"
                )
            }
        }
    }

    fun updateVaultNoteItem(
        existingItem: VaultItemEntity,
        existingMeta: NoteEntity?,
        title: String,
        content: String,
        pagesJson: String,
        category: String,
        colorPreset: String,
        backgroundId: String,
        customColorArgb: Long,
        isPinned: Boolean,
        checklist: List<ChecklistItem>,
        audioDurationSec: Int,
        audioFilePath: String,
        audioByteSize: Long,
        isFavorite: Boolean = existingMeta?.isFavorite ?: false,
        reminderAt: Long = existingMeta?.reminderAt ?: 0L,
        showFeedback: Boolean = true
    ) {
        vm.viewModelScope.launch {
            try {
                val app = vm.getApplication<Application>()
                val (updated, isOver900KbLocal) = withContext(Dispatchers.IO) {
                    val decodedPages = NotePagesCodec.decodePages(content, pagesJson)
                    val over900Kb = NoteImageStorageManager.isOverLocalThreshold(
                        NoteImageStorageManager.calculateTotalNoteBytes(title, decodedPages, checklist)
                    )
                    val saved = LocalDeviceStorageManager.updateVaultNoteAndAudioItem(
                        context = app,
                        existingItem = existingItem,
                        existingMeta = existingMeta,
                        title = title,
                        content = content,
                        pagesJson = pagesJson,
                        category = category,
                        colorPreset = colorPreset,
                        backgroundId = backgroundId,
                        customColorArgb = customColorArgb,
                        isPinned = isPinned,
                        checklist = checklist,
                        audioDurationSec = audioDurationSec,
                        audioFilePath = audioFilePath,
                        audioByteSize = audioByteSize,
                        isFavorite = isFavorite,
                        reminderAt = reminderAt
                    )
                    vm.vaultDao.upsertEditedVaultItem(saved)
                    if (reminderAt > System.currentTimeMillis()) {
                        NoteReminderScheduler.scheduleVaultReminder(app, saved.id, reminderAt)
                    } else {
                        NoteReminderScheduler.cancelVaultReminder(app, saved.id)
                    }
                    saved to over900Kb
                }
                vm.vaultMetaRevision.value += 1L

                if (AudioCloudPolicy.canStoreVaultItemInCloud(updated) && !isOver900KbLocal) {
                    vm.currentUser.value?.uid?.let { uid ->
                        launch(Dispatchers.IO) {
                            FirebaseSyncRepository.upsertVaultItem(app, uid, updated)
                        }
                    }
                }
                vm.scheduleDebouncedDriveBackupIfEnabled()
                if (showFeedback) {
                    val isAudio = audioDurationSec > 0 || audioFilePath.isNotBlank()
                    vm.showSnackbar(
                        if (isOver900KbLocal) {
                            translateText(
                                vm.appLanguage.value,
                                ar = "حجم الملاحظة تخطى 900 ك.ب — تم حفظها محلياً في الهاتف فقط 🔒📱",
                                fr = "Taille > 900 Ko — enregistrée localement sur le téléphone uniquement 🔒📱",
                                en = "Note exceeds 900 KB — saved locally on your phone only 🔒📱",
                                tzm = "Tazmilt tɛedda 900 KB — tettwaḥfeḍ deg tilifun-ik kan 🔒📱"
                            )
                        } else {
                            translateText(
                                vm.appLanguage.value,
                                ar = if (isAudio) "تم تحديث التسجيل الصوتي في الـ Vault ✓" else "تم تحديث المدونة في الـ Vault ✓",
                                fr = if (isAudio) "Note vocale mise à jour dans le Vault ✓" else "Note mise à jour dans le Vault ✓",
                                en = if (isAudio) "Voice note updated in Vault ✓" else "Note updated in Vault ✓",
                                tzm = if (isAudio) "Tira n yimesli ttwaseqdec deg Vault ✓" else "Tira ttwaseqdec deg Vault ✓"
                            )
                        }
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (showFeedback) {
                    vm.showSnackbar(
                        if (vm.isArabic.value) "تعذر التحديث: ${e.localizedMessage}"
                        else "Update failed: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun reorderVaultItems(reorderedVisibleItems: List<VaultItemEntity>) {
        if (reorderedVisibleItems.size <= 1) return
        val allCurrent = vm.vaultItems.value
        if (allCurrent.isEmpty()) return
        val metaMap = vm.vaultNoteMetaMap.value
        val visibleIds = reorderedVisibleItems.map { it.id }.toHashSet()
        val queue = ArrayDeque(reorderedVisibleItems)
        val mergedGlobal = mutableListOf<VaultItemEntity>()
        for (item in allCurrent) {
            if (item.id in visibleIds && queue.isNotEmpty()) {
                mergedGlobal.add(queue.removeFirst())
            } else {
                mergedGlobal.add(item)
            }
        }
        while (queue.isNotEmpty()) {
            mergedGlobal.add(queue.removeFirst())
        }
        val partitioned = mergedGlobal.filter { metaMap[it.id]?.isPinned == true } +
            mergedGlobal.filter { metaMap[it.id]?.isPinned != true }
        val newOrderIds = partitioned.map { it.id }
        vm.vaultSortOrderIds.value = newOrderIds
        vm.viewModelScope.launch(Dispatchers.IO) {
            saveVaultSortOrderIds(newOrderIds)
        }
    }

    private fun updateVaultItemQuickFields(
        item: VaultItemEntity,
        transform: (NoteEntity) -> NoteEntity,
        onComplete: ((NoteEntity) -> Unit)? = null
    ) {
        val currentMeta = vm.vaultNoteMetaMap.value[item.id]
        val isAudio = AudioCloudPolicy.isAudioFile(item.mimeType, item.fileName) ||
            ((currentMeta?.audioDurationSec ?: 0) > 0 && item.localFilePath.isNotBlank())
        val baseNote = currentMeta ?: NoteEntity(
            id = 0L,
            title = item.title,
            content = item.literalContent,
            category = when {
                isAudio -> if (vm.isArabic.value) "تسجيل صوتي" else "Audio"
                item.fileName.isNotEmpty() -> if (vm.isArabic.value) "ملف محمي" else "File"
                else -> if (vm.isArabic.value) "عام" else "General"
            },
            colorPreset = when {
                isAudio -> GlassTint.ROSE.id
                item.fileName.isNotEmpty() -> GlassTint.CYAN.id
                else -> GlassTint.AMETHYST.id
            },
            audioFilePath = if (isAudio) item.localFilePath else "",
            audioByteSize = if (isAudio) item.byteSize else 0L,
            createdAt = item.createdAt,
            updatedAt = System.currentTimeMillis(),
            syncId = item.id
        )
        val nextNote = transform(baseNote)
        updateVaultNoteItem(
            existingItem = item,
            existingMeta = currentMeta,
            title = nextNote.title,
            content = nextNote.content,
            pagesJson = nextNote.pagesJson,
            category = nextNote.category,
            colorPreset = nextNote.colorPreset,
            backgroundId = nextNote.backgroundId,
            customColorArgb = nextNote.customColorArgb,
            isPinned = nextNote.isPinned,
            checklist = ChecklistItem.jsonToList(nextNote.checklistJson),
            audioDurationSec = nextNote.audioDurationSec,
            audioFilePath = nextNote.audioFilePath,
            audioByteSize = nextNote.audioByteSize,
            isFavorite = nextNote.isFavorite,
            reminderAt = nextNote.reminderAt,
            showFeedback = false
        )
        onComplete?.invoke(nextNote)
    }

    fun toggleVaultItemPin(item: VaultItemEntity) {
        updateVaultItemQuickFields(item, transform = { it.copy(isPinned = !it.isPinned) })
    }

    fun toggleVaultItemFavorite(item: VaultItemEntity) {
        updateVaultItemQuickFields(item, transform = { it.copy(isFavorite = !it.isFavorite) })
    }

    fun changeVaultItemCategory(item: VaultItemEntity, category: String) {
        val clean = category.trim().ifBlank { return }
        updateVaultItemQuickFields(item, transform = { it.copy(category = clean) })
    }

    fun pinVaultItemsBatch(items: List<VaultItemEntity>, pinned: Boolean) {
        items.forEach { item ->
            updateVaultItemQuickFields(item, transform = { it.copy(isPinned = pinned) })
        }
    }

    fun favoriteVaultItemsBatch(items: List<VaultItemEntity>, favorite: Boolean) {
        items.forEach { item ->
            updateVaultItemQuickFields(item, transform = { it.copy(isFavorite = favorite) })
        }
    }

    fun changeVaultItemsCategoryBatch(items: List<VaultItemEntity>, category: String) {
        val clean = category.trim().ifBlank { return }
        items.forEach { item ->
            updateVaultItemQuickFields(item, transform = { it.copy(category = clean) })
        }
    }

    fun deleteVaultItemsBatch(items: List<VaultItemEntity>) {
        items.forEach { deleteVaultItem(it) }
    }

    fun moveVaultItemsToNotesBatch(items: List<VaultItemEntity>) {
        items.forEach { moveVaultItemToNotes(it) }
    }

    fun toggleVaultChecklistItem(item: VaultItemEntity, itemIndex: Int) {
        updateVaultItemQuickFields(
            item = item,
            transform = { note ->
                val list = ChecklistItem.jsonToList(note.checklistJson).toMutableList()
                if (itemIndex !in list.indices) return@updateVaultItemQuickFields note
                list[itemIndex] = list[itemIndex].copy(isDone = !list[itemIndex].isDone)
                note.copy(checklistJson = ChecklistItem.listToJson(list))
            }
        )
    }

    fun setVaultItemReminder(item: VaultItemEntity, reminderAtMillis: Long) {
        val cleanReminder = reminderAtMillis.coerceAtLeast(0L)
        updateVaultItemQuickFields(
            item = item,
            transform = { it.copy(reminderAt = cleanReminder) },
            onComplete = {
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
        )
    }

    fun saveFileToVault(uri: Uri) {
        vm.viewModelScope.launch {
            try {
                val item = withContext(Dispatchers.IO) {
                    val saved = LocalDeviceStorageManager.saveFileUriLiterallyToVault(
                        context = vm.getApplication(),
                        uri = uri
                    )
                    vm.vaultDao.insertImmutableItem(saved)
                    saved
                }
                val allowedInCloud = AudioCloudPolicy.canStoreVaultItemInCloud(item)
                if (allowedInCloud) {
                    vm.currentUser.value?.uid?.let { uid ->
                        launch(Dispatchers.IO) {
                            FirebaseSyncRepository.upsertVaultItemIfAbsent(vm.getApplication(), uid, item)
                        }
                    }
                    vm.scheduleDebouncedDriveBackupIfEnabled()
                    vm.showSnackbar(
                        if (vm.isArabic.value) "تم حفظ الملف حرفياً في ذاكرة الهاتف والـ Vault 🔒"
                        else "File saved verbatim in phone storage & Vault 🔒"
                    )
                } else {
                    vm.showSnackbar(
                        if (vm.isArabic.value) "التسجيل يتعدى 900 م.ب — محفوظ في الهاتف فقط ولن يُخزَّن سحابياً 🔒"
                        else "Audio > 900 MB — saved locally only, excluded from cloud 🔒"
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر حفظ الملف: ${e.localizedMessage}"
                    else "Unable to save file: ${e.localizedMessage}"
                )
            }
        }
    }

    fun exportVaultItemToUri(item: VaultItemEntity, destUri: Uri) {
        vm.viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    LocalDeviceStorageManager.exportVaultItemToUri(vm.getApplication(), item, destUri)
                }
                vm.showSnackbar(
                    if (vm.isArabic.value) "تم تصدير النسخة الحرفية إلى ذاكرة الهاتف 📁"
                    else "Literal copy exported to phone storage 📁"
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر التصدير: ${e.localizedMessage}"
                    else "Export failed: ${e.localizedMessage}"
                )
            }
        }
    }

    fun deleteVaultItem(item: VaultItemEntity) {
        vm.viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val app = vm.getApplication<Application>()
                    val existingMeta = LocalDeviceStorageManager.loadVaultNoteMetadata(app, item.id)
                    val candidateImages = existingMeta?.let { NoteImageStorageManager.extractImagePaths(it) }.orEmpty()
                    NoteReminderScheduler.cancelVaultReminder(app, item.id)
                    markVaultIdDeleted(item.id)
                    vm.vaultDao.deleteVaultItemById(item.id)
                    LocalDeviceStorageManager.deleteVaultItemFromDisk(app, item)
                    if (candidateImages.isNotEmpty()) {
                        val remainingVaultMeta = vm.vaultDao.getAllVaultItemsOnce().mapNotNull {
                            LocalDeviceStorageManager.loadVaultNoteMetadata(app, it.id)
                        }
                        NoteImageStorageManager.cleanupOrphanedImages(
                            context = app,
                            candidatePaths = candidateImages,
                            remainingNotes = vm.repository.getAllNotesOnce(),
                            remainingVaultMetaNotes = remainingVaultMeta
                        )
                    }
                }
                vm.currentUser.value?.uid?.let { uid ->
                    launch(Dispatchers.IO) {
                        FirebaseSyncRepository.deleteVaultItem(vm.getApplication(), uid, item.id)
                    }
                }
                vm.scheduleDebouncedDriveBackupIfEnabled()
                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = "تم حذف المستند من الـ Vault 🗑️",
                        fr = "Document supprimé du Vault 🗑️",
                        en = "Deleted from Vault 🗑️",
                        tzm = "Yettwakkes seg Vault 🗑️"
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر الحذف: ${e.localizedMessage}"
                    else "Unable to delete: ${e.localizedMessage}"
                )
            }
        }
    }

    fun moveNoteToVault(note: NoteEntity) {
        vm.viewModelScope.launch {
            try {
                val app = vm.getApplication<Application>()
                val hasAudio = note.audioDurationSec > 0 || note.audioFilePath.isNotBlank()
                val isNonEmpty = withContext(Dispatchers.Default) {
                    note.title.isNotEmpty() ||
                        NotePagesCodec.hasAnyContent(note.content, note.pagesJson) ||
                        ChecklistItem.jsonToList(note.checklistJson).any { it.text.isNotEmpty() } ||
                        hasAudio
                }
                if (!isNonEmpty) {
                    vm.showSnackbar(
                        translateText(
                            vm.appLanguage.value,
                            ar = "الملاحظة فارغة ولا تحتوي على محتوى للنقل",
                            fr = "La note est vide",
                            en = "Note is empty",
                            tzm = "Tira d tilemt"
                        )
                    )
                    return@launch
                }

                val savedVaultItem = withContext(Dispatchers.IO) {
                    val saved = LocalDeviceStorageManager.saveNoteAsVaultItem(app, note)
                    vm.vaultDao.insertImmutableItem(saved)
                    if (note.id != 0L) {
                        NoteReminderScheduler.cancelReminder(vm.getApplication(), note.id)
                        vm.repository.deleteNote(note)
                    }
                    if (note.audioFilePath.isNotBlank() && !note.audioFilePath.startsWith("content://")) {
                        val oldAudio = File(note.audioFilePath)
                        val audioDir = AudioStorageManager.audioDir(app)
                        if (oldAudio.exists() && oldAudio.parentFile?.absolutePath == audioDir.absolutePath) {
                            oldAudio.delete()
                        }
                    }
                    saved
                }

                val uid = vm.currentUser.value?.uid
                if (uid != null && AudioCloudPolicy.canStoreVaultItemInCloud(savedVaultItem)) {
                    launch(Dispatchers.IO) {
                        FirebaseSyncRepository.upsertVaultItemIfAbsent(app, uid, savedVaultItem)
                    }
                }
                if (note.syncId.isNotBlank()) {
                    vm.notesCrudDelegate.syncNoteDeleteIfSignedIn(note.syncId)
                }
                vm.scheduleDebouncedDriveBackupIfEnabled()
                val activeEditor = vm.editingNote.value
                if (activeEditor != null && ((note.id != 0L && activeEditor.id == note.id) || (note.syncId.isNotBlank() && activeEditor.syncId == note.syncId))) {
                    vm.closeEditor()
                }

                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = if (hasAudio) "تم نقل التسجيل الصوتي إلى الـ Vault 🔒" else "تم نقل المسودة إلى الـ Vault 🔒",
                        fr = if (hasAudio) "Enregistrement déplacé vers le Vault 🔒" else "Note déplacée vers le Vault 🔒",
                        en = if (hasAudio) "Recording moved to Vault 🔒" else "Note moved to Vault 🔒",
                        tzm = if (hasAudio) "Asekles yemmutti ɣer Vault 🔒" else "Tira temmutti ɣer Vault 🔒"
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر النقل إلى الـ Vault: ${e.localizedMessage}"
                    else "Unable to move to Vault: ${e.localizedMessage}"
                )
            }
        }
    }

    fun moveVaultItemToNotes(item: VaultItemEntity, editedNote: NoteEntity? = null) {
        vm.viewModelScope.launch {
            try {
                val app = vm.getApplication<Application>()
                val savedNote = withContext(Dispatchers.IO) {
                    val sourceItem = if (editedNote != null) {
                        val existingMeta = LocalDeviceStorageManager.loadVaultNoteMetadata(app, item.id)
                        LocalDeviceStorageManager.updateVaultNoteAndAudioItem(
                            context = app,
                            existingItem = item,
                            existingMeta = existingMeta,
                            title = editedNote.title,
                            content = editedNote.content,
                            pagesJson = editedNote.pagesJson,
                            category = editedNote.category,
                            colorPreset = editedNote.colorPreset,
                            backgroundId = editedNote.backgroundId,
                            customColorArgb = editedNote.customColorArgb,
                            isPinned = editedNote.isPinned,
                            checklist = ChecklistItem.jsonToList(editedNote.checklistJson),
                            audioDurationSec = editedNote.audioDurationSec,
                            audioFilePath = editedNote.audioFilePath,
                            audioByteSize = editedNote.audioByteSize,
                            isFavorite = editedNote.isFavorite,
                            reminderAt = editedNote.reminderAt
                        )
                    } else {
                        item
                    }
                    val minOrder = vm.repository.getMinSortOrder() - 1000L
                    val restoredNote = LocalDeviceStorageManager.buildNoteFromVaultItem(
                        context = app,
                        item = sourceItem,
                        isArabic = vm.isArabic.value,
                        targetSortOrder = minOrder
                    )
                    val insertedId = vm.repository.insertOrUpdate(restoredNote)
                    val persisted = if (insertedId > 0L) restoredNote.copy(id = insertedId) else restoredNote
                    NoteReminderScheduler.cancelVaultReminder(app, sourceItem.id)
                    if (persisted.reminderAt > System.currentTimeMillis()) {
                        NoteReminderScheduler.scheduleReminder(app, persisted.id, persisted.reminderAt, persisted.syncId)
                    }
                    markVaultIdDeleted(sourceItem.id)
                    vm.vaultDao.deleteVaultItemById(sourceItem.id)
                    LocalDeviceStorageManager.deleteVaultItemFromDisk(app, sourceItem)
                    persisted
                }
                vm.notesCrudDelegate.syncNoteUpsertIfSignedIn(savedNote)
                vm.currentUser.value?.uid?.let { uid ->
                    launch(Dispatchers.IO) {
                        FirebaseSyncRepository.deleteVaultItem(app, uid, item.id)
                    }
                }
                vm.scheduleDebouncedDriveBackupIfEnabled()

                val isAudio = AudioCloudPolicy.isAudioFile(item.mimeType, item.fileName) ||
                    savedNote.audioDurationSec > 0 || savedNote.audioFilePath.isNotBlank()
                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = if (isAudio) "تم نقل التسجيل الصوتي إلى التسجيلات ✨" else "تم نقل المسودة إلى الواجهة الرئيسية ✨",
                        fr = if (isAudio) "Enregistrement restauré depuis le Vault ✨" else "Note déplacée hors du Vault ✨",
                        en = if (isAudio) "Recording moved to Audio & Notes ✨" else "Note moved out of Vault ✨",
                        tzm = if (isAudio) "Asekles yuɣal-d seg Vault ✨" else "Tira tuɣal-d seg Vault ✨"
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                vm.showSnackbar(
                    if (vm.isArabic.value) "تعذر النقل من الـ Vault: ${e.localizedMessage}"
                    else "Unable to move from Vault: ${e.localizedMessage}"
                )
            }
        }
    }
}
