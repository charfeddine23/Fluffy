package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties

enum class PremiumRequestStatus(val id: String) {
    NONE("none"),
    PENDING("pending"),
    APPROVED("approved"),
    REJECTED("rejected");

    companion object {
        fun fromId(id: String?): PremiumRequestStatus =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class PremiumPlanDuration(
    val id: String,
    val days: Long?
) {
    MONTHLY("monthly", 30L),
    YEARLY("yearly", 365L),
    LIFETIME("lifetime", null);

    fun computeExpiresAt(nowMs: Long = System.currentTimeMillis()): Long {
        val d = days ?: return 0L
        return nowMs + d * 86_400_000L
    }

    companion object {
        fun fromId(id: String?): PremiumPlanDuration =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: LIFETIME
    }
}

@Keep
@IgnoreExtraProperties
data class PremiumRequestItem(
    val userId: String = "",
    val userEmail: String = "",
    val displayName: String = "",
    val note: String = "",
    val status: String = PremiumRequestStatus.PENDING.id,
    val reviewedByEmail: String = "",
    val rejectionReason: String = "",
    val planDuration: String = PremiumPlanDuration.LIFETIME.id,
    val expiresAt: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val parsedStatus: PremiumRequestStatus
        get() = PremiumRequestStatus.fromId(status)

    val parsedPlanDuration: PremiumPlanDuration
        get() = PremiumPlanDuration.fromId(planDuration)

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        parsedStatus == PremiumRequestStatus.APPROVED && expiresAt > 0L && nowMs >= expiresAt

    fun isCurrentlyActive(nowMs: Long = System.currentTimeMillis()): Boolean =
        parsedStatus == PremiumRequestStatus.APPROVED && (expiresAt <= 0L || nowMs < expiresAt)
}

@Keep
@IgnoreExtraProperties
data class AdminAccountEntry(
    val email: String = "",
    val addedByEmail: String = "",
    val createdAt: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class DriveAccessRequestItem(
    val userId: String = "",
    val userEmail: String = "",
    val displayName: String = "",
    val note: String = "",
    val status: String = PremiumRequestStatus.PENDING.id,
    val reviewedByEmail: String = "",
    val rejectionReason: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val parsedStatus: PremiumRequestStatus
        get() = PremiumRequestStatus.fromId(status)
}

object AdminAccountPolicy {
    const val ADMIN_EMAIL = "charfeddine23aa@gmail.com"

    fun isPrimaryAdminEmail(email: String?): Boolean =
        email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true

    fun isAdminEmail(
        email: String?,
        dynamicAdmins: Set<String> = emptySet()
    ): Boolean {
        val normalized = email?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return false
        return normalized == ADMIN_EMAIL || dynamicAdmins.any { it.trim().equals(normalized, ignoreCase = true) }
    }
}
