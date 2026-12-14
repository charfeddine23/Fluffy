package com.example.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.NoteVersionEntity
import com.example.ui.theme.translateText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

internal class FluffyFoldersAndVersionsDelegate(
    private val vm: FluffyViewModel
) {

    fun createFolder(name: String, parentFolderId: Long? = null, colorArgb: Long = 0L) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        vm.viewModelScope.launch {
            val existingCount = withContext(Dispatchers.IO) { vm.noteFolderDao.getAllFoldersOnce().size }
            if (!com.example.data.model.PremiumPolicy.canCreateFolder(vm.isPremium.value, existingCount, parentFolderId)) {
                vm.openPremiumUpgradeDialog()
                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = if (parentFolderId != null) {
                            "المجلدات الفرعية المتداخلة ميزة Premium 👑"
                        } else {
                            "الحد المجاني ${com.example.data.model.PremiumPolicy.FREE_MAX_FOLDERS} مجلدات — فعّل Premium لمجلدات غير محدودة 👑"
                        },
                        fr = "Dossiers imbriqués et illimités réservés à Premium 👑",
                        en = "Nested & unlimited folders require Premium 👑",
                        tzm = "Ikaramen ur nesɛi tilisa d Premium 👑"
                    )
                )
                return@launch
            }
            val createdId = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                vm.noteFolderDao.insertFolder(
                    NoteFolderEntity(
                        name = trimmed,
                        parentFolderId = parentFolderId,
                        colorArgb = colorArgb,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            if (createdId > 0L) {
                vm.scheduleDebouncedDriveBackupIfEnabled()
                vm.showSnackbar(
                    translateText(
                        vm.appLanguage.value,
                        ar = "تم إنشاء المجلد \"$trimmed\" 📁",
                        fr = "Dossier « $trimmed » créé 📁",
                        en = "Folder \"$trimmed\" created 📁",
                        tzm = "Akaram \"$trimmed\" yettwaxdem 📁"
                    )
                )
            }
        }
    }

    fun renameFolder(folder: NoteFolderEntity, newName: String, newColorArgb: Long = folder.colorArgb) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        vm.viewModelScope.launch {
            withContext(Dispatchers.IO) {
                vm.noteFolderDao.updateFolder(
                    folder.copy(
                        name = trimmed,
                        colorArgb = newColorArgb,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            vm.scheduleDebouncedDriveBackupIfEnabled()
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تم تحديث المجلد",
                    fr = "Dossier mis à jour",
                    en = "Folder updated",
                    tzm = "Akaram yettwaṣeggem"
                )
            )
        }
    }

    fun deleteFolder(folder: NoteFolderEntity) {
        vm.viewModelScope.launch {
            withContext(Dispatchers.IO) {
                vm.noteFolderDao.reparentChildren(folder.id, folder.parentFolderId)
                vm.repository.reassignFolderForNotes(folder.id, folder.parentFolderId)
                vm.noteFolderDao.deleteFolderById(folder.id)
            }
            vm.scheduleDebouncedDriveBackupIfEnabled()
            if (vm.selectedFolderId.value == folder.id) {
                vm.selectedFolderId.value = folder.parentFolderId
            }
            if (vm.editingNote.value?.folderId == folder.id) {
                vm.editingNote.value = vm.editingNote.value?.copy(folderId = folder.parentFolderId)
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تم حذف المجلد ونقل الملاحظات للأعلى",
                    fr = "Dossier supprimé et notes déplacées",
                    en = "Folder deleted; notes moved up",
                    tzm = "Akaram yettwakkes"
                )
            )
        }
    }

    fun moveNoteToFolder(note: NoteEntity, targetFolderId: Long?) {
        vm.viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                vm.noteSaveMutex.withLock {
                    val current = (if (note.id > 0L) vm.repository.getNoteByIdOnce(note.id) else null) ?: note
                    val ensuredSyncId = current.syncId.ifBlank { UUID.randomUUID().toString() }
                    val updated = current.copy(
                        folderId = targetFolderId,
                        updatedAt = System.currentTimeMillis(),
                        syncId = ensuredSyncId
                    )
                    val id = vm.repository.insertOrUpdate(updated)
                    val persisted = if (updated.id == 0L && id > 0L) updated.copy(id = id) else updated
                    vm.notesCrudDelegate.syncNoteUpsertIfSignedIn(persisted)
                    persisted
                }
            }
            if (vm.editingNote.value?.id == saved.id || vm.editingNote.value?.syncId == saved.syncId) {
                vm.editingNote.value = saved
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = if (targetFolderId == null) "تمت إزالة الملاحظة من المجلد" else "تم نقل الملاحظة إلى المجلد 📁",
                    fr = if (targetFolderId == null) "Note retirée du dossier" else "Note déplacée dans le dossier 📁",
                    en = if (targetFolderId == null) "Note removed from folder" else "Note moved to folder 📁",
                    tzm = if (targetFolderId == null) "Tazmilt tettwakkes seg ukaram" else "Tazmilt tettwawezzen ɣer ukaram 📁"
                )
            )
        }
    }

    fun moveNotesToFolderBatch(notes: List<NoteEntity>, targetFolderId: Long?) {
        if (notes.isEmpty()) return
        vm.viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val ids = notes.map { it.id }.filter { it > 0L }
                val now = System.currentTimeMillis()
                if (ids.isNotEmpty()) {
                    vm.repository.moveNotesToFolder(ids, targetFolderId, now)
                }
                notes.forEach { n ->
                    vm.notesCrudDelegate.syncNoteUpsertIfSignedIn(n.copy(folderId = targetFolderId, updatedAt = now))
                }
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تم نقل ${notes.size} ملاحظة إلى المجلد 📁",
                    fr = "${notes.size} notes déplacées 📁",
                    en = "Moved ${notes.size} notes to folder 📁",
                    tzm = "${notes.size} n tezmiltin ttwawezzenent 📁"
                )
            )
        }
    }

    fun toggleNoteLock(note: NoteEntity) {
        val nextLocked = !note.isLocked
        vm.viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                vm.noteSaveMutex.withLock {
                    val current = (if (note.id > 0L) vm.repository.getNoteByIdOnce(note.id) else null) ?: note
                    val ensuredSyncId = current.syncId.ifBlank { UUID.randomUUID().toString() }
                    val updated = current.copy(
                        isLocked = nextLocked,
                        updatedAt = System.currentTimeMillis(),
                        syncId = ensuredSyncId
                    )
                    val id = vm.repository.insertOrUpdate(updated)
                    val persisted = if (updated.id == 0L && id > 0L) updated.copy(id = id) else updated
                    vm.notesCrudDelegate.syncNoteUpsertIfSignedIn(persisted)
                    persisted
                }
            }
            if (vm.editingNote.value?.id == saved.id || vm.editingNote.value?.syncId == saved.syncId) {
                vm.editingNote.value = saved
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = if (nextLocked) "تم قفل الملاحظة بالبصمة 🔒" else "تم فتح قفل الملاحظة 🔓",
                    fr = if (nextLocked) "Note verrouillée par biométrie 🔒" else "Verrouillage retiré 🔓",
                    en = if (nextLocked) "Note locked with privacy lock 🔒" else "Note lock removed 🔓",
                    tzm = if (nextLocked) "Tazmilt tettwaqfel 🔒" else "Tazmilt teldi 🔓"
                )
            )
        }
    }

    fun observeNoteVersions(syncId: String): Flow<List<NoteVersionEntity>> {
        if (syncId.isBlank()) return flowOf(emptyList())
        return vm.noteVersionDao.getVersionsForSyncId(syncId)
    }

    suspend fun captureVersionSnapshotIfMeaningful(
        note: NoteEntity,
        isManual: Boolean,
        forceSaveTrigger: Boolean = false
    ) {
        if (note.syncId.isBlank()) return
        if (note.title.isEmpty() && !NotePagesCodec.hasAnyContent(note.content, note.pagesJson) && note.checklistJson.isBlank()) {
            return
        }
        val latest = vm.noteVersionDao.getLatestVersionOnce(note.syncId)
        val sameAsLatest = latest != null &&
            latest.title == note.title &&
            latest.content == note.content &&
            latest.pagesJson == note.pagesJson &&
            latest.checklistJson == note.checklistJson
        if (sameAsLatest && !isManual) return

        if (!isManual && !forceSaveTrigger && latest != null) {
            val elapsedMs = System.currentTimeMillis() - latest.createdAt
            val lengthDelta = kotlin.math.abs(latest.content.length - note.content.length)
            if (elapsedMs < 120_000L && lengthDelta < 150) {
                return
            }
        }

        vm.noteVersionDao.insertVersion(
            NoteVersionEntity(
                noteSyncId = note.syncId,
                noteId = note.id,
                title = note.title,
                content = note.content,
                pagesJson = note.pagesJson,
                checklistJson = note.checklistJson,
                category = note.category,
                isManualCheckpoint = isManual,
                createdAt = System.currentTimeMillis()
            )
        )
        vm.noteVersionDao.trimOldVersions(note.syncId, 20)
    }

    fun saveManualVersionCheckpoint(
        note: NoteEntity,
        currentTitle: String = note.title,
        currentContent: String = note.content,
        currentPagesJson: String = note.pagesJson,
        currentChecklist: List<ChecklistItem> = ChecklistItem.jsonToList(note.checklistJson),
        currentCategory: String = note.category
    ) {
        if (!com.example.data.model.PremiumPolicy.canSaveManualCheckpoint(vm.isPremium.value)) {
            vm.openPremiumUpgradeDialog()
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "حفظ نقاط الاستعادة اليدوية وسجل الـ 20 نسخة ميزة Premium 👑",
                    fr = "Les instantanés manuels sont réservés à Premium 👑",
                    en = "Manual checkpoints & 20-version history require Premium 👑",
                    tzm = "Tiqsiḍin s ufus d Premium 👑"
                )
            )
            return
        }
        vm.viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val snapshotSource = note.copy(
                    title = currentTitle,
                    content = currentContent,
                    pagesJson = currentPagesJson,
                    checklistJson = ChecklistItem.listToJson(currentChecklist.filter { it.text.isNotEmpty() }),
                    category = currentCategory,
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                captureVersionSnapshotIfMeaningful(snapshotSource, isManual = true)
            }
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تم حفظ نقطة استعادة جديدة 🕒",
                    fr = "Point de restauration enregistré 🕒",
                    en = "Checkpoint snapshot saved 🕒",
                    tzm = "Tazmilt n tuɣalin tettwaḥfeḍ 🕒"
                )
            )
        }
    }

    fun restoreNoteVersion(version: NoteVersionEntity) {
        val current = vm.editingNote.value ?: return
        vm.viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                vm.noteSaveMutex.withLock {
                    captureVersionSnapshotIfMeaningful(current, isManual = true)
                    val updated = current.copy(
                        title = version.title,
                        content = version.content,
                        pagesJson = version.pagesJson,
                        checklistJson = version.checklistJson,
                        category = version.category.ifBlank { current.category },
                        updatedAt = System.currentTimeMillis()
                    )
                    val id = vm.repository.insertOrUpdate(updated)
                    val persisted = if (updated.id == 0L && id > 0L) updated.copy(id = id) else updated
                    vm.notesCrudDelegate.syncNoteUpsertIfSignedIn(persisted)
                    persisted
                }
            }
            vm.editingNote.value = restored
            vm.editorExternalSyncNonce.value = vm.editorExternalSyncNonce.value + 1L
            vm.showSnackbar(
                translateText(
                    vm.appLanguage.value,
                    ar = "تمت استعادة النسخة المحددة ✨",
                    fr = "Version restaurée avec succès ✨",
                    en = "Version restored successfully ✨",
                    tzm = "Tameddurt tettwaɛawed s rrbeḥ ✨"
                )
            )
        }
    }

    fun applyAiTextToEditingNote(aiText: String, replaceExisting: Boolean = false) {
        val clean = aiText.trim()
        if (clean.isEmpty()) return
        val current = vm.editingNote.value
        if (current == null) {
            val firstLine = clean.lineSequence().firstOrNull()?.take(60).orEmpty()
            vm.openNewNoteWithInitialContent(initialTitle = firstLine, initialContent = clean)
            return
        }
        val currentPages = NotePagesCodec.decodeDraftPages(current.content, current.pagesJson).toMutableList()
        if (currentPages.isEmpty()) {
            currentPages.add(NotePagesCodec.DraftPage("", ""))
        }
        if (replaceExisting) {
            currentPages[0] = currentPages[0].copy(body = clean)
            val encodedEntries = listOf(NotePagesCodec.encodePageEntry(currentPages[0].title, currentPages[0].body))
            vm.editingNote.value = current.copy(
                content = encodedEntries.firstOrNull().orEmpty(),
                pagesJson = "",
                updatedAt = System.currentTimeMillis()
            )
        } else {
            val lastIdx = currentPages.lastIndex
            val oldBody = currentPages[lastIdx].body
            val nextBody = if (oldBody.isBlank()) clean else "$oldBody\n\n$clean"
            currentPages[lastIdx] = currentPages[lastIdx].copy(body = nextBody)
            val encodedEntries = currentPages.map { NotePagesCodec.encodePageEntry(it.title, it.body) }
            vm.editingNote.value = current.copy(
                content = encodedEntries.firstOrNull().orEmpty(),
                pagesJson = NotePagesCodec.encodeExtraPages(encodedEntries),
                updatedAt = System.currentTimeMillis()
            )
        }
        vm.editorExternalSyncNonce.value = vm.editorExternalSyncNonce.value + 1L
        vm.showSnackbar(
            if (vm.isArabic.value) "تمت إضافة رد المساعد إلى الملاحظة ✨"
            else "AI result applied to note ✨"
        )
    }

    fun applyAiChecklistToEditingNote(items: List<String>) {
        val cleanItems = items.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanItems.isEmpty()) return
        val current = vm.editingNote.value
        if (current == null) {
            val newJson = ChecklistItem.listToJson(cleanItems.map { ChecklistItem(text = it, isDone = false) })
            val now = System.currentTimeMillis()
            vm.editingNote.value = NoteEntity(
                title = if (vm.isArabic.value) "قائمة مهام AI" else "AI Action Checklist",
                content = "",
                category = if (vm.isArabic.value) "مهام" else "Todo",
                colorPreset = GlassTint.FROST.id,
                checklistJson = newJson,
                createdAt = now,
                updatedAt = now,
                syncId = UUID.randomUUID().toString(),
                folderId = vm.selectedFolderId.value?.takeIf { it > 0L }
            )
            vm.isCreatingNew.value = true
            return
        }
        val existing = ChecklistItem.jsonToList(current.checklistJson).toMutableList()
        cleanItems.forEach { line ->
            if (existing.none { it.text.equals(line, ignoreCase = true) }) {
                existing.add(ChecklistItem(text = line, isDone = false))
            }
        }
        vm.editingNote.value = current.copy(
            checklistJson = ChecklistItem.listToJson(existing),
            updatedAt = System.currentTimeMillis()
        )
        vm.editorExternalSyncNonce.value = vm.editorExternalSyncNonce.value + 1L
        vm.showSnackbar(
            if (vm.isArabic.value) "تمت إضافة ${cleanItems.size} مهام إلى الملاحظة ✓"
            else "Added ${cleanItems.size} checklist items ✓"
        )
    }
}
