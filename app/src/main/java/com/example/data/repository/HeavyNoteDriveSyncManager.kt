package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.local.FluffyDatabase
import com.example.data.model.NoteEntity
import com.example.data.storage.AudioCloudPolicy
import com.example.data.storage.AudioStorageManager
import com.example.data.storage.LocalDeviceStorageManager
import com.example.data.storage.NoteImageStorageManager
import com.example.workers.GoogleDriveBackupScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class HeavyNoteDriveSyncSummary(
    val uploadedCount: Int = 0,
    val deletedCount: Int = 0,
    val totalRemoteBytes: Long = 0L
)

data class SyncedHeavyNoteRecord(
    val syncId: String,
    val driveFileId: String,
    val syncedUpdatedAt: Long,
    val sizeBytes: Long
)

object HeavyNoteDriveSyncManager {

    private const val SYNC_PREFS_NAME = "fluffy_heavy_note_drive_sync_prefs"
    private const val KEY_SYNCED_NOTES_JSON = "synced_heavy_notes_json"
    private const val KEY_PENDING_DELETES_JSON = "pending_heavy_note_deletes_json"
    private const val KEY_DIRTY_SYNC_IDS = "dirty_heavy_note_sync_ids"

    private const val ZIP_ENTRY_NOTE_JSON = "note.json"
    private const val ZIP_ENTRY_MANIFEST_JSON = "manifest.json"
    private const val MAX_AUDIO_BUNDLE_BYTES = 100L * 1024L * 1024L

    private val syncMutex = Mutex()
    private val prefsLock = Any()

    private fun syncPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(SYNC_PREFS_NAME, Context.MODE_PRIVATE)

