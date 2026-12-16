package com.example.data.repository

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class GoogleDriveBackupUiState(
    val autoBackupEnabled: Boolean = false,
    val isAuthorized: Boolean = false,
    val needsConsent: Boolean = false,
    val isBusy: Boolean = false,
    val isRestoring: Boolean = false,
    val lastBackupAt: Long = 0L,
    val lastBackupSizeBytes: Long = 0L,
    val lastError: String? = null,
    val linkedAccountEmail: String? = null,
    val disabledProjectUrl: String? = null
)

data class LocalFileBackupUiState(
    val isExporting: Boolean = false,
    val isImporting: Boolean = false,
    val lastBackupAt: Long = 0L,
    val lastBackupSizeBytes: Long = 0L,
    val lastRestoreAt: Long = 0L,
    val lastError: String? = null
)

sealed interface DriveTokenResult {
    data class Authorized(
        val accessToken: String,
        val accountEmail: String? = null
    ) : DriveTokenResult
    data class NeedsConsent(val pendingIntent: PendingIntent) : DriveTokenResult
    data class Failed(val message: String) : DriveTokenResult
}

class DriveUnauthorizedException(message: String) : Exception(message)

class DriveApiDisabledException(
    val projectIdOrNumber: String?,
    val activationUrl: String?,
    message: String
) : Exception(message)

data class DriveBackupFileInfo(
    val fileId: String,
    val modifiedTimeMs: Long,
    val sizeBytes: Long
)

data class DriveScannerFileInfo(
    val fileId: String,
    val name: String,
    val docId: String,
    val modifiedTimeMs: Long,
    val sizeBytes: Long,
    val updatedAtMs: Long = 0L
)

object GoogleDriveBackupRepository {

    const val DRIVE_APP_DATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    const val BACKUP_FILE_NAME = "fluffy_full_backup.json"
    const val APP_PROP_FLUFFY_TYPE = "fluffyType"
    const val APP_PROP_TYPE_SCANNER_DOC = "scanner_doc"
    const val APP_PROP_TYPE_HEAVY_NOTE = "heavy_note"
    const val APP_PROP_DOC_ID = "fluffyDocId"
    const val APP_PROP_UPDATED_AT = "fluffyUpdatedAt"

    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"

    private const val PREF_AUTO_BACKUP_ENABLED = "drive_auto_backup_enabled"
    private const val PREF_IS_AUTHORIZED = "drive_is_authorized"
    private const val PREF_NEEDS_CONSENT = "drive_needs_consent"
    private const val PREF_LAST_BACKUP_AT = "drive_last_backup_at"
    private const val PREF_LAST_BACKUP_SIZE = "drive_last_backup_size_bytes"
    private const val PREF_LAST_ERROR = "drive_last_error"
    private const val PREF_LINKED_ACCOUNT_EMAIL = "drive_linked_account_email"
    private const val PREF_LOCAL_LAST_BACKUP_AT = "local_file_last_backup_at"
    private const val PREF_LOCAL_LAST_BACKUP_SIZE = "local_file_last_backup_size_bytes"
    private const val PREF_LOCAL_LAST_RESTORE_AT = "local_file_last_restore_at"
    private const val PREF_LOCAL_LAST_ERROR = "local_file_last_error"

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val pdfMediaType = "application/pdf".toMediaType()
    private val zipMediaType = "application/zip".toMediaType()
    private val multipartRelatedMediaType = "multipart/related".toMediaType()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    internal var clientOverride: OkHttpClient? = null

    private val activeClient: OkHttpClient
        get() = clientOverride ?: httpClient

    fun isAutoBackupEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(PREF_AUTO_BACKUP_ENABLED, false)

