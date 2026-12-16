package com.example.data.storage

import android.content.Context
import android.net.Uri
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
import com.example.data.model.VaultItemEntity

/**
 * Facade for Fluffy's literal device storage, Vault encryption/storage, and portable JSON backups.
 * Delegates snapshot/bundle codecs to [BackupBundleCodec] and Vault file operations to [VaultDiskStorageManager].
 */
object LocalDeviceStorageManager {

    fun encryptVaultItemForStorage(context: Context, item: VaultItemEntity): VaultItemEntity =
        VaultDiskStorageManager.encryptVaultItemForStorage(context, item)

    fun decryptVaultItemFromStorage(context: Context, item: VaultItemEntity): VaultItemEntity =
        VaultDiskStorageManager.decryptVaultItemFromStorage(context, item)

    fun saveSettingsSnapshot(context: Context, settings: FluffySettingsSnapshot) =
        BackupBundleCodec.saveSettingsSnapshot(context, settings)

    fun loadSettingsSnapshot(context: Context): FluffySettingsSnapshot? =
        BackupBundleCodec.loadSettingsSnapshot(context)

    fun loadAudioBookmarks(context: Context, trackId: String): List<AudioBookmark> =
        BackupBundleCodec.loadAudioBookmarks(context, trackId)

    fun saveAudioBookmarks(context: Context, trackId: String, bookmarks: List<AudioBookmark>) =
        BackupBundleCodec.saveAudioBookmarks(context, trackId, bookmarks)

    fun saveNotesLiteralSnapshot(context: Context, notes: List<NoteEntity>) =
        BackupBundleCodec.saveNotesLiteralSnapshot(context, notes)

    fun loadNotesLiteralSnapshot(context: Context): List<NoteEntity> =
        BackupBundleCodec.loadNotesLiteralSnapshot(context)

    suspend fun saveLiteralTextToVault(
        context: Context,
        title: String,
        literalContent: String
    ): VaultItemEntity = VaultDiskStorageManager.saveLiteralTextToVault(context, title, literalContent)

    suspend fun saveFileUriLiterallyToVault(
        context: Context,
        uri: Uri,
        customTitle: String = ""
    ): VaultItemEntity = VaultDiskStorageManager.saveFileUriLiterallyToVault(context, uri, customTitle)

    fun persistVaultEntityWriteOnce(context: Context, item: VaultItemEntity) =
        VaultDiskStorageManager.persistVaultEntityWriteOnce(context, item)

    fun persistVaultNoteMetaJson(context: Context, vaultId: String, noteJson: String?) =
        VaultDiskStorageManager.persistVaultNoteMetaJson(context, vaultId, noteJson)

    fun loadVaultNoteMetaJson(context: Context, vaultId: String): String? =
        VaultDiskStorageManager.loadVaultNoteMetaJson(context, vaultId)

    fun loadVaultNoteMetadata(context: Context, vaultId: String): NoteEntity? =
        VaultDiskStorageManager.loadVaultNoteMetadata(context, vaultId)

    fun loadAllVaultNoteMetadata(context: Context): Map<String, NoteEntity> =
        VaultDiskStorageManager.loadAllVaultNoteMetadata(context)

    suspend fun saveNoteAsVaultItem(
        context: Context,
        note: NoteEntity
    ): VaultItemEntity = VaultDiskStorageManager.saveNoteAsVaultItem(context, note)

    suspend fun updateVaultNoteAndAudioItem(
        context: Context,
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
        reminderAt: Long = existingMeta?.reminderAt ?: 0L
    ): VaultItemEntity = VaultDiskStorageManager.updateVaultNoteAndAudioItem(
        context = context,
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

    suspend fun buildNoteFromVaultItem(
        context: Context,
        item: VaultItemEntity,
        isArabic: Boolean,
        targetSortOrder: Long
    ): NoteEntity = VaultDiskStorageManager.buildNoteFromVaultItem(context, item, isArabic, targetSortOrder)

    fun loadAllLiteralVaultItemsFromDisk(context: Context): List<VaultItemEntity> =
        VaultDiskStorageManager.loadAllLiteralVaultItemsFromDisk(context)

    fun restoreVaultRawFileFromBase64WriteOnce(
        context: Context,
        item: VaultItemEntity,
        base64Data: String?,
        noteMetaJson: String? = null
    ): VaultItemEntity = VaultDiskStorageManager.restoreVaultRawFileFromBase64WriteOnce(
        context = context,
        item = item,
        base64Data = base64Data,
        noteMetaJson = noteMetaJson
    )

    fun verifyVaultItemIntegrity(context: Context, item: VaultItemEntity): Boolean =
        VaultDiskStorageManager.verifyVaultItemIntegrity(context, item)

    suspend fun exportVaultItemToUri(
        context: Context,
        item: VaultItemEntity,
        destUri: Uri
    ) = VaultDiskStorageManager.exportVaultItemToUri(context, item, destUri)

    suspend fun deleteVaultItemFromDisk(context: Context, item: VaultItemEntity) =
        VaultDiskStorageManager.deleteVaultItemFromDisk(context, item)

    suspend fun clearAccountWorkspaceData(context: Context): Unit =
        VaultDiskStorageManager.clearAccountWorkspaceData(context)

    suspend fun buildAndPersistFullBackupJson(
        context: Context,
        settings: FluffySettingsSnapshot,
        notes: List<NoteEntity>,
        vaultItems: List<VaultItemEntity>,
        folders: List<NoteFolderEntity> = emptyList()
    ): String = BackupBundleCodec.buildAndPersistFullBackupJson(context, settings, notes, vaultItems, folders)

    suspend fun exportJsonToUri(context: Context, jsonContent: String, destUri: Uri) =
        BackupBundleCodec.exportJsonToUri(context, jsonContent, destUri)

    suspend fun readUtf8FromUri(context: Context, srcUri: Uri): String =
        BackupBundleCodec.readUtf8FromUri(context, srcUri)

    fun parseFullBackupBundle(jsonString: String): FluffyBackupBundle =
        BackupBundleCodec.parseFullBackupBundle(jsonString)

    fun noteToJson(note: NoteEntity): org.json.JSONObject =
        BackupBundleCodec.noteToJson(note)

    fun jsonToNote(obj: org.json.JSONObject): NoteEntity =
        BackupBundleCodec.jsonToNote(obj)
}