    private fun mainPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)

    fun isDriveAutoSyncEnabled(context: Context): Boolean =
        GoogleDriveBackupRepository.isAutoBackupEnabled(mainPrefs(context))

    fun isDriveAutoSyncActive(context: Context): Boolean =
        GoogleDriveBackupRepository.isAutoBackupActive(mainPrefs(context))

    fun markHeavyNoteDirty(context: Context, syncId: String) {
        if (syncId.isBlank()) return
        synchronized(prefsLock) {
            val prefs = syncPrefs(context)
            val dirty = loadStringSetLocked(prefs, KEY_DIRTY_SYNC_IDS).toMutableSet()
            if (dirty.add(syncId)) {
                saveStringSetLocked(prefs, KEY_DIRTY_SYNC_IDS, dirty)
            }
        }
    }

    fun clearHeavyNoteDirty(context: Context, syncId: String) {
        if (syncId.isBlank()) return
        synchronized(prefsLock) {
            val prefs = syncPrefs(context)
            val dirty = loadStringSetLocked(prefs, KEY_DIRTY_SYNC_IDS).toMutableSet()
            if (dirty.remove(syncId)) {
                saveStringSetLocked(prefs, KEY_DIRTY_SYNC_IDS, dirty)
            }
        }
    }

    fun isHeavyNoteDirty(context: Context, syncId: String): Boolean {
        if (syncId.isBlank()) return false
        synchronized(prefsLock) {
            return syncId in loadStringSetLocked(syncPrefs(context), KEY_DIRTY_SYNC_IDS)
        }
    }

    fun clearSyncMappingKeepPendingDeletes(context: Context) {
        synchronized(prefsLock) {
            syncPrefs(context).edit()
                .remove(KEY_SYNCED_NOTES_JSON)
                .apply()
        }
    }

    fun clearAllSyncState(context: Context) {
        synchronized(prefsLock) {
            syncPrefs(context).edit().clear().commit()
        }
    }

    fun hasPendingDeletes(context: Context): Boolean = synchronized(prefsLock) {
        loadPendingDeletesLocked(syncPrefs(context)).isNotEmpty()
    }

    fun getPendingDeleteSyncIds(context: Context): Set<String> = synchronized(prefsLock) {
        loadPendingDeletesLocked(syncPrefs(context)).keys.toSet()
    }

    fun getSyncedNotesMap(context: Context): Map<String, SyncedHeavyNoteRecord> = synchronized(prefsLock) {
        loadSyncedNotesLocked(syncPrefs(context))
    }

    fun onNoteUpsertedOrModified(
        context: Context,
        note: NoteEntity
    ) {
        val syncId = note.syncId.trim()
        if (syncId.isEmpty()) return
        val appContext = context.applicationContext
        val isOver900Kb = NoteImageStorageManager.isNoteOverLocalLimit(note)

        if (isOver900Kb) {
            synchronized(prefsLock) {
                val prefs = syncPrefs(appContext)
                val pending = loadPendingDeletesLocked(prefs).toMutableMap()
                if (pending.remove(syncId) != null) {
                    savePendingDeletesLocked(prefs, pending)
                }
            }
            markHeavyNoteDirty(appContext, syncId)
            if (isDriveAutoSyncEnabled(appContext)) {
                GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(appContext, delaySeconds = 4L)
            }
        } else {
            val wasTrackedAsHeavy = synchronized(prefsLock) {
                syncId in loadSyncedNotesLocked(syncPrefs(appContext))
            }
            if (wasTrackedAsHeavy) {
                onHeavyNotesDeleted(appContext, listOf(syncId))
                if (isDriveAutoSyncEnabled(appContext)) {
                    GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(appContext, delaySeconds = 4L)
                }
            }
        }
    }

    suspend fun syncNoteOver900KbNowOrSchedule(
        context: Context,
        note: NoteEntity
    ) {
        val syncId = note.syncId.trim()
        if (syncId.isEmpty()) return
        val appContext = context.applicationContext
        onNoteUpsertedOrModified(appContext, note)
        if (!isDriveAutoSyncEnabled(appContext)) return
        if (!NoteImageStorageManager.isNoteOverLocalLimit(note)) return
        trySyncHeavyNotesSilentlyOrSchedule(appContext)
    }

    fun onHeavyNotesDeleted(context: Context, syncIds: Collection<String>) {
        val cleanIds = syncIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return
        val appContext = context.applicationContext
        synchronized(prefsLock) {
            val prefs = syncPrefs(appContext)
            val synced = loadSyncedNotesLocked(prefs).toMutableMap()
            val pending = loadPendingDeletesLocked(prefs).toMutableMap()
            val dirty = loadStringSetLocked(prefs, KEY_DIRTY_SYNC_IDS).toMutableSet()

            cleanIds.forEach { syncId ->
                val knownFileId = synced[syncId]?.driveFileId.orEmpty()
                val existingPending = pending[syncId].orEmpty()
                pending[syncId] = knownFileId.ifBlank { existingPending }
                synced.remove(syncId)
                dirty.remove(syncId)
            }
            saveSyncedNotesLocked(prefs, synced)
            savePendingDeletesLocked(prefs, pending)
            saveStringSetLocked(prefs, KEY_DIRTY_SYNC_IDS, dirty)
        }
    }

    suspend fun deleteHeavyNotesFromDriveNowOrSchedule(
        context: Context,
        syncIds: Collection<String>
    ) {
        val appContext = context.applicationContext
        onHeavyNotesDeleted(appContext, syncIds)
        if (!isDriveAutoSyncEnabled(appContext)) return
        trySyncHeavyNotesSilentlyOrSchedule(appContext)
    }

    private suspend fun trySyncHeavyNotesSilentlyOrSchedule(appContext: Context) {
        val prefs = mainPrefs(appContext)
        val status = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
        val email = status.linkedAccountEmail?.trim()?.takeIf { it.isNotEmpty() }
        var syncedOk = false
        try {
            when (
                val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(
                    context = appContext,
                    accountEmail = email
                )
            ) {
                is DriveTokenResult.Authorized -> {
                    syncAllHeavyNotesWithDrive(appContext, tokenResult.accessToken)
                    syncedOk = true
                }
                is DriveTokenResult.NeedsConsent -> {
                    GoogleDriveBackupRepository.saveStatusToPrefs(
                        prefs,
                        status.copy(isAuthorized = false, needsConsent = true)
                    )
                }
                is DriveTokenResult.Failed -> Unit
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: DriveUnauthorizedException) {
            val latest = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
            GoogleDriveBackupRepository.saveStatusToPrefs(
                prefs,
                latest.copy(isAuthorized = false, needsConsent = true)
            )
        } catch (_: Exception) {
            // Queue remains persisted; WorkManager with NetworkType.CONNECTED retries automatically.
        }

        if (!syncedOk || hasPendingDeletes(appContext)) {
            GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(appContext, delaySeconds = 2L)
        }
    }

    suspend fun syncAllHeavyNotesWithDrive(
        context: Context,
        accessToken: String
    ): HeavyNoteDriveSyncSummary = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val appContext = context.applicationContext
            val dao = FluffyDatabase.getDatabase(appContext).noteDao()
            val allLocalNotes = dao.getAllNotesOnce()

            val localBySyncId = HashMap<String, NoteEntity>()
            val heavyBySyncId = linkedMapOf<String, NoteEntity>()
            allLocalNotes.forEach { note ->
                val sid = note.syncId.trim()
                if (sid.isNotEmpty()) {
                    localBySyncId[sid] = note
                    if (NoteImageStorageManager.isNoteOverLocalLimit(note)) {
                        heavyBySyncId[sid] = note
                    }
                }
            }

            val remoteFiles = GoogleDriveBackupRepository.listHeavyNoteFiles(accessToken).getOrThrow()
            val remoteBySyncId = HashMap<String, MutableList<DriveScannerFileInfo>>()
            remoteFiles.forEach { file ->
                if (file.docId.isNotBlank()) {
                    remoteBySyncId.getOrPut(file.docId) { mutableListOf() }.add(file)
                }
            }

            val initialSynced = synchronized(prefsLock) { loadSyncedNotesLocked(syncPrefs(appContext)) }
            val initialPending = synchronized(prefsLock) { loadPendingDeletesLocked(syncPrefs(appContext)) }

            val syncIdsToDelete = linkedSetOf<String>()
            syncIdsToDelete.addAll(initialPending.keys)
            initialSynced.keys.forEach { sid ->
                if (sid !in heavyBySyncId) {
                    syncIdsToDelete.add(sid)
                }
            }
            remoteBySyncId.keys.forEach { sid ->
                val existsLocallyBelowLimit = sid in localBySyncId && sid !in heavyBySyncId
                if (existsLocallyBelowLimit) {
                    syncIdsToDelete.add(sid)
                }
            }

            var deletedCount = 0
            for (syncId in syncIdsToDelete) {
                val candidateFileIds = linkedSetOf<String>()
                initialPending[syncId]?.takeIf { it.isNotBlank() }?.let { candidateFileIds.add(it) }
                initialSynced[syncId]?.driveFileId?.takeIf { it.isNotBlank() }?.let { candidateFileIds.add(it) }
                remoteBySyncId[syncId]?.forEach { candidateFileIds.add(it.fileId) }

                if (candidateFileIds.isEmpty()) {
                    val queried = GoogleDriveBackupRepository.findHeavyNoteFilesBySyncId(accessToken, syncId).getOrThrow()
                    queried.forEach { candidateFileIds.add(it.fileId) }
                }

                var allDeleted = true
                for (fileId in candidateFileIds) {
                    val res = GoogleDriveBackupRepository.deleteFile(accessToken, fileId)
                    if (res.isFailure) {
                        val err = res.exceptionOrNull()
                        if (err is DriveUnauthorizedException || err is DriveApiDisabledException) {
                            throw err
                        }
                        allDeleted = false
                    } else {
                        deletedCount++
                        remoteBySyncId[syncId]?.removeAll { it.fileId == fileId }
                    }
                }

                if (allDeleted) {
                    synchronized(prefsLock) {
                        val prefs = syncPrefs(appContext)
                        val pending = loadPendingDeletesLocked(prefs).toMutableMap()
                        pending.remove(syncId)
                        savePendingDeletesLocked(prefs, pending)

                        val synced = loadSyncedNotesLocked(prefs).toMutableMap()
                        synced.remove(syncId)
                        saveSyncedNotesLocked(prefs, synced)
                    }
                }
            }

            var uploadedCount = 0
            for ((syncId, note) in heavyBySyncId) {
                val currentlyPendingDelete = synchronized(prefsLock) {
                    syncId in loadPendingDeletesLocked(syncPrefs(appContext))
                }
                if (currentlyPendingDelete) continue

                val remoteMatches = remoteBySyncId[syncId].orEmpty()
                val syncedRecord = synchronized(prefsLock) {
                    loadSyncedNotesLocked(syncPrefs(appContext))[syncId]
                }
                val isDirty = isHeavyNoteDirty(appContext, syncId)
                val remoteHasCurrentFile = syncedRecord != null &&
                    remoteMatches.any { it.fileId == syncedRecord.driveFileId }
                val alreadyUpToDate = !isDirty &&
                    syncedRecord != null &&
                    syncedRecord.syncedUpdatedAt == note.updatedAt &&
                    remoteHasCurrentFile

                if (alreadyUpToDate) {
                    continue
                }

                val bundleZip = buildHeavyNoteZipBundle(appContext, note) ?: continue
                try {
                    val targetExistingFileId = syncedRecord?.driveFileId
                        ?.takeIf { id -> remoteMatches.any { it.fileId == id } }
                        ?: remoteMatches.firstOrNull()?.fileId

                    val uploaded = GoogleDriveBackupRepository.uploadHeavyNoteBundle(
                        accessToken = accessToken,
                        syncId = syncId,
                        driveFileName = buildDriveBundleFileName(note),
                        zipFile = bundleZip,
                        updatedAtMs = note.updatedAt,
                        existingFileId = targetExistingFileId
                    ).getOrThrow()

                    remoteMatches
                        .filter { it.fileId != uploaded.fileId }
                        .forEach { dup ->
                            GoogleDriveBackupRepository.deleteFile(accessToken, dup.fileId)
                        }

                    val deletedWhileUploading = synchronized(prefsLock) {
                        syncId in loadPendingDeletesLocked(syncPrefs(appContext))
                    }
                    if (deletedWhileUploading) {
                        GoogleDriveBackupRepository.deleteFile(accessToken, uploaded.fileId)
                    } else {
                        synchronized(prefsLock) {
                            val prefs = syncPrefs(appContext)
                            val synced = loadSyncedNotesLocked(prefs).toMutableMap()
                            synced[syncId] = SyncedHeavyNoteRecord(
                                syncId = syncId,
                                driveFileId = uploaded.fileId,
                                syncedUpdatedAt = note.updatedAt,
                                sizeBytes = uploaded.sizeBytes
                            )
                            saveSyncedNotesLocked(prefs, synced)
                        }
                        clearHeavyNoteDirty(appContext, syncId)
                        remoteBySyncId[syncId] = mutableListOf(uploaded)
                        uploadedCount++
                    }
                } finally {
                    runCatching { bundleZip.delete() }
                }
            }

            val finalSyncedBytes = synchronized(prefsLock) {
                loadSyncedNotesLocked(syncPrefs(appContext)).values.sumOf { it.sizeBytes }
            }
            HeavyNoteDriveSyncSummary(
                uploadedCount = uploadedCount,
                deletedCount = deletedCount,
                totalRemoteBytes = finalSyncedBytes
            )
        }
    }

    suspend fun restoreMissingHeavyNotesFromDrive(
        context: Context,
        accessToken: String
    ): Int = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val appContext = context.applicationContext
            val dao = FluffyDatabase.getDatabase(appContext).noteDao()
            val remoteFiles = GoogleDriveBackupRepository.listHeavyNoteFiles(accessToken).getOrThrow()
            val pendingDeletes = getPendingDeleteSyncIds(appContext)

            val uniqueBySyncId = linkedMapOf<String, DriveScannerFileInfo>()
            remoteFiles.sortedByDescending { it.modifiedTimeMs }.forEach { file ->
                if (file.docId.isNotBlank() && file.docId !in uniqueBySyncId) {
                    uniqueBySyncId[file.docId] = file
                }
            }

            var restoredCount = 0
            for ((syncId, remote) in uniqueBySyncId) {
                if (syncId in pendingDeletes) continue
                val existing = dao.getNoteBySyncId(syncId)
                val existingHasMissingAssets = existing != null && hasMissingLocalMediaAssets(existing)
                val shouldRestore = existing == null ||
                    existingHasMissingAssets ||
                    remote.updatedAtMs > existing.updatedAt
                if (!shouldRestore) continue

                val tempZip = File(appContext.cacheDir, "heavy_restore_${syncId.take(12)}_${UUID.randomUUID()}.zip")
                try {
                    val downloaded = GoogleDriveBackupRepository.downloadFileToDest(
                        accessToken = accessToken,
                        fileId = remote.fileId,
                        destFile = tempZip
                    )
                    if (downloaded.isFailure) {
                        val err = downloaded.exceptionOrNull()
                        if (err is DriveUnauthorizedException || err is DriveApiDisabledException) {
                            throw err
                        }
                        continue
                    }

                    val unpacked = unpackHeavyNoteZipBundle(appContext, tempZip) ?: continue
                    val targetNote = if (existing != null) {
                        val useRemoteContent = existingHasMissingAssets || unpacked.updatedAt >= existing.updatedAt
                        if (useRemoteContent) {
                            unpacked.copy(
                                id = existing.id,
                                folderId = existing.folderId ?: unpacked.folderId,
                                updatedAt = maxOf(existing.updatedAt, unpacked.updatedAt)
                            )
                        } else {
                            existing
                        }
                    } else {
                        unpacked.copy(id = 0L)
                    }

                    if (existing != null) {
                        dao.updateNote(targetNote)
                    } else {
                        dao.insertNote(targetNote)
                    }

                    synchronized(prefsLock) {
                        val prefs = syncPrefs(appContext)
                        val synced = loadSyncedNotesLocked(prefs).toMutableMap()
                        synced[syncId] = SyncedHeavyNoteRecord(
                            syncId = syncId,
                            driveFileId = remote.fileId,
                            syncedUpdatedAt = targetNote.updatedAt,
                            sizeBytes = remote.sizeBytes.takeIf { it > 0L } ?: tempZip.length()
                        )
                        saveSyncedNotesLocked(prefs, synced)
                    }
                    restoredCount++
                } finally {
                    runCatching { tempZip.delete() }
                }
            }
            restoredCount
        }
    }

    private fun hasMissingLocalMediaAssets(note: NoteEntity): Boolean {
        val imagePaths = NoteImageStorageManager.extractImagePaths(note)
        for (raw in imagePaths) {
            val clean = NoteImageStorageManager.normalizeLocalPath(raw)
            if (clean.isBlank() ||
                clean.startsWith("http://") ||
                clean.startsWith("https://") ||
                clean.startsWith("content://")
            ) {
                continue
            }
            val file = File(clean)
            if (!file.exists() || !file.isFile || file.length() <= 0L) {
                return true
            }
        }
        val audioClean = NoteImageStorageManager.normalizeLocalPath(note.audioFilePath)
        if (audioClean.isNotBlank() &&
            !audioClean.startsWith("content://") &&
            !audioClean.startsWith("http://") &&
            !audioClean.startsWith("https://")
        ) {
            val audioFile = File(audioClean)
            if (!audioFile.exists() || audioFile.length() <= 0L) {
                return true
            }
        }
        return false
    }

    private fun buildHeavyNoteZipBundle(context: Context, note: NoteEntity): File? {
        val syncId = note.syncId.trim()
        if (syncId.isEmpty()) return null
        val tempZip = File(context.cacheDir, "heavy_note_${syncId.take(12)}_${UUID.randomUUID()}.zip")
        return try {
            val imagePathMap = JSONObject()
            val filesToPack = mutableListOf<Pair<String, File>>()

            NoteImageStorageManager.extractImagePaths(note).forEachIndexed { idx, rawPath ->
                val clean = NoteImageStorageManager.normalizeLocalPath(rawPath)
                if (clean.isNotBlank() &&
                    !clean.startsWith("http://") &&
                    !clean.startsWith("https://") &&
                    !clean.startsWith("content://")
                ) {
                    val file = File(clean)
                    if (file.exists() && file.isFile && file.length() > 0L) {
                        val safeName = sanitizeZipFileName(file.name, "img_$idx.jpg")
                        val entryName = "images/${idx}_$safeName"
                        imagePathMap.put(rawPath, entryName)
                        filesToPack.add(entryName to file)
                    }
                }
            }

            var audioOriginalPath = ""
            var audioEntryName = ""
            val cleanAudio = NoteImageStorageManager.normalizeLocalPath(note.audioFilePath)
            if (cleanAudio.isNotBlank() &&
                !cleanAudio.startsWith("content://") &&
                AudioCloudPolicy.canStoreNoteAudioInCloud(note)
            ) {
                val audioFile = File(cleanAudio)
                if (audioFile.exists() && audioFile.isFile && audioFile.length() in 1L..MAX_AUDIO_BUNDLE_BYTES) {
                    audioOriginalPath = note.audioFilePath
                    audioEntryName = "audio/${sanitizeZipFileName(audioFile.name, "voice.wav")}"
                    filesToPack.add(audioEntryName to audioFile)
                }
            }

            val manifest = JSONObject().apply {
                put("schemaVersion", 1)
                put("syncId", syncId)
                put("images", imagePathMap)
                if (audioEntryName.isNotEmpty()) {
                    put("audioOriginalPath", audioOriginalPath)
                    put("audioEntry", audioEntryName)
                }
            }

            val noteJson = LocalDeviceStorageManager.noteToJson(note).toString()

            ZipOutputStream(BufferedOutputStream(FileOutputStream(tempZip))).use { zos ->
                zos.putNextEntry(ZipEntry(ZIP_ENTRY_NOTE_JSON))
                zos.write(noteJson.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry(ZIP_ENTRY_MANIFEST_JSON))
                zos.write(manifest.toString().toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                val buf = ByteArray(16 * 1024)
                filesToPack.forEach { (entryName, file) ->
                    zos.putNextEntry(ZipEntry(entryName))
                    BufferedInputStream(FileInputStream(file)).use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            zos.write(buf, 0, read)
                        }
                    }
                    zos.closeEntry()
                }
            }
            tempZip.takeIf { it.exists() && it.length() > 0L }
        } catch (_: Exception) {
            runCatching { tempZip.delete() }
            null
        }
    }

    private fun unpackHeavyNoteZipBundle(context: Context, zipFile: File): NoteEntity? {
        if (!zipFile.exists() || zipFile.length() <= 0L) return null
        return runCatching {
            ZipFile(zipFile).use { zip ->
                val noteEntry = zip.getEntry(ZIP_ENTRY_NOTE_JSON) ?: return null
                val noteText = zip.getInputStream(noteEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val baseNote = LocalDeviceStorageManager.jsonToNote(JSONObject(noteText))

                val manifestEntry = zip.getEntry(ZIP_ENTRY_MANIFEST_JSON)
                val manifest = if (manifestEntry != null) {
                    val mText = zip.getInputStream(manifestEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    JSONObject(mText)
                } else {
                    null
                }

                var updatedContent = baseNote.content
                var updatedPagesJson = baseNote.pagesJson
                var updatedAudioPath = baseNote.audioFilePath

                val imagesDir = NoteImageStorageManager.imagesDir(context)
                val imagesMap = manifest?.optJSONObject("images")
                if (imagesMap != null) {
                    val keys = imagesMap.keys()
                    while (keys.hasNext()) {
                        val originalPath = keys.next()
                        val entryName = imagesMap.optString(originalPath, "").trim()
                        if (entryName.isEmpty()) continue
                        val entry = zip.getEntry(entryName) ?: continue

                        val targetFile = resolveSafeRestoredAssetFile(
                            targetDir = imagesDir,
                            preferredName = sanitizeZipFileName(File(entryName).name, "restored_img.jpg")
                        )
                        zip.getInputStream(entry).use { input ->
                            FileOutputStream(targetFile).use { out ->
                                input.copyTo(out)
                            }
                        }
                        if (targetFile.exists() && targetFile.length() > 0L) {
                            updatedContent = updatedContent.replace(originalPath, targetFile.absolutePath)
                            updatedPagesJson = updatedPagesJson.replace(originalPath, targetFile.absolutePath)
                        }
                    }
                }

                val audioEntryName = manifest?.optString("audioEntry", "")?.trim().orEmpty()
                if (audioEntryName.isNotEmpty()) {
                    val audioEntry = zip.getEntry(audioEntryName)
                    if (audioEntry != null) {
                        val audioDir = AudioStorageManager.audioDir(context)
                        val targetAudio = resolveSafeRestoredAssetFile(
                            targetDir = audioDir,
                            preferredName = sanitizeZipFileName(File(audioEntryName).name, "restored_audio.wav")
                        )
                        zip.getInputStream(audioEntry).use { input ->
                            FileOutputStream(targetAudio).use { out ->
                                input.copyTo(out)
                            }
                        }
                        if (targetAudio.exists() && targetAudio.length() > 0L) {
                            updatedAudioPath = targetAudio.absolutePath
                        }
                    }
                }

                baseNote.copy(
                    content = updatedContent,
                    pagesJson = updatedPagesJson,
                    audioFilePath = updatedAudioPath
                )
            }
        }.getOrNull()
    }

    private fun resolveSafeRestoredAssetFile(targetDir: File, preferredName: String): File {
        val cleanName = preferredName.ifBlank { "asset_${UUID.randomUUID().toString().take(8)}" }
        val candidate = File(targetDir, cleanName)
        if (candidate.canonicalPath.startsWith(targetDir.canonicalPath)) {
            return candidate
        }
        return File(targetDir, "restored_${UUID.randomUUID().toString().take(8)}")
    }

    private fun sanitizeZipFileName(raw: String, fallback: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
            .trim('_')
            .take(72)
        return base.ifBlank { fallback }
    }

    internal fun buildDriveBundleFileName(note: NoteEntity): String {
        val safeTitle = note.title
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .trim()
            .ifBlank { "FluffyNote" }
            .take(64)
        val shortId = note.syncId.replace("-", "").take(8).ifBlank { "note" }
        return "${safeTitle}__${shortId}.fluffynote.zip"
    }

    private fun loadSyncedNotesLocked(prefs: SharedPreferences): Map<String, SyncedHeavyNoteRecord> {
        val raw = prefs.getString(KEY_SYNCED_NOTES_JSON, null)?.takeIf { it.isNotBlank() } ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val syncId = keys.next()
                    val item = root.optJSONObject(syncId) ?: continue
                    val fileId = item.optString("driveFileId", "").trim()
                    if (fileId.isEmpty()) continue
                    put(
                        syncId,
                        SyncedHeavyNoteRecord(
                            syncId = syncId,
                            driveFileId = fileId,
                            syncedUpdatedAt = item.optLong("syncedUpdatedAt", 0L),
                            sizeBytes = item.optLong("sizeBytes", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveSyncedNotesLocked(prefs: SharedPreferences, map: Map<String, SyncedHeavyNoteRecord>) {
        val root = JSONObject()
        map.forEach { (syncId, record) ->
            root.put(
                syncId,
                JSONObject().apply {
                    put("driveFileId", record.driveFileId)
                    put("syncedUpdatedAt", record.syncedUpdatedAt)
                    put("sizeBytes", record.sizeBytes)
                }
            )
        }
        prefs.edit().putString(KEY_SYNCED_NOTES_JSON, root.toString()).apply()
    }

    private fun loadPendingDeletesLocked(prefs: SharedPreferences): Map<String, String> {
        val raw = prefs.getString(KEY_PENDING_DELETES_JSON, null)?.takeIf { it.isNotBlank() } ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val syncId = keys.next()
                    put(syncId, root.optString(syncId, ""))
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun savePendingDeletesLocked(prefs: SharedPreferences, map: Map<String, String>) {
        if (map.isEmpty()) {
            prefs.edit().remove(KEY_PENDING_DELETES_JSON).apply()
            return
        }
        val root = JSONObject()
        map.forEach { (syncId, fileId) ->
            root.put(syncId, fileId)
        }
        prefs.edit().putString(KEY_PENDING_DELETES_JSON, root.toString()).apply()
    }

    private fun loadStringSetLocked(prefs: SharedPreferences, key: String): Set<String> {
        val raw = prefs.getString(key, null)?.takeIf { it.isNotBlank() } ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }.getOrDefault(emptySet())
    }

    private fun saveStringSetLocked(prefs: SharedPreferences, key: String, values: Set<String>) {
        if (values.isEmpty()) {
            prefs.edit().remove(key).apply()
            return
        }
        val arr = JSONArray()
        values.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