    fun isAutoBackupActive(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(PREF_AUTO_BACKUP_ENABLED, false) &&
            prefs.getBoolean(PREF_IS_AUTHORIZED, false)

    fun loadStatusFromPrefs(prefs: SharedPreferences): GoogleDriveBackupUiState {
        return GoogleDriveBackupUiState(
            autoBackupEnabled = prefs.getBoolean(PREF_AUTO_BACKUP_ENABLED, false),
            isAuthorized = prefs.getBoolean(PREF_IS_AUTHORIZED, false),
            needsConsent = prefs.getBoolean(PREF_NEEDS_CONSENT, false),
            isBusy = false,
            isRestoring = false,
            lastBackupAt = prefs.getLong(PREF_LAST_BACKUP_AT, 0L).coerceAtLeast(0L),
            lastBackupSizeBytes = prefs.getLong(PREF_LAST_BACKUP_SIZE, 0L).coerceAtLeast(0L),
            lastError = prefs.getString(PREF_LAST_ERROR, null)?.takeIf { it.isNotBlank() },
            linkedAccountEmail = prefs.getString(PREF_LINKED_ACCOUNT_EMAIL, null)?.takeIf { it.isNotBlank() }
        )
    }

    fun saveStatusToPrefs(prefs: SharedPreferences, state: GoogleDriveBackupUiState) {
        prefs.edit().apply {
            putBoolean(PREF_AUTO_BACKUP_ENABLED, state.autoBackupEnabled)
            putBoolean(PREF_IS_AUTHORIZED, state.isAuthorized)
            putBoolean(PREF_NEEDS_CONSENT, state.needsConsent)
            putLong(PREF_LAST_BACKUP_AT, state.lastBackupAt.coerceAtLeast(0L))
            putLong(PREF_LAST_BACKUP_SIZE, state.lastBackupSizeBytes.coerceAtLeast(0L))
            if (state.lastError.isNullOrBlank()) {
                remove(PREF_LAST_ERROR)
            } else {
                putString(PREF_LAST_ERROR, state.lastError)
            }
            if (state.linkedAccountEmail.isNullOrBlank()) {
                remove(PREF_LINKED_ACCOUNT_EMAIL)
            } else {
                putString(PREF_LINKED_ACCOUNT_EMAIL, state.linkedAccountEmail.trim())
            }
        }.apply()
    }

    fun clearAccountDrivePrefs(prefs: SharedPreferences) {
        prefs.edit().apply {
            remove(PREF_AUTO_BACKUP_ENABLED)
            remove(PREF_IS_AUTHORIZED)
            remove(PREF_NEEDS_CONSENT)
            remove(PREF_LAST_BACKUP_AT)
            remove(PREF_LAST_BACKUP_SIZE)
            remove(PREF_LAST_ERROR)
            remove(PREF_LINKED_ACCOUNT_EMAIL)
        }.apply()
    }

    fun loadLocalBackupStatusFromPrefs(prefs: SharedPreferences): LocalFileBackupUiState {
        return LocalFileBackupUiState(
            isExporting = false,
            isImporting = false,
            lastBackupAt = prefs.getLong(PREF_LOCAL_LAST_BACKUP_AT, 0L).coerceAtLeast(0L),
            lastBackupSizeBytes = prefs.getLong(PREF_LOCAL_LAST_BACKUP_SIZE, 0L).coerceAtLeast(0L),
            lastRestoreAt = prefs.getLong(PREF_LOCAL_LAST_RESTORE_AT, 0L).coerceAtLeast(0L),
            lastError = prefs.getString(PREF_LOCAL_LAST_ERROR, null)?.takeIf { it.isNotBlank() }
        )
    }

    fun saveLocalBackupStatusToPrefs(prefs: SharedPreferences, state: LocalFileBackupUiState) {
        prefs.edit().apply {
            putLong(PREF_LOCAL_LAST_BACKUP_AT, state.lastBackupAt.coerceAtLeast(0L))
            putLong(PREF_LOCAL_LAST_BACKUP_SIZE, state.lastBackupSizeBytes.coerceAtLeast(0L))
            putLong(PREF_LOCAL_LAST_RESTORE_AT, state.lastRestoreAt.coerceAtLeast(0L))
            if (state.lastError.isNullOrBlank()) {
                remove(PREF_LOCAL_LAST_ERROR)
            } else {
                putString(PREF_LOCAL_LAST_ERROR, state.lastError)
            }
        }.apply()
    }

    suspend fun requestSilentAccessToken(
        context: Context,
        accountEmail: String? = null
    ): DriveTokenResult {
        return try {
            val requestBuilder = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_APP_DATA_SCOPE)))
            val cleanEmail = accountEmail?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanEmail != null) {
                requestBuilder.setAccount(Account(cleanEmail, "com.google"))
            }
            val result = Identity.getAuthorizationClient(context.applicationContext)
                .authorize(requestBuilder.build())
                .await()
            val pendingIntent = result.pendingIntent
            if (result.hasResolution() && pendingIntent != null) {
                DriveTokenResult.NeedsConsent(pendingIntent)
            } else {
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    val resolvedEmail = result.toGoogleSignInAccount()?.email?.takeIf { it.isNotBlank() }
                        ?: cleanEmail
                    DriveTokenResult.Authorized(token, resolvedEmail)
                } else {
                    DriveTokenResult.Failed("Google Drive did not return an access token")
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            DriveTokenResult.Failed(e.localizedMessage ?: "Google Drive authorization error")
        }
    }

    fun extractTokenFromIntent(context: Context, data: Intent): Result<String> {
        return extractAuthDetailsFromIntent(context, data).map { it.first }
    }

    fun extractAuthDetailsFromIntent(context: Context, data: Intent): Result<Pair<String, String?>> {
        return runCatching {
            val result = Identity.getAuthorizationClient(context.applicationContext)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken?.takeIf { it.isNotBlank() }
                ?: error("Google Drive access token missing from authorization response")
            val email = result.toGoogleSignInAccount()?.email?.takeIf { it.isNotBlank() }
            token to email
        }
    }

    suspend fun clearCachedAccessToken(context: Context, accessToken: String) = withContext(Dispatchers.IO) {
        val clean = accessToken.trim()
        if (clean.isEmpty()) return@withContext
        try {
            GoogleAuthUtil.clearToken(context.applicationContext, clean)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
        }
    }

    suspend fun findLatestBackup(accessToken: String): Result<DriveBackupFileInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = DRIVE_FILES_URL.toHttpUrl().newBuilder()
                    .addQueryParameter("spaces", "appDataFolder")
                    .addQueryParameter("q", "name = '$BACKUP_FILE_NAME' and trashed = false")
                    .addQueryParameter("fields", "files(id,name,modifiedTime,size)")
                    .addQueryParameter("orderBy", "modifiedTime desc")
                    .addQueryParameter("pageSize", "5")
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()

                activeClient.newCall(request).execute().use { response ->
                    val bodyText = response.body?.string().orEmpty()
                    throwIfHttpError(response.code, response.message, bodyText)
                    val root = JSONObject(bodyText)
                    val files = root.optJSONArray("files")
                    if (files == null || files.length() == 0) {
                        return@runCatching null
                    }
                    val first = files.optJSONObject(0) ?: return@runCatching null
                    parseDriveFileInfo(first)
                }
            }
        }

    suspend fun uploadBackupJson(
        accessToken: String,
        jsonContent: String
    ): Result<DriveBackupFileInfo> = withContext(Dispatchers.IO) {
        val existingResult = findLatestBackup(accessToken)
        if (existingResult.isFailure) {
            return@withContext Result.failure(
                existingResult.exceptionOrNull() ?: IllegalStateException("Unable to inspect Drive appDataFolder")
            )
        }
        val existingId = existingResult.getOrNull()?.fileId?.takeIf { it.isNotBlank() }

        runCatching {
            val metadata = JSONObject().apply {
                put("name", BACKUP_FILE_NAME)
                put("mimeType", "application/json")
                if (existingId == null) {
                    put("parents", org.json.JSONArray().put("appDataFolder"))
                }
            }.toString()

            val multipartBody = MultipartBody.Builder()
                .setType(multipartRelatedMediaType)
                .addPart(metadata.toRequestBody(jsonMediaType))
                .addPart(jsonContent.toRequestBody(jsonMediaType))
                .build()

            val targetUrl = if (existingId == null) {
                DRIVE_UPLOAD_URL.toHttpUrl().newBuilder()
                    .addQueryParameter("uploadType", "multipart")
                    .addQueryParameter("fields", "id,modifiedTime,size")
                    .build()
            } else {
                "$DRIVE_UPLOAD_URL/$existingId".toHttpUrl().newBuilder()
                    .addQueryParameter("uploadType", "multipart")
                    .addQueryParameter("fields", "id,modifiedTime,size")
                    .build()
            }

            val requestBuilder = Request.Builder()
                .url(targetUrl)
                .header("Authorization", "Bearer $accessToken")

            val request = if (existingId == null) {
                requestBuilder.post(multipartBody).build()
            } else {
                requestBuilder.patch(multipartBody).build()
            }

            activeClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                throwIfHttpError(response.code, response.message, bodyText)
                val obj = JSONObject(bodyText)
                val parsed = parseDriveFileInfo(obj)
                parsed.copy(
                    sizeBytes = parsed.sizeBytes.takeIf { it > 0L }
                        ?: jsonContent.toByteArray(Charsets.UTF_8).size.toLong(),
                    modifiedTimeMs = parsed.modifiedTimeMs.takeIf { it > 0L }
                        ?: System.currentTimeMillis()
                )
            }
        }
    }

    suspend fun downloadBackupJson(
        accessToken: String,
        fileId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = fileId.trim()
            require(cleanId.isNotEmpty()) { "Backup file ID is empty" }
            val url = "$DRIVE_FILES_URL/$cleanId".toHttpUrl().newBuilder()
                .addQueryParameter("alt", "media")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            activeClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                throwIfHttpError(response.code, response.message, bodyText)
                bodyText
            }
        }
    }

    suspend fun listScannerFiles(accessToken: String): Result<List<DriveScannerFileInfo>> =
        listAppPropertyFilesByType(accessToken, APP_PROP_TYPE_SCANNER_DOC)

    suspend fun listHeavyNoteFiles(accessToken: String): Result<List<DriveScannerFileInfo>> =
        listAppPropertyFilesByType(accessToken, APP_PROP_TYPE_HEAVY_NOTE)

    private suspend fun listAppPropertyFilesByType(
        accessToken: String,
        fluffyType: String
    ): Result<List<DriveScannerFileInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val escapedType = escapeDriveQueryValue(fluffyType)
            val results = mutableListOf<DriveScannerFileInfo>()
            var pageToken: String? = null
            do {
                val urlBuilder = DRIVE_FILES_URL.toHttpUrl().newBuilder()
                    .addQueryParameter("spaces", "appDataFolder")
                    .addQueryParameter(
                        "q",
                        "appProperties has { key='$APP_PROP_FLUFFY_TYPE' and value='$escapedType' } and trashed = false"
                    )
                    .addQueryParameter("fields", "nextPageToken,files(id,name,modifiedTime,size,appProperties)")
                    .addQueryParameter("pageSize", "200")
                if (!pageToken.isNullOrBlank()) {
                    urlBuilder.addQueryParameter("pageToken", pageToken)
                }
                val request = Request.Builder()
                    .url(urlBuilder.build())
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()

                activeClient.newCall(request).execute().use { response ->
                    val bodyText = response.body?.string().orEmpty()
                    throwIfHttpError(response.code, response.message, bodyText)
                    val root = JSONObject(bodyText)
                    val files = root.optJSONArray("files")
                    if (files != null) {
                        for (i in 0 until files.length()) {
                            val obj = files.optJSONObject(i) ?: continue
                            val itemType = obj.optJSONObject("appProperties")
                                ?.optString(APP_PROP_FLUFFY_TYPE, "")
                                ?.trim()
                                .orEmpty()
                            if (itemType.isNotEmpty() && itemType != fluffyType) continue
                            parseDriveScannerFileInfo(obj)?.let { results.add(it) }
                        }
                    }
                    pageToken = root.optString("nextPageToken", "").takeIf { it.isNotBlank() }
                }
            } while (pageToken != null)
            results
        }
    }

    suspend fun findScannerFilesByDocId(
        accessToken: String,
        docId: String
    ): Result<List<DriveScannerFileInfo>> =
        findAppPropertyFilesByDocId(accessToken, docId, APP_PROP_TYPE_SCANNER_DOC)

    suspend fun findHeavyNoteFilesBySyncId(
        accessToken: String,
        syncId: String
    ): Result<List<DriveScannerFileInfo>> =
        findAppPropertyFilesByDocId(accessToken, syncId, APP_PROP_TYPE_HEAVY_NOTE)

    private suspend fun findAppPropertyFilesByDocId(
        accessToken: String,
        docId: String,
        fluffyType: String
    ): Result<List<DriveScannerFileInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanDocId = docId.trim()
            if (cleanDocId.isEmpty()) return@runCatching emptyList()
            val escaped = escapeDriveQueryValue(cleanDocId)
            val escapedType = escapeDriveQueryValue(fluffyType)
            val url = DRIVE_FILES_URL.toHttpUrl().newBuilder()
                .addQueryParameter("spaces", "appDataFolder")
                .addQueryParameter(
                    "q",
                    "appProperties has { key='$APP_PROP_FLUFFY_TYPE' and value='$escapedType' } and appProperties has { key='$APP_PROP_DOC_ID' and value='$escaped' } and trashed = false"
                )
                .addQueryParameter("fields", "files(id,name,modifiedTime,size,appProperties)")
                .addQueryParameter("pageSize", "20")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            activeClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                throwIfHttpError(response.code, response.message, bodyText)
                val root = JSONObject(bodyText)
                val files = root.optJSONArray("files") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until files.length()) {
                        val obj = files.optJSONObject(i) ?: continue
                        val itemType = obj.optJSONObject("appProperties")
                            ?.optString(APP_PROP_FLUFFY_TYPE, "")
                            ?.trim()
                            .orEmpty()
                        if (itemType.isNotEmpty() && itemType != fluffyType) continue
                        parseDriveScannerFileInfo(obj)?.let(::add)
                    }
                }
            }
        }
    }

    suspend fun uploadScannerPdf(
        accessToken: String,
        docId: String,
        driveFileName: String,
        pdfFile: File,
        updatedAtMs: Long,
        existingFileId: String? = null
    ): Result<DriveScannerFileInfo> = uploadAppPropertyFile(
        accessToken = accessToken,
        fluffyType = APP_PROP_TYPE_SCANNER_DOC,
        docId = docId,
        driveFileName = driveFileName,
        mimeType = "application/pdf",
        mediaType = pdfMediaType,
        payloadFile = pdfFile,
        updatedAtMs = updatedAtMs,
        existingFileId = existingFileId
    )

    suspend fun uploadHeavyNoteBundle(
        accessToken: String,
        syncId: String,
        driveFileName: String,
        zipFile: File,
        updatedAtMs: Long,
        existingFileId: String? = null
    ): Result<DriveScannerFileInfo> = uploadAppPropertyFile(
        accessToken = accessToken,
        fluffyType = APP_PROP_TYPE_HEAVY_NOTE,
        docId = syncId,
        driveFileName = driveFileName,
        mimeType = "application/zip",
        mediaType = zipMediaType,
        payloadFile = zipFile,
        updatedAtMs = updatedAtMs,
        existingFileId = existingFileId
    )

    private suspend fun uploadAppPropertyFile(
        accessToken: String,
        fluffyType: String,
        docId: String,
        driveFileName: String,
        mimeType: String,
        mediaType: okhttp3.MediaType,
        payloadFile: File,
        updatedAtMs: Long,
        existingFileId: String? = null
    ): Result<DriveScannerFileInfo> = withContext(Dispatchers.IO) {
        runCatching {
            require(docId.isNotBlank()) { "Drive item docId cannot be blank" }
            require(payloadFile.exists() && payloadFile.length() > 0L) { "Upload payload file is missing or empty" }
            val cleanExistingId = existingFileId?.trim()?.takeIf { it.isNotEmpty() }

            suspend fun executeUpload(targetFileId: String?): Pair<Int, String> {
                val appProps = JSONObject().apply {
                    put(APP_PROP_FLUFFY_TYPE, fluffyType)
                    put(APP_PROP_DOC_ID, docId)
                    put(APP_PROP_UPDATED_AT, updatedAtMs.toString())
                }
                val metadata = JSONObject().apply {
                    put("name", driveFileName)
                    put("mimeType", mimeType)
                    put("appProperties", appProps)
                    if (targetFileId == null) {
                        put("parents", JSONArray().put("appDataFolder"))
                    }
                }.toString()

                val multipartBody = MultipartBody.Builder()
                    .setType(multipartRelatedMediaType)
                    .addPart(metadata.toRequestBody(jsonMediaType))
                    .addPart(payloadFile.asRequestBody(mediaType))
                    .build()

                val url = if (targetFileId == null) {
                    DRIVE_UPLOAD_URL.toHttpUrl().newBuilder()
                        .addQueryParameter("uploadType", "multipart")
                        .addQueryParameter("fields", "id,name,modifiedTime,size,appProperties")
                        .build()
                } else {
                    "$DRIVE_UPLOAD_URL/$targetFileId".toHttpUrl().newBuilder()
                        .addQueryParameter("uploadType", "multipart")
                        .addQueryParameter("fields", "id,name,modifiedTime,size,appProperties")
                        .build()
                }

                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $accessToken")
                val request = if (targetFileId == null) {
                    reqBuilder.post(multipartBody).build()
                } else {
                    reqBuilder.patch(multipartBody).build()
                }

                return activeClient.newCall(request).execute().use { response ->
                    response.code to response.body?.string().orEmpty()
                }
            }

            var (code, bodyText) = executeUpload(cleanExistingId)
            if (code == 404 && cleanExistingId != null) {
                val retry = executeUpload(null)
                code = retry.first
                bodyText = retry.second
            }
            if (code !in 200..299) {
                throwIfHttpError(code, "HTTP $code", bodyText)
            }

            val obj = JSONObject(bodyText)
            val parsed = parseDriveScannerFileInfo(obj)
                ?: DriveScannerFileInfo(
                    fileId = obj.optString("id", ""),
                    name = obj.optString("name", driveFileName),
                    docId = docId,
                    modifiedTimeMs = System.currentTimeMillis(),
                    sizeBytes = payloadFile.length(),
                    updatedAtMs = updatedAtMs
                )
            parsed.copy(
                docId = parsed.docId.ifBlank { docId },
                sizeBytes = parsed.sizeBytes.takeIf { it > 0L } ?: payloadFile.length(),
                modifiedTimeMs = parsed.modifiedTimeMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                updatedAtMs = parsed.updatedAtMs.takeIf { it > 0L } ?: updatedAtMs
            )
        }
    }

    suspend fun deleteFile(
        accessToken: String,
        fileId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = fileId.trim()
            if (cleanId.isEmpty()) return@runCatching
            val url = "$DRIVE_FILES_URL/$cleanId".toHttpUrl()
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()

            activeClient.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@runCatching
                }
                val bodyText = response.body?.string().orEmpty()
                throwIfHttpError(response.code, response.message, bodyText)
            }
        }
    }

    suspend fun downloadFileToDest(
        accessToken: String,
        fileId: String,
        destFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = fileId.trim()
            require(cleanId.isNotEmpty()) { "Drive file ID is empty" }
            destFile.parentFile?.mkdirs()
            val url = "$DRIVE_FILES_URL/$cleanId".toHttpUrl().newBuilder()
                .addQueryParameter("alt", "media")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            val tempFile = File(destFile.parentFile, "${destFile.name}.part")
            try {
                activeClient.newCall(request).execute().use { response ->
                    if (response.code !in 200..299) {
                        val bodyText = response.body?.string().orEmpty()
                        throwIfHttpError(response.code, response.message, bodyText)
                    }
                    val body = response.body ?: error("Empty Drive download body")
                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
                if (destFile.exists()) destFile.delete()
                if (!tempFile.renameTo(destFile)) {
                    tempFile.copyTo(destFile, overwrite = true)
                    tempFile.delete()
                }
                destFile
            } catch (e: Exception) {
                runCatching { tempFile.delete() }
                throw e
            }
        }
    }

    private fun throwIfHttpError(code: Int, message: String, bodyText: String) {
        if (code == 401) {
            throw DriveUnauthorizedException(extractDriveErrorMessage(bodyText) ?: "Unauthorized (HTTP 401)")
        }
        if (code == 403) {
            val detail = extractDriveErrorMessage(bodyText) ?: message.ifBlank { "HTTP 403" }
            val (projectIdOrNumber, activationUrl) = parseDriveApiDisabledInfo(bodyText)
            val isDisabledError = projectIdOrNumber != null ||
                activationUrl != null ||
                detail.contains("has not been used in project", ignoreCase = true) ||
                detail.contains("it is disabled", ignoreCase = true) ||
                bodyText.contains("accessNotConfigured", ignoreCase = true) ||
                bodyText.contains("SERVICE_DISABLED", ignoreCase = true)
            if (isDisabledError) {
                throw DriveApiDisabledException(
                    projectIdOrNumber = projectIdOrNumber,
                    activationUrl = activationUrl ?: projectIdOrNumber?.let {
                        "https://console.developers.google.com/apis/api/drive.googleapis.com/overview?project=$it"
                    },
                    message = detail
                )
            }
            throw IllegalStateException("Drive API error (403): $detail")
        }
        if (code !in 200..299) {
            val detail = extractDriveErrorMessage(bodyText) ?: message.ifBlank { "HTTP $code" }
            throw IllegalStateException("Drive API error ($code): $detail")
        }
    }

    internal fun parseDriveApiDisabledInfo(bodyText: String): Pair<String?, String?> {
        if (bodyText.isBlank()) return null to null
        val jsonInfo = runCatching {
            val errObj = JSONObject(bodyText).optJSONObject("error")
            val msg = errObj?.optString("message").orEmpty()
            var projectRef: String? = null
            var activationUrl: String? = null

            val details = errObj?.optJSONArray("details")
            if (details != null) {
                for (i in 0 until details.length()) {
                    val item = details.optJSONObject(i) ?: continue
                    val meta = item.optJSONObject("metadata") ?: continue
                    if (projectRef == null) {
                        projectRef = meta.optString("consumer")
                            .removePrefix("projects/")
                            .trim()
                            .takeIf { it.isNotEmpty() }
                            ?: meta.optString("containerInfo").trim().takeIf { it.isNotEmpty() }
                    }
                    if (activationUrl == null) {
                        activationUrl = meta.optString("activationUrl").trim().takeIf { it.isNotEmpty() }
                    }
                }
            }
            if (projectRef == null) {
                val match = Regex("""project\s+([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE).find(msg)
                projectRef = match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            }
            if (activationUrl == null) {
                val urlMatch = Regex("""https://console\.developers\.google\.com/[^\s,"']+""").find(msg)
                activationUrl = urlMatch?.value?.trim()?.takeIf { it.isNotEmpty() }
            }
            projectRef to activationUrl
        }.getOrNull()
        if (jsonInfo != null && (jsonInfo.first != null || jsonInfo.second != null)) {
            return jsonInfo
        }
        val projectMatch = Regex("""project\s+([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE).find(bodyText)
        val urlMatch = Regex("""https://console\.developers\.google\.com/[^\s,"']+""").find(bodyText)
        return projectMatch?.groupValues?.getOrNull(1) to urlMatch?.value
    }

    private fun extractDriveErrorMessage(bodyText: String): String? {
        if (bodyText.isBlank()) return null
        return runCatching {
            val obj = JSONObject(bodyText)
            obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun parseDriveFileInfo(obj: JSONObject): DriveBackupFileInfo {
        val id = obj.optString("id", "")
        val modifiedStr = obj.optString("modifiedTime", "")
        val sizeStr = obj.optString("size", "0")
        val sizeBytes = sizeStr.toLongOrNull() ?: obj.optLong("size", 0L)
        return DriveBackupFileInfo(
            fileId = id,
            modifiedTimeMs = parseRfc3339Millis(modifiedStr),
            sizeBytes = sizeBytes.coerceAtLeast(0L)
        )
    }

    private fun parseDriveScannerFileInfo(obj: JSONObject): DriveScannerFileInfo? {
        val id = obj.optString("id", "").trim()
        if (id.isEmpty()) return null
        val appProps = obj.optJSONObject("appProperties")
        val docId = appProps?.optString(APP_PROP_DOC_ID, "")?.trim().orEmpty()
        val updatedAtMs = appProps?.optString(APP_PROP_UPDATED_AT, "")?.toLongOrNull() ?: 0L
        val modifiedStr = obj.optString("modifiedTime", "")
        val sizeStr = obj.optString("size", "0")
        val sizeBytes = sizeStr.toLongOrNull() ?: obj.optLong("size", 0L)
        return DriveScannerFileInfo(
            fileId = id,
            name = obj.optString("name", ""),
            docId = docId,
            modifiedTimeMs = parseRfc3339Millis(modifiedStr),
            sizeBytes = sizeBytes.coerceAtLeast(0L),
            updatedAtMs = updatedAtMs
        )
    }

    private fun escapeDriveQueryValue(raw: String): String =
        raw.replace("\\", "\\\\").replace("'", "\\'")

    internal fun parseRfc3339Millis(value: String): Long {
        val raw = value.trim()
        if (raw.isEmpty()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
            "yyyy-MM-dd'T'HH:mm:ssX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(raw)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }
}
