package com.example.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ReleaseUpdateInfo(
    val versionName: String,
    val remoteVersionCode: Int?,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val expectedSha256: String? = null
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val info: ReleaseUpdateInfo) : UpdateUiState
    data class Downloading(
        val info: ReleaseUpdateInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateUiState
    data class ReadyToInstall(val info: ReleaseUpdateInfo, val apkFile: File) : UpdateUiState
    data class NeedsInstallPermission(val info: ReleaseUpdateInfo, val apkFile: File) : UpdateUiState
    data class Error(
        val messageAr: String,
        val messageEn: String,
        val info: ReleaseUpdateInfo? = null
    ) : UpdateUiState
}

object AppUpdateManager {

    private const val GITHUB_LATEST_RELEASE_API =
        "https://api.github.com/repos/charfeddine23/Fluffy/releases/latest"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    sealed interface CheckResult {
        data class UpdateAvailable(val info: ReleaseUpdateInfo) : CheckResult
        data object AlreadyLatest : CheckResult
        data class Failure(val messageAr: String, val messageEn: String) : CheckResult
    }

    sealed interface ApkVerificationResult {
        data object Verified : ApkVerificationResult
        data class InvalidFile(val reason: String) : ApkVerificationResult
        data class ChecksumMismatch(val expected: String, val actual: String) : ApkVerificationResult
        data class SignatureMismatch(val reason: String) : ApkVerificationResult
        data object UnsignedApk : ApkVerificationResult
    }

    suspend fun checkForUpdate(): CheckResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(GITHUB_LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Fluffy-Android/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext CheckResult.AlreadyLatest
                }
                if (!response.isSuccessful) {
                    return@withContext CheckResult.Failure(
                        messageAr = "تعذر الاتصال بخادم التحديثات (${response.code})",
                        messageEn = "Unable to reach update server (${response.code})"
                    )
                }

                val bodyString = response.body?.string().orEmpty()
                if (bodyString.isBlank()) {
                    return@withContext CheckResult.AlreadyLatest
                }

                val json = JSONObject(bodyString)
                val tagName = json.optString("tag_name", "").trim()
                val releaseName = json.optString("name", tagName).trim()
                val rawNotes = json.optString("body", "").trim()
                val assets = json.optJSONArray("assets") ?: return@withContext CheckResult.AlreadyLatest

