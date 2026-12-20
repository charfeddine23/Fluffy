package com.example.workers

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.FluffyDatabase
import com.example.data.model.FabMenuStyle
import com.example.data.model.NotesSortOrder
import com.example.data.model.NotesViewMode
import com.example.data.repository.DriveApiDisabledException
import com.example.data.repository.DriveTokenResult
import com.example.data.repository.DriveUnauthorizedException
import com.example.data.repository.GoogleDriveBackupRepository
import com.example.data.repository.HeavyNoteDriveSyncManager
import com.example.data.repository.ScannerDriveSyncManager
import com.example.data.storage.FluffySettingsSnapshot
import com.example.data.storage.LocalDeviceStorageManager
import com.example.ui.theme.AppFontCatalog
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.BackdropOrbMode
import com.example.ui.theme.CardCornerStyle
import com.example.ui.theme.CardPreviewDensity
import com.example.ui.theme.ThemeModeOption
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

class GoogleDriveAutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("fluffy_prefs", Context.MODE_PRIVATE)
        val currentState = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
        if (!currentState.autoBackupEnabled) {
            return Result.success()
        }

        val hasFirebaseUser = runCatching { FirebaseAuth.getInstance().currentUser != null }.getOrDefault(false)
        if (!hasFirebaseUser && !currentState.isAuthorized) {
            return Result.success()
        }

        return when (
            val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(
                context = applicationContext,
                accountEmail = currentState.linkedAccountEmail
            )
        ) {
            is DriveTokenResult.NeedsConsent -> {
                GoogleDriveBackupRepository.saveStatusToPrefs(
                    prefs,
                    currentState.copy(
                        isAuthorized = false,
                        needsConsent = true,
                        isBusy = false,
                        isRestoring = false
                    )
                )
                Result.success()
            }
            is DriveTokenResult.Failed -> {
                if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
            }
            is DriveTokenResult.Authorized -> {
                try {
                    val db = FluffyDatabase.getDatabase(applicationContext)
                    val notes = db.noteDao().getAllNotesOnce()
                    val vaultItems = db.vaultDao().getAllVaultItemsOnce()
                    val folders = db.noteFolderDao().getAllFoldersOnce()
                    val settings = LocalDeviceStorageManager.loadSettingsSnapshot(applicationContext)
                        ?: buildFallbackSettingsSnapshot(prefs)

                    val json = LocalDeviceStorageManager.buildAndPersistFullBackupJson(
                        context = applicationContext,
                        settings = settings,
                        notes = notes,
                        vaultItems = vaultItems,
                        folders = folders
                    )

                    val info = GoogleDriveBackupRepository.uploadBackupJson(
                        accessToken = tokenResult.accessToken,
                        jsonContent = json
                    ).getOrThrow()

                    val scannerSummary = ScannerDriveSyncManager.syncAllScannerDocsWithDrive(
                        context = applicationContext,
                        accessToken = tokenResult.accessToken
                    )

                    val heavyNoteSummary = HeavyNoteDriveSyncManager.syncAllHeavyNotesWithDrive(
                        context = applicationContext,
                        accessToken = tokenResult.accessToken
                    )

                    val latestState = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
                    val updatedAt = info.modifiedTimeMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                    val jsonBytes = info.sizeBytes.takeIf { it > 0L }
                        ?: json.toByteArray(Charsets.UTF_8).size.toLong()
                    val sizeBytes = jsonBytes + scannerSummary.totalRemoteBytes + heavyNoteSummary.totalRemoteBytes
                    GoogleDriveBackupRepository.saveStatusToPrefs(
                        prefs,
                        latestState.copy(
                            isAuthorized = true,
                            needsConsent = false,
                            isBusy = false,
                            isRestoring = false,
                            lastBackupAt = updatedAt,
                            lastBackupSizeBytes = sizeBytes,
                            lastError = null,
                            disabledProjectUrl = null
                        )
                    )
                    Result.success()
                } catch (disabled: DriveApiDisabledException) {
                    GoogleDriveBackupRepository.clearCachedAccessToken(applicationContext, tokenResult.accessToken)
                    val latestState = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
                    GoogleDriveBackupRepository.saveStatusToPrefs(
                        prefs,
                        latestState.copy(
                            isBusy = false,
                            isRestoring = false,
                            lastError = disabled.message,
                            disabledProjectUrl = disabled.activationUrl
                        )
                    )
                    Result.failure()
                } catch (unauth: DriveUnauthorizedException) {
                    GoogleDriveBackupRepository.clearCachedAccessToken(applicationContext, tokenResult.accessToken)
                    val latestState = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
                    GoogleDriveBackupRepository.saveStatusToPrefs(
                        prefs,
                        latestState.copy(
                            isAuthorized = false,
                            needsConsent = true,
                            isBusy = false,
                            isRestoring = false,
                            lastError = unauth.message,
                            disabledProjectUrl = null
                        )
                    )
                    Result.failure()
                } catch (e: Exception) {
                    val latestState = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
                    GoogleDriveBackupRepository.saveStatusToPrefs(
                        prefs,
                        latestState.copy(
                            isBusy = false,
                            isRestoring = false,
                            lastError = e.localizedMessage ?: "Drive auto-backup failed",
                            disabledProjectUrl = null
                        )
                    )
                    if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
                }
            }
        }
    }

    private fun buildFallbackSettingsSnapshot(prefs: android.content.SharedPreferences): FluffySettingsSnapshot {
        val isDark = prefs.getBoolean("is_dark_mode", true)
        val initialArabic = prefs.getBoolean("is_arabic", true)
        val appLanguage = AppLanguage.fromCode(
            code = prefs.getString("app_language_code", if (initialArabic) "ar" else "en"),
            fallbackArabic = initialArabic
        )
        val isArabic = appLanguage == AppLanguage.ARABIC
        val viewMode = NotesViewMode.fromId(
            id = prefs.getString("notes_view_mode", null),
            fallbackGrid = prefs.getBoolean("is_grid_view", true)
        )
        val vaultViewMode = NotesViewMode.fromId(
            id = prefs.getString("vault_view_mode", viewMode.id),
            fallbackGrid = viewMode.isGridLike
        )
        val fabStyle = FabMenuStyle.fromId(prefs.getString("fab_menu_style", FabMenuStyle.VERTICAL_STACK.id))
        val lastCustomFab = FabMenuStyle.fromId(prefs.getString("last_custom_fab_menu_style", FabMenuStyle.VERTICAL_STACK.id))
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
        val isPremium = !uid.isNullOrBlank() && prefs.getBoolean("is_premium_uid_$uid", false)

        return FluffySettingsSnapshot(
            isDarkMode = isDark,
            isArabic = isArabic,
            isGridView = viewMode.isGridLike,
            isBiometricEnabled = prefs.getBoolean("biometric_enabled", false),
            selectedCategory = prefs.getString("selected_category", "ALL") ?: "ALL",
            cloudSyncEnabled = true,
            selectedThemeId = prefs.getString(
                "selected_theme_id",
                if (isDark) AppThemePreset.DEFAULT_DARK_ID else AppThemePreset.DEFAULT_LIGHT_ID
            ) ?: AppThemePreset.DEFAULT_DARK_ID,
            appLanguageCode = appLanguage.code,
            nonScreenshotEnabled = prefs.getBoolean("non_screenshot_enabled", false),
            coloredContainerBorders = prefs.getBoolean("colored_container_borders", false),
            notesViewMode = viewMode.id,
            isPremium = isPremium,
            fabMenuStyle = fabStyle.id,
            selectedFontId = AppFontCatalog.resolve(
                prefs.getString(
                    "selected_font_id",
                    AppFontCatalog.defaultFontForLanguage(appLanguage == AppLanguage.ARABIC).id
                )
            ).id,
            vaultViewMode = vaultViewMode.id,
            lastCustomFabMenuStyle = if (lastCustomFab.isCustomEnabled) lastCustomFab.id else FabMenuStyle.VERTICAL_STACK.id,
            isVaultLockEnabled = prefs.getBoolean("vault_lock_enabled", false),
            editorFontSizeSp = prefs.getFloat("editor_font_size_sp", 16f).coerceIn(12f, 32f),
            editorTextAlign = prefs.getString("editor_text_align", "start") ?: "start",
            useGoogleAccountName = prefs.getBoolean("use_google_account_name", false),
            profileFirstName = prefs.getString("profile_first_name", "") ?: "",
            profileLastName = prefs.getString("profile_last_name", "") ?: "",
            profileAvatarChoice = prefs.getString("profile_avatar_choice", "") ?: "",
            notesSortOrder = NotesSortOrder.fromId(prefs.getString("notes_sort_order", NotesSortOrder.CUSTOM.id)).id,
            floatingGlassDockEnabled = prefs.getBoolean("floating_glass_dock_enabled", false),
            themeMode = ThemeModeOption.fromId(
                prefs.getString(
                    "appearance_theme_mode",
                    if (isDark) ThemeModeOption.DARK.id else ThemeModeOption.LIGHT.id
                )
            ).id,
            appFontScale = prefs.getFloat("appearance_font_scale", 1.0f).coerceIn(0.85f, 1.35f),
            lineHeightMultiplier = prefs.getFloat("appearance_line_height", 1.0f).coerceIn(0.95f, 1.40f),
            cardCornerStyle = CardCornerStyle.fromId(prefs.getString("appearance_card_corner_style", CardCornerStyle.BALANCED.id)).id,
            backdropOrbMode = BackdropOrbMode.fromId(prefs.getString("appearance_orb_mode", BackdropOrbMode.STATIC.id)).id,
            customWallpaperPath = prefs.getString("appearance_wallpaper_path", "") ?: "",
            wallpaperDimAlpha = prefs.getFloat("appearance_wallpaper_dim", 0.45f).coerceIn(0.10f, 0.85f),
            wallpaperBlurEnabled = prefs.getBoolean("appearance_wallpaper_blur", true),
            cardPreviewDensity = CardPreviewDensity.fromId(prefs.getString("appearance_card_density", CardPreviewDensity.STANDARD.id)).id,
            cardShowImagePreview = prefs.getBoolean("appearance_card_show_images", true),
            cardShowChecklistPreview = prefs.getBoolean("appearance_card_show_checklists", true),
            cardShowDateFooter = prefs.getBoolean("appearance_card_show_date", true),
            useDynamicColor = prefs.getBoolean("appearance_dynamic_color", false),
            customAccentArgb = prefs.getLong("appearance_custom_accent_argb", 0L),
            reduceMotionEnabled = prefs.getBoolean("appearance_reduce_motion", false)
        )
    }

    companion object {
        private const val MAX_RETRY_ATTEMPTS = 3
    }
}

object GoogleDriveBackupScheduler {
    private const val PERIODIC_WORK_NAME = "fluffy_google_drive_periodic_backup"
    private const val DEBOUNCED_WORK_NAME = "fluffy_google_drive_debounced_backup"

    fun schedulePeriodicBackup(context: Context) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<GoogleDriveAutoBackupWorker>(24L, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    fun triggerDebouncedAutoBackup(context: Context, delaySeconds: Long = 15L) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<GoogleDriveAutoBackupWorker>()
                .setInitialDelay(delaySeconds.coerceAtLeast(1L), TimeUnit.SECONDS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                DEBOUNCED_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    fun cancelAll(context: Context) {
        runCatching {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
            wm.cancelUniqueWork(DEBOUNCED_WORK_NAME)
        }
    }
}
