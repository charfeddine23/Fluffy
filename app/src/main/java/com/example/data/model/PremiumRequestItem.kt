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

@Keep
@IgnoreExtraProperties
data class PremiumRequestItem(
    val userId: String = "",
    val userEmail: String = "",
    val displayName: String = "",
    val note: String = "",
    val status: String = PremiumRequestStatus.PENDING.id,
    val reviewedByEmail: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val parsedStatus: PremiumRequestStatus
        get() = PremiumRequestStatus.fromId(status)
}

object AdminAccountPolicy {
    const val ADMIN_EMAIL = "charfeddine23aa@gmail.com"

    fun isAdminEmail(email: String?): Boolean =
        email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true
}