                var apkUrl = ""
                var apkName = ""
                var apkSize = 0L
                var metadataUrl = ""

                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true) && apkUrl.isBlank()) {
                        apkUrl = asset.optString("browser_download_url", "")
                        apkName = name
                        apkSize = asset.optLong("size", 0L)
                    } else if (name.equals(UPDATE_METADATA_ASSET_NAME, ignoreCase = true) && metadataUrl.isBlank()) {
                        metadataUrl = asset.optString("browser_download_url", "")
                    }
                }

                if (apkUrl.isBlank()) {
                    return@withContext CheckResult.AlreadyLatest
                }

                val remoteVersion = tagName.removePrefix("v").removePrefix("V").trim()
                if (remoteVersion.isBlank()) {
                    return@withContext CheckResult.AlreadyLatest
                }

                val (metaCode, metaSha256) = if (metadataUrl.isNotBlank()) {
                    fetchUpdateMetadata(metadataUrl)
                } else {
                    null to null
                }
                val remoteCode = metaCode ?: extractVersionCode(rawNotes)
                val expectedSha256 = metaSha256 ?: extractSha256(rawNotes)
                val currentVersion = BuildConfig.VERSION_NAME.removePrefix("v").removePrefix("V").trim()
                val currentCode = BuildConfig.VERSION_CODE

                val isNewer = when {
                    remoteCode != null && remoteCode > currentCode -> true
                    compareVersions(remoteVersion, currentVersion) > 0 -> true
                    else -> false
                }

                if (!isNewer) {
                    return@withContext CheckResult.AlreadyLatest
                }

                val cleanedNotes = cleanReleaseNotes(rawNotes)
                CheckResult.UpdateAvailable(
                    ReleaseUpdateInfo(
                        versionName = remoteVersion,
                        remoteVersionCode = remoteCode,
                        releaseTitle = releaseName.ifBlank { "Fluffy v$remoteVersion" },
                        releaseNotes = cleanedNotes,
                        apkUrl = apkUrl,
                        apkName = apkName,
                        apkSizeBytes = apkSize,
                        expectedSha256 = expectedSha256
                    )
                )
            }
        } catch (e: Exception) {
            CheckResult.Failure(
                messageAr = "تحقق من اتصالك بالإنترنت وحاول مجدداً",
                messageEn = e.localizedMessage ?: "Network error while checking updates"
            )
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: ReleaseUpdateInfo,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply {
            if (!exists()) mkdirs()
        }

        // Remove older cached APKs
        updatesDir.listFiles()?.forEach { old ->
            if (old.isFile) old.delete()
        }

        val targetFile = File(updatesDir, info.apkName.ifBlank { "Fluffy-v${info.versionName}.apk" })
        val tempFile = File(updatesDir, "${targetFile.name}.part")

        val request = Request.Builder()
            .url(info.apkUrl)
            .header("User-Agent", "Fluffy-Android/${BuildConfig.VERSION_NAME}")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Download failed with HTTP ${response.code}")
            }

            val body = response.body ?: throw IllegalStateException("Empty download response")
            val totalBytes = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes

            body.byteStream().use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var downloaded = 0L
                    var lastReportTime = 0L

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloaded += bytesRead

                        val now = System.currentTimeMillis()
                        if (now - lastReportTime >= 60L || (totalBytes > 0 && downloaded >= totalBytes)) {
                            lastReportTime = now
                            val fraction = if (totalBytes > 0L) {
                                (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            onProgress(fraction, downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }
        }

        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }

        onProgress(1f, targetFile.length(), targetFile.length())
        targetFile
    }

    fun verifyDownloadedApk(
        context: Context,
        apkFile: File,
        expectedSha256: String? = null
    ): ApkVerificationResult {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
            return ApkVerificationResult.InvalidFile("Downloaded APK file is missing or empty")
        }

        if (!expectedSha256.isNullOrBlank()) {
            val normalizedExpected = expectedSha256.trim().lowercase()
            val actual = computeFileSha256(apkFile)
            if (!actual.equals(normalizedExpected, ignoreCase = true)) {
                return ApkVerificationResult.ChecksumMismatch(
                    expected = normalizedExpected,
                    actual = actual
                )
            }
        }

        if (!hasZipHeader(apkFile)) {
            return ApkVerificationResult.InvalidFile("Downloaded file is not a valid APK archive")
        }

        val pm = context.packageManager
        val archiveInfo = getPackageArchiveCompat(pm, apkFile.absolutePath)
            ?: return ApkVerificationResult.InvalidFile("Downloaded file is not a valid APK archive")

        if (archiveInfo.packageName.isNullOrBlank()) {
            return ApkVerificationResult.InvalidFile("Downloaded APK archive has no package metadata")
        }

        if (archiveInfo.packageName != context.packageName) {
            return ApkVerificationResult.SignatureMismatch(
                "APK package mismatch (${archiveInfo.packageName})"
            )
        }

        val archiveCerts = extractSigningCertSha256s(archiveInfo)
        if (archiveCerts.isEmpty()) {
            return ApkVerificationResult.UnsignedApk
        }

        val installedInfo = getInstalledPackageCompat(pm, context.packageName)
        val installedCerts = installedInfo?.let { extractSigningCertSha256s(it) }.orEmpty()
        if (installedCerts.isNotEmpty() && archiveCerts.intersect(installedCerts).isEmpty()) {
            return ApkVerificationResult.SignatureMismatch(
                "APK signing certificate does not match installed app"
            )
        }

        return ApkVerificationResult.Verified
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

    private fun hasZipHeader(file: File): Boolean {
        return runCatching {
            FileInputStream(file).use { input ->
                val b0 = input.read()
                val b1 = input.read()
                b0 == 'P'.code && b1 == 'K'.code
            }
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun getPackageArchiveCompat(pm: PackageManager, apkPath: String): PackageInfo? {
        return runCatching {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            pm.getPackageArchiveInfo(apkPath, flags)
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageCompat(pm: PackageManager, packageName: String): PackageInfo? {
        return runCatching {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            pm.getPackageInfo(packageName, flags)
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractSigningCertSha256s(pkgInfo: PackageInfo): Set<String> {
        val digest = MessageDigest.getInstance("SHA-256")
        val rawCerts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            val signers = signingInfo?.apkContentsSigners?.takeIf { it.isNotEmpty() }
                ?: signingInfo?.signingCertificateHistory
            signers?.map { it.toByteArray() }
        } else {
            pkgInfo.signatures?.map { it.toByteArray() }
        }.orEmpty()

        return rawCerts.mapTo(LinkedHashSet()) { certBytes ->
            digest.reset()
            digest.digest(certBytes).joinToString("") { "%02x".format(it) }
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createInstallPermissionIntent(context: Context): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else null
    }

    fun installApk(context: Context, apkFile: File, expectedSha256: String? = null): Boolean {
        if (!apkFile.exists()) return false
        if (!canInstallPackages(context)) return false
        if (verifyDownloadedApk(context, apkFile, expectedSha256) != ApkVerificationResult.Verified) {
            return false
        }

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    private const val UPDATE_METADATA_ASSET_NAME = "update-metadata.json"

    private fun fetchUpdateMetadata(url: String): Pair<Int?, String?> {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "Fluffy-Android/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null to null
                val raw = resp.body?.string().orEmpty()
                parseMetadataJson(raw)
            }
        }.getOrDefault(null to null)
    }

    internal fun parseMetadataJson(raw: String): Pair<Int?, String?> {
        if (raw.isBlank()) return null to null
        return runCatching {
            val obj = JSONObject(raw)
            val code = obj.optInt("versionCode", -1).takeIf { it > 0 }
            val sha = obj.optString("sha256", "").trim().lowercase()
                .takeIf { it.matches(Regex("^[a-f0-9]{64}$")) }
            code to sha
        }.getOrDefault(null to null)
    }

    internal fun extractVersionCode(body: String): Int? {
        val regex = Regex("""Version Code[^\d]*(\d+)""", RegexOption.IGNORE_CASE)
        return regex.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    internal fun extractSha256(body: String): String? {
        val regex = Regex("""sha-?256[\s*:=\-`]*([a-fA-F0-9]{64})""", RegexOption.IGNORE_CASE)
        return regex.find(body)?.groupValues?.getOrNull(1)?.lowercase()
    }

    private fun compareVersions(remote: String, current: String): Int {
        val rParts = remote.split(".", "-", "_").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val cParts = current.split(".", "-", "_").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        return 0
    }

    private fun cleanReleaseNotes(raw: String): String {
        if (raw.isBlank()) return ""
        return raw.lines()
            .map { it.trim() }
            .filter { line ->
                line.isNotBlank() &&
                    !line.startsWith("- **Download APK**") &&
                    !line.startsWith("- **Version Code**") &&
                    !line.startsWith("- **SHA-256**", ignoreCase = true)
            }
            .joinToString("\n") { line ->
                line.replace(Regex("""^#{1,6}\s*"""), "")
                    .replace("**", "")
                    .replace("`", "")
                    .trim()
            }
            .take(360)
    }
}
