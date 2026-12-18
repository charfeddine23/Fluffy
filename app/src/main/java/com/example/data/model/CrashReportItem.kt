package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CrashReportStatus(val id: String) {
    OPEN("open"),
    RESOLVED("resolved");

    companion object {
        fun fromId(id: String?): CrashReportStatus =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class CrashReportItem(
    val reportId: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val displayName: String = "",
    val errorType: String = "",
    val message: String = "",
    val stackTrace: String = "",
    val screenTag: String = "",
    val deviceModel: String = "",
    val androidVersion: String = "",
    val appVersion: String = "",
    val fatal: Boolean = false,
    val status: String = CrashReportStatus.OPEN.id,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val parsedStatus: CrashReportStatus
        get() = CrashReportStatus.fromId(status)

    val isResolved: Boolean
        get() = parsedStatus == CrashReportStatus.RESOLVED

    fun toFormattedCopyText(): String {
        val severity = if (fatal) "FATAL CRASH" else "NON-FATAL ERROR"
        val formattedDate = if (createdAt > 0L) {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date(createdAt))
        } else {
            "unknown"
        }
        val userLabel = listOfNotNull(
            displayName.takeIf { it.isNotBlank() },
            userEmail.takeIf { it.isNotBlank() },
            userId.takeIf { it.isNotBlank() }?.let { "uid:$it" }
        ).joinToString(" | ").ifBlank { "unknown" }

        return buildString {
            appendLine("=== FLUFFY $severity ===")
            appendLine("Report ID : $reportId")
            appendLine("Status    : ${status.uppercase(Locale.US)}")
            appendLine("Time      : $formattedDate")
            appendLine("User      : $userLabel")
            appendLine("Screen    : ${screenTag.ifBlank { "app" }}")
            appendLine("Device    : ${deviceModel.ifBlank { "unknown" }}")
            appendLine("Android   : ${androidVersion.ifBlank { "unknown" }}")
            appendLine("App Ver   : ${appVersion.ifBlank { "unknown" }}")
            appendLine("Error     : ${errorType.ifBlank { "Exception" }}")
            if (message.isNotBlank()) {
                appendLine("Message   : $message")
            }
            appendLine("--- Stack Trace ---")
            appendLine(stackTrace.ifBlank { "(no stack trace)" })
        }.trimEnd()
    }
}
