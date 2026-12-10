package com.example.data.model

import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Centralized Free vs Premium tier policy for Fluffy Notes.
 *
 * Free tier remains generous on core note-taking, privacy locks, reminders,
 * manual flashcards, standard PDF scanning, and a daily starter AI allowance.
 * Premium unlocks unlimited scale, deep organization, full AI, knowledge graph,
 * scanner pro exports/signatures, and luxury personalization.
 */
object PremiumPolicy {
    const val FREE_MAX_FOLDERS = 2
    const val FREE_MAX_VISIBLE_VERSIONS = 3
    const val FREE_DAILY_AI_LIMIT = 8
    const val FREE_MAX_NOTE_PAGES = NotePagesCodec.MAX_FREE_NOTE_PAGES
    const val PREMIUM_MAX_NOTE_PAGES = NotePagesCodec.MAX_NOTE_PAGES

    fun canCreateFolder(
        isPremium: Boolean,
        currentFolderCount: Int,
        parentFolderId: Long?
    ): Boolean {
        if (isPremium) return true
        if (parentFolderId != null) return false
        return currentFolderCount < FREE_MAX_FOLDERS
    }

    fun canCreateSubfolder(isPremium: Boolean): Boolean = isPremium

    fun canSaveManualCheckpoint(isPremium: Boolean): Boolean = isPremium

    fun visibleVersions(
        versions: List<NoteVersionEntity>,
        isPremium: Boolean
    ): List<NoteVersionEntity> {
        return if (isPremium) versions else versions.take(FREE_MAX_VISIBLE_VERSIONS)
    }

    fun lockedOlderVersionsCount(
        totalVersionsCount: Int,
        isPremium: Boolean
    ): Int {
        if (isPremium) return 0
        return (totalVersionsCount - FREE_MAX_VISIBLE_VERSIONS).coerceAtLeast(0)
    }
}

object AiDailyQuotaTracker {
    private const val KEY_DAY = "ai_daily_quota_day"
    private const val KEY_USED = "ai_daily_quota_used"

    private fun currentDayKey(nowMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
    }

    fun getUsedToday(
        prefs: SharedPreferences,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        val today = currentDayKey(nowMs)
        val storedDay = prefs.getString(KEY_DAY, null)
        return if (storedDay == today) prefs.getInt(KEY_USED, 0).coerceAtLeast(0) else 0
    }

    fun getRemainingToday(
        prefs: SharedPreferences,
        isPremium: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        if (isPremium) return Int.MAX_VALUE
        val used = getUsedToday(prefs, nowMs)
        return (PremiumPolicy.FREE_DAILY_AI_LIMIT - used).coerceAtLeast(0)
    }

    fun tryConsumeAiRequest(
        prefs: SharedPreferences,
        isPremium: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (isPremium) return true
        val today = currentDayKey(nowMs)
        val used = getUsedToday(prefs, nowMs)
        if (used >= PremiumPolicy.FREE_DAILY_AI_LIMIT) {
            return false
        }
        prefs.edit()
            .putString(KEY_DAY, today)
            .putInt(KEY_USED, used + 1)
            .apply()
        return true
    }
}
