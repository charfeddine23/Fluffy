package com.example.data.storage

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import com.example.BuildConfig
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.VaultItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

data class FluffySettingsSnapshot(
    val isDarkMode: Boolean,
    val isArabic: Boolean,
    val isGridView: Boolean,
    val isBiometricEnabled: Boolean,
    val selectedCategory: String,
    val cloudSyncEnabled: Boolean = true,
    val selectedThemeId: String = "ayu_dark",
    val appLanguageCode: String = if (isArabic) "ar" else "en",
    val nonScreenshotEnabled: Boolean = false,
    val coloredContainerBorders: Boolean = true,
    val notesViewMode: String = if (isGridView) "grid" else "list",
    val isPremium: Boolean = false,
    val fabMenuStyle: String = "vertical_stack",
    val selectedFontId: String = "sans_serif",
    val vaultViewMode: String = notesViewMode,
    val lastCustomFabMenuStyle: String = if (fabMenuStyle == "original") "vertical_stack" else fabMenuStyle,
    val isVaultLockEnabled: Boolean = false,
    val editorFontSizeSp: Float = 16f,
    val editorTextAlign: String = "start",
    val useGoogleAccountName: Boolean = false,
    val profileFirstName: String = "",
    val profileLastName: String = "",
    val profileAvatarChoice: String = "",
    val notesSortOrder: String = "custom",
    val floatingGlassDockEnabled: Boolean = false,
    val themeMode: String = if (isDarkMode) "dark" else "light",
    val appFontScale: Float = 1.0f,
    val lineHeightMultiplier: Float = 1.0f,
    val cardCornerStyle: String = "balanced",
    val backdropOrbMode: String = "static",
    val customWallpaperPath: String = "",
    val wallpaperDimAlpha: Float = 0.45f,
    val wallpaperBlurEnabled: Boolean = true,
    val cardPreviewDensity: String = "standard",
    val cardShowImagePreview: Boolean = true,
    val cardShowChecklistPreview: Boolean = true,
    val cardShowDateFooter: Boolean = true,
    val useDynamicColor: Boolean = false,
    val customAccentArgb: Long = 0L,
    val reduceMotionEnabled: Boolean = false
)

data class AudioBookmark(
    val id: String,
    val positionMs: Long,
    val label: String
)

data class FluffyBackupBundle(
    val schemaVersion: Int,
    val exportedAt: Long,
    val appVersion: String,
    val settings: FluffySettingsSnapshot?,
    val notes: List<NoteEntity>,
    val vaultItems: List<RestorableVaultItem>,
    val folders: List<NoteFolderEntity> = emptyList()
)

data class RestorableVaultItem(
    val entity: VaultItemEntity,
    val rawFileBase64: String?
)

/**
 * Literal, tamper-resistant local phone storage engine.
 * - Stores Notes, Settings, and Vault items verbatim on device internal storage.
 * - Uses write-once semantics for Vault records and raw files (never mutates or trims saved data).
 * - Builds and parses portable full JSON backups (Settings + Notes + Vault) for Firebase Cloud Sync and phone storage.
 */
object LocalDeviceStorageManager {

    private const val ROOT_DIR = "fluffy_persistent_store"
    private const val NOTES_DIR = "notes"
    private const val SETTINGS_DIR = "settings"
    private const val VAULT_ITEMS_DIR = "vault/items"
    private const val VAULT_RAW_DIR = "vault/raw"
    private const val VAULT_NOTE_META_DIR = "vault/note_meta"
    private const val BACKUPS_DIR = "backups"

    private const val NOTES_SNAPSHOT_FILE = "notes_literal_snapshot.json"
    private const val SETTINGS_SNAPSHOT_FILE = "settings_literal.json"
    private const val FULL_BACKUP_FILE = "fluffy_full_backup.json"

    // Up to 12 MB per attached Vault file embedded verbatim in cloud/JSON backup
    private const val MAX_INLINE_BACKUP_FILE_BYTES = 12L * 1024L * 1024L

    private val fileWriteLock = Any()

    private fun rootDir(context: Context): File =
        File(context.applicationContext.filesDir, ROOT_DIR).apply { if (!exists()) mkdirs() }

    private fun subDir(context: Context, relative: String): File =
        File(rootDir(context), relative).apply { if (!exists()) mkdirs() }

