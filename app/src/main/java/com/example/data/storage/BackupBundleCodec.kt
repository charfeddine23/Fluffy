package com.example.data.storage

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Base64
import com.example.BuildConfig
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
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
    val rawFileBase64: String?,
    val noteMetaJson: String? = null
)

internal object BackupBundleCodec {

    const val ROOT_DIR = "fluffy_persistent_store"
    const val NOTES_DIR = "notes"
    const val SETTINGS_DIR = "settings"
    const val BACKUPS_DIR = "backups"

    private const val NOTES_SNAPSHOT_FILE = "notes_literal_snapshot.json"
    private const val SETTINGS_SNAPSHOT_FILE = "settings_literal.json"
    private const val FULL_BACKUP_FILE = "fluffy_full_backup.json"
    private const val MAX_INLINE_BACKUP_FILE_BYTES = 12L * 1024L * 1024L

    val fileWriteLock = Any()

    fun rootDir(context: Context): File =
        File(context.applicationContext.filesDir, ROOT_DIR).apply { if (!exists()) mkdirs() }

    fun subDir(context: Context, relative: String): File =
        File(rootDir(context), relative).apply { if (!exists()) mkdirs() }

    fun atomicWriteUtf8(target: File, content: String, syncFd: Boolean = true) {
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

    fun writeOnceUtf8(target: File, content: String) {
        if (target.exists()) return
        atomicWriteUtf8(target, content, syncFd = true)
    }

    fun computeSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun computeFileSha256(file: File): String {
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
            VaultDiskStorageManager.persistVaultEntityWriteOnce(context, item)
            val decrypted = VaultDiskStorageManager.decryptVaultItemFromStorage(context, item)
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
        runCatching {
            val legacyBackupFile = File(subDir(context, BACKUPS_DIR), FULL_BACKUP_FILE)
            if (legacyBackupFile.exists()) legacyBackupFile.delete()
        }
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

    fun settingsToJson(s: FluffySettingsSnapshot): JSONObject = JSONObject().apply {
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

    fun jsonToSettings(obj: JSONObject): FluffySettingsSnapshot {
        val dark = obj.optBoolean("isDarkMode", true)
        val arabic = obj.optBoolean("isArabic", true)
        val gridFlag = obj.optBoolean("isGridView", true)
        val notesMode = obj.optString("notesViewMode", if (gridFlag) "grid" else "list")
        val fabStyle = obj.optString("fabMenuStyle", "vertical_stack")
        return FluffySettingsSnapshot(
            isDarkMode = dark,
            isArabic = arabic,
            isGridView = gridFlag,
            isBiometricEnabled = obj.optBoolean("isBiometricEnabled", false),
            selectedCategory = obj.optString("selectedCategory", "ALL"),
            cloudSyncEnabled = obj.optBoolean("cloudSyncEnabled", true),
            selectedThemeId = obj.optString("selectedThemeId", if (dark) "ayu_dark" else "frosted_arctic_glass"),
            appLanguageCode = obj.optString("appLanguageCode", if (arabic) "ar" else "en"),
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

    fun noteToJson(n: NoteEntity): JSONObject = JSONObject().apply {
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

    fun jsonToNote(obj: JSONObject): NoteEntity = NoteEntity(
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

    fun vaultItemToJson(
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
        val metaJson = VaultDiskStorageManager.loadVaultNoteMetaJson(context, v.id)
        if (!metaJson.isNullOrBlank()) {
            put("noteMetaJson", metaJson)
        }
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

    fun jsonToVaultItem(obj: JSONObject): RestorableVaultItem {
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
        val noteMetaJson = obj.optString("noteMetaJson", "").ifBlank { null }
        return RestorableVaultItem(entity = entity, rawFileBase64 = b64, noteMetaJson = noteMetaJson)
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
