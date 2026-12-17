package com.example.data.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.VaultItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

internal object VaultDiskStorageManager {

    private const val VAULT_ITEMS_DIR = "vault/items"
    private const val VAULT_RAW_DIR = "vault/raw"
    private const val VAULT_NOTE_META_DIR = "vault/note_meta"
    private const val NOTES_SNAPSHOT_FILE = "notes_literal_snapshot.json"
    private const val SETTINGS_SNAPSHOT_FILE = "settings_literal.json"
    private const val FULL_BACKUP_FILE = "fluffy_full_backup.json"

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

    suspend fun saveLiteralTextToVault(
        context: Context,
        title: String,
        literalContent: String
    ): VaultItemEntity = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val rawBytes = literalContent.toByteArray(Charsets.UTF_8)
        val sha256 = BackupBundleCodec.computeSha256(rawBytes)
        val rawFile = File(BackupBundleCodec.subDir(context, VAULT_RAW_DIR), "${id}_literal.txt")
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
        val destFile = File(BackupBundleCodec.subDir(context, VAULT_RAW_DIR), "${id}_$safeName")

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
        val metaFile = File(BackupBundleCodec.subDir(context, VAULT_ITEMS_DIR), "${encryptedItem.id}.json")
        val json = BackupBundleCodec.vaultItemToJson(context, encryptedItem, includeRawFile = false).toString(2)
        BackupBundleCodec.writeOnceUtf8(metaFile, NotesVaultCryptoHelper.encryptText(context, json))
    }

    fun persistVaultNoteMetaJson(context: Context, vaultId: String, noteJson: String?) {
        if (noteJson.isNullOrBlank()) return
        runCatching {
            val file = File(BackupBundleCodec.subDir(context, VAULT_NOTE_META_DIR), "$vaultId.json")
            BackupBundleCodec.writeOnceUtf8(file, NotesVaultCryptoHelper.encryptText(context, noteJson))
        }
    }

    fun loadVaultNoteMetaJson(context: Context, vaultId: String): String? {
        return runCatching {
            val file = File(BackupBundleCodec.subDir(context, VAULT_NOTE_META_DIR), "$vaultId.json")
            if (file.exists()) {
                NotesVaultCryptoHelper.decryptText(context, file.readText(Charsets.UTF_8))
            } else {
                null
            }
        }.getOrNull()
    }

    fun loadVaultNoteMetadata(context: Context, vaultId: String): NoteEntity? {
        val raw = loadVaultNoteMetaJson(context, vaultId) ?: return null
        return runCatching { BackupBundleCodec.jsonToNote(JSONObject(raw)) }.getOrNull()
    }

    fun loadAllVaultNoteMetadata(context: Context): Map<String, NoteEntity> {
        return runCatching {
            val dir = BackupBundleCodec.subDir(context, VAULT_NOTE_META_DIR)
            dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
                ?.mapNotNull { file ->
                    val id = file.name.removeSuffix(".json")
                    runCatching {
                        val raw = NotesVaultCryptoHelper.decryptText(context, file.readText(Charsets.UTF_8))
                        id to BackupBundleCodec.jsonToNote(JSONObject(raw))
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
        if (body.isNotEmpty()) sb.append(body)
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
                    val destFile = File(BackupBundleCodec.subDir(context, VAULT_RAW_DIR), "${id}_$safeName")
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
                    val destFile = File(BackupBundleCodec.subDir(context, VAULT_RAW_DIR), "${id}_$safeName")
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
            resolvedSha256 = BackupBundleCodec.computeSha256(rawBytes)
            val rawFile = File(BackupBundleCodec.subDir(context, VAULT_RAW_DIR), "${id}_literal.txt")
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
        persistVaultNoteMetaJson(context, id, BackupBundleCodec.noteToJson(normalizedNote).toString(2))

        val plainEntity = VaultItemEntity(
            id = id,
            title = note.title.ifEmpty { if (hasAudio) "Voice Recording" else "" },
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
        val rawDir = BackupBundleCodec.subDir(context, VAULT_RAW_DIR)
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
                val existingFile = File(audioFilePath)
                if (existingFile.exists()) {
                    resolvedByteSize = plainExisting.byteSize.takeIf { it > 0L } ?: existingFile.length()
                    resolvedSha256 = plainExisting.sha256.ifBlank {
                        NotesVaultCryptoHelper.computeDecryptedFileSha256(context, existingFile)
                            ?: BackupBundleCodec.computeFileSha256(existingFile)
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
                    val existingFile = File(plainExisting.localFilePath)
                    resolvedFileName = plainExisting.fileName.ifBlank { existingFile.name }
                    resolvedMimeType = plainExisting.mimeType.ifBlank { guessAudioMimeType(resolvedFileName) }
                    resolvedLocalPath = plainExisting.localFilePath
                    resolvedByteSize = plainExisting.byteSize.takeIf { it > 0L } ?: existingFile.length()
                    resolvedSha256 = plainExisting.sha256.ifBlank {
                        NotesVaultCryptoHelper.computeDecryptedFileSha256(context, existingFile)
                            ?: BackupBundleCodec.computeFileSha256(existingFile)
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
            if (plainExisting.localFilePath.isNotBlank() && plainExisting.fileName.isNotEmpty()) {
                runCatching {
                    File(plainExisting.localFilePath).takeIf { it.parentFile?.absolutePath == rawDir.absolutePath }?.delete()
                }
            }
            resolvedFileName = ""
            resolvedMimeType = "text/plain; charset=utf-8"
            val rawBytes = literalText.toByteArray(Charsets.UTF_8)
            resolvedSha256 = BackupBundleCodec.computeSha256(rawBytes)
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
        val noteMetaFile = File(BackupBundleCodec.subDir(context, VAULT_NOTE_META_DIR), "$id.json")
        BackupBundleCodec.atomicWriteUtf8(
            noteMetaFile,
            NotesVaultCryptoHelper.encryptText(context, BackupBundleCodec.noteToJson(finalMetaNote).toString(2))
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
        val itemMetaFile = File(BackupBundleCodec.subDir(context, VAULT_ITEMS_DIR), "$id.json")
        BackupBundleCodec.atomicWriteUtf8(
            itemMetaFile,
            NotesVaultCryptoHelper.encryptText(
                context,
                BackupBundleCodec.vaultItemToJson(context, updatedEncryptedEntity, includeRawFile = false).toString(2)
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
            val dir = BackupBundleCodec.subDir(context, VAULT_ITEMS_DIR)
            dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
                ?.mapNotNull { file ->
                    runCatching {
                        val rawJson = NotesVaultCryptoHelper.decryptText(context, file.readText(Charsets.UTF_8))
                        val entity = BackupBundleCodec.jsonToVaultItem(JSONObject(rawJson)).entity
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
        val rawDir = BackupBundleCodec.subDir(context, VAULT_RAW_DIR)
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
            BackupBundleCodec.computeSha256(plain.toByteArray(Charsets.UTF_8))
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
            val rawDir = BackupBundleCodec.subDir(context, VAULT_RAW_DIR)
            rawDir.listFiles { f -> f.isFile && f.name.startsWith("${item.id}_") }?.forEach { it.delete() }
        }
        runCatching {
            val metaFile = File(BackupBundleCodec.subDir(context, VAULT_ITEMS_DIR), "${item.id}.json")
            if (metaFile.exists()) metaFile.delete()
        }
        runCatching {
            val noteMetaFile = File(BackupBundleCodec.subDir(context, VAULT_NOTE_META_DIR), "${item.id}.json")
            if (noteMetaFile.exists()) noteMetaFile.delete()
        }
    }

    suspend fun clearAccountWorkspaceData(context: Context): Unit = withContext(Dispatchers.IO) {
        synchronized(BackupBundleCodec.fileWriteLock) {
            runCatching {
                val notesSnapshot = File(BackupBundleCodec.subDir(context, BackupBundleCodec.NOTES_DIR), NOTES_SNAPSHOT_FILE)
                if (notesSnapshot.exists()) notesSnapshot.delete()
            }
            runCatching {
                val settingsSnapshot = File(BackupBundleCodec.subDir(context, BackupBundleCodec.SETTINGS_DIR), SETTINGS_SNAPSHOT_FILE)
                if (settingsSnapshot.exists()) settingsSnapshot.delete()
            }
            listOf(VAULT_ITEMS_DIR, VAULT_RAW_DIR, VAULT_NOTE_META_DIR).forEach { relativeDir ->
                runCatching {
                    val dir = BackupBundleCodec.subDir(context, relativeDir)
                    dir.listFiles()?.forEach { file -> file.deleteRecursively() }
                }
            }
            runCatching {
                val backupFile = File(BackupBundleCodec.subDir(context, BackupBundleCodec.BACKUPS_DIR), FULL_BACKUP_FILE)
                if (backupFile.exists()) backupFile.delete()
            }
            listOf(
                NoteImageStorageManager.imagesDir(context),
                AudioStorageManager.audioDir(context),
                File(context.applicationContext.filesDir, "profile_avatars")
            ).forEach { dir ->
                runCatching {
                    if (dir.exists()) {
                        dir.listFiles()?.forEach { file -> file.deleteRecursively() }
                    }
                }
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.applicationContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
            }
        }.getOrNull()
    }
}