    private fun atomicWriteUtf8(target: File, content: String, syncFd: Boolean = true) {
        synchronized(fileWriteLock) {
            val parent = target.parentFile ?: return
            if (!parent.exists()) parent.mkdirs()
            val tmp = File(parent, "${target.name}.tmp")
            FileOutputStream(tmp).use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
                if (syncFd) {
                    try {
                        out.fd.sync()
                    } catch (_: Exception) {
                    }
                }
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }

    /**
     * Write-once file writer: if [target] already exists, NEVER overwrites or alters it.
     */
    private fun writeOnceUtf8(target: File, content: String) {
        if (target.exists()) return
        atomicWriteUtf8(target, content, syncFd = true)
    }

    fun encryptVaultItemForStorage(context: Context, item: VaultItemEntity): VaultItemEntity {
        return item.copy(
            title = NotesVaultCryptoHelper.encryptText(context, item.title),
            literalContent = NotesVaultCryptoHelper.encryptText(context, item.literalContent)
        )
    }

    fun decryptVaultItemFromStorage(context: Context, item: VaultItemEntity): VaultItemEntity {
        return item.copy(
            title = NotesVaultCryptoHelper.decryptText(context, item.title),
            literalContent = NotesVaultCryptoHelper.decryptText(context, item.literalContent)
        )
    }

    fun saveSettingsSnapshot(context: Context, settings: FluffySettingsSnapshot) {
        runCatching {
            val json = settingsToJson(settings).toString()
            val file = File(subDir(context, SETTINGS_DIR), SETTINGS_SNAPSHOT_FILE)
            atomicWriteUtf8(file, json, syncFd = true)
        }
    }

    fun loadSettingsSnapshot(context: Context): FluffySettingsSnapshot? {
        return runCatching {
            val file = File(subDir(context, SETTINGS_DIR), SETTINGS_SNAPSHOT_FILE)
            if (!file.exists()) return null
            jsonToSettings(JSONObject(file.readText(Charsets.UTF_8)))
        }.getOrNull()
    }

    fun loadAudioBookmarks(context: Context, trackId: String): List<AudioBookmark> {
        if (trackId.isBlank()) return emptyList()
        return runCatching {
            val prefs = context.applicationContext.getSharedPreferences("fluffy_audio_bookmarks", Context.MODE_PRIVATE)
            val raw = prefs.getString("bm_$trackId", "") ?: return emptyList()
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        AudioBookmark(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            positionMs = obj.optLong("positionMs", 0L).coerceAtLeast(0L),
                            label = obj.optString("label", "")
                        )
                    )
                }
            }.sortedBy { it.positionMs }
        }.getOrDefault(emptyList())
    }

    fun saveAudioBookmarks(context: Context, trackId: String, bookmarks: List<AudioBookmark>) {
        if (trackId.isBlank()) return
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences("fluffy_audio_bookmarks", Context.MODE_PRIVATE)
            val arr = JSONArray()
            bookmarks.sortedBy { it.positionMs }.forEach { bm ->
                arr.put(
                    JSONObject().apply {
                        put("id", bm.id)
                        put("positionMs", bm.positionMs)
                        put("label", bm.label)
                    }
                )
            }
            prefs.edit().putString("bm_$trackId", arr.toString()).apply()
        }
    }

    fun saveNotesLiteralSnapshot(context: Context, notes: List<NoteEntity>) {
        runCatching {
            val array = JSONArray()
            notes.forEach { array.put(noteToJson(it)) }
            val wrapper = JSONObject().apply {
                put("updatedAt", System.currentTimeMillis())
                put("count", notes.size)
                put("notes", array)
            }
            val file = File(subDir(context, NOTES_DIR), NOTES_SNAPSHOT_FILE)
            atomicWriteUtf8(file, wrapper.toString(), syncFd = false)
        }
    }

    fun loadNotesLiteralSnapshot(context: Context): List<NoteEntity> {
        return runCatching {
            val file = File(subDir(context, NOTES_DIR), NOTES_SNAPSHOT_FILE)
            if (!file.exists()) return emptyList()
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val arr = obj.optJSONArray("notes") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    add(jsonToNote(arr.getJSONObject(i)))
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveLiteralTextToVault(
        context: Context,
        title: String,
        literalContent: String
    ): VaultItemEntity = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val rawBytes = literalContent.toByteArray(Charsets.UTF_8)
        val sha256 = computeSha256(rawBytes)
        val rawFile = File(subDir(context, VAULT_RAW_DIR), "${id}_literal.txt")
        if (!rawFile.exists()) {
            NotesVaultCryptoHelper.writeEncryptedFile(context, rawFile, rawBytes)
        }

        val plainEntity = VaultItemEntity(
            id = id,
            title = title,
            literalContent = literalContent,
            fileName = "",
            mimeType = "text/plain; charset=utf-8",
            localFilePath = rawFile.absolutePath,
            byteSize = rawBytes.size.toLong(),
            sha256 = sha256,
            createdAt = System.currentTimeMillis(),
            isImmutable = true
        )

        val persistedEntity = encryptVaultItemForStorage(context, plainEntity)
        persistVaultEntityWriteOnce(context, persistedEntity)
        persistedEntity
    }

    suspend fun saveFileUriLiterallyToVault(
        context: Context,
        uri: Uri,
        customTitle: String = ""
    ): VaultItemEntity = withContext(Dispatchers.IO) {
        val resolver = context.applicationContext.contentResolver
        val originalName = queryDisplayName(context, uri) ?: "vault_file_${System.currentTimeMillis()}"
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        val id = UUID.randomUUID().toString()
        val safeName = originalName.replace(Regex("""[^\w.\-() ]"""), "_")
        val destFile = File(subDir(context, VAULT_RAW_DIR), "${id}_$safeName")

        val digest = MessageDigest.getInstance("SHA-256")
        var totalBytes = 0L

        if (!destFile.exists()) {
            resolver.openInputStream(uri)?.use { input ->
                totalBytes = NotesVaultCryptoHelper.encryptStreamToFile(
                    context = context,
                    input = input,
                    destFile = destFile,
                    sha256Out = digest
                )
            } ?: throw IllegalStateException("Cannot open selected file")
        } else {
            totalBytes = destFile.length()
        }

        val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
        val plainEntity = VaultItemEntity(
            id = id,
            title = customTitle.ifEmpty { originalName },
            literalContent = "",
            fileName = originalName,
            mimeType = mimeType,
            localFilePath = destFile.absolutePath,
            byteSize = totalBytes,
            sha256 = sha256,
            createdAt = System.currentTimeMillis(),
            isImmutable = true
        )

        val persistedEntity = encryptVaultItemForStorage(context, plainEntity)
        persistVaultEntityWriteOnce(context, persistedEntity)
        persistedEntity
    }

    fun persistVaultEntityWriteOnce(context: Context, item: VaultItemEntity) {
        val encryptedItem = encryptVaultItemForStorage(context, item)
        val metaFile = File(subDir(context, VAULT_ITEMS_DIR), "${encryptedItem.id}.json")
        val json = vaultItemToJson(context, encryptedItem, includeRawFile = false).toString(2)
        writeOnceUtf8(metaFile, NotesVaultCryptoHelper.encryptText(context, json))
    }

    fun persistVaultNoteMetaJson(context: Context, vaultId: String, noteJson: String?) {
        if (noteJson.isNullOrBlank()) return
        runCatching {
            val file = File(subDir(context, VAULT_NOTE_META_DIR), "$vaultId.json")
            writeOnceUtf8(file, NotesVaultCryptoHelper.encryptText(context, noteJson))
        }
    }

    fun loadVaultNoteMetaJson(context: Context, vaultId: String): String? {
        return runCatching {
            val file = File(subDir(context, VAULT_NOTE_META_DIR), "$vaultId.json")
            if (file.exists()) {
                NotesVaultCryptoHelper.decryptText(context, file.readText(Charsets.UTF_8))
            } else {
                null
            }
        }.getOrNull()
    }

    fun loadVaultNoteMetadata(context: Context, vaultId: String): NoteEntity? {
        val raw = loadVaultNoteMetaJson(context, vaultId) ?: return null
        return runCatching { jsonToNote(JSONObject(raw)) }.getOrNull()
    }

    fun loadAllVaultNoteMetadata(context: Context): Map<String, NoteEntity> {
        return runCatching {
            val dir = subDir(context, VAULT_NOTE_META_DIR)
            dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
                ?.mapNotNull { file ->
                    val id = file.name.removeSuffix(".json")
                    runCatching {
                        val raw = NotesVaultCryptoHelper.decryptText(context, file.readText(Charsets.UTF_8))
                        id to jsonToNote(JSONObject(raw))
                    }.getOrNull()
                }
                ?.toMap()
                ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    private fun buildReadableVaultLiteral(note: NoteEntity): String {
        val draftPages = NotePagesCodec.decodeDraftPages(note.content, note.pagesJson)
        val checklist = ChecklistItem.jsonToList(note.checklistJson)
        if (draftPages.size <= 1 && checklist.isEmpty()) {
            val p1 = draftPages.firstOrNull()
            return if (p1 != null && p1.title.isNotBlank()) {
                "${p1.title}\n${p1.body}".trimEnd()
            } else {
                note.content
            }
        }
        val sb = StringBuilder()
        val nonEmptyPages = draftPages.filterIndexed { index, page ->
            index == 0 || page.title.isNotBlank() || page.body.isNotEmpty()
        }
        val body = nonEmptyPages.joinToString("\n\n") { page ->
            if (page.title.isNotBlank()) "${page.title}\n${page.body}".trimEnd() else page.body.trimEnd()
        }.trimEnd()
        if (body.isNotEmpty()) {
            sb.append(body)
        }
        if (checklist.isNotEmpty()) {
            if (sb.isNotEmpty()) sb.append("\n\n")
            checklist.forEachIndexed { idx, item ->
                if (idx > 0) sb.append('\n')
                sb.append(if (item.isDone) "[✓] " else "[ ] ")
                sb.append(item.text)
            }
        }
        return sb.toString()
    }

    private fun guessAudioMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "ogg", "opus" -> "audio/ogg"
            "aac" -> "audio/aac"
            "flac" -> "audio/flac"
            "3gp" -> "audio/3gpp"
            "amr" -> "audio/amr"
            "weba" -> "audio/webm"
            else -> "audio/wav"
        }
    }

    suspend fun saveNoteAsVaultItem(
        context: Context,
        note: NoteEntity
    ): VaultItemEntity = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val literalText = buildReadableVaultLiteral(note)
        val resolver = context.applicationContext.contentResolver

        val hasAudio = note.audioFilePath.isNotBlank() || note.audioDurationSec > 0
        var resolvedFileName = ""
        var resolvedMimeType = "text/plain; charset=utf-8"
        var resolvedLocalPath = ""
        var resolvedByteSize: Long
        var resolvedSha256 = ""

        if (hasAudio && note.audioFilePath.isNotBlank()) {
            val sourcePath = note.audioFilePath
            if (sourcePath.startsWith("content://")) {
                val uri = Uri.parse(sourcePath)
                val origName = queryDisplayName(context, uri)
                    ?: (note.title.ifBlank { "voice_$now" }.replace(Regex("""[^\w.\-() ]"""), "_") + ".m4a")
                val safeName = origName.replace(Regex("""[^\w.\-() ]"""), "_")
                val queriedSize = AudioStorageManager.getFileByteSize(context, sourcePath)
                val canCopyLocally = queriedSize in 1L..(150L * 1024L * 1024L)
                if (canCopyLocally) {
                    val destFile = File(subDir(context, VAULT_RAW_DIR), "${id}_$safeName")
                    val digest = MessageDigest.getInstance("SHA-256")
                    var total = 0L
                    val copied = runCatching {
                        resolver.openInputStream(uri)?.use { input ->
                            total = NotesVaultCryptoHelper.encryptStreamToFile(
                                context = context,
                                input = input,
                                destFile = destFile,
                                sha256Out = digest
                            )
                        } ?: error("Cannot open audio URI")
                        true
                    }.getOrDefault(false)

                    if (copied && destFile.exists()) {
                        resolvedFileName = origName
                        resolvedMimeType = resolver.getType(uri) ?: guessAudioMimeType(origName)
                        resolvedLocalPath = destFile.absolutePath
                        resolvedByteSize = total.coerceAtLeast(1L)
                        resolvedSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                    } else {
                        resolvedFileName = origName
                        resolvedMimeType = resolver.getType(uri) ?: guessAudioMimeType(origName)
                        resolvedLocalPath = sourcePath
                        resolvedByteSize = AudioCloudPolicy.effectiveAudioByteSize(note.audioByteSize, sourcePath)
                        resolvedSha256 = ""
                    }
                } else {
                    resolvedFileName = origName
                    resolvedMimeType = resolver.getType(uri) ?: guessAudioMimeType(origName)
                    resolvedLocalPath = sourcePath
                    resolvedByteSize = AudioCloudPolicy.effectiveAudioByteSize(note.audioByteSize, sourcePath)
                    resolvedSha256 = ""
                }
            } else {
                val srcFile = File(sourcePath)
                val origName = srcFile.name.ifBlank { "voice_$now.wav" }
                val safeName = origName.replace(Regex("""[^\w.\-() ]"""), "_")
                resolvedFileName = origName
                resolvedMimeType = guessAudioMimeType(origName)
                if (srcFile.exists()) {
                    val destFile = File(subDir(context, VAULT_RAW_DIR), "${id}_$safeName")
                    val digest = MessageDigest.getInstance("SHA-256")
                    val total = FileInputStream(srcFile).use { input ->
                        NotesVaultCryptoHelper.encryptStreamToFile(
                            context = context,
                            input = input,
                            destFile = destFile,
                            sha256Out = digest
                        )
                    }
                    resolvedLocalPath = destFile.absolutePath
                    resolvedByteSize = total.coerceAtLeast(1L)
                    resolvedSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                } else {
                    resolvedLocalPath = sourcePath
                    resolvedByteSize = AudioCloudPolicy.effectiveAudioByteSize(note.audioByteSize, sourcePath)
                    resolvedSha256 = ""
                }
            }
        } else {
            val rawBytes = literalText.toByteArray(Charsets.UTF_8)
            resolvedSha256 = computeSha256(rawBytes)
            val rawFile = File(subDir(context, VAULT_RAW_DIR), "${id}_literal.txt")
            if (!rawFile.exists()) {
                NotesVaultCryptoHelper.writeEncryptedFile(context, rawFile, rawBytes)
            }
            resolvedLocalPath = rawFile.absolutePath
            resolvedByteSize = rawBytes.size.toLong()
        }

        val resolvedDuration = if (hasAudio && note.audioDurationSec <= 0 && resolvedLocalPath.isNotBlank()) {
            AudioStorageManager.computeDurationSec(context, resolvedLocalPath)
        } else {
            note.audioDurationSec
        }

        val normalizedNote = note.copy(
            audioDurationSec = resolvedDuration,
            audioByteSize = if (hasAudio) resolvedByteSize else note.audioByteSize
        )
        persistVaultNoteMetaJson(context, id, noteToJson(normalizedNote).toString(2))

        val plainEntity = VaultItemEntity(
            id = id,
            title = note.title.ifEmpty {
                if (hasAudio) "Voice Recording" else ""
            },
            literalContent = literalText,
            fileName = resolvedFileName,
            mimeType = resolvedMimeType,
            localFilePath = resolvedLocalPath,
            byteSize = resolvedByteSize,
            sha256 = resolvedSha256,
            createdAt = now,
            isImmutable = true
        )

        val persistedEntity = encryptVaultItemForStorage(context, plainEntity)
        persistVaultEntityWriteOnce(context, persistedEntity)
        persistedEntity
    }

    /**
     * Updates an existing Vault note, blog, or voice note directly inside the Vault:
     * - Updates title, multi-page content, checklist, styling metadata, and literal storage file.
     * - Updates or replaces/removes attached audio recording in vault/raw & recalculates byteSize + sha256.
     */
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
    ): VaultItemEntity = withContext(Dispatchers.IO) {
        val plainExisting = decryptVaultItemFromStorage(context, existingItem)
        val id = plainExisting.id
        val now = System.currentTimeMillis()
        val rawDir = subDir(context, VAULT_RAW_DIR)
        val checklistJson = ChecklistItem.listToJson(checklist)

        val baseMeta = existingMeta ?: NoteEntity(
            id = 0L,
            title = plainExisting.title,
            content = plainExisting.literalContent,
            category = category,
            colorPreset = colorPreset,
            backgroundId = backgroundId,
            customColorArgb = customColorArgb,
            isPinned = isPinned,
            isFavorite = isFavorite,
            reminderAt = reminderAt,
            createdAt = plainExisting.createdAt,
            updatedAt = now,
            syncId = id
        )

        val updatedNoteTemp = baseMeta.copy(
            title = title,
            content = content,
            pagesJson = pagesJson,
            category = category,
            colorPreset = colorPreset,
            backgroundId = backgroundId,
            customColorArgb = customColorArgb,
            isPinned = isPinned,
            isFavorite = isFavorite,
            reminderAt = reminderAt,
            checklistJson = checklistJson,
            audioDurationSec = audioDurationSec,
            audioFilePath = audioFilePath,
            audioByteSize = audioByteSize,
            updatedAt = now
        )
        val literalText = buildReadableVaultLiteral(updatedNoteTemp)

        val wasNonAudioBinaryFile = plainExisting.fileName.isNotEmpty() &&
            !AudioCloudPolicy.isAudioFile(plainExisting.mimeType, plainExisting.fileName) &&
            audioFilePath.isBlank()

        var resolvedFileName = plainExisting.fileName
        var resolvedMimeType = plainExisting.mimeType
        var resolvedLocalPath = plainExisting.localFilePath
        var resolvedByteSize = plainExisting.byteSize
        var resolvedSha256 = plainExisting.sha256
        var resolvedDuration = audioDurationSec

        if (wasNonAudioBinaryFile) {
            // Keep imported non-audio binary file untouched while persisting title/note annotations
        } else if (audioFilePath.isNotBlank()) {
            if (audioFilePath == plainExisting.localFilePath) {
                // Keep existing audio file inside VAULT_RAW_DIR
                val existingFile = File(audioFilePath)
                if (existingFile.exists()) {
                    resolvedByteSize = plainExisting.byteSize.takeIf { it > 0L } ?: existingFile.length()
                    resolvedSha256 = plainExisting.sha256.ifBlank {
                        NotesVaultCryptoHelper.computeDecryptedFileSha256(context, existingFile)
                            ?: computeFileSha256(existingFile)
                    }
                } else {
                    resolvedByteSize = AudioCloudPolicy.effectiveAudioByteSize(audioByteSize, audioFilePath)
                }
                if (resolvedDuration <= 0) {
                    resolvedDuration = AudioStorageManager.computeDurationSec(context, audioFilePath)
                }
                if (resolvedMimeType.isBlank() || resolvedMimeType.startsWith("text/")) {
                    resolvedMimeType = guessAudioMimeType(resolvedFileName.ifBlank { existingFile.name })
                }
            } else if (audioFilePath.startsWith("content://")) {
                val resolver = context.applicationContext.contentResolver
                val uri = Uri.parse(audioFilePath)
                val origName = queryDisplayName(context, uri)
                    ?: (title.ifBlank { "voice_$now" }.replace(Regex("""[^\w.\-() ]"""), "_") + ".m4a")
                val safeName = origName.replace(Regex("""[^\w.\-() ]"""), "_")
                val queriedSize = AudioStorageManager.getFileByteSize(context, audioFilePath)
                val canCopyLocally = queriedSize in 1L..(150L * 1024L * 1024L)
                if (canCopyLocally) {
                    val destFile = File(rawDir, "${id}_${now}_$safeName")
                    val digest = MessageDigest.getInstance("SHA-256")
                    var total = 0L
                    val copied = runCatching {
                        resolver.openInputStream(uri)?.use { input ->
                            total = NotesVaultCryptoHelper.encryptStreamToFile(
                                context = context,
                                input = input,
                                destFile = destFile,
                                sha256Out = digest
                            )
                        } ?: error("Cannot open audio URI")
                        true
                    }.getOrDefault(false)

                    if (copied && destFile.exists()) {
                        if (plainExisting.localFilePath.isNotBlank() && plainExisting.localFilePath != destFile.absolutePath) {
                            runCatching { File(plainExisting.localFilePath).takeIf { it.parentFile?.absolutePath == rawDir.absolutePath }?.delete() }
                        }
                        resolvedFileName = origName
                        resolvedMimeType = resolver.getType(uri) ?: guessAudioMimeType(origName)
                        resolvedLocalPath = destFile.absolutePath
                        resolvedByteSize = total.coerceAtLeast(1L)
                        resolvedSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                    }
                } else {
                    resolvedFileName = origName
                    resolvedMimeType = resolver.getType(uri) ?: guessAudioMimeType(origName)
                    resolvedLocalPath = audioFilePath
                    resolvedByteSize = AudioCloudPolicy.effectiveAudioByteSize(audioByteSize, audioFilePath)
                    resolvedSha256 = ""
                }
                if (resolvedDuration <= 0) {
                    resolvedDuration = AudioStorageManager.computeDurationSec(context, resolvedLocalPath)
                }
            } else {
                val srcFile = File(audioFilePath)
                val origName = srcFile.name.ifBlank { "voice_$now.wav" }
                val safeName = origName.replace(Regex("""[^\w.\-() ]"""), "_")
                resolvedFileName = origName
                resolvedMimeType = guessAudioMimeType(origName)
                if (srcFile.exists()) {
                    val destFile = File(rawDir, "${id}_${now}_$safeName")
                    val digest = MessageDigest.getInstance("SHA-256")
                    val total = FileInputStream(srcFile).use { input ->
                        NotesVaultCryptoHelper.encryptStreamToFile(
                            context = context,
                            input = input,
                            destFile = destFile,
                            sha256Out = digest
                        )
                    }
                    if (plainExisting.localFilePath.isNotBlank() && plainExisting.localFilePath != destFile.absolutePath) {
                        runCatching { File(plainExisting.localFilePath).takeIf { it.parentFile?.absolutePath == rawDir.absolutePath }?.delete() }
                    }
                    resolvedLocalPath = destFile.absolutePath
                    resolvedByteSize = total.coerceAtLeast(1L)
                    resolvedSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                    val audioDir = AudioStorageManager.audioDir(context)
                    if (srcFile.parentFile?.absolutePath == audioDir.absolutePath) {
                        runCatching { srcFile.delete() }
                    }
                } else if (plainExisting.localFilePath.isNotBlank() && File(plainExisting.localFilePath).exists()) {
                    // Temp audio source was already moved to vault/raw on a preceding auto-save
                    val existingFile = File(plainExisting.localFilePath)
                    resolvedFileName = plainExisting.fileName.ifBlank { existingFile.name }
                    resolvedMimeType = plainExisting.mimeType.ifBlank { guessAudioMimeType(resolvedFileName) }
                    resolvedLocalPath = plainExisting.localFilePath
                    resolvedByteSize = plainExisting.byteSize.takeIf { it > 0L } ?: existingFile.length()
                    resolvedSha256 = plainExisting.sha256.ifBlank {
                        NotesVaultCryptoHelper.computeDecryptedFileSha256(context, existingFile)
                            ?: computeFileSha256(existingFile)
                    }
                    if (resolvedDuration <= 0) {
                        resolvedDuration = AudioStorageManager.computeDurationSec(context, resolvedLocalPath)
                    }
                } else {
                    resolvedLocalPath = audioFilePath
                    resolvedByteSize = AudioCloudPolicy.effectiveAudioByteSize(audioByteSize, audioFilePath)
                    resolvedSha256 = ""
                }
                if (resolvedDuration <= 0) {
                    resolvedDuration = AudioStorageManager.computeDurationSec(context, resolvedLocalPath)
                }
            }
        } else {
            // Audio removed or plain rich note/blog edit -> write encrypted literal UTF-8 file
            if (plainExisting.localFilePath.isNotBlank() && plainExisting.fileName.isNotEmpty()) {
                runCatching {
                    File(plainExisting.localFilePath).takeIf { it.parentFile?.absolutePath == rawDir.absolutePath }?.delete()
                }
            }
            resolvedFileName = ""
            resolvedMimeType = "text/plain; charset=utf-8"
            val rawBytes = literalText.toByteArray(Charsets.UTF_8)
            resolvedSha256 = computeSha256(rawBytes)
            val rawFile = File(rawDir, "${id}_literal.txt")
            NotesVaultCryptoHelper.writeEncryptedFile(context, rawFile, rawBytes)
            resolvedLocalPath = rawFile.absolutePath
            resolvedByteSize = rawBytes.size.toLong()
            resolvedDuration = 0
        }

        val finalMetaNote = updatedNoteTemp.copy(
            audioDurationSec = resolvedDuration,
            audioFilePath = if (audioFilePath.isNotBlank()) resolvedLocalPath else "",
            audioByteSize = if (audioFilePath.isNotBlank()) resolvedByteSize else 0L
        )
        val noteMetaFile = File(subDir(context, VAULT_NOTE_META_DIR), "$id.json")
        atomicWriteUtf8(
            noteMetaFile,
            NotesVaultCryptoHelper.encryptText(context, noteToJson(finalMetaNote).toString(2))
        )

        val updatedPlainEntity = plainExisting.copy(
            title = title.ifEmpty {
                if (resolvedFileName.isNotEmpty() && audioFilePath.isNotBlank()) "Voice Recording" else ""
            },
            literalContent = literalText,
            fileName = resolvedFileName,
            mimeType = resolvedMimeType,
            localFilePath = resolvedLocalPath,
            byteSize = resolvedByteSize,
            sha256 = resolvedSha256
        )

        val updatedEncryptedEntity = encryptVaultItemForStorage(context, updatedPlainEntity)
        val itemMetaFile = File(subDir(context, VAULT_ITEMS_DIR), "$id.json")
        atomicWriteUtf8(
            itemMetaFile,
            NotesVaultCryptoHelper.encryptText(
                context,
                vaultItemToJson(context, updatedEncryptedEntity, includeRawFile = false).toString(2)
            )
        )
        updatedEncryptedEntity
    }

    suspend fun buildNoteFromVaultItem(
        context: Context,
        item: VaultItemEntity,
        isArabic: Boolean,
        targetSortOrder: Long
    ): NoteEntity = withContext(Dispatchers.IO) {
        val plainItem = decryptVaultItemFromStorage(context, item)
        val now = System.currentTimeMillis()
        val meta = loadVaultNoteMetadata(context, plainItem.id)
        val isAudioItem = AudioCloudPolicy.isAudioFile(plainItem.mimeType, plainItem.fileName) ||
            (meta != null && (meta.audioFilePath.isNotBlank() || meta.audioDurationSec > 0))

        var restoredAudioPath = ""
        var restoredAudioBytes = 0L
        var restoredAudioDuration = meta?.audioDurationSec ?: 0

        if (isAudioItem) {
            val sourcePath = plainItem.localFilePath.ifBlank { meta?.audioFilePath.orEmpty() }
            if (sourcePath.isNotBlank() && !sourcePath.startsWith("content://")) {
                val srcFile = File(sourcePath)
                if (srcFile.exists()) {
                    val extName = plainItem.fileName.ifBlank { srcFile.name }.replace(Regex("""[^\w.\-() ]"""), "_")
                    val destFile = File(AudioStorageManager.audioDir(context), "voice_${now}_$extName")
                    val tmpFile = File(destFile.parentFile, "${destFile.name}.part")
                    FileOutputStream(tmpFile).use { output ->
                        NotesVaultCryptoHelper.decryptFileToStream(context, srcFile, output)
                    }
                    if (!tmpFile.renameTo(destFile)) {
                        tmpFile.copyTo(destFile, overwrite = true)
                        tmpFile.delete()
                    }
                    restoredAudioPath = destFile.absolutePath
                    restoredAudioBytes = destFile.length()
                    if (restoredAudioDuration <= 0) {
                        restoredAudioDuration = AudioStorageManager.computeDurationSec(context, restoredAudioPath).coerceAtLeast(1)
                    }
                } else {
                    restoredAudioPath = sourcePath
                    restoredAudioBytes = AudioCloudPolicy.effectiveAudioByteSize(plainItem.byteSize, sourcePath)
                }
            } else if (sourcePath.isNotBlank()) {
                restoredAudioPath = sourcePath
                restoredAudioBytes = AudioCloudPolicy.effectiveAudioByteSize(plainItem.byteSize, sourcePath)
                if (restoredAudioDuration <= 0) {
                    restoredAudioDuration = AudioStorageManager.computeDurationSec(context, sourcePath).coerceAtLeast(1)
                }
            }
        }

        if (meta != null) {
            return@withContext meta.copy(
                id = 0L,
                isArchived = false,
                isDeleted = false,
                deletedAt = 0L,
                audioFilePath = if (isAudioItem) restoredAudioPath else meta.audioFilePath,
                audioByteSize = if (isAudioItem) restoredAudioBytes else meta.audioByteSize,
                audioDurationSec = if (isAudioItem) restoredAudioDuration else meta.audioDurationSec,
                sortOrder = targetSortOrder,
                updatedAt = now,
                syncId = UUID.randomUUID().toString()
            )
        }

        if (isAudioItem) {
            val resolvedTitle = plainItem.title.ifBlank {
                plainItem.fileName.substringBeforeLast('.').ifBlank {
                    if (isArabic) "تسجيل صوتي" else "Voice Recording"
                }
            }
            return@withContext NoteEntity(
                title = resolvedTitle,
                content = "",
                category = if (isArabic) "صوتي" else "Audio",
                colorPreset = GlassTint.ROSE.id,
                audioDurationSec = restoredAudioDuration.coerceAtLeast(1),
                audioFilePath = restoredAudioPath,
                audioByteSize = restoredAudioBytes,
                createdAt = plainItem.createdAt,
                updatedAt = now,
                syncId = UUID.randomUUID().toString(),
                sortOrder = targetSortOrder
            )
        }

        // Fallback for standalone Vault text or Vault file item created inside Vault
        val fallbackBody = when {
            plainItem.literalContent.isNotEmpty() -> plainItem.literalContent
            plainItem.mimeType.startsWith("text/", ignoreCase = true) && plainItem.localFilePath.isNotBlank() -> {
                val f = File(plainItem.localFilePath)
                val plainBytes = if (f.exists()) NotesVaultCryptoHelper.readDecryptedFileBytes(context, f) else null
                if (plainBytes != null && plainBytes.size <= NotePagesCodec.MAX_NOTE_BYTES) {
                    String(plainBytes, Charsets.UTF_8)
                } else ""
            }
            plainItem.fileName.isNotEmpty() -> {
                val sizeLabel = AudioCloudPolicy.formatByteSize(plainItem.byteSize, isArabic)
                if (isArabic) "ملف مستورد من الـ Vault: ${plainItem.fileName} ($sizeLabel)"
                else "Imported from Vault: ${plainItem.fileName} ($sizeLabel)"
            }
            else -> ""
        }

        val (fittedBody, _) = NotePagesCodec.fitWithinByteBudget(fallbackBody, NotePagesCodec.MAX_NOTE_BYTES)

        return@withContext NoteEntity(
            title = plainItem.title.ifBlank { plainItem.fileName.ifBlank { if (isArabic) "ملاحظة من الـ Vault" else "Vault Note" } },
            content = fittedBody,
            category = if (isArabic) "أفكار" else "Ideas",
            colorPreset = GlassTint.AMETHYST.id,
            createdAt = plainItem.createdAt,
            updatedAt = now,
            syncId = UUID.randomUUID().toString(),
            sortOrder = targetSortOrder
        )
    }

    fun loadAllLiteralVaultItemsFromDisk(context: Context): List<VaultItemEntity> {
        return runCatching {
            val dir = subDir(context, VAULT_ITEMS_DIR)
            dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
                ?.mapNotNull { file ->
                    runCatching {
                        val rawJson = NotesVaultCryptoHelper.decryptText(context, file.readText(Charsets.UTF_8))
                        val entity = jsonToVaultItem(JSONObject(rawJson)).entity
                        encryptVaultItemForStorage(context, entity)
                    }.getOrNull()
                }
                ?.sortedByDescending { it.createdAt }
                ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun restoreVaultRawFileFromBase64WriteOnce(
        context: Context,
        item: VaultItemEntity,
        base64Data: String?,
        noteMetaJson: String? = null
    ): VaultItemEntity {
        val plainItem = decryptVaultItemFromStorage(context, item)
        persistVaultNoteMetaJson(context, plainItem.id, noteMetaJson)
        val rawDir = subDir(context, VAULT_RAW_DIR)
        if (!base64Data.isNullOrEmpty() && plainItem.fileName.isNotEmpty()) {
            val safeName = plainItem.fileName.replace(Regex("""[^\w.\-() ]"""), "_")
            val target = File(rawDir, "${plainItem.id}_$safeName")
            if (!target.exists()) {
                val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                NotesVaultCryptoHelper.writeEncryptedFile(context, target, bytes)
            }
            val encryptedUpdated = encryptVaultItemForStorage(context, plainItem.copy(localFilePath = target.absolutePath))
            persistVaultEntityWriteOnce(context, encryptedUpdated)
            return encryptedUpdated
        } else if (plainItem.literalContent.isNotEmpty()) {
            val target = File(rawDir, "${plainItem.id}_literal.txt")
            if (!target.exists()) {
                NotesVaultCryptoHelper.writeEncryptedFile(
                    context,
                    target,
                    plainItem.literalContent.toByteArray(Charsets.UTF_8)
                )
            }
            val encryptedUpdated = encryptVaultItemForStorage(context, plainItem.copy(localFilePath = target.absolutePath))
            persistVaultEntityWriteOnce(context, encryptedUpdated)
            return encryptedUpdated
        }
        val encrypted = encryptVaultItemForStorage(context, plainItem)
        persistVaultEntityWriteOnce(context, encrypted)
        return encrypted
    }

    fun verifyVaultItemIntegrity(context: Context, item: VaultItemEntity): Boolean {
        if (item.sha256.isBlank()) return true
        val file = item.localFilePath.takeIf { it.isNotBlank() }?.let(::File)
        val actualHash = if (file != null && file.exists()) {
            NotesVaultCryptoHelper.computeDecryptedFileSha256(context, file).orEmpty()
        } else {
            val plain = NotesVaultCryptoHelper.decryptText(context, item.literalContent)
            computeSha256(plain.toByteArray(Charsets.UTF_8))
        }
        return actualHash.equals(item.sha256, ignoreCase = true)
    }

    suspend fun exportVaultItemToUri(
        context: Context,
        item: VaultItemEntity,
        destUri: Uri
    ) = withContext(Dispatchers.IO) {
        val resolver = context.applicationContext.contentResolver
        resolver.openOutputStream(destUri)?.use { out ->
            val rawFile = item.localFilePath.takeIf { it.isNotBlank() }?.let(::File)
            if (rawFile != null && rawFile.exists()) {
                NotesVaultCryptoHelper.decryptFileToStream(context, rawFile, out)
            } else {
                val plain = NotesVaultCryptoHelper.decryptText(context, item.literalContent)
                out.write(plain.toByteArray(Charsets.UTF_8))
            }
            out.flush()
        } ?: throw IllegalStateException("Unable to write to destination")
    }

    suspend fun deleteVaultItemFromDisk(context: Context, item: VaultItemEntity) = withContext(Dispatchers.IO) {
        runCatching {
            item.localFilePath.takeIf { it.isNotBlank() }?.let(::File)?.let { file ->
                if (file.exists()) file.delete()
            }
        }
        runCatching {
            val rawDir = subDir(context, VAULT_RAW_DIR)
            rawDir.listFiles { f -> f.isFile && f.name.startsWith("${item.id}_") }?.forEach { it.delete() }
        }
        runCatching {
            val metaFile = File(subDir(context, VAULT_ITEMS_DIR), "${item.id}.json")
            if (metaFile.exists()) metaFile.delete()
        }
        runCatching {
            val noteMetaFile = File(subDir(context, VAULT_NOTE_META_DIR), "${item.id}.json")
            if (noteMetaFile.exists()) noteMetaFile.delete()
        }
    }

    suspend fun clearAccountWorkspaceData(context: Context): Unit = withContext(Dispatchers.IO) {
        synchronized(fileWriteLock) {
            runCatching {
                val notesSnapshot = File(subDir(context, NOTES_DIR), NOTES_SNAPSHOT_FILE)
                if (notesSnapshot.exists()) notesSnapshot.delete()
            }
            runCatching {
                val settingsSnapshot = File(subDir(context, SETTINGS_DIR), SETTINGS_SNAPSHOT_FILE)
                if (settingsSnapshot.exists()) settingsSnapshot.delete()
            }
            listOf(VAULT_ITEMS_DIR, VAULT_RAW_DIR, VAULT_NOTE_META_DIR).forEach { relativeDir ->
                runCatching {
                    val dir = subDir(context, relativeDir)
                    dir.listFiles()?.forEach { file ->
                        file.deleteRecursively()
                    }
                }
            }
            runCatching {
                val backupFile = File(subDir(context, BACKUPS_DIR), FULL_BACKUP_FILE)
                if (backupFile.exists()) backupFile.delete()
            }
        }
    }

    suspend fun buildAndPersistFullBackupJson(
        context: Context,
        settings: FluffySettingsSnapshot,
        notes: List<NoteEntity>,
        vaultItems: List<VaultItemEntity>,
        folders: List<NoteFolderEntity> = emptyList()
    ): String = withContext(Dispatchers.IO) {
        saveSettingsSnapshot(context, settings)
        saveNotesLiteralSnapshot(context, notes)

        val notesArr = JSONArray()
        notes.forEach { notesArr.put(noteToJson(it)) }

        val foldersArr = JSONArray()
        folders.forEach { foldersArr.put(folderToJson(it)) }

        val vaultArr = JSONArray()
        vaultItems.forEach { item ->
            persistVaultEntityWriteOnce(context, item)
            val decrypted = decryptVaultItemFromStorage(context, item)
            vaultArr.put(vaultItemToJson(context, decrypted, includeRawFile = true))
        }

        val root = JSONObject().apply {
            put("schemaVersion", 3)
            put("exportedAt", System.currentTimeMillis())
            put("appVersion", BuildConfig.VERSION_NAME)
            put("deviceModel", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("settings", settingsToJson(settings))
            put("folders", foldersArr)
            put("notes", notesArr)
            put("vaultItems", vaultArr)
        }

        val jsonText = root.toString(2)
        val localBackupFile = File(subDir(context, BACKUPS_DIR), FULL_BACKUP_FILE)
        atomicWriteUtf8(localBackupFile, jsonText)
        jsonText
    }

    suspend fun exportJsonToUri(context: Context, jsonContent: String, destUri: Uri) =
        withContext(Dispatchers.IO) {
            context.applicationContext.contentResolver.openOutputStream(destUri)?.use { out ->
                out.write(jsonContent.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Cannot write backup file")
        }

    suspend fun readUtf8FromUri(context: Context, srcUri: Uri): String =
        withContext(Dispatchers.IO) {
            context.applicationContext.contentResolver.openInputStream(srcUri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: throw IllegalStateException("Cannot read selected backup file")
        }

    fun parseFullBackupBundle(jsonString: String): FluffyBackupBundle {
        val root = JSONObject(jsonString)
        val settingsObj = root.optJSONObject("settings")
        val settings = settingsObj?.let(::jsonToSettings)

        val notesList = buildList {
            val arr = root.optJSONArray("notes")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    add(jsonToNote(arr.getJSONObject(i)))
                }
            }
        }

        val vaultList = buildList {
            val arr = root.optJSONArray("vaultItems")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    add(jsonToVaultItem(arr.getJSONObject(i)))
                }
            }
        }

        val foldersList = buildList {
            val arr = root.optJSONArray("folders")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    add(jsonToFolder(arr.getJSONObject(i)))
                }
            }
        }

        return FluffyBackupBundle(
            schemaVersion = root.optInt("schemaVersion", 1),
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            appVersion = root.optString("appVersion", ""),
            settings = settings,
            notes = notesList,
            vaultItems = vaultList,
            folders = foldersList
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.applicationContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
            }
        }.getOrNull()
    }

    private fun computeSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(8192)
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun settingsToJson(s: FluffySettingsSnapshot): JSONObject = JSONObject().apply {
        put("isDarkMode", s.isDarkMode)
        put("isArabic", s.isArabic)
        put("isGridView", s.isGridView)
        put("isBiometricEnabled", s.isBiometricEnabled)
        put("selectedCategory", s.selectedCategory)
        put("cloudSyncEnabled", s.cloudSyncEnabled)
        put("selectedThemeId", s.selectedThemeId)
        put("appLanguageCode", s.appLanguageCode)
        put("nonScreenshotEnabled", s.nonScreenshotEnabled)
        put("coloredContainerBorders", s.coloredContainerBorders)
        put("notesViewMode", s.notesViewMode)
        put("isPremium", s.isPremium)
        put("fabMenuStyle", s.fabMenuStyle)
        put("selectedFontId", s.selectedFontId)
        put("vaultViewMode", s.vaultViewMode)
        put("lastCustomFabMenuStyle", s.lastCustomFabMenuStyle)
        put("isVaultLockEnabled", s.isVaultLockEnabled)
        put("editorFontSizeSp", s.editorFontSizeSp.toDouble())
        put("editorTextAlign", s.editorTextAlign)
        put("useGoogleAccountName", s.useGoogleAccountName)
        put("profileFirstName", s.profileFirstName)
        put("profileLastName", s.profileLastName)
        put("profileAvatarChoice", s.profileAvatarChoice)
        put("notesSortOrder", s.notesSortOrder)
        put("floatingGlassDockEnabled", s.floatingGlassDockEnabled)
        put("themeMode", s.themeMode)
        put("appFontScale", s.appFontScale.toDouble())
        put("lineHeightMultiplier", s.lineHeightMultiplier.toDouble())
        put("cardCornerStyle", s.cardCornerStyle)
        put("backdropOrbMode", s.backdropOrbMode)
        put("customWallpaperPath", s.customWallpaperPath)
        put("wallpaperDimAlpha", s.wallpaperDimAlpha.toDouble())
        put("wallpaperBlurEnabled", s.wallpaperBlurEnabled)
        put("cardPreviewDensity", s.cardPreviewDensity)
        put("cardShowImagePreview", s.cardShowImagePreview)
        put("cardShowChecklistPreview", s.cardShowChecklistPreview)
        put("cardShowDateFooter", s.cardShowDateFooter)
        put("useDynamicColor", s.useDynamicColor)
        put("customAccentArgb", s.customAccentArgb)
        put("reduceMotionEnabled", s.reduceMotionEnabled)
    }

    private fun jsonToSettings(obj: JSONObject): FluffySettingsSnapshot {
        val dark = obj.optBoolean("isDarkMode", true)
        val arabic = obj.optBoolean("isArabic", true)
        val gridFlag = obj.optBoolean("isGridView", true)
        val notesMode = obj.optString(
            "notesViewMode",
            if (gridFlag) "grid" else "list"
        )
        val fabStyle = obj.optString("fabMenuStyle", "vertical_stack")
        return FluffySettingsSnapshot(
            isDarkMode = dark,
            isArabic = arabic,
            isGridView = gridFlag,
            isBiometricEnabled = obj.optBoolean("isBiometricEnabled", false),
            selectedCategory = obj.optString("selectedCategory", "ALL"),
            cloudSyncEnabled = obj.optBoolean("cloudSyncEnabled", true),
            selectedThemeId = obj.optString(
                "selectedThemeId",
                if (dark) "ayu_dark" else "frosted_arctic_glass"
            ),
            appLanguageCode = obj.optString(
                "appLanguageCode",
                if (arabic) "ar" else "en"
            ),
            nonScreenshotEnabled = obj.optBoolean("nonScreenshotEnabled", false),
            coloredContainerBorders = obj.optBoolean("coloredContainerBorders", true),
            notesViewMode = notesMode,
            isPremium = obj.optBoolean("isPremium", false),
            fabMenuStyle = fabStyle,
            selectedFontId = obj.optString("selectedFontId", "sans_serif"),
            vaultViewMode = obj.optString("vaultViewMode", notesMode),
            lastCustomFabMenuStyle = obj.optString(
                "lastCustomFabMenuStyle",
                if (fabStyle == "original") "vertical_stack" else fabStyle
            ),
            isVaultLockEnabled = obj.optBoolean("isVaultLockEnabled", false),
            editorFontSizeSp = obj.optDouble("editorFontSizeSp", 16.0).toFloat().coerceIn(12f, 32f),
            editorTextAlign = obj.optString("editorTextAlign", "start"),
            useGoogleAccountName = obj.optBoolean("useGoogleAccountName", false),
            profileFirstName = obj.optString("profileFirstName", ""),
            profileLastName = obj.optString("profileLastName", ""),
            profileAvatarChoice = obj.optString("profileAvatarChoice", ""),
            notesSortOrder = obj.optString("notesSortOrder", "custom"),
            floatingGlassDockEnabled = obj.optBoolean("floatingGlassDockEnabled", false),
            themeMode = obj.optString("themeMode", if (dark) "dark" else "light"),
            appFontScale = obj.optDouble("appFontScale", 1.0).toFloat().coerceIn(0.85f, 1.35f),
            lineHeightMultiplier = obj.optDouble("lineHeightMultiplier", 1.0).toFloat().coerceIn(0.95f, 1.40f),
            cardCornerStyle = obj.optString("cardCornerStyle", "balanced"),
            backdropOrbMode = obj.optString("backdropOrbMode", "static"),
            customWallpaperPath = obj.optString("customWallpaperPath", ""),
            wallpaperDimAlpha = obj.optDouble("wallpaperDimAlpha", 0.45).toFloat().coerceIn(0.10f, 0.85f),
            wallpaperBlurEnabled = obj.optBoolean("wallpaperBlurEnabled", true),
            cardPreviewDensity = obj.optString("cardPreviewDensity", "standard"),
            cardShowImagePreview = obj.optBoolean("cardShowImagePreview", true),
            cardShowChecklistPreview = obj.optBoolean("cardShowChecklistPreview", true),
            cardShowDateFooter = obj.optBoolean("cardShowDateFooter", true),
            useDynamicColor = obj.optBoolean("useDynamicColor", false),
            customAccentArgb = obj.optLong("customAccentArgb", 0L),
            reduceMotionEnabled = obj.optBoolean("reduceMotionEnabled", false)
        )
    }

    private fun noteToJson(n: NoteEntity): JSONObject = JSONObject().apply {
        put("id", n.id)
        put("syncId", n.syncId)
        put("sortOrder", n.sortOrder)
        put("title", n.title)
        put("content", n.content)
        put("pagesJson", n.pagesJson)
        put("category", n.category)
        put("colorPreset", n.colorPreset)
        put("backgroundId", n.backgroundId)
        put("customColorArgb", n.customColorArgb)
        put("isPinned", n.isPinned)
        put("isFavorite", n.isFavorite)
        put("isArchived", n.isArchived)
        put("isDeleted", n.isDeleted)
        put("deletedAt", n.deletedAt)
        put("reminderAt", n.reminderAt)
        if (n.folderId != null) put("folderId", n.folderId) else put("folderId", JSONObject.NULL)
        put("isLocked", n.isLocked)
        put("checklistJson", n.checklistJson)
        put("audioDurationSec", n.audioDurationSec)
        put("audioFilePath", n.audioFilePath)
        put("audioByteSize", n.audioByteSize)
        put("createdAt", n.createdAt)
        put("updatedAt", n.updatedAt)
    }

    private fun jsonToNote(obj: JSONObject): NoteEntity = NoteEntity(
        id = obj.optLong("id", 0L),
        title = obj.optString("title", ""),
        content = obj.optString("content", ""),
        pagesJson = obj.optString("pagesJson", ""),
        category = obj.optString("category", "Ideas"),
        colorPreset = obj.optString("colorPreset", "frost"),
        backgroundId = obj.optString("backgroundId", "none"),
        customColorArgb = obj.optLong("customColorArgb", 0L),
        isPinned = obj.optBoolean("isPinned", false),
        isFavorite = obj.optBoolean("isFavorite", false),
        isArchived = obj.optBoolean("isArchived", false),
        checklistJson = obj.optString("checklistJson", ""),
        audioDurationSec = obj.optInt("audioDurationSec", 0),
        audioFilePath = obj.optString("audioFilePath", ""),
        audioByteSize = obj.optLong("audioByteSize", 0L),
        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
        syncId = obj.optString("syncId", "").ifBlank { UUID.randomUUID().toString() },
        sortOrder = obj.optLong("sortOrder", 0L),
        isDeleted = obj.optBoolean("isDeleted", false),
        deletedAt = obj.optLong("deletedAt", 0L),
        reminderAt = obj.optLong("reminderAt", 0L),
        folderId = if (obj.has("folderId") && !obj.isNull("folderId")) obj.optLong("folderId", 0L).takeIf { it > 0L } else null,
        isLocked = obj.optBoolean("isLocked", false)
    )

    private fun vaultItemToJson(
        context: Context,
        v: VaultItemEntity,
        includeRawFile: Boolean
    ): JSONObject = JSONObject().apply {
        put("id", v.id)
        put("title", v.title)
        put("literalContent", v.literalContent)
        put("fileName", v.fileName)
        put("mimeType", v.mimeType)
        put("localFilePath", v.localFilePath)
        put("byteSize", v.byteSize)
        put("sha256", v.sha256)
        put("createdAt", v.createdAt)
        put("isImmutable", v.isImmutable)
        if (includeRawFile && v.fileName.isNotEmpty() && v.localFilePath.isNotBlank()) {
            val file = File(v.localFilePath)
            if (file.exists() && file.length() <= MAX_INLINE_BACKUP_FILE_BYTES) {
                val plainBytes = NotesVaultCryptoHelper.readDecryptedFileBytes(context, file)
                if (plainBytes != null && plainBytes.size <= MAX_INLINE_BACKUP_FILE_BYTES) {
                    put("rawFileBase64", Base64.encodeToString(plainBytes, Base64.NO_WRAP))
                }
            }
        }
    }

    private fun jsonToVaultItem(obj: JSONObject): RestorableVaultItem {
        val entity = VaultItemEntity(
            id = obj.optString("id", UUID.randomUUID().toString()),
            title = obj.optString("title", ""),
            literalContent = obj.optString("literalContent", ""),
            fileName = obj.optString("fileName", ""),
            mimeType = obj.optString("mimeType", ""),
            localFilePath = obj.optString("localFilePath", ""),
            byteSize = obj.optLong("byteSize", 0L),
            sha256 = obj.optString("sha256", ""),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            isImmutable = obj.optBoolean("isImmutable", true)
        )
        val b64 = obj.optString("rawFileBase64", "").ifBlank { null }
        return RestorableVaultItem(entity = entity, rawFileBase64 = b64)
    }

    private fun folderToJson(f: NoteFolderEntity): JSONObject = JSONObject().apply {
        put("id", f.id)
        put("name", f.name)
        if (f.parentFolderId != null) put("parentFolderId", f.parentFolderId) else put("parentFolderId", JSONObject.NULL)
        put("colorArgb", f.colorArgb)
        put("createdAt", f.createdAt)
        put("updatedAt", f.updatedAt)
    }

    private fun jsonToFolder(obj: JSONObject): NoteFolderEntity = NoteFolderEntity(
        id = obj.optLong("id", 0L),
        name = obj.optString("name", ""),
        parentFolderId = if (obj.has("parentFolderId") && !obj.isNull("parentFolderId")) {
            obj.optLong("parentFolderId", 0L).takeIf { it > 0L }
        } else null,
        colorArgb = obj.optLong("colorArgb", 0L),
        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
    )
}
