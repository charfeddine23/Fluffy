package com.example.viewmodel

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.FluffyDatabase
import com.example.data.model.AdminAccountEntry
import com.example.data.model.AdminAccountPolicy
import com.example.data.model.ChecklistItem
import com.example.data.model.FabMenuStyle
import com.example.data.model.FolderTreeHelper
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.NoteTagExtractor
import com.example.data.model.NoteTemplateOption
import com.example.data.model.NoteVersionEntity
import com.example.data.model.NotesSortOrder
import com.example.data.model.NotesViewMode
import com.example.data.model.PremiumPlanDuration
import com.example.data.model.PremiumRequestItem
import com.example.data.model.PremiumRequestStatus
import com.example.data.model.VaultItemEntity
import com.example.data.model.sortNotesList
import com.example.data.model.sortVaultItemsList
import com.example.data.repository.CloudSyncStatus
import com.example.data.repository.DriveTokenResult
import com.example.data.repository.DriveUnauthorizedException
import com.example.data.repository.FirebaseSyncRepository
import com.example.data.repository.FirebaseUserInfo
import com.example.data.repository.GoogleDriveBackupRepository
import com.example.data.repository.GoogleDriveBackupUiState
import com.example.data.repository.NoteRepository
import com.example.data.storage.AudioCloudPolicy
import com.example.data.storage.AudioStorageManager
import com.example.data.storage.FluffySettingsSnapshot
import com.example.data.storage.LocalDeviceStorageManager
import com.example.data.storage.NoteImageStorageManager
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.AppWallpaperStorageManager
import com.example.ui.theme.AppearanceConfig
import com.example.ui.theme.BackdropOrbMode
import com.example.ui.theme.CardCornerStyle
import com.example.ui.theme.CardPreviewDensity
import com.example.ui.theme.ThemeModeOption
import com.example.ui.theme.translateText
import com.example.reminders.NoteReminderScheduler
import com.example.update.AppUpdateManager
import com.example.update.ReleaseUpdateInfo
import com.example.update.UpdateUiState
import com.example.widget.FluffyWidgetCache
import com.example.workers.GoogleDriveBackupScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.util.UUID

class FluffyViewModel(application: Application) : AndroidViewModel(application) {

    private val db = FluffyDatabase.getDatabase(application)
    private val repository = NoteRepository(db.noteDao())
    private val vaultDao = db.vaultDao()
    private val noteFolderDao = db.noteFolderDao()
    private val noteVersionDao = db.noteVersionDao()
    private val prefs = application.getSharedPreferences("fluffy_prefs", android.content.Context.MODE_PRIVATE)

    private inline fun commitPrefs(block: android.content.SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).commit()
    }

    private inline fun applyPrefs(block: android.content.SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
    }

    // App Preferences (Persisted across restarts, literal phone storage & Cloud Firestore)
    val isDarkMode = MutableStateFlow(prefs.getBoolean("is_dark_mode", true))
    private val initialIsArabic = prefs.getBoolean("is_arabic", true)
    val appLanguage = MutableStateFlow(
        AppLanguage.fromCode(
            code = prefs.getString("app_language_code", if (initialIsArabic) "ar" else "en"),
            fallbackArabic = initialIsArabic
        )
    )
    val isArabic = MutableStateFlow(appLanguage.value == AppLanguage.ARABIC)
    private val initialViewMode = NotesViewMode.fromId(
        id = prefs.getString("notes_view_mode", null),
        fallbackGrid = prefs.getBoolean("is_grid_view", true)
    )
    val viewMode = MutableStateFlow(initialViewMode)
    val isGridView = MutableStateFlow(initialViewMode.isGridLike)
    private val initialVaultViewMode = NotesViewMode.fromId(
        id = prefs.getString("vault_view_mode", initialViewMode.id),
        fallbackGrid = initialViewMode.isGridLike
    )
    val vaultViewMode = MutableStateFlow(initialVaultViewMode)
    val selectedThemeId = MutableStateFlow(
        prefs.getString(
            "selected_theme_id",
            if (isDarkMode.value) AppThemePreset.DEFAULT_DARK_ID else AppThemePreset.DEFAULT_LIGHT_ID
        ) ?: AppThemePreset.DEFAULT_DARK_ID
    )
    val isColoredBordersEnabled = MutableStateFlow(prefs.getBoolean("colored_container_borders", true))
    val isFloatingGlassDockEnabled = MutableStateFlow(prefs.getBoolean("floating_glass_dock_enabled", false))
    val notesSortOrder = MutableStateFlow(NotesSortOrder.fromId(prefs.getString("notes_sort_order", NotesSortOrder.CUSTOM.id)))
    val vaultSortOrder = MutableStateFlow(NotesSortOrder.fromId(prefs.getString("vault_sort_order", NotesSortOrder.CUSTOM.id)))
    val fabMenuStyle = MutableStateFlow(
        FabMenuStyle.fromId(prefs.getString("fab_menu_style", FabMenuStyle.VERTICAL_STACK.id))
    )
    private var lastCustomFabMenuStyle: FabMenuStyle = run {
        val stored = FabMenuStyle.fromId(
            prefs.getString("last_custom_fab_menu_style", FabMenuStyle.VERTICAL_STACK.id)
        )
        if (stored.isCustomEnabled) stored else FabMenuStyle.VERTICAL_STACK
    }
    val selectedFontId = MutableStateFlow(
        com.example.ui.theme.AppFontCatalog.resolve(
            prefs.getString("selected_font_id", com.example.ui.theme.AppFontCatalog.DEFAULT_FONT_ID)
        ).id
    )
    val editorFontSizeSp = MutableStateFlow(
        prefs.getFloat("editor_font_size_sp", 16f).coerceIn(12f, 32f)
    )
    val editorTextAlign = MutableStateFlow(
        prefs.getString("editor_text_align", "start") ?: "start"
    )
    val appearanceConfig = MutableStateFlow(
        AppearanceConfig(
            themeMode = ThemeModeOption.fromId(
                prefs.getString(
                    "appearance_theme_mode",
                    if (isDarkMode.value) ThemeModeOption.DARK.id else ThemeModeOption.LIGHT.id
                )
            ),
            appFontScale = prefs.getFloat("appearance_font_scale", 1.0f).coerceIn(0.85f, 1.35f),
            lineHeightMultiplier = prefs.getFloat("appearance_line_height", 1.0f).coerceIn(0.95f, 1.40f),
            cardCornerStyle = CardCornerStyle.fromId(prefs.getString("appearance_card_corner_style", CardCornerStyle.BALANCED.id)),
            backdropOrbMode = BackdropOrbMode.fromId(prefs.getString("appearance_orb_mode", BackdropOrbMode.STATIC.id)),
            customWallpaperPath = prefs.getString("appearance_wallpaper_path", "")
                ?.takeIf { it.isNotBlank() && File(it).exists() }
                .orEmpty(),
            wallpaperDimAlpha = prefs.getFloat("appearance_wallpaper_dim", 0.45f).coerceIn(0.10f, 0.85f),
            wallpaperBlurEnabled = prefs.getBoolean("appearance_wallpaper_blur", true),
            cardPreviewDensity = CardPreviewDensity.fromId(prefs.getString("appearance_card_density", CardPreviewDensity.STANDARD.id)),
            cardShowImagePreview = prefs.getBoolean("appearance_card_show_images", true),
            cardShowChecklistPreview = prefs.getBoolean("appearance_card_show_checklists", true),
            cardShowDateFooter = prefs.getBoolean("appearance_card_show_date", true),
            useDynamicColor = prefs.getBoolean("appearance_dynamic_color", false),
            customAccentArgb = prefs.getLong("appearance_custom_accent_argb", 0L),
            reduceMotionEnabled = prefs.getBoolean("appearance_reduce_motion", false)
        )
    )

    // Biometric Authentication, App Lock, Non-Screenshot & Vault Lock (Biometric + Passkey)
    val isBiometricEnabled = MutableStateFlow(prefs.getBoolean("biometric_enabled", false))
    val isAppLocked = MutableStateFlow(prefs.getBoolean("biometric_enabled", false))
    val isScreenshotProtectionEnabled = MutableStateFlow(prefs.getBoolean("non_screenshot_enabled", false))
    val isVaultLockEnabled = MutableStateFlow(prefs.getBoolean("vault_lock_enabled", false))
    val hasVaultPasskey = MutableStateFlow(!prefs.getString("vault_passkey_hash", "").isNullOrBlank())
    val vaultPasskeyLockoutUntilMs = MutableStateFlow(prefs.getLong("vault_passkey_lockout_until_ms", 0L))
    val isVaultUnlockedForSession = MutableStateFlow(false)
    val vaultSessionId = MutableStateFlow(0L)

    private fun getDeletedVaultIds(): Set<String> =
        prefs.getStringSet("deleted_vault_item_ids", emptySet())?.toSet() ?: emptySet()

    private fun markVaultIdDeleted(itemId: String) {
        val updated = getDeletedVaultIds().toMutableSet().apply { add(itemId) }
        commitPrefs { putStringSet("deleted_vault_item_ids", updated) }
    }

    private var openedTrashFromSettings = false
    private var openedArchiveFromSettings = false
    private var openedThemesFromSettings = false

    // Settings Drawer, Themes Gallery, Trash, Archive, Audio Player & Account Profile
    val isSettingsDrawerOpen = MutableStateFlow(false)
    val requestedSettingsPage = MutableStateFlow<String?>(null)
    val isThemesScreenOpen = MutableStateFlow(false)
    val isTrashScreenOpen = MutableStateFlow(false)
    val isArchiveScreenOpen = MutableStateFlow(false)
    val isAccountScreenOpen = MutableStateFlow(false)
    val isScannerHubOpen = MutableStateFlow(false)

    // Filter, Search & Folders
    val searchQuery = MutableStateFlow("")
    val selectedCategory = MutableStateFlow(prefs.getString("selected_category", "ALL") ?: "ALL")
    val selectedFolderId = MutableStateFlow<Long?>(null)
    val allFolders: StateFlow<List<NoteFolderEntity>> = noteFolderDao.getAllFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active Editor, Vault & Sheets
    val editingNote = MutableStateFlow<NoteEntity?>(null)
    val isCreatingNew = MutableStateFlow(false)
    val isVaultOpen = MutableStateFlow(false)
    val showStatsSheet = MutableStateFlow(false)
    val showVoiceRecorder = MutableStateFlow(false)
    val showAuthDialog = MutableStateFlow(false)
    val showPremiumUpgradeDialog = MutableStateFlow(false)
    private val initialAuthUser: FirebaseUserInfo? = FirebaseSyncRepository.currentUser(application)
    private val cachedAdminEmails: Set<String> =
        prefs.getStringSet("cached_admin_emails", emptySet())?.toSet().orEmpty()
    val isPrimaryAdminUser = MutableStateFlow(
        AdminAccountPolicy.isPrimaryAdminEmail(initialAuthUser?.email)
    )
    val isAdminUser = MutableStateFlow(
        AdminAccountPolicy.isAdminEmail(initialAuthUser?.email, cachedAdminEmails)
    )
    val isPremium = MutableStateFlow(
        initialAuthUser?.uid?.takeIf { it.isNotBlank() }?.let { uid ->
            isAdminUser.value || prefs.getBoolean("is_premium_uid_$uid", false)
        } ?: false
    )
    val remainingFreeAiQuota = MutableStateFlow(
        com.example.data.model.AiDailyQuotaTracker.getRemainingToday(prefs, isPremium.value)
    )
    val ownPremiumRequest = MutableStateFlow<PremiumRequestItem?>(null)
    val isSubmittingPremiumRequest = MutableStateFlow(false)
    val adminPremiumRequests = MutableStateFlow<List<PremiumRequestItem>>(emptyList())
    val secondaryAdmins = MutableStateFlow<List<AdminAccountEntry>>(emptyList())
    val isManagingAdmins = MutableStateFlow(false)
    val reviewingRequestUserId = MutableStateFlow<String?>(null)
    val pendingAdminRequestsCount: StateFlow<Int> = combine(
        isAdminUser,
        adminPremiumRequests
    ) { admin, list ->
        if (!admin) 0 else list.count { it.parsedStatus == PremiumRequestStatus.PENDING }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val snackbarMessage = MutableStateFlow<String?>(null)

    // In-App OTA Update State
    val updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val showUpdateDialog = MutableStateFlow(false)

    // Firebase Auth & Real-Time Cloud Firestore Sync State + Guest Mode
    val currentUser = MutableStateFlow<FirebaseUserInfo?>(initialAuthUser)
    val isGuestMode = MutableStateFlow(prefs.getBoolean("is_guest_mode", false))
    val isAuthBusy = MutableStateFlow(false)
    val authErrorMessage = MutableStateFlow<String?>(null)
    val authInfoMessage = MutableStateFlow<String?>(null)
    val cloudSyncStatus = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.Disconnected)
    val profileFirstName = MutableStateFlow(prefs.getString("profile_first_name", "") ?: "")
    val profileLastName = MutableStateFlow(prefs.getString("profile_last_name", "") ?: "")
    val profileAvatarChoice = MutableStateFlow(prefs.getString("profile_avatar_choice", "") ?: "")
    val useGoogleAccountName = MutableStateFlow(prefs.getBoolean("use_google_account_name", false))

    private enum class DrivePendingAction { BACKUP_NOW, RESTORE_NOW, ENABLE_AUTO }
    val driveBackupState = MutableStateFlow(GoogleDriveBackupRepository.loadStatusFromPrefs(prefs))
    val pendingDriveConsentIntent = MutableStateFlow<PendingIntent?>(null)
    private var pendingDriveAction: DrivePendingAction? = null

    private var cloudSyncJob: Job? = null
    private var premiumSyncJob: Job? = null
    private var adminDataSyncJob: Job? = null
    private var lastAppliedRemoteSettingsAt = prefs.getLong("last_remote_settings_at", 0L)
    private val noteSaveMutex = Mutex()
    private val accountSwitchMutex = Mutex()

    private fun loadVaultSortOrderIds(): List<String> {
        val raw = prefs.getString("vault_sort_order_ids", "") ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i, "")
                    if (id.isNotBlank()) add(id)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveVaultSortOrderIds(ids: List<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        commitPrefs { putString("vault_sort_order_ids", arr.toString()) }
    }

    private val rawVaultItems = vaultDao.getAllVaultItems()
    private val vaultMetaRevision = MutableStateFlow(0L)
    private val vaultSortOrderIds = MutableStateFlow(loadVaultSortOrderIds())

    val vaultNoteMetaMap: StateFlow<Map<String, NoteEntity>> = combine(
        rawVaultItems,
        vaultMetaRevision
    ) { _, _ ->
        withContext(Dispatchers.IO) {
            LocalDeviceStorageManager.loadAllVaultNoteMetadata(getApplication())
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    val vaultItems: StateFlow<List<VaultItemEntity>> = combine(
        rawVaultItems,
        vaultNoteMetaMap,
        vaultSortOrderIds,
        vaultSortOrder
    ) { encryptedItems, metaMap, orderIds, sortMode ->
        val items = withContext(Dispatchers.IO) {
            val app = getApplication<Application>()
            encryptedItems.map { LocalDeviceStorageManager.decryptVaultItemFromStorage(app, it) }
        }
        if (sortMode != NotesSortOrder.CUSTOM) {
            sortVaultItemsList(items, metaMap, sortMode)
        } else {
            val orderIndex = HashMap<String, Int>(orderIds.size)
            orderIds.forEachIndexed { idx, id -> orderIndex[id] = idx }
            items.sortedWith(
                compareBy<VaultItemEntity>(
                    { !(metaMap[it.id]?.isPinned == true) },
                    { orderIndex[it.id] ?: -1 },
                    { -it.createdAt }
                )
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val archivedNotes: StateFlow<List<NoteEntity>> = repository.archivedNotes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val trashedNotes: StateFlow<List<NoteEntity>> = repository.trashedNotes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            val startupAuthUid = initialAuthUser?.uid?.takeIf { it.isNotBlank() }
            if (startupAuthUid != null) {
                if (!prefs.contains(PREF_ACTIVE_DATA_OWNER_UID)) {
                    commitPrefs { putString(PREF_ACTIVE_DATA_OWNER_UID, startupAuthUid) }
                } else {
                    switchAccountDataOwnerIfNeeded(startupAuthUid)
                }
            } else {
                val leftoverOwnerUid = prefs.getString(PREF_ACTIVE_DATA_OWNER_UID, "").orEmpty()
                if (leftoverOwnerUid.isNotBlank()) {
                    clearLocalAccountWorkspace(targetNewUid = null)
                }
            }

            // Reconcile and guarantee literal recovery from phone storage BEFORE writing settings snapshot
            recoverLiteralStorageIfNeeded()
            persistSettingsSnapshot(syncToCloud = false)
            backfillMissingSyncIds()
            backfillSortOrderIfNeeded()
            purgeExpiredTrashNotes()
            launch(Dispatchers.IO) {
                NoteReminderScheduler.ensureNotificationChannel(getApplication())
                NoteReminderScheduler.rescheduleAllActiveReminders(getApplication())
            }

            // Observe Firebase Authentication & automatically bind real-time Cloud Firestore listeners
            launch {
                FirebaseSyncRepository.observeAuthState(getApplication()).collect { user ->
                    if (user != null && user.uid.isNotBlank()) {
                        switchAccountDataOwnerIfNeeded(user.uid)
                    }
                    val previousUid = currentUser.value?.uid
                    currentUser.value = user
                    val primaryNow = AdminAccountPolicy.isPrimaryAdminEmail(user?.email)
                    val knownAdmins = prefs.getStringSet("cached_admin_emails", emptySet())?.toSet().orEmpty()
                    val adminNow = AdminAccountPolicy.isAdminEmail(user?.email, knownAdmins)
                    isPrimaryAdminUser.value = primaryNow
                    isAdminUser.value = adminNow
                    if (user != null && user.uid.isNotBlank()) {
                        if (adminNow) {
                            isPremium.value = true
                            remainingFreeAiQuota.value = Int.MAX_VALUE
                        } else {
                            val uidPremium = prefs.getBoolean(premiumPrefKeyForUid(user.uid), false)
                            isPremium.value = uidPremium
                            remainingFreeAiQuota.value = com.example.data.model.AiDailyQuotaTracker.getRemainingToday(
                                prefs,
                                uidPremium
                            )
                        }
                        syncProfileNameFromUser(user.displayName, forceIfGoogleNaming = useGoogleAccountName.value)
                        if (isGuestMode.value) {
                            isGuestMode.value = false
                            commitPrefs { putBoolean("is_guest_mode", false) }
                        }
                        if (previousUid != user.uid || cloudSyncJob == null || cloudSyncJob?.isActive != true) {
                            startRealTimeCloudSync(user.uid)
                        }
                        if (previousUid != user.uid || premiumSyncJob == null || premiumSyncJob?.isActive != true) {
                            startPremiumRequestSync(user.uid, user.email)
                        }
                        if (driveBackupState.value.autoBackupEnabled && driveBackupState.value.isAuthorized) {
                            GoogleDriveBackupScheduler.schedulePeriodicBackup(getApplication())
                        }
                    } else {
                        GoogleDriveBackupScheduler.cancelAll(getApplication())
                        cloudSyncJob?.cancel()
                        cloudSyncJob = null
                        premiumSyncJob?.cancel()
                        premiumSyncJob = null
                        adminDataSyncJob?.cancel()
                        adminDataSyncJob = null
                        ownPremiumRequest.value = null
                        adminPremiumRequests.value = emptyList()
                        secondaryAdmins.value = emptyList()
                        isPrimaryAdminUser.value = false
                        isAdminUser.value = false
                        isPremium.value = false
                        remainingFreeAiQuota.value = com.example.data.model.AiDailyQuotaTracker.getRemainingToday(
                            prefs,
                            false
                        )
                        cloudSyncStatus.value = CloudSyncStatus.Disconnected
                    }
                }
            }

            // Keep local literal snapshot synced automatically (debounced to prevent main/IO contention during typing)
            var isFirstNotesSnapshotEmission = true
            @OptIn(FlowPreview::class)
            combine(
                repository.allNotes,
                repository.archivedNotes,
                repository.trashedNotes
            ) { active, archived, trashed ->
                active + archived + trashed
            }
                .distinctUntilChanged()
                .debounce(1500L)
                .collect {
                    withContext(Dispatchers.IO) {
                        noteSaveMutex.withLock {
                            val currentNotes = repository.getAllNotesOnce()
                            LocalDeviceStorageManager.saveNotesLiteralSnapshot(getApplication(), currentNotes)
                            runCatching { FluffyWidgetCache.syncFromNotes(getApplication(), currentNotes) }
                        }
                    }
                    if (isFirstNotesSnapshotEmission) {
                        isFirstNotesSnapshotEmission = false
                    } else {
                        scheduleDebouncedDriveBackupIfEnabled()
                    }
                }
        }
        checkForUpdates(isManual = false)
    }

    suspend fun purgeExpiredTrashNotes() = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - TRASH_RETENTION_MILLIS
        val expired = repository.getExpiredTrashNotes(cutoff)
        if (expired.isNotEmpty()) {
            expired.forEach { NoteReminderScheduler.cancelReminder(getApplication(), it.id) }
            repository.deleteExpiredTrash(cutoff)
            val uid = currentUser.value?.uid
            if (uid != null) {
                expired.forEach { note ->
                    if (note.syncId.isNotBlank()) {
                        runCatching { FirebaseSyncRepository.deleteNote(getApplication(), uid, note.syncId) }
                    }
                }
            }
        }
    }

    private suspend fun recoverLiteralStorageIfNeeded() = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val existingNotes = db.noteDao().getAllNotesOnce()
        if (existingNotes.isEmpty()) {
            val savedNotes = LocalDeviceStorageManager.loadNotesLiteralSnapshot(app)
            savedNotes.forEach { note ->
                db.noteDao().insertNoteIfAbsent(note)
            }
        }

        // Recover any immutable Vault entries persisted on phone storage (excluding explicitly deleted IDs)
        val deletedVaultIds = getDeletedVaultIds()
        val diskVaultItems = LocalDeviceStorageManager.loadAllLiteralVaultItemsFromDisk(app)
        diskVaultItems.forEach { item ->
            if (item.id !in deletedVaultIds) {
                vaultDao.insertImmutableItem(item)
            }
        }

        // Recover settings if SharedPreferences were cleared while local snapshot survived
        if (!prefs.contains("is_dark_mode") && !prefs.contains("selected_theme_id")) {
            val restored = LocalDeviceStorageManager.loadSettingsSnapshot(app)
            if (restored != null) {
                withContext(Dispatchers.Main) {
                    applyRestoredSettings(restored, fromRemote = false)
                    if (restored.isBiometricEnabled) {
                        isAppLocked.value = true
                    }
                }
            }
        }
    }

    private suspend fun backfillMissingSyncIds() = withContext(Dispatchers.IO) {
        val notes = repository.getAllNotesOnce()
        notes.filter { it.syncId.isBlank() }.forEach { note ->
            repository.insertOrUpdate(note.copy(syncId = UUID.randomUUID().toString()))
        }
    }

    private suspend fun backfillSortOrderIfNeeded() = withContext(Dispatchers.IO) {
        val notes = repository.getAllNotesOnce()
        if (notes.size > 1 && notes.all { it.sortOrder == 0L }) {
            val indexed = notes.mapIndexed { idx, note ->
                note.copy(sortOrder = idx * 1000L)
            }
            repository.updateSortOrders(indexed)
        }
    }

    private fun toFriendlySyncError(error: Throwable, isInitial: Boolean): CloudSyncStatus.Error {
        val fsEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val msg = fsEx?.message ?: error.message.orEmpty()
        return when {
            fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                msg.contains("PERMISSION_DENIED", ignoreCase = true) -> {
                CloudSyncStatus.Error(
                    messageAr = "تعذر الوصول إلى المزامنة السحابية: يرجى التأكد من تسجيل الدخول بحساب Google ثم إعادة المحاولة.",
                    messageEn = "Cloud sync access denied. Please verify your Google sign-in session and tap Sync Now."
                )
            }
            msg.contains("Quota exceeded", ignoreCase = true) ||
                fsEx?.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> {
                CloudSyncStatus.Error(
                    messageAr = "تم تجاوز الحد اليومي للمزامنة السحابية اليوم، ستعود المزامنة تلقائياً غداً.",
                    messageEn = "Daily cloud sync quota reached. Quota resets tomorrow; notes remain saved locally."
                )
            }
            fsEx?.code == FirebaseFirestoreException.Code.UNAVAILABLE -> {
                CloudSyncStatus.Error(
                    messageAr = "الاتصال بالسحابة غير متاح حالياً، ملاحظاتك محفوظة محلياً.",
                    messageEn = "Cloud service temporarily unavailable. Your notes are safely saved locally."
                )
            }
            else -> {
                val detail = error.localizedMessage?.take(120) ?: if (isArabic.value) "خطأ غير متوقع" else "Unexpected error"
                CloudSyncStatus.Error(
                    messageAr = if (isInitial) "تعذر المزامنة الأولية: $detail" else "توقفت المزامنة الفورية: $detail",
                    messageEn = if (isInitial) "Initial sync failed: $detail" else "Realtime sync interrupted: $detail"
                )
            }
        }
    }

    private fun startRealTimeCloudSync(uid: String) {
        if (uid.isBlank()) return
        cloudSyncJob?.cancel()
        cloudSyncJob = viewModelScope.launch {
            cloudSyncStatus.value = CloudSyncStatus.Syncing
            try {
                reconcileLocalAndCloud(uid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cloudSyncStatus.value = toFriendlySyncError(e, isInitial = true)
            }

            // 1) Real-time listener for users/{userId}/notes
            launch {
                FirebaseSyncRepository.observeNotes(getApplication(), uid)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        cloudSyncStatus.value = toFriendlySyncError(e, isInitial = false)
                    }
                    .collect { remoteSnapshot ->
                        withContext(Dispatchers.IO) {
                            remoteSnapshot.upserted.forEach { remoteNote ->
                                val existing = repository.getNoteBySyncId(remoteNote.syncId)
                                val savedId = if (existing == null) {
                                    repository.insertOrUpdate(remoteNote.copy(id = 0L))
                                } else if (!NoteImageStorageManager.canSyncNoteToCloud(existing)) {
                                    // Local note exceeds 900 KB — keep local device copy intact
                                    existing.id
                                } else if (remoteNote.updatedAt > existing.updatedAt) {
                                    // Preserve local device audio attachment if local audio exists or exceeds 900 MB cloud limit
                                    val keepLocalAudio = existing.audioFilePath.isNotBlank() &&
                                        (remoteNote.audioFilePath.isBlank() || !AudioCloudPolicy.canStoreNoteAudioInCloud(existing))
                                    val merged = if (keepLocalAudio) {
                                        remoteNote.copy(
                                            id = existing.id,
                                            audioFilePath = existing.audioFilePath,
                                            audioByteSize = existing.audioByteSize,
                                            audioDurationSec = maxOf(existing.audioDurationSec, remoteNote.audioDurationSec)
                                        )
                                    } else {
                                        remoteNote.copy(id = existing.id)
                                    }
                                    repository.insertOrUpdate(merged)
                                    existing.id
                                } else {
                                    existing.id
                                }
                                if (savedId > 0L && (existing == null || NoteImageStorageManager.canSyncNoteToCloud(existing))) {
                                    if (!remoteNote.isDeleted && remoteNote.reminderAt > System.currentTimeMillis()) {
                                        NoteReminderScheduler.scheduleReminder(getApplication(), savedId, remoteNote.reminderAt, remoteNote.syncId)
                                    } else if (remoteNote.isDeleted || remoteNote.reminderAt <= 0L) {
                                        NoteReminderScheduler.cancelReminder(getApplication(), savedId)
                                    }
                                }
                            }

                            if (!remoteSnapshot.hasPendingWrites) {
                                remoteSnapshot.removedSyncIds.forEach { sid ->
                                    if (editingNote.value?.syncId != sid) {
                                        val toRemove = repository.getNoteBySyncId(sid)
                                        if (toRemove == null || NoteImageStorageManager.canSyncNoteToCloud(toRemove)) {
                                            if (toRemove != null) {
                                                NoteReminderScheduler.cancelReminder(getApplication(), toRemove.id)
                                            }
                                            repository.deleteBySyncId(sid)
                                        }
                                    }
                                }
                            }
                        }
                        val count = withContext(Dispatchers.IO) {
                            repository.getAllNotesOnce().size
                        }
                        cloudSyncStatus.value = CloudSyncStatus.Synced(
                            lastSyncAt = System.currentTimeMillis(),
                            syncedCount = count
                        )
                    }
            }

            // 2) Real-time listener for users/{userId}/settings/preferences
            launch {
                FirebaseSyncRepository.observeSettings(getApplication(), uid)
                    .catch { /* logged inside repository */ }
                    .collect { payload ->
                        if (payload != null) {
                            val localUpdatedAt = prefs.getLong("local_settings_updated_at", 0L)
                            if (payload.updatedAt > lastAppliedRemoteSettingsAt && payload.updatedAt > localUpdatedAt) {
                                lastAppliedRemoteSettingsAt = payload.updatedAt
                                applyRestoredSettings(
                                    payload.snapshot,
                                    fromRemote = true,
                                    remoteUpdatedAt = payload.updatedAt
                                )
                            }
                        }
                    }
            }

            // 3) Real-time listener for users/{userId}/vault (immutable write-once)
            launch {
                FirebaseSyncRepository.observeVaultItems(getApplication(), uid)
                    .catch { /* logged inside repository */ }
                    .collect { remotePayloads ->
                        val deletedVaultIds = getDeletedVaultIds()
                        withContext(Dispatchers.IO) {
                            remotePayloads.forEach { payload ->
                                if (payload.item.id !in deletedVaultIds) {
                                    val materialized = LocalDeviceStorageManager.restoreVaultRawFileFromBase64WriteOnce(
                                        context = getApplication(),
                                        item = payload.item,
                                        base64Data = payload.rawFileBase64,
                                        noteMetaJson = payload.noteMetaJson
                                    )
                                    vaultDao.insertImmutableItem(materialized)
                                }
                            }
                        }
                    }
            }
        }
    }

    private fun premiumPrefKeyForUid(uid: String?): String =
        if (uid.isNullOrBlank()) "is_premium_guest" else "is_premium_uid_$uid"

    private fun startPremiumRequestSync(uid: String, email: String?) {
        if (uid.isBlank()) return
        premiumSyncJob?.cancel()
        adminDataSyncJob?.cancel()
        premiumSyncJob = viewModelScope.launch {
            launch {
                FirebaseSyncRepository.observeOwnPremiumRequest(getApplication(), uid)
                    .catch { /* logged inside repository */ }
                    .collect { req ->
                        ownPremiumRequest.value = req
                        if (!isAdminUser.value) {
                            val nowMs = System.currentTimeMillis()
                            val active = req?.isCurrentlyActive(nowMs) == true
                            if (active && !isPremium.value) {
                                applyAuthoritativePremiumState(
                                    enabled = true,
                                    uid = uid,
                                    syncSettings = true,
                                    statusMessage = if (isArabic.value) {
                                        "تمت الموافقة على طلبك! وضع Premium مفعّل الآن 👑✨"
                                    } else {
                                        "Your Premium request was approved! Premium Mode is now active 👑✨"
                                    }
                                )
                            } else if (!active && isPremium.value) {
                                val msg = when {
                                    req?.isExpired(nowMs) == true -> if (isArabic.value) {
                                        "انتهت مدة اشتراك Premium — يمكنك إرسال طلب تجديد"
                                    } else {
                                        "Your Premium period expired — submit a renewal request"
                                    }
                                    req?.parsedStatus == PremiumRequestStatus.REJECTED -> if (isArabic.value) {
                                        "تم إيقاف وضع Premium من قبل المشرف"
                                    } else {
                                        "Premium access was revoked by Admin"
                                    }
                                    else -> null
                                }
                                applyAuthoritativePremiumState(
                                    enabled = false,
                                    uid = uid,
                                    syncSettings = true,
                                    statusMessage = msg
                                )
                            }
                        }
                    }
            }

            launch {
                FirebaseSyncRepository.observeIsEmailAdmin(getApplication(), email)
                    .catch { /* logged inside repository */ }
                    .collect { isListed ->
                        val adminEffective = AdminAccountPolicy.isPrimaryAdminEmail(email) || isListed
                        isAdminUser.value = adminEffective
                        if (adminEffective) {
                            isPremium.value = true
                            remainingFreeAiQuota.value = Int.MAX_VALUE
                            if (adminDataSyncJob?.isActive != true) {
                                adminDataSyncJob = launch {
                                    launch {
                                        FirebaseSyncRepository.observeAllPremiumRequestsForAdmin(
                                            context = getApplication(),
                                            adminEmail = email,
                                            allowAdmin = true
                                        )
                                            .catch { /* logged inside repository */ }
                                            .collect { items ->
                                                adminPremiumRequests.value = items
                                            }
                                    }
                                    launch {
                                        FirebaseSyncRepository.observeAdminList(
                                            context = getApplication(),
                                            allowAdmin = true
                                        )
                                            .catch { /* logged inside repository */ }
                                            .collect { admins ->
                                                secondaryAdmins.value = admins
                                                commitPrefs {
                                                    putStringSet(
                                                        "cached_admin_emails",
                                                        admins.map { it.email }.toSet()
                                                    )
                                                }
                                            }
                                    }
                                }
                            }
                        } else {
                            adminDataSyncJob?.cancel()
                            adminDataSyncJob = null
                            adminPremiumRequests.value = emptyList()
                            secondaryAdmins.value = emptyList()
                            val activeByRequest = ownPremiumRequest.value?.isCurrentlyActive() == true
                            applyAuthoritativePremiumState(
                                enabled = activeByRequest,
                                uid = uid,
                                syncSettings = false
                            )
                        }
                    }
            }
        }
    }

    private fun applyAuthoritativePremiumState(
        enabled: Boolean,
        uid: String?,
        syncSettings: Boolean = true,
        statusMessage: String? = null
    ) {
        val changed = isPremium.value != enabled
        isPremium.value = enabled
        remainingFreeAiQuota.value = com.example.data.model.AiDailyQuotaTracker.getRemainingToday(prefs, enabled)
        commitPrefs {
            remove("is_premium")
            if (!uid.isNullOrBlank()) {
                putBoolean(premiumPrefKeyForUid(uid), enabled)
            }
        }
        if (syncSettings && changed) {
            persistSettingsSnapshot(syncToCloud = true)
        }
        if (!statusMessage.isNullOrBlank()) {
            showSnackbar(statusMessage)
        }
    }

    private suspend fun reconcileLocalAndCloud(uid: String) = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        backfillMissingSyncIds()

        // Reconcile Notes (last-write-wins using updatedAt; literal text untouched)
        val localNotes = repository.getAllNotesOnce()
        val remoteNotes = FirebaseSyncRepository.fetchNotesOnce(app, uid)
        val localBySync = localNotes.associateBy { it.syncId }
        val remoteBySync = remoteNotes.associateBy { it.syncId }

        for (local in localNotes) {
            if (!NoteImageStorageManager.canSyncNoteToCloud(local)) continue
            val remote = remoteBySync[local.syncId]
            if (remote == null || local.updatedAt > remote.updatedAt) {
                FirebaseSyncRepository.upsertNote(app, uid, local)
            }
        }
        for (remote in remoteNotes) {
            val local = localBySync[remote.syncId]
            if (local == null) {
                repository.insertOrUpdate(remote.copy(id = 0L))
            } else if (!NoteImageStorageManager.canSyncNoteToCloud(local)) {
                // Keep >900KB local-only note untouched
                continue
            } else if (remote.updatedAt > local.updatedAt) {
                val keepLocalAudio = local.audioFilePath.isNotBlank() &&
                    (remote.audioFilePath.isBlank() || !AudioCloudPolicy.canStoreNoteAudioInCloud(local))
                val merged = if (keepLocalAudio) {
                    remote.copy(
                        id = local.id,
                        audioFilePath = local.audioFilePath,
                        audioByteSize = local.audioByteSize,
                        audioDurationSec = maxOf(local.audioDurationSec, remote.audioDurationSec)
                    )
                } else {
                    remote.copy(id = local.id)
                }
                repository.insertOrUpdate(merged)
            }
        }

        // Reconcile Settings
        val remoteSettings = FirebaseSyncRepository.fetchSettingsOnce(app, uid)
        val localSettingsAt = prefs.getLong("local_settings_updated_at", 0L)
        if (remoteSettings == null || localSettingsAt > remoteSettings.updatedAt) {
            FirebaseSyncRepository.upsertSettings(
                context = app,
                userId = uid,
                settings = currentSettingsSnapshot(),
                updatedAt = localSettingsAt.takeIf { it > 0L } ?: System.currentTimeMillis()
            )
        } else if (remoteSettings.updatedAt > localSettingsAt) {
            lastAppliedRemoteSettingsAt = remoteSettings.updatedAt
            withContext(Dispatchers.Main) {
                applyRestoredSettings(
                    remoteSettings.snapshot,
                    fromRemote = true,
                    remoteUpdatedAt = remoteSettings.updatedAt
                )
            }
        }

        // Reconcile Immutable Vault Items (bidirectional union; skips explicitly deleted IDs)
        val deletedVaultIds = getDeletedVaultIds()
        val localVault = vaultDao.getAllVaultItemsOnce()
        val remoteVault = FirebaseSyncRepository.fetchVaultItemsOnce(app, uid)
        val localVaultIds = localVault.map { it.id }.toHashSet()
        val remoteVaultIds = remoteVault.map { it.item.id }.toHashSet()

        localVault.forEach { item ->
            if (item.id !in remoteVaultIds && item.id !in deletedVaultIds && AudioCloudPolicy.canStoreVaultItemInCloud(item)) {
                FirebaseSyncRepository.upsertVaultItemIfAbsent(app, uid, item)
            }
        }
        remoteVault.forEach { payload ->
            if (payload.item.id !in localVaultIds && payload.item.id !in deletedVaultIds) {
                val materialized = LocalDeviceStorageManager.restoreVaultRawFileFromBase64WriteOnce(
                    context = app,
                    item = payload.item,
                    base64Data = payload.rawFileBase64,
                    noteMetaJson = payload.noteMetaJson
                )
                vaultDao.insertImmutableItem(materialized)
            }
        }

        val finalCount = repository.getAllNotesOnce().size
        cloudSyncStatus.value = CloudSyncStatus.Synced(
            lastSyncAt = System.currentTimeMillis(),
            syncedCount = finalCount
        )
    }

    val allActiveNotes: StateFlow<List<NoteEntity>> = repository.allNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDiscoveredTags: StateFlow<List<Pair<String, Int>>> = repository.allNotes
        .map { notes -> NoteTagExtractor.collectAllTags(notes) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered Notes Flow
    val filteredNotes: StateFlow<List<NoteEntity>> = combine(
        repository.allNotes,
        searchQuery,
        selectedCategory,
        notesSortOrder,
        combine(selectedFolderId, allFolders) { fid, folders -> fid to folders }
    ) { notes, query, category, sortMode, (folderId, folders) ->
        var list = notes

        if (folderId != null) {
            list = if (folderId == -1L) {
                list.filter { it.folderId == null }
            } else {
                val allowedFolderIds = FolderTreeHelper.collectDescendantIds(folderId, folders)
                list.filter { it.folderId in allowedFolderIds }
            }
        }

        if (query.isNotBlank()) {
            val q = query.trim().lowercase()
            list = list.filter { note ->
                if (note.isLocked) {
                    note.title.lowercase().contains(q) ||
                        note.category.lowercase().contains(q)
                } else {
                    note.title.lowercase().contains(q) ||
                        NotePagesCodec.searchableBody(note).lowercase().contains(q) ||
                        note.category.lowercase().contains(q) ||
                        NoteTagExtractor.extractTags(note).any { t -> "#${t.lowercase()}".contains(q) }
                }
            }
        }

        val categoryFiltered = when {
            category == "ALL" -> list
            category == "PINNED" -> list.filter { it.isPinned }
            category == "FAVORITES" -> list.filter { it.isFavorite }
            category == "TODO" -> list.filter { !it.isLocked && it.checklistJson.isNotBlank() }
            category == "REMINDERS" -> list.filter { it.reminderAt > 0L }.sortedBy { it.reminderAt }
            category == "SMART_OPEN_TASKS" -> list.filter { n ->
                !n.isLocked && ChecklistItem.jsonToList(n.checklistJson).any { !it.isDone }
            }
            category == "SMART_AUDIO" -> list.filter { !it.isLocked && it.audioDurationSec > 0 }
            category == "SMART_IMAGES" -> list.filter { !it.isLocked && NoteImageStorageManager.countImages(it) > 0 }
            category == "SMART_LOCAL_HEAVY" -> list.filter { !it.isLocked && NoteImageStorageManager.isNoteOverLocalLimit(it) }
            category.startsWith("TAG:") -> {
                val tagName = category.removePrefix("TAG:")
                list.filter { !it.isLocked && NoteTagExtractor.hasTag(it, tagName) }
            }
            else -> list.filter { it.category.equals(category, ignoreCase = true) }
        }
        if (category == "REMINDERS" || sortMode == NotesSortOrder.CUSTOM) {
            categoryFiltered
        } else {
            sortNotesList(categoryFiltered, sortMode, respectPinnedFirst = true)
        }
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allNotesCount: StateFlow<Int> = repository.allNotes.combine(searchQuery) { notes, _ ->
        notes.size
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun toggleDarkMode() {
        val next = !isDarkMode.value
        isDarkMode.value = next

        val currentTheme = AppThemeRegistry.resolve(selectedThemeId.value, !next)
        val switchedTheme = currentTheme.pairedThemeId?.let { AppThemeRegistry.findById(it) }
            ?: if (next) AppThemeRegistry.defaultDark else AppThemeRegistry.defaultLight

        val nextMode = if (next) ThemeModeOption.DARK else ThemeModeOption.LIGHT
        appearanceConfig.value = appearanceConfig.value.copy(themeMode = nextMode)
        selectedThemeId.value = switchedTheme.id
        commitPrefs {
            putBoolean("is_dark_mode", next)
            putString("selected_theme_id", switchedTheme.id)
            putString("appearance_theme_mode", nextMode.id)
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun selectTheme(preset: AppThemePreset) {
        if (preset.isPremium && !isPremium.value) {
            openPremiumUpgradeDialog()
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "ثيم \"${preset.name}\" حصري لوضع Premium 👑",
                    fr = "Le thème « ${preset.name} » est réservé à Premium 👑",
                    en = "\"${preset.name}\" is a Premium signature theme 👑",
                    tzm = "Asentel \"${preset.name}\" d Premium 👑"
                )
            )
            return
        }
        selectedThemeId.value = preset.id
        isDarkMode.value = preset.isDark
        val updatedMode = when {
            !preset.isDark -> ThemeModeOption.LIGHT
            appearanceConfig.value.themeMode == ThemeModeOption.AMOLED -> ThemeModeOption.AMOLED
            else -> ThemeModeOption.DARK
        }
        appearanceConfig.value = appearanceConfig.value.copy(themeMode = updatedMode)
        commitPrefs {
            putString("selected_theme_id", preset.id)
            putBoolean("is_dark_mode", preset.isDark)
            putString("appearance_theme_mode", updatedMode.id)
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    private fun updateAppearanceConfig(
        syncToCloud: Boolean = true,
        debounceSnapshot: Boolean = false,
        transform: (AppearanceConfig) -> AppearanceConfig
    ) {
        val updated = transform(appearanceConfig.value)
        appearanceConfig.value = updated
        val writer: (android.content.SharedPreferences.Editor.() -> Unit) -> Unit =
            if (debounceSnapshot) ::applyPrefs else ::commitPrefs
        writer {
            putString("appearance_theme_mode", updated.themeMode.id)
            putFloat("appearance_font_scale", updated.appFontScale)
            putFloat("appearance_line_height", updated.lineHeightMultiplier)
            remove("appearance_glass_intensity")
            remove("liquid_glass_buttons_enabled")
            putString("appearance_card_corner_style", updated.cardCornerStyle.id)
            putString("appearance_orb_mode", updated.backdropOrbMode.id)
            putString("appearance_wallpaper_path", updated.customWallpaperPath)
            putFloat("appearance_wallpaper_dim", updated.wallpaperDimAlpha)
            putBoolean("appearance_wallpaper_blur", updated.wallpaperBlurEnabled)
            putString("appearance_card_density", updated.cardPreviewDensity.id)
            putBoolean("appearance_card_show_images", updated.cardShowImagePreview)
            putBoolean("appearance_card_show_checklists", updated.cardShowChecklistPreview)
            putBoolean("appearance_card_show_date", updated.cardShowDateFooter)
            putBoolean("appearance_dynamic_color", updated.useDynamicColor)
            putLong("appearance_custom_accent_argb", updated.customAccentArgb)
            putBoolean("appearance_reduce_motion", updated.reduceMotionEnabled)
        }
        if (debounceSnapshot) {
            persistSettingsSnapshotDebounced(syncToCloud = syncToCloud)
        } else {
            persistSettingsSnapshot(syncToCloud = syncToCloud)
        }
    }

    fun setThemeMode(mode: ThemeModeOption, systemIsDark: Boolean) {
        val effectiveDark = when (mode) {
            ThemeModeOption.SYSTEM -> systemIsDark
            ThemeModeOption.DARK, ThemeModeOption.AMOLED -> true
            ThemeModeOption.LIGHT -> false
        }
        val currentTheme = AppThemeRegistry.resolve(selectedThemeId.value, effectiveDark)
        val switchedTheme = if (currentTheme.isDark == effectiveDark) {
            currentTheme
        } else {
            currentTheme.pairedThemeId?.let { AppThemeRegistry.findById(it) }
                ?: if (effectiveDark) AppThemeRegistry.defaultDark else AppThemeRegistry.defaultLight
        }
        isDarkMode.value = effectiveDark
        selectedThemeId.value = switchedTheme.id
        commitPrefs {
            putBoolean("is_dark_mode", effectiveDark)
            putString("selected_theme_id", switchedTheme.id)
        }
        updateAppearanceConfig { it.copy(themeMode = mode) }
    }

    fun syncSystemDarkModeIfNeeded(systemIsDark: Boolean) {
        if (appearanceConfig.value.themeMode != ThemeModeOption.SYSTEM) return
        if (isDarkMode.value == systemIsDark) return
        val currentTheme = AppThemeRegistry.resolve(selectedThemeId.value, systemIsDark)
        val switchedTheme = if (currentTheme.isDark == systemIsDark) {
            currentTheme
        } else {
            currentTheme.pairedThemeId?.let { AppThemeRegistry.findById(it) }
                ?: if (systemIsDark) AppThemeRegistry.defaultDark else AppThemeRegistry.defaultLight
        }
        isDarkMode.value = systemIsDark
        selectedThemeId.value = switchedTheme.id
        commitPrefs {
            putBoolean("is_dark_mode", systemIsDark)
            putString("selected_theme_id", switchedTheme.id)
        }
    }

    fun setAppFontScale(scale: Float) {
        updateAppearanceConfig { it.copy(appFontScale = scale.coerceIn(0.85f, 1.35f)) }
    }

    fun setLineHeightMultiplier(multiplier: Float) {
        updateAppearanceConfig { it.copy(lineHeightMultiplier = multiplier.coerceIn(0.95f, 1.40f)) }
    }

    fun setCardCornerStyle(style: CardCornerStyle) {
        updateAppearanceConfig { it.copy(cardCornerStyle = style) }
    }

    fun setBackdropOrbMode(mode: BackdropOrbMode) {
        updateAppearanceConfig { it.copy(backdropOrbMode = mode) }
    }

    fun setCustomWallpaperUri(uri: Uri) {
        viewModelScope.launch {
            val savedPath = AppWallpaperStorageManager.saveWallpaperFromUri(getApplication(), uri)
            if (!savedPath.isNullOrBlank()) {
                updateAppearanceConfig(syncToCloud = false) {
                    it.copy(customWallpaperPath = savedPath)
                }
            }
        }
    }

    fun clearCustomWallpaper() {
        AppWallpaperStorageManager.clearWallpaper(getApplication())
        updateAppearanceConfig(syncToCloud = false) { it.copy(customWallpaperPath = "") }
    }

    fun setWallpaperDimAlpha(alpha: Float) {
        updateAppearanceConfig { it.copy(wallpaperDimAlpha = alpha.coerceIn(0.10f, 0.85f)) }
    }

    fun setWallpaperBlurEnabled(enabled: Boolean) {
        updateAppearanceConfig { it.copy(wallpaperBlurEnabled = enabled) }
    }

    fun setCardPreviewDensity(density: CardPreviewDensity) {
        updateAppearanceConfig { it.copy(cardPreviewDensity = density) }
    }

    fun setCardShowImagePreview(show: Boolean) {
        updateAppearanceConfig { it.copy(cardShowImagePreview = show) }
    }

    fun setCardShowChecklistPreview(show: Boolean) {
        updateAppearanceConfig { it.copy(cardShowChecklistPreview = show) }
    }

    fun setCardShowDateFooter(show: Boolean) {
        updateAppearanceConfig { it.copy(cardShowDateFooter = show) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        updateAppearanceConfig { it.copy(useDynamicColor = enabled) }
    }

    fun setCustomAccentArgb(argb: Long) {
        updateAppearanceConfig { it.copy(customAccentArgb = argb) }
    }

    fun setReduceMotionEnabled(enabled: Boolean) {
        updateAppearanceConfig { it.copy(reduceMotionEnabled = enabled) }
    }

    fun resetAppearanceToDefaults() {
        AppWallpaperStorageManager.clearWallpaper(getApplication())
        updateAppearanceConfig {
            AppearanceConfig(
                themeMode = if (isDarkMode.value) ThemeModeOption.DARK else ThemeModeOption.LIGHT
            )
        }
    }

    fun setColoredBordersEnabled(enabled: Boolean) {
        isColoredBordersEnabled.value = enabled
        commitPrefs { putBoolean("colored_container_borders", enabled) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setFloatingGlassDockEnabled(enabled: Boolean) {
        isFloatingGlassDockEnabled.value = enabled
        commitPrefs { putBoolean("floating_glass_dock_enabled", enabled) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setNotesSortOrder(order: NotesSortOrder) {
        notesSortOrder.value = order
        commitPrefs { putString("notes_sort_order", order.id) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setVaultSortOrder(order: NotesSortOrder) {
        vaultSortOrder.value = order
        commitPrefs { putString("vault_sort_order", order.id) }
    }

    fun setFabMenuStyle(style: FabMenuStyle) {
        fabMenuStyle.value = style
        commitPrefs {
            putString("fab_menu_style", style.id)
            if (style.isCustomEnabled) {
                lastCustomFabMenuStyle = style
                putString("last_custom_fab_menu_style", style.id)
            }
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setCustomFabMenuEnabled(enabled: Boolean) {
        if (enabled) {
            val target = if (lastCustomFabMenuStyle.isCustomEnabled) {
                lastCustomFabMenuStyle
            } else {
                FabMenuStyle.VERTICAL_STACK
            }
            setFabMenuStyle(target)
        } else {
            setFabMenuStyle(FabMenuStyle.ORIGINAL)
        }
    }

    fun selectFont(font: com.example.ui.theme.AppFontOption) {
        selectedFontId.value = font.id
        commitPrefs { putString("selected_font_id", font.id) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setEditorFontSizeSp(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(12f, 32f)
        editorFontSizeSp.value = clamped
        commitPrefs { putFloat("editor_font_size_sp", clamped) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setEditorTextAlign(alignKey: String) {
        val normalized = when (alignKey.lowercase()) {
            "center" -> "center"
            "end" -> "end"
            else -> "start"
        }
        editorTextAlign.value = normalized
        commitPrefs { putString("editor_text_align", normalized) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun openThemesScreen(fromSettings: Boolean = false) {
        openedThemesFromSettings = fromSettings || isSettingsDrawerOpen.value
        isSettingsDrawerOpen.value = false
        isTrashScreenOpen.value = false
        isArchiveScreenOpen.value = false
        isAccountScreenOpen.value = false
        isThemesScreenOpen.value = true
    }

    fun closeThemesScreen() {
        isThemesScreenOpen.value = false
        if (openedThemesFromSettings) {
            openedThemesFromSettings = false
            requestedSettingsPage.value = "APPEARANCE"
            isSettingsDrawerOpen.value = true
        }
    }

    fun clearRequestedSettingsPage() {
        requestedSettingsPage.value = null
    }

    fun openTrashScreen(fromSettings: Boolean = false) {
        openedTrashFromSettings = fromSettings || isSettingsDrawerOpen.value
        isSettingsDrawerOpen.value = false
        isThemesScreenOpen.value = false
        isArchiveScreenOpen.value = false
        isAccountScreenOpen.value = false
        isTrashScreenOpen.value = true
        viewModelScope.launch {
            purgeExpiredTrashNotes()
        }
    }

    fun closeTrashScreen() {
        isTrashScreenOpen.value = false
        if (openedTrashFromSettings) {
            openedTrashFromSettings = false
            isSettingsDrawerOpen.value = true
        }
    }

    fun openArchiveScreen(fromSettings: Boolean = false) {
        openedArchiveFromSettings = fromSettings || isSettingsDrawerOpen.value
        isSettingsDrawerOpen.value = false
        isThemesScreenOpen.value = false
        isTrashScreenOpen.value = false
        isAccountScreenOpen.value = false
        isArchiveScreenOpen.value = true
    }

    fun closeArchiveScreen() {
        isArchiveScreenOpen.value = false
        if (openedArchiveFromSettings) {
            openedArchiveFromSettings = false
            isSettingsDrawerOpen.value = true
        }
    }

    fun openAccountScreen() {
        isThemesScreenOpen.value = false
        isTrashScreenOpen.value = false
        isArchiveScreenOpen.value = false
        isAccountScreenOpen.value = false
        requestedSettingsPage.value = "ACCOUNT_CLOUD"
        isSettingsDrawerOpen.value = true
        if (driveBackupState.value.isAuthorized) {
            refreshGoogleDriveBackupStatus()
        }
    }

    fun closeAccountScreen() {
        isAccountScreenOpen.value = false
    }

    fun openScannerHub() {
        isSettingsDrawerOpen.value = false
        isThemesScreenOpen.value = false
        isTrashScreenOpen.value = false
        isArchiveScreenOpen.value = false
        isAccountScreenOpen.value = false
        isScannerHubOpen.value = true
    }

    fun closeScannerHub() {
        isScannerHubOpen.value = false
    }

    fun saveQuickScannedNote(title: String, content: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val minOrder = withContext(Dispatchers.IO) { repository.getMinSortOrder() }
            val note = NoteEntity(
                title = title.ifBlank { if (isArabic.value) "ملاحظة ممسوحة ضوئياً" else "Scanned Note" },
                content = content,
                category = if (isArabic.value) "شخصي" else "Personal",
                colorPreset = GlassTint.CYAN.id,
                createdAt = now,
                updatedAt = now,
                syncId = UUID.randomUUID().toString(),
                sortOrder = minOrder - 1000L
            )
            val id = repository.insertOrUpdate(note)
            val saved = if (id > 0) note.copy(id = id) else note
            syncNoteUpsertIfSignedIn(saved)
            showSnackbar(
                if (isArabic.value) "تم حفظ النتيجة كملاحظة في Fluffy ✨" else "Saved as a Fluffy note ✨"
            )
        }
    }

    private fun syncProfileNameFromUser(displayName: String?, forceIfGoogleNaming: Boolean = false) {
        if (!forceIfGoogleNaming && (profileFirstName.value.isNotBlank() || profileLastName.value.isNotBlank())) return
        val raw = displayName?.trim().orEmpty()
        if (raw.isBlank()) return
        val parts = raw.split("\\s+".toRegex()).filter { it.isNotBlank() }
        val first = parts.firstOrNull().orEmpty()
        val last = if (parts.size > 1) parts.drop(1).joinToString(" ") else ""
        profileFirstName.value = first
        profileLastName.value = last
        commitPrefs {
            putString("profile_first_name", first)
            putString("profile_last_name", last)
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setUseGoogleAccountName(enabled: Boolean) {
        useGoogleAccountName.value = enabled
        commitPrefs { putBoolean("use_google_account_name", enabled) }
        if (enabled) {
            val googleName = currentUser.value?.displayName?.trim().orEmpty()
            if (googleName.isNotBlank()) {
                syncProfileNameFromUser(googleName, forceIfGoogleNaming = true)
                showSnackbar(
                    if (isArabic.value) "تم تفعيل التسمية حسب حساب Google ✨"
                    else "Using Google account name ✨"
                )
            } else {
                persistSettingsSnapshot(syncToCloud = true)
                showSnackbar(
                    if (isArabic.value) "تم تفعيل التسمية التلقائية من Google ✨"
                    else "Google account naming enabled ✨"
                )
            }
        } else {
            persistSettingsSnapshot(syncToCloud = true)
            showSnackbar(
                if (isArabic.value) "يمكنك الآن كتابة الاسم واللقب المخصص"
                else "Custom Name & Surname enabled"
            )
        }
    }

    fun updateProfileName(firstName: String, lastName: String) {
        val cleanFirst = firstName.trim()
        val cleanLast = lastName.trim()
        useGoogleAccountName.value = false
        profileFirstName.value = cleanFirst
        profileLastName.value = cleanLast
        commitPrefs {
            putBoolean("use_google_account_name", false)
            putString("profile_first_name", cleanFirst)
            putString("profile_last_name", cleanLast)
        }
        persistSettingsSnapshot(syncToCloud = true)

        val fullName = listOf(cleanFirst, cleanLast).filter { it.isNotBlank() }.joinToString(" ")
        if (currentUser.value != null && fullName.isNotBlank()) {
            viewModelScope.launch {
                FirebaseSyncRepository.updateUserDisplayName(getApplication(), fullName)
                    .onSuccess { updatedUser ->
                        currentUser.value = updatedUser
                    }
            }
        }
        showSnackbar(if (isArabic.value) "تم حفظ الاسم واللقب بنجاح ✨" else "Profile name updated ✨")
    }

    fun selectPresetAvatar(presetId: String) {
        val choice = "preset:$presetId"
        profileAvatarChoice.value = choice
        commitPrefs { putString("profile_avatar_choice", choice) }
        persistSettingsSnapshot(syncToCloud = true)
        showSnackbar(if (isArabic.value) "تم تحديث صورة الأفاتار ✨" else "Avatar updated ✨")
    }

    fun useGoogleProfilePhoto() {
        profileAvatarChoice.value = "google"
        commitPrefs { putString("profile_avatar_choice", "google") }
        persistSettingsSnapshot(syncToCloud = true)
        showSnackbar(if (isArabic.value) "تم تفعيل صورة حساب Google ✨" else "Google profile photo enabled ✨")
    }

    fun resetProfileAvatarToInitials() {
        profileAvatarChoice.value = "initials"
        commitPrefs { putString("profile_avatar_choice", "initials") }
        persistSettingsSnapshot(syncToCloud = true)
        showSnackbar(if (isArabic.value) "تم تعيين الأحرف الأولى للصورة ✨" else "Monogram avatar enabled ✨")
    }

    fun selectCustomProfilePhoto(uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val dir = java.io.File(app.filesDir, "profile_avatars").apply {
                        if (!exists()) mkdirs()
                    }
                    // Clean up older custom avatar files
                    dir.listFiles()?.forEach { oldFile ->
                        if (oldFile.name.startsWith("custom_avatar_")) {
                            oldFile.delete()
                        }
                    }

                    val outFile = java.io.File(dir, "custom_avatar_${System.currentTimeMillis()}.jpg")
                    val rawBytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@runCatching null

                    val decoded = android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    if (decoded != null) {
                        val maxDim = 512
                        val w = decoded.width
                        val h = decoded.height
                        val scale = if (w > maxDim || h > maxDim) {
                            maxDim.toFloat() / maxOf(w, h).toFloat()
                        } else {
                            1f
                        }
                        val finalBmp = if (scale < 1f) {
                            android.graphics.Bitmap.createScaledBitmap(
                                decoded,
                                (w * scale).toInt().coerceAtLeast(1),
                                (h * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        } else {
                            decoded
                        }
                        outFile.outputStream().use { stream ->
                            finalBmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, stream)
                        }
                        if (finalBmp !== decoded) {
                            finalBmp.recycle()
                        }
                        decoded.recycle()
                    } else {
                        outFile.writeBytes(rawBytes)
                    }
                    outFile.absolutePath
                }.getOrNull()
            }

            if (!savedPath.isNullOrBlank()) {
                val choice = "custom:$savedPath"
                profileAvatarChoice.value = choice
                commitPrefs { putString("profile_avatar_choice", choice) }
                persistSettingsSnapshot(syncToCloud = true)
                showSnackbar(
                    if (isArabic.value) "تم تعيين صورة البروفايل بنجاح ✨"
                    else "Profile picture updated ✨"
                )
            } else {
                showSnackbar(
                    if (isArabic.value) "تعذر قراءة الصورة المختارة"
                    else "Unable to load selected image"
                )
            }
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        val arabicFlag = language == AppLanguage.ARABIC
        appLanguage.value = language
        isArabic.value = arabicFlag
        commitPrefs {
            putString("app_language_code", language.code)
            putBoolean("is_arabic", arabicFlag)
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun toggleLanguage() {
        val languages = AppLanguage.entries
        val currentIdx = languages.indexOf(appLanguage.value)
        val next = languages[(currentIdx + 1) % languages.size]
        setAppLanguage(next)
    }

    fun setViewMode(mode: NotesViewMode) {
        viewMode.value = mode
        isGridView.value = mode.isGridLike
        commitPrefs {
            putString("notes_view_mode", mode.id)
            putBoolean("is_grid_view", mode.isGridLike)
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun toggleViewMode() {
        setViewMode(viewMode.value.next())
    }

    fun setVaultViewMode(mode: NotesViewMode) {
        vaultViewMode.value = mode
        commitPrefs { putString("vault_view_mode", mode.id) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setSearch(query: String) {
        searchQuery.value = query
    }

    fun selectCategory(cat: String) {
        selectedCategory.value = cat
        commitPrefs { putString("selected_category", cat) }
        persistSettingsSnapshot(syncToCloud = true)
    }

    private fun currentSettingsSnapshot(): FluffySettingsSnapshot = FluffySettingsSnapshot(
        isDarkMode = isDarkMode.value,
        isArabic = isArabic.value,
        isGridView = isGridView.value,
        isBiometricEnabled = isBiometricEnabled.value,
        selectedCategory = selectedCategory.value,
        cloudSyncEnabled = true,
        selectedThemeId = selectedThemeId.value,
        appLanguageCode = appLanguage.value.code,
        nonScreenshotEnabled = isScreenshotProtectionEnabled.value,
        coloredContainerBorders = isColoredBordersEnabled.value,
        notesViewMode = viewMode.value.id,
        isPremium = isPremium.value,
        fabMenuStyle = fabMenuStyle.value.id,
        selectedFontId = selectedFontId.value,
        vaultViewMode = vaultViewMode.value.id,
        lastCustomFabMenuStyle = lastCustomFabMenuStyle.id,
        isVaultLockEnabled = isVaultLockEnabled.value,
        editorFontSizeSp = editorFontSizeSp.value,
        editorTextAlign = editorTextAlign.value,
        useGoogleAccountName = useGoogleAccountName.value,
        profileFirstName = profileFirstName.value,
        profileLastName = profileLastName.value,
        profileAvatarChoice = profileAvatarChoice.value,
        notesSortOrder = notesSortOrder.value.id,
        floatingGlassDockEnabled = isFloatingGlassDockEnabled.value,
        themeMode = appearanceConfig.value.themeMode.id,
        appFontScale = appearanceConfig.value.appFontScale,
        lineHeightMultiplier = appearanceConfig.value.lineHeightMultiplier,
        cardCornerStyle = appearanceConfig.value.cardCornerStyle.id,
        backdropOrbMode = appearanceConfig.value.backdropOrbMode.id,
        customWallpaperPath = appearanceConfig.value.customWallpaperPath,
        wallpaperDimAlpha = appearanceConfig.value.wallpaperDimAlpha,
        wallpaperBlurEnabled = appearanceConfig.value.wallpaperBlurEnabled,
        cardPreviewDensity = appearanceConfig.value.cardPreviewDensity.id,
        cardShowImagePreview = appearanceConfig.value.cardShowImagePreview,
        cardShowChecklistPreview = appearanceConfig.value.cardShowChecklistPreview,
        cardShowDateFooter = appearanceConfig.value.cardShowDateFooter,
        useDynamicColor = appearanceConfig.value.useDynamicColor,
        customAccentArgb = appearanceConfig.value.customAccentArgb,
        reduceMotionEnabled = appearanceConfig.value.reduceMotionEnabled
    )

    private var settingsPersistDebounceJob: Job? = null

    private fun persistSettingsSnapshotDebounced(syncToCloud: Boolean = true) {
        settingsPersistDebounceJob?.cancel()
        settingsPersistDebounceJob = viewModelScope.launch {
            delay(120L)
            val now = System.currentTimeMillis()
            if (syncToCloud) {
                applyPrefs { putLong("local_settings_updated_at", now) }
            }
            val snapshot = currentSettingsSnapshot()
            val uid = currentUser.value?.uid
            withContext(Dispatchers.IO + NonCancellable) {
                LocalDeviceStorageManager.saveSettingsSnapshot(getApplication(), snapshot)
                if (syncToCloud && uid != null) {
                    runCatching {
                        FirebaseSyncRepository.upsertSettings(getApplication(), uid, snapshot, now)
                    }
                }
            }
            if (syncToCloud) {
                scheduleDebouncedDriveBackupIfEnabled()
            }
        }
    }

    private fun persistSettingsSnapshot(syncToCloud: Boolean = true) {
        settingsPersistDebounceJob?.cancel()
        val now = System.currentTimeMillis()
        if (syncToCloud) {
            commitPrefs { putLong("local_settings_updated_at", now) }
        }
        val snapshot = currentSettingsSnapshot()
        val uid = currentUser.value?.uid
        viewModelScope.launch(Dispatchers.IO + NonCancellable) {
            LocalDeviceStorageManager.saveSettingsSnapshot(getApplication(), snapshot)
            if (syncToCloud && uid != null) {
                runCatching {
                    FirebaseSyncRepository.upsertSettings(getApplication(), uid, snapshot, now)
                }
            }
        }
        if (syncToCloud) {
            scheduleDebouncedDriveBackupIfEnabled()
        }
    }

    private fun applyRestoredSettings(
        s: FluffySettingsSnapshot,
        fromRemote: Boolean,
        remoteUpdatedAt: Long = 0L
    ) {
        val resolvedTheme = AppThemeRegistry.resolve(s.selectedThemeId, s.isDarkMode)
        val resolvedLanguage = AppLanguage.fromCode(s.appLanguageCode, fallbackArabic = s.isArabic)
        val resolvedViewMode = NotesViewMode.fromId(s.notesViewMode, fallbackGrid = s.isGridView)
        val resolvedVaultViewMode = NotesViewMode.fromId(s.vaultViewMode, fallbackGrid = resolvedViewMode.isGridLike)
        val resolvedFabStyle = FabMenuStyle.fromId(s.fabMenuStyle)
        val resolvedCustomFabStyle = FabMenuStyle.fromId(s.lastCustomFabMenuStyle).let {
            if (it.isCustomEnabled) it
            else if (resolvedFabStyle.isCustomEnabled) resolvedFabStyle
            else FabMenuStyle.VERTICAL_STACK
        }
        val resolvedFont = com.example.ui.theme.AppFontCatalog.resolve(s.selectedFontId)
        val arabicFlag = resolvedLanguage == AppLanguage.ARABIC
        val resolvedPremium = isPremium.value
        val resolvedFontSize = s.editorFontSizeSp.coerceIn(12f, 32f)
        val resolvedAlign = when (s.editorTextAlign.lowercase()) {
            "center" -> "center"
            "end" -> "end"
            else -> "start"
        }
        val resolvedAvatar = if (fromRemote && s.profileAvatarChoice.startsWith("custom:")) {
            val remotePath = s.profileAvatarChoice.removePrefix("custom:")
            if (remotePath.isNotBlank() && File(remotePath).exists()) s.profileAvatarChoice
            else profileAvatarChoice.value
        } else {
            s.profileAvatarChoice
        }

        isDarkMode.value = s.isDarkMode
        appLanguage.value = resolvedLanguage
        isArabic.value = arabicFlag
        viewMode.value = resolvedViewMode
        isGridView.value = resolvedViewMode.isGridLike
        vaultViewMode.value = resolvedVaultViewMode
        isBiometricEnabled.value = s.isBiometricEnabled
        isScreenshotProtectionEnabled.value = s.nonScreenshotEnabled
        isColoredBordersEnabled.value = s.coloredContainerBorders
        isFloatingGlassDockEnabled.value = s.floatingGlassDockEnabled
        notesSortOrder.value = NotesSortOrder.fromId(s.notesSortOrder)
        selectedCategory.value = s.selectedCategory
        selectedThemeId.value = resolvedTheme.id
        isPremium.value = resolvedPremium
        remainingFreeAiQuota.value = com.example.data.model.AiDailyQuotaTracker.getRemainingToday(prefs, resolvedPremium)
        fabMenuStyle.value = resolvedFabStyle
        lastCustomFabMenuStyle = resolvedCustomFabStyle
        selectedFontId.value = resolvedFont.id
        isVaultLockEnabled.value = s.isVaultLockEnabled
        editorFontSizeSp.value = resolvedFontSize
        editorTextAlign.value = resolvedAlign
        useGoogleAccountName.value = s.useGoogleAccountName
        if (s.profileFirstName.isNotBlank() || !fromRemote) {
            profileFirstName.value = s.profileFirstName
        }
        if (s.profileLastName.isNotBlank() || !fromRemote) {
            profileLastName.value = s.profileLastName
        }
        if (resolvedAvatar.isNotBlank() || !fromRemote) {
            profileAvatarChoice.value = resolvedAvatar
        }

        val currentWallpaper = appearanceConfig.value.customWallpaperPath
        val resolvedWallpaper = if (s.customWallpaperPath.isNotBlank() && File(s.customWallpaperPath).exists()) {
            s.customWallpaperPath
        } else if (fromRemote) {
            currentWallpaper
        } else {
            ""
        }
        val resolvedAppearance = AppearanceConfig(
            themeMode = ThemeModeOption.fromId(s.themeMode),
            appFontScale = s.appFontScale.coerceIn(0.85f, 1.35f),
            lineHeightMultiplier = s.lineHeightMultiplier.coerceIn(0.95f, 1.40f),
            cardCornerStyle = CardCornerStyle.fromId(s.cardCornerStyle),
            backdropOrbMode = BackdropOrbMode.fromId(s.backdropOrbMode),
            customWallpaperPath = resolvedWallpaper,
            wallpaperDimAlpha = s.wallpaperDimAlpha.coerceIn(0.10f, 0.85f),
            wallpaperBlurEnabled = s.wallpaperBlurEnabled,
            cardPreviewDensity = CardPreviewDensity.fromId(s.cardPreviewDensity),
            cardShowImagePreview = s.cardShowImagePreview,
            cardShowChecklistPreview = s.cardShowChecklistPreview,
            cardShowDateFooter = s.cardShowDateFooter,
            useDynamicColor = s.useDynamicColor,
            customAccentArgb = s.customAccentArgb,
            reduceMotionEnabled = s.reduceMotionEnabled
        )
        appearanceConfig.value = resolvedAppearance

        commitPrefs {
            putBoolean("is_dark_mode", s.isDarkMode)
            putBoolean("is_arabic", arabicFlag)
            putString("app_language_code", resolvedLanguage.code)
            putString("notes_view_mode", resolvedViewMode.id)
            putBoolean("is_grid_view", resolvedViewMode.isGridLike)
            putString("vault_view_mode", resolvedVaultViewMode.id)
            putBoolean("biometric_enabled", s.isBiometricEnabled)
            putBoolean("non_screenshot_enabled", s.nonScreenshotEnabled)
            putBoolean("colored_container_borders", s.coloredContainerBorders)
            remove("liquid_glass_buttons_enabled")
            remove("second_liquid_glass_enabled")
            remove("liquid_glass_lab_enabled")
            remove("liquid_glass_lab_corner_dp")
            remove("liquid_glass_lab_blur")
            remove("liquid_glass_lab_refraction")
            remove("liquid_glass_lab_specular")
            remove("liquid_glass_lab_tint")
            remove("liquid_glass_lab_glow")
            remove("liquid_glass_lab_edge_falloff")
            remove("liquid_glass_lab_lens_zoom")
            remove("liquid_glass_lab_refraction_curve")
            remove("liquid_glass_lab_dispersion")
            putBoolean("floating_glass_dock_enabled", s.floatingGlassDockEnabled)
            putString("notes_sort_order", NotesSortOrder.fromId(s.notesSortOrder).id)
            putString("selected_category", s.selectedCategory)
            putString("selected_theme_id", resolvedTheme.id)
            putBoolean("is_premium", resolvedPremium)
            putString("fab_menu_style", resolvedFabStyle.id)
            putString("last_custom_fab_menu_style", resolvedCustomFabStyle.id)
            putString("selected_font_id", resolvedFont.id)
            putBoolean("vault_lock_enabled", s.isVaultLockEnabled)
            putFloat("editor_font_size_sp", resolvedFontSize)
            putString("editor_text_align", resolvedAlign)
            putString("appearance_theme_mode", resolvedAppearance.themeMode.id)
            putFloat("appearance_font_scale", resolvedAppearance.appFontScale)
            putFloat("appearance_line_height", resolvedAppearance.lineHeightMultiplier)
            remove("appearance_glass_intensity")
            putString("appearance_card_corner_style", resolvedAppearance.cardCornerStyle.id)
            putString("appearance_orb_mode", resolvedAppearance.backdropOrbMode.id)
            putString("appearance_wallpaper_path", resolvedAppearance.customWallpaperPath)
            putFloat("appearance_wallpaper_dim", resolvedAppearance.wallpaperDimAlpha)
            putBoolean("appearance_wallpaper_blur", resolvedAppearance.wallpaperBlurEnabled)
            putString("appearance_card_density", resolvedAppearance.cardPreviewDensity.id)
            putBoolean("appearance_card_show_images", resolvedAppearance.cardShowImagePreview)
            putBoolean("appearance_card_show_checklists", resolvedAppearance.cardShowChecklistPreview)
            putBoolean("appearance_card_show_date", resolvedAppearance.cardShowDateFooter)
            putBoolean("appearance_dynamic_color", resolvedAppearance.useDynamicColor)
            putLong("appearance_custom_accent_argb", resolvedAppearance.customAccentArgb)
            putBoolean("appearance_reduce_motion", resolvedAppearance.reduceMotionEnabled)
            putBoolean("use_google_account_name", s.useGoogleAccountName)
            if (s.profileFirstName.isNotBlank() || !fromRemote) {
                putString("profile_first_name", s.profileFirstName)
            }
            if (s.profileLastName.isNotBlank() || !fromRemote) {
                putString("profile_last_name", s.profileLastName)
            }
            if (resolvedAvatar.isNotBlank() || !fromRemote) {
                putString("profile_avatar_choice", resolvedAvatar)
            }
            if (fromRemote && remoteUpdatedAt > 0L) {
                val mergedLocalAt = maxOf(prefs.getLong("local_settings_updated_at", 0L), remoteUpdatedAt)
                putLong("local_settings_updated_at", mergedLocalAt)
                putLong("last_remote_settings_at", remoteUpdatedAt)
            }
        }

        persistSettingsSnapshot(syncToCloud = !fromRemote)
    }

    fun openPremiumUpgradeDialog() {
        showPremiumUpgradeDialog.value = true
    }

    fun closePremiumUpgradeDialog() {
        showPremiumUpgradeDialog.value = false
    }

    fun submitPremiumActivationRequest(
        note: String = "",
        planDuration: PremiumPlanDuration = PremiumPlanDuration.LIFETIME
    ) {
        val user = currentUser.value
        if (user == null || user.uid.isBlank() || user.email.isNullOrBlank()) {
            openAuthDialog()
            showSnackbar(
                if (isArabic.value) "يرجى ربط حساب Google أولاً لإرسال طلب تفعيل Premium"
                else "Please link your Google account first to request Premium activation"
            )
            return
        }
        if (isAdminUser.value) {
            isPremium.value = true
            remainingFreeAiQuota.value = Int.MAX_VALUE
            return
        }
        if (isSubmittingPremiumRequest.value) return
        viewModelScope.launch {
            isSubmittingPremiumRequest.value = true
            val result = FirebaseSyncRepository.submitPremiumActivationRequest(
                context = getApplication(),
                user = user,
                note = note,
                planDuration = planDuration
            )
            isSubmittingPremiumRequest.value = false
            result.onSuccess { item ->
                ownPremiumRequest.value = item
                if (item.isCurrentlyActive()) {
                    applyAuthoritativePremiumState(
                        enabled = true,
                        uid = user.uid,
                        syncSettings = true,
                        statusMessage = if (isArabic.value) {
                            "تمت الموافقة على طلبك! وضع Premium مفعّل الآن 👑✨"
                        } else {
                            "Your Premium request was approved! Premium Mode is now active 👑✨"
                        }
                    )
                } else {
                    showSnackbar(
                        if (isArabic.value) "تم إرسال طلب التفعيل بنجاح — بانتظار موافقة المشرف ✨"
                        else "Activation request sent — awaiting admin approval ✨"
                    )
                }
            }.onFailure { err ->
                showSnackbar(
                    if (isArabic.value) "تعذر إرسال الطلب: ${err.localizedMessage ?: "تحقق من الاتصال"}"
                    else "Failed to send request: ${err.localizedMessage ?: "Check connection"}"
                )
            }
        }
    }

    fun reviewPremiumRequest(
        targetUserId: String,
        approve: Boolean,
        rejectionReason: String = "",
        planDuration: PremiumPlanDuration = PremiumPlanDuration.LIFETIME
    ) {
        val email = currentUser.value?.email
        if (!isAdminUser.value && !AdminAccountPolicy.isAdminEmail(email)) return
        if (reviewingRequestUserId.value != null) return
        viewModelScope.launch {
            reviewingRequestUserId.value = targetUserId
            val result = FirebaseSyncRepository.reviewPremiumRequest(
                context = getApplication(),
                adminEmail = email,
                targetUserId = targetUserId,
                approve = approve,
                rejectionReason = rejectionReason,
                planDuration = planDuration,
                allowAdmin = isAdminUser.value
            )
            reviewingRequestUserId.value = null
            result.onSuccess {
                val now = System.currentTimeMillis()
                val newExpiresAt = if (approve) planDuration.computeExpiresAt(now) else 0L
                val cleanReason = if (approve) "" else rejectionReason.trim().take(300)
                adminPremiumRequests.value = adminPremiumRequests.value.map { item ->
                    if (item.userId == targetUserId) {
                        item.copy(
                            status = if (approve) PremiumRequestStatus.APPROVED.id else PremiumRequestStatus.REJECTED.id,
                            reviewedByEmail = email?.trim()?.lowercase() ?: AdminAccountPolicy.ADMIN_EMAIL,
                            rejectionReason = cleanReason,
                            planDuration = planDuration.id,
                            expiresAt = newExpiresAt,
                            updatedAt = now
                        )
                    } else item
                }
                showSnackbar(
                    if (approve) {
                        if (isArabic.value) "تم قبول الطلب وتفعيل وضع Premium للمستخدم ✓"
                        else "Request approved and Premium activated ✓"
                    } else {
                        if (isArabic.value) "تم رفض طلب الانضمام"
                        else "Premium request rejected"
                    }
                )
            }.onFailure { err ->
                showSnackbar(
                    if (isArabic.value) "تعذر تحديث الطلب: ${err.localizedMessage ?: "خطأ"}"
                    else "Failed to update request: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun deletePremiumRequest(targetUserId: String) {
        val email = currentUser.value?.email
        if (!isAdminUser.value && !AdminAccountPolicy.isAdminEmail(email)) return
        if (reviewingRequestUserId.value != null) return
        viewModelScope.launch {
            reviewingRequestUserId.value = targetUserId
            val result = FirebaseSyncRepository.deletePremiumRequest(
                context = getApplication(),
                adminEmail = email,
                targetUserId = targetUserId,
                allowAdmin = isAdminUser.value
            )
            reviewingRequestUserId.value = null
            result.onSuccess {
                adminPremiumRequests.value = adminPremiumRequests.value.filterNot { it.userId == targetUserId }
                showSnackbar(if (isArabic.value) "تم حذف الطلب من القائمة" else "Request deleted")
            }.onFailure { err ->
                showSnackbar(
                    if (isArabic.value) "تعذر حذف الطلب: ${err.localizedMessage ?: "خطأ"}"
                    else "Failed to delete request: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun addSecondaryAdmin(targetEmail: String) {
        val email = currentUser.value?.email
        if (!AdminAccountPolicy.isPrimaryAdminEmail(email) || isManagingAdmins.value) return
        viewModelScope.launch {
            isManagingAdmins.value = true
            val result = FirebaseSyncRepository.addSecondaryAdmin(
                context = getApplication(),
                primaryAdminEmail = email,
                targetEmail = targetEmail
            )
            isManagingAdmins.value = false
            result.onSuccess { entry ->
                if (secondaryAdmins.value.none { it.email.equals(entry.email, ignoreCase = true) }) {
                    secondaryAdmins.value = (secondaryAdmins.value + entry).sortedBy { it.email }
                }
                showSnackbar(
                    if (isArabic.value) "تمت إضافة ${entry.email} كمشرف ✓"
                    else "Added ${entry.email} as Admin ✓"
                )
            }.onFailure { err ->
                showSnackbar(
                    if (isArabic.value) "تعذر إضافة المشرف: ${err.localizedMessage ?: "بريد غير صالح"}"
                    else "Could not add admin: ${err.localizedMessage ?: "Invalid email"}"
                )
            }
        }
    }

    fun removeSecondaryAdmin(targetEmail: String) {
        val email = currentUser.value?.email
        if (!AdminAccountPolicy.isPrimaryAdminEmail(email) || isManagingAdmins.value) return
        viewModelScope.launch {
            isManagingAdmins.value = true
            val result = FirebaseSyncRepository.removeSecondaryAdmin(
                context = getApplication(),
                primaryAdminEmail = email,
                targetEmail = targetEmail
            )
            isManagingAdmins.value = false
            result.onSuccess {
                secondaryAdmins.value = secondaryAdmins.value.filterNot {
                    it.email.equals(targetEmail.trim(), ignoreCase = true)
                }
                showSnackbar(
                    if (isArabic.value) "تم سحب صلاحية المشرف"
                    else "Admin role revoked"
                )
            }.onFailure { err ->
                showSnackbar(
                    if (isArabic.value) "تعذر إزالة المشرف: ${err.localizedMessage ?: "خطأ"}"
                    else "Could not remove admin: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun consumeAiQuotaIfAllowed(): Boolean {
        val allowed = com.example.data.model.AiDailyQuotaTracker.tryConsumeAiRequest(prefs, isPremium.value)
        remainingFreeAiQuota.value = com.example.data.model.AiDailyQuotaTracker.getRemainingToday(prefs, isPremium.value)
        if (!allowed) {
            openPremiumUpgradeDialog()
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "استنفدت رصيد AI المجاني اليوم (${com.example.data.model.PremiumPolicy.FREE_DAILY_AI_LIMIT}/${com.example.data.model.PremiumPolicy.FREE_DAILY_AI_LIMIT}) — فعّل Premium للذكاء بلا حدود 👑",
                    fr = "Quota IA quotidien épuisé — passez à Premium 👑",
                    en = "Daily free AI quota reached — upgrade to Premium for unlimited AI 👑",
                    tzm = "Yekfa AI n wass-a — sermed Premium 👑"
                )
            )
        }
        return allowed
    }

    fun openNewNote(initialCategory: String = "أفكار", startWithChecklist: Boolean = false) {
        val emptyChecklist = if (startWithChecklist) {
            ChecklistItem.listToJson(listOf(ChecklistItem(text = "", isDone = false)))
        } else ""

        val defaultCat = if (isArabic.value) {
            if (startWithChecklist) "مهام" else initialCategory
        } else {
            if (startWithChecklist) "Todo" else "Ideas"
        }

        val activeFolderId = selectedFolderId.value?.takeIf { it > 0L }
        editingNote.value = NoteEntity(
            title = "",
            content = "",
            category = defaultCat,
            colorPreset = GlassTint.FROST.id,
            checklistJson = emptyChecklist,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            syncId = UUID.randomUUID().toString(),
            folderId = activeFolderId
        )
        isCreatingNew.value = true
    }

    fun openNewNoteWithInitialContent(
        initialTitle: String = "",
        initialContent: String = "",
        initialReminderAt: Long = 0L,
        initialFolderId: Long? = selectedFolderId.value?.takeIf { it > 0L },
        initialCategory: String? = null
    ) {
        val defaultCat = initialCategory ?: if (isArabic.value) "أفكار" else "Ideas"
        isSettingsDrawerOpen.value = false
        isThemesScreenOpen.value = false
        isTrashScreenOpen.value = false
        isArchiveScreenOpen.value = false
        isAccountScreenOpen.value = false
        isScannerHubOpen.value = false
        isVaultOpen.value = false
        val now = System.currentTimeMillis()
        editingNote.value = NoteEntity(
            title = initialTitle,
            content = initialContent,
            category = defaultCat,
            colorPreset = GlassTint.FROST.id,
            createdAt = now,
            updatedAt = now,
            syncId = UUID.randomUUID().toString(),
            reminderAt = initialReminderAt,
            folderId = initialFolderId
        )
        isCreatingNew.value = true
    }

    fun openNewNoteFromTemplate(template: NoteTemplateOption) {
        val lang = appLanguage.value
        val checklist = template.localizedChecklist(lang)
        val activeFolderId = selectedFolderId.value?.takeIf { it > 0L }
        editingNote.value = NoteEntity(
            title = template.localizedTitle(lang),
            content = template.localizedBody(lang),
            category = template.category,
            colorPreset = template.tint.id,
            checklistJson = if (checklist.isNotEmpty()) ChecklistItem.listToJson(checklist) else "",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            syncId = UUID.randomUUID().toString(),
            folderId = activeFolderId
        )
        isCreatingNew.value = true
    }

    val pendingLockedNoteUnlock = MutableStateFlow<NoteEntity?>(null)
    val editorExternalSyncNonce = MutableStateFlow(0L)

    fun openExistingNote(note: NoteEntity) {
        editingNote.value = note
        isCreatingNew.value = false
    }

    fun requestOpenNote(note: NoteEntity) {
        if (note.isLocked) {
            pendingLockedNoteUnlock.value = note
        } else {
            openExistingNote(note)
        }
    }

    fun dismissPendingLockedNoteUnlock() {
        pendingLockedNoteUnlock.value = null
    }

    fun completeLockedNoteUnlock(note: NoteEntity) {
        pendingLockedNoteUnlock.value = null
        openExistingNote(note)
    }

    fun closeEditor() {
        editingNote.value = null
        isCreatingNew.value = false
    }

    fun openNoteById(noteId: Long) {
        if (noteId <= 0L) return
        viewModelScope.launch {
            val found = withContext(Dispatchers.IO) { repository.getNoteByIdOnce(noteId) }
            if (found != null && !found.isDeleted) {
                isSettingsDrawerOpen.value = false
                isThemesScreenOpen.value = false
                isTrashScreenOpen.value = false
                isArchiveScreenOpen.value = false
                isAccountScreenOpen.value = false
                isScannerHubOpen.value = false
                isVaultOpen.value = false
                requestOpenNote(found)
            } else {
                showSnackbar(
                    if (isArabic.value) "المسودة غير متوفرة أو تم حذفها"
                    else "Draft is unavailable or was moved to Trash"
                )
            }
        }
    }

    fun setNoteReminder(note: NoteEntity, reminderAtMillis: Long) {
        viewModelScope.launch {
            val cleanReminder = reminderAtMillis.coerceAtLeast(0L)
            val saved = withContext(Dispatchers.IO) {
                noteSaveMutex.withLock {
                    val now = System.currentTimeMillis()
                    val ensuredSyncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    val targetSortOrder = if (note.id == 0L) repository.getMinSortOrder() - 1000L else note.sortOrder
                    val updated = note.copy(
                        reminderAt = cleanReminder,
                        updatedAt = now,
                        sortOrder = targetSortOrder,
                        syncId = ensuredSyncId
                    )
                    val insertedId = repository.insertOrUpdate(updated)
                    val persisted = if (updated.id == 0L && insertedId > 0L) updated.copy(id = insertedId) else updated
                    if (persisted.reminderAt > System.currentTimeMillis() && !persisted.isDeleted) {
                        NoteReminderScheduler.scheduleReminder(getApplication(), persisted.id, persisted.reminderAt, persisted.syncId)
                    } else {
                        NoteReminderScheduler.cancelReminder(getApplication(), persisted.id)
                    }
                    persisted
                }
            }
            if (editingNote.value?.id == saved.id || editingNote.value?.syncId == saved.syncId) {
                editingNote.value = saved
            }
            syncNoteUpsertIfSignedIn(saved)
            showSnackbar(
                if (cleanReminder > 0L) {
                    val formatted = NoteReminderScheduler.formatReminderBadgeText(cleanReminder, isArabic.value)
                    translateText(
                        appLanguage.value,
                        ar = "تم ضبط التذكير: $formatted 🔔",
                        fr = "Rappel défini : $formatted 🔔",
                        en = "Reminder set: $formatted 🔔",
                        tzm = "Asmekti yettusbadu: $formatted 🔔"
                    )
                } else {
                    translateText(
                        appLanguage.value,
                        ar = "تم إلغاء التذكير",
                        fr = "Rappel supprimé",
                        en = "Reminder cleared",
                        tzm = "Asmekti yettwakkes"
                    )
                }
            )
        }
    }

    /**
     * Silent real-time autosave while editing:
     * Saves written text LITERALLY without altering/trimming whitespace, formatting, or newlines,
     * and automatically syncs to Cloud Firestore when authenticated.
     */
    fun autoSaveNote(
        title: String,
        content: String,
        pagesJson: String = "",
        category: String,
        colorPreset: String,
        backgroundId: String = "none",
        customColorArgb: Long = 0L,
        isPinned: Boolean,
        isFavorite: Boolean,
        checklist: List<ChecklistItem>,
        audioDurationSec: Int,
        audioFilePath: String = "",
        audioByteSize: Long = 0L,
        reminderAt: Long = editingNote.value?.reminderAt ?: 0L
    ) {
        if (editingNote.value == null) return
        val activeChecklist = checklist.filter { it.text.isNotEmpty() }

        // Only skip when completely empty (never touch non-empty literal whitespace)
        if (title.isEmpty() &&
            !NotePagesCodec.hasAnyContent(content, pagesJson) &&
            activeChecklist.isEmpty() &&
            audioDurationSec == 0 &&
            audioFilePath.isBlank() &&
            reminderAt <= 0L
        ) {
            return
        }

        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO + NonCancellable) {
                noteSaveMutex.withLock {
                    val current = editingNote.value ?: return@withContext null
                    val ensuredSyncId = current.syncId.ifBlank { UUID.randomUUID().toString() }
                    val targetSortOrder = if (current.id == 0L) {
                        repository.getMinSortOrder() - 1000L
                    } else {
                        current.sortOrder
                    }
                    val resolvedAudioSize = AudioCloudPolicy.effectiveAudioByteSize(audioByteSize, audioFilePath)
                    val updatedNote = current.copy(
                        title = title,
                        content = content,
                        pagesJson = pagesJson,
                        category = category.ifBlank { if (isArabic.value) "عام" else "General" },
                        colorPreset = colorPreset,
                        backgroundId = backgroundId,
                        customColorArgb = customColorArgb,
                        isPinned = isPinned,
                        isFavorite = isFavorite,
                        checklistJson = ChecklistItem.listToJson(activeChecklist),
                        audioDurationSec = audioDurationSec,
                        audioFilePath = audioFilePath,
                        audioByteSize = resolvedAudioSize,
                        reminderAt = reminderAt,
                        sortOrder = targetSortOrder,
                        updatedAt = System.currentTimeMillis(),
                        syncId = ensuredSyncId
                    )
                    val id = repository.insertOrUpdate(updatedNote)
                    val persisted = if (current.id == 0L && id > 0) updatedNote.copy(id = id) else updatedNote
                    if (persisted.reminderAt > System.currentTimeMillis() && !persisted.isDeleted) {
                        NoteReminderScheduler.scheduleReminder(getApplication(), persisted.id, persisted.reminderAt, persisted.syncId)
                    } else if (persisted.reminderAt <= 0L && persisted.id > 0L) {
                        NoteReminderScheduler.cancelReminder(getApplication(), persisted.id)
                    }
                    captureVersionSnapshotIfMeaningful(persisted, isManual = false)
                    syncNoteUpsertIfSignedIn(persisted)
                    persisted
                }
            }
            if (saved != null && editingNote.value != null) {
                editingNote.value = saved
            }
        }
    }

    fun saveNote(
        title: String,
        content: String,
        pagesJson: String = "",
        category: String,
        colorPreset: String,
        backgroundId: String = "none",
        customColorArgb: Long = 0L,
        isPinned: Boolean,
        isFavorite: Boolean,
        checklist: List<ChecklistItem>,
        audioDurationSec: Int,
        audioFilePath: String = "",
        audioByteSize: Long = 0L,
        reminderAt: Long = editingNote.value?.reminderAt ?: 0L
    ) {
        if (editingNote.value == null) return
        val activeChecklist = checklist.filter { it.text.isNotEmpty() }

        if (title.isEmpty() &&
            !NotePagesCodec.hasAnyContent(content, pagesJson) &&
            activeChecklist.isEmpty() &&
            audioDurationSec == 0 &&
            audioFilePath.isBlank() &&
            reminderAt <= 0L
        ) {
            closeEditor()
            return
        }

        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO + NonCancellable) {
                noteSaveMutex.withLock {
                    val current = editingNote.value ?: return@withContext null
                    val ensuredSyncId = current.syncId.ifBlank { UUID.randomUUID().toString() }
                    val targetSortOrder = if (current.id == 0L) {
                        repository.getMinSortOrder() - 1000L
                    } else {
                        current.sortOrder
                    }
                    val resolvedAudioSize = AudioCloudPolicy.effectiveAudioByteSize(audioByteSize, audioFilePath)
                    val updatedNote = current.copy(
                        title = title,
                        content = content,
                        pagesJson = pagesJson,
                        category = category.ifBlank { if (isArabic.value) "عام" else "General" },
                        colorPreset = colorPreset,
                        backgroundId = backgroundId,
                        customColorArgb = customColorArgb,
                        isPinned = isPinned,
                        isFavorite = isFavorite,
                        checklistJson = ChecklistItem.listToJson(activeChecklist),
                        audioDurationSec = audioDurationSec,
                        audioFilePath = audioFilePath,
                        audioByteSize = resolvedAudioSize,
                        reminderAt = reminderAt,
                        sortOrder = targetSortOrder,
                        updatedAt = System.currentTimeMillis(),
                        syncId = ensuredSyncId
                    )
                    val id = repository.insertOrUpdate(updatedNote)
                    val persisted = if (current.id == 0L && id > 0) updatedNote.copy(id = id) else updatedNote
                    if (persisted.reminderAt > System.currentTimeMillis() && !persisted.isDeleted) {
                        NoteReminderScheduler.scheduleReminder(getApplication(), persisted.id, persisted.reminderAt, persisted.syncId)
                    } else if (persisted.reminderAt <= 0L && persisted.id > 0L) {
                        NoteReminderScheduler.cancelReminder(getApplication(), persisted.id)
                    }
                    captureVersionSnapshotIfMeaningful(persisted, isManual = false, forceSaveTrigger = true)
                    syncNoteUpsertIfSignedIn(persisted)
                    persisted
                }
            }
            if (saved != null) {
                closeEditor()
                if (!AudioCloudPolicy.canStoreNoteAudioInCloud(saved)) {
                    showSnackbar(
                        if (isArabic.value) "حجم التسجيل يتعدى 900 م.ب — محفوظ محلياً فقط ولن يُخزَّن سحابياً"
                        else "Audio exceeds 900 MB — saved locally only, excluded from cloud"
                    )
                } else if (NoteImageStorageManager.isNoteOverLocalLimit(saved)) {
                    showSnackbar(
                        translateText(
                            appLanguage.value,
                            ar = "حجم الملاحظة تخطى 900 ك.ب — تم حفظها محلياً في الهاتف فقط 📱",
                            fr = "Taille > 900 Ko — note enregistrée localement sur le téléphone uniquement 📱",
                            en = "Note exceeds 900 KB — saved locally on your phone only 📱",
                            tzm = "Tazmilt tɛedda 900 KB — tettwaḥfeḍ deg tilifun-ik kan 📱"
                        )
                    )
                } else {
                    showSnackbar(if (isArabic.value) "تم حفظ الملاحظة حرفياً بنجاح ✨" else "Note saved verbatim ✨")
                }
            }
        }
    }

    fun reorderNotes(reorderedVisibleNotes: List<NoteEntity>) {
        if (reorderedVisibleNotes.size <= 1) return
        viewModelScope.launch(Dispatchers.IO) {
            val allNotes = repository.getAllNotesOnce()
            if (allNotes.isEmpty()) return@launch

            val visibleIds = reorderedVisibleNotes.map { it.id }.toHashSet()
            val queue = ArrayDeque(reorderedVisibleNotes)
            val mergedGlobal = mutableListOf<NoteEntity>()

            for (note in allNotes) {
                if (note.id in visibleIds && queue.isNotEmpty()) {
                    mergedGlobal.add(queue.removeFirst())
                } else {
                    mergedGlobal.add(note)
                }
            }
            while (queue.isNotEmpty()) {
                mergedGlobal.add(queue.removeFirst())
            }

            val partitionedGlobal = mergedGlobal.filter { it.isPinned } +
                mergedGlobal.filter { !it.isPinned }

            val hasDuplicateSortOrders = allNotes.map { it.sortOrder }.distinct().size != allNotes.size
            val now = System.currentTimeMillis()
            val changedNotes = mutableListOf<NoteEntity>()
            partitionedGlobal.forEachIndexed { index, note ->
                val targetSortOrder = index * 1000L
                if (hasDuplicateSortOrders || note.sortOrder != targetSortOrder) {
                    changedNotes.add(
                        note.copy(
                            sortOrder = targetSortOrder,
                            updatedAt = now,
                            syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                        )
                    )
                }
            }

            if (changedNotes.isNotEmpty()) {
                repository.updateSortOrders(changedNotes)
                val uid = currentUser.value?.uid
                if (uid != null) {
                    changedNotes.forEach { changed ->
                        runCatching {
                            FirebaseSyncRepository.upsertNote(getApplication(), uid, changed)
                        }
                    }
                }
            }
        }
    }

    fun deleteCurrentNote() {
        val current = editingNote.value ?: return
        viewModelScope.launch {
            if (current.id != 0L) {
                val trashed = withContext(Dispatchers.IO) {
                    NoteReminderScheduler.cancelReminder(getApplication(), current.id)
                    val now = System.currentTimeMillis()
                    val updated = current.copy(
                        isDeleted = true,
                        deletedAt = now,
                        isArchived = false,
                        isPinned = false,
                        reminderAt = 0L,
                        updatedAt = now,
                        syncId = current.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    repository.insertOrUpdate(updated)
                    updated
                }
                syncNoteUpsertIfSignedIn(trashed)
                showSnackbar(
                    if (isArabic.value) "تم النقل إلى سلة المهملات (يُحذف تلقائياً خلال 30 يوم)"
                    else "Moved to Trash (auto-deletes in 30 days)"
                )
            }
            closeEditor()
        }
    }

    fun deleteNoteDirectly(note: NoteEntity) {
        viewModelScope.launch {
            val trashed = withContext(Dispatchers.IO) {
                NoteReminderScheduler.cancelReminder(getApplication(), note.id)
                val now = System.currentTimeMillis()
                val updated = note.copy(
                    isDeleted = true,
                    deletedAt = now,
                    isArchived = false,
                    isPinned = false,
                    reminderAt = 0L,
                    updatedAt = now,
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                repository.insertOrUpdate(updated)
                updated
            }
            syncNoteUpsertIfSignedIn(trashed)
            showSnackbar(
                if (isArabic.value) "تم النقل إلى سلة المهملات (يُحذف تلقائياً خلال 30 يوم)"
                else "Moved to Trash (auto-deletes in 30 days)"
            )
        }
    }

    fun restoreFromTrash(note: NoteEntity) {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                val updated = note.copy(
                    isDeleted = false,
                    deletedAt = 0L,
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                repository.insertOrUpdate(updated)
                updated
            }
            syncNoteUpsertIfSignedIn(restored)
            showSnackbar(if (isArabic.value) "تمت استعادة الملاحظة ✨" else "Note restored ✨")
        }
    }

    fun deletePermanentlyFromTrash(note: NoteEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                val candidateImages = NoteImageStorageManager.extractImagePaths(note)
                NoteReminderScheduler.cancelReminder(app, note.id)
                repository.deleteNote(note)
                if (note.syncId.isNotBlank()) {
                    noteVersionDao.deleteVersionsForSyncId(note.syncId)
                }
                if (candidateImages.isNotEmpty()) {
                    val remainingVaultMeta = vaultDao.getAllVaultItemsOnce().mapNotNull {
                        LocalDeviceStorageManager.loadVaultNoteMetadata(app, it.id)
                    }
                    NoteImageStorageManager.cleanupOrphanedImages(
                        context = app,
                        candidatePaths = candidateImages,
                        remainingNotes = repository.getAllNotesOnce(),
                        remainingVaultMetaNotes = remainingVaultMeta
                    )
                }
            }
            syncNoteDeleteIfSignedIn(note.syncId)
            showSnackbar(if (isArabic.value) "تم الحذف النهائي" else "Permanently deleted")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val trashed = withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                val items = repository.getTrashedNotesOnce()
                val candidateImages = items.flatMap { NoteImageStorageManager.extractImagePaths(it) }.distinct()
                items.forEach {
                    NoteReminderScheduler.cancelReminder(app, it.id)
                    if (it.syncId.isNotBlank()) {
                        noteVersionDao.deleteVersionsForSyncId(it.syncId)
                    }
                }
                repository.emptyTrash()
                if (candidateImages.isNotEmpty()) {
                    val remainingVaultMeta = vaultDao.getAllVaultItemsOnce().mapNotNull {
                        LocalDeviceStorageManager.loadVaultNoteMetadata(app, it.id)
                    }
                    NoteImageStorageManager.cleanupOrphanedImages(
                        context = app,
                        candidatePaths = candidateImages,
                        remainingNotes = repository.getAllNotesOnce(),
                        remainingVaultMetaNotes = remainingVaultMeta
                    )
                }
                items
            }
            val uid = currentUser.value?.uid
            if (uid != null) {
                withContext(Dispatchers.IO) {
                    trashed.forEach { item ->
                        if (item.syncId.isNotBlank()) {
                            runCatching {
                                FirebaseSyncRepository.deleteNote(getApplication(), uid, item.syncId)
                            }
                        }
                    }
                }
            }
            showSnackbar(if (isArabic.value) "تم تفريغ سلة المهملات نهائياً" else "Trash emptied")
        }
    }

    fun toggleArchive(note: NoteEntity) {
        val nextArchived = !note.isArchived
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                val next = note.copy(
                    isArchived = nextArchived,
                    isDeleted = false,
                    deletedAt = 0L,
                    isPinned = if (nextArchived) false else note.isPinned,
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                repository.insertOrUpdate(next)
                next
            }
            syncNoteUpsertIfSignedIn(updated)
            if (editingNote.value?.id == note.id) {
                closeEditor()
            }
            showSnackbar(
                if (nextArchived) {
                    if (isArabic.value) "تمت أرشفة الملاحظة 📦" else "Note archived 📦"
                } else {
                    if (isArabic.value) "تم إلغاء أرشفة الملاحظة ✨" else "Note unarchived ✨"
                }
            )
        }
    }

    fun togglePin(note: NoteEntity) {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                val next = note.copy(
                    isPinned = !note.isPinned,
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                repository.insertOrUpdate(next)
                next
            }
            syncNoteUpsertIfSignedIn(updated)
        }
    }

    fun toggleFavorite(note: NoteEntity) {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                val next = note.copy(
                    isFavorite = !note.isFavorite,
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                repository.insertOrUpdate(next)
                next
            }
            syncNoteUpsertIfSignedIn(updated)
        }
    }

    fun toggleChecklistItem(note: NoteEntity, itemIndex: Int) {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                val items = ChecklistItem.jsonToList(note.checklistJson).toMutableList()
                if (itemIndex !in items.indices) return@withContext null
                val item = items[itemIndex]
                items[itemIndex] = item.copy(isDone = !item.isDone)
                val next = note.copy(
                    checklistJson = ChecklistItem.listToJson(items),
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                repository.insertOrUpdate(next)
                next
            }
            if (updated != null) {
                syncNoteUpsertIfSignedIn(updated)
            }
        }
    }

    fun changeNoteCategory(note: NoteEntity, category: String) {
        val cleanCategory = category.trim().ifBlank { return }
        if (note.category.equals(cleanCategory, ignoreCase = false)) return
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                val next = note.copy(
                    category = cleanCategory,
                    updatedAt = System.currentTimeMillis(),
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                repository.insertOrUpdate(next)
                next
            }
            syncNoteUpsertIfSignedIn(updated)
        }
    }

    fun pinNotesBatch(notes: List<NoteEntity>, pinned: Boolean) {
        if (notes.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updatedList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    val next = note.copy(
                        isPinned = pinned,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    repository.insertOrUpdate(next)
                    next
                }
            }
            updatedList.forEach { syncNoteUpsertIfSignedIn(it) }
            showSnackbar(
                if (pinned) {
                    if (isArabic.value) "تم تثبيت ${notes.size} عناصر 📌" else "Pinned ${notes.size} notes 📌"
                } else {
                    if (isArabic.value) "تم إلغاء تثبيت ${notes.size} عناصر" else "Unpinned ${notes.size} notes"
                }
            )
        }
    }

    fun favoriteNotesBatch(notes: List<NoteEntity>, favorite: Boolean) {
        if (notes.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updatedList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    val next = note.copy(
                        isFavorite = favorite,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    repository.insertOrUpdate(next)
                    next
                }
            }
            updatedList.forEach { syncNoteUpsertIfSignedIn(it) }
            showSnackbar(
                if (favorite) {
                    if (isArabic.value) "تمت إضافة ${notes.size} إلى المفضلة ⭐" else "Added ${notes.size} to favorites ⭐"
                } else {
                    if (isArabic.value) "تمت إزالة ${notes.size} من المفضلة" else "Removed ${notes.size} from favorites"
                }
            )
        }
    }

    fun changeNotesCategoryBatch(notes: List<NoteEntity>, category: String) {
        val clean = category.trim().ifBlank { return }
        if (notes.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updatedList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    val next = note.copy(
                        category = clean,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    repository.insertOrUpdate(next)
                    next
                }
            }
            updatedList.forEach { syncNoteUpsertIfSignedIn(it) }
            showSnackbar(
                if (isArabic.value) "تم نقل ${notes.size} إلى تصنيف $clean" else "Moved ${notes.size} to $clean"
            )
        }
    }

    fun archiveNotesBatch(notes: List<NoteEntity>, archived: Boolean) {
        if (notes.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updatedList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    val next = note.copy(
                        isArchived = archived,
                        isDeleted = false,
                        deletedAt = 0L,
                        isPinned = if (archived) false else note.isPinned,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    repository.insertOrUpdate(next)
                    next
                }
            }
            updatedList.forEach { syncNoteUpsertIfSignedIn(it) }
            showSnackbar(
                if (archived) {
                    if (isArabic.value) "تمت أرشفة ${notes.size} عناصر 📦" else "Archived ${notes.size} notes 📦"
                } else {
                    if (isArabic.value) "تمت استعادة ${notes.size} من الأرشيف ✨" else "Unarchived ${notes.size} notes ✨"
                }
            )
        }
    }

    fun deleteNotesBatch(notes: List<NoteEntity>) {
        if (notes.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val trashedList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    NoteReminderScheduler.cancelReminder(getApplication(), note.id)
                    val next = note.copy(
                        isDeleted = true,
                        deletedAt = now,
                        isArchived = false,
                        isPinned = false,
                        reminderAt = 0L,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    repository.insertOrUpdate(next)
                    next
                }
            }
            trashedList.forEach { syncNoteUpsertIfSignedIn(it) }
            showSnackbar(
                if (isArabic.value) "تم نقل ${notes.size} إلى سلة المهملات 🗑️" else "Moved ${notes.size} notes to Trash 🗑️"
            )
        }
    }

    fun restoreNotesBatch(notes: List<NoteEntity>) {
        if (notes.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val restoredList = withContext(Dispatchers.IO) {
                notes.map { note ->
                    val next = note.copy(
                        isDeleted = false,
                        deletedAt = 0L,
                        updatedAt = now,
                        syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                    )
                    repository.insertOrUpdate(next)
                    next
                }
            }
            restoredList.forEach { syncNoteUpsertIfSignedIn(it) }
            showSnackbar(
                if (isArabic.value) "تمت استعادة ${notes.size} عناصر ✨" else "Restored ${notes.size} notes ✨"
            )
        }
    }

    fun deleteNotesForeverBatch(notes: List<NoteEntity>) {
        if (notes.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                val candidateImages = notes.flatMap { NoteImageStorageManager.extractImagePaths(it) }.distinct()
                notes.forEach { note ->
                    NoteReminderScheduler.cancelReminder(app, note.id)
                    repository.deleteNote(note)
                }
                if (candidateImages.isNotEmpty()) {
                    val remainingVaultMeta = vaultDao.getAllVaultItemsOnce().mapNotNull {
                        LocalDeviceStorageManager.loadVaultNoteMetadata(app, it.id)
                    }
                    NoteImageStorageManager.cleanupOrphanedImages(
                        context = app,
                        candidatePaths = candidateImages,
                        remainingNotes = repository.getAllNotesOnce(),
                        remainingVaultMetaNotes = remainingVaultMeta
                    )
                }
            }
            notes.forEach { syncNoteDeleteIfSignedIn(it.syncId) }
            showSnackbar(
                if (isArabic.value) "تم الحذف النهائي لـ ${notes.size} عناصر" else "Permanently deleted ${notes.size} notes"
            )
        }
    }

    fun moveNotesToVaultBatch(notes: List<NoteEntity>) {
        if (notes.isEmpty()) return
        notes.forEach { moveNoteToVault(it) }
    }

    private fun syncNoteUpsertIfSignedIn(note: NoteEntity) {
        val uid = currentUser.value?.uid ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                FirebaseSyncRepository.upsertNote(getApplication(), uid, note)
            }.onFailure { e ->
                cloudSyncStatus.value = CloudSyncStatus.Error(
                    messageAr = "تعذر رفع الملاحظة: ${e.localizedMessage ?: "خطأ"}",
                    messageEn = "Upload error: ${e.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    private fun syncNoteDeleteIfSignedIn(syncId: String) {
        val uid = currentUser.value?.uid ?: return
        if (syncId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                FirebaseSyncRepository.deleteNote(getApplication(), uid, syncId)
            }
        }
    }

    // --- Firebase Authentication, Guest Mode & Manual Cloud Sync Triggers ---

    fun openAuthDialog() {
        showAuthDialog.value = true
    }

    fun closeAuthDialog() {
        showAuthDialog.value = false
    }

    fun enterGuestMode(guestName: String = "") {
        val cleanName = guestName.trim()
        if (cleanName.isNotEmpty()) {
            useGoogleAccountName.value = false
            profileFirstName.value = cleanName
            profileLastName.value = ""
            commitPrefs {
                putBoolean("use_google_account_name", false)
                putString("profile_first_name", cleanName)
                putString("profile_last_name", "")
            }
        }
        isGuestMode.value = true
        commitPrefs { putBoolean("is_guest_mode", true) }
        persistSettingsSnapshot(syncToCloud = false)
        showAuthDialog.value = false
        showSnackbar(
            if (isArabic.value) {
                if (cleanName.isNotEmpty()) "مرحباً $cleanName — بياناتك محفوظة محلياً على هاتفك 👤"
                else "تم الدخول بوضع الضيف — بياناتك محفوظة محلياً على هاتفك 👤"
            } else {
                if (cleanName.isNotEmpty()) "Welcome $cleanName — notes saved locally on your device 👤"
                else "Guest Mode active — notes saved locally on your device 👤"
            }
        )
    }

    fun clearAuthMessages() {
        authErrorMessage.value = null
        authInfoMessage.value = null
    }

    fun signInWithGoogleIdToken(idToken: String) {
        viewModelScope.launch {
            authErrorMessage.value = null
            authInfoMessage.value = null
            isAuthBusy.value = true
            val result = FirebaseSyncRepository.signInWithGoogleIdToken(getApplication(), idToken)
            isAuthBusy.value = false
            result.onSuccess { user ->
                switchAccountDataOwnerIfNeeded(user.uid)
                isGuestMode.value = false
                useGoogleAccountName.value = true
                commitPrefs {
                    putBoolean("is_guest_mode", false)
                    putBoolean("use_google_account_name", true)
                }
                syncProfileNameFromUser(user.displayName, forceIfGoogleNaming = true)
                currentUser.value = user
                showAuthDialog.value = false
                if (driveBackupState.value.autoBackupEnabled) {
                    refreshGoogleDriveBackupStatus()
                }
                showSnackbar(
                    if (isArabic.value) "تم إنشاء/ربط حساب Google وتفعيل المزامنة ☁️✨"
                    else "Google account connected — Cloud sync active ☁️✨"
                )
            }.onFailure { err ->
                val msg = if (isArabic.value) {
                    "فشل الدخول عبر Google: ${err.localizedMessage ?: "خطأ غير متوقع"}"
                } else {
                    "Google Sign-In failed: ${err.localizedMessage ?: "Unexpected error"}"
                }
                authErrorMessage.value = msg
                showSnackbar(msg)
            }
        }
    }

    fun signInWithEmailPassword(email: String, password: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            authErrorMessage.value = if (isArabic.value) {
                "يرجى إدخال بريد إلكتروني صحيح"
            } else {
                "Please enter a valid email address"
            }
            return
        }
        if (password.length < 6) {
            authErrorMessage.value = if (isArabic.value) {
                "كلمة المرور يجب أن تكون 6 أحرف على الأقل"
            } else {
                "Password must be at least 6 characters"
            }
            return
        }

        viewModelScope.launch {
            authErrorMessage.value = null
            authInfoMessage.value = null
            isAuthBusy.value = true
            val result = FirebaseSyncRepository.signInWithEmailPassword(getApplication(), trimmedEmail, password)
            isAuthBusy.value = false
            result.onSuccess { user ->
                switchAccountDataOwnerIfNeeded(user.uid)
                isGuestMode.value = false
                commitPrefs { putBoolean("is_guest_mode", false) }
                currentUser.value = user
                showAuthDialog.value = false
                showSnackbar(
                    if (isArabic.value) "تم تسجيل الدخول ومزامنة السحابة بنجاح ✨"
                    else "Signed in & Cloud sync active ✨"
                )
            }.onFailure { err ->
                authErrorMessage.value = mapFirebaseAuthError(err)
            }
        }
    }

    fun signUpWithEmailPassword(
        username: String,
        email: String,
        password: String,
        confirmPassword: String
    ) {
        val trimmedUsername = username.trim()
        if (trimmedUsername.isEmpty()) {
            authErrorMessage.value = if (isArabic.value) {
                "يرجى كتابة اسم المستخدم (حقل إجباري لإنشاء الحساب)"
            } else {
                "Username is required to create an account"
            }
            return
        }
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            authErrorMessage.value = if (isArabic.value) {
                "يرجى إدخال بريد إلكتروني صحيح"
            } else {
                "Please enter a valid email address"
            }
            return
        }
        if (password.length < 6) {
            authErrorMessage.value = if (isArabic.value) {
                "كلمة المرور يجب أن تتكون من 6 أحرف على الأقل"
            } else {
                "Password must be at least 6 characters"
            }
            return
        }
        if (password != confirmPassword) {
            authErrorMessage.value = if (isArabic.value) {
                "كلمتا المرور غير متطابقتين"
            } else {
                "Passwords do not match"
            }
            return
        }

        viewModelScope.launch {
            authErrorMessage.value = null
            authInfoMessage.value = null
            isAuthBusy.value = true
            val result = FirebaseSyncRepository.signUpWithEmailPassword(getApplication(), trimmedEmail, password)
            val createdUser = result.getOrNull()
            if (result.isSuccess && createdUser != null) {
                switchAccountDataOwnerIfNeeded(createdUser.uid)
                useGoogleAccountName.value = false
                commitPrefs {
                    putBoolean("is_guest_mode", false)
                    putBoolean("use_google_account_name", false)
                }
                syncProfileNameFromUser(trimmedUsername, forceIfGoogleNaming = true)

                val renamedUser = FirebaseSyncRepository.updateUserDisplayName(getApplication(), trimmedUsername)
                    .getOrElse { createdUser }

                isAuthBusy.value = false
                isGuestMode.value = false
                currentUser.value = renamedUser
                showAuthDialog.value = false
                showSnackbar(
                    if (isArabic.value) "تم إنشاء الحساب وتفعيل المزامنة السحابية ✨"
                    else "Account created & Cloud sync enabled ✨"
                )
            } else {
                isAuthBusy.value = false
                val err = result.exceptionOrNull() ?: Exception("Sign-up failed")
                authErrorMessage.value = mapFirebaseAuthError(err)
            }
        }
    }

    fun sendPasswordResetEmail(email: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            authErrorMessage.value = if (isArabic.value) {
                "أدخل بريدك الإلكتروني لإرسال رابط استعادة كلمة المرور"
            } else {
                "Enter a valid email to receive a password reset link"
            }
            return
        }

        viewModelScope.launch {
            authErrorMessage.value = null
            authInfoMessage.value = null
            isAuthBusy.value = true
            val result = FirebaseSyncRepository.sendPasswordResetEmail(getApplication(), trimmedEmail)
            isAuthBusy.value = false
            result.onSuccess {
                authInfoMessage.value = if (isArabic.value) {
                    "تم إرسال رابط إعادة تعيين كلمة المرور إلى $trimmedEmail 📩"
                } else {
                    "Password reset link sent to $trimmedEmail 📩"
                }
            }.onFailure { err ->
                authErrorMessage.value = mapFirebaseAuthError(err)
            }
        }
    }

    private fun mapFirebaseAuthError(error: Throwable): String {
        val msg = error.message.orEmpty()
        return when {
            msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                msg.contains("wrong password", ignoreCase = true) ||
                msg.contains("credential is incorrect", ignoreCase = true) ||
                msg.contains("no user record", ignoreCase = true) ->
                if (isArabic.value) "البريد الإلكتروني أو كلمة المرور غير صحيحة" else "Incorrect email or password"
            msg.contains("email address is already in use", ignoreCase = true) ||
                msg.contains("EMAIL_EXISTS", ignoreCase = true) ->
                if (isArabic.value) "هذا البريد الإلكتروني مسجل مسبقاً، يمكنك تسجيل الدخول مباشرة" else "Email is already registered"
            msg.contains("badly formatted", ignoreCase = true) ||
                msg.contains("INVALID_EMAIL", ignoreCase = true) ->
                if (isArabic.value) "صيغة البريد الإلكتروني غير صالحة" else "Invalid email format"
            msg.contains("network", ignoreCase = true) ->
                if (isArabic.value) "تحقق من اتصالك بالإنترنت وحاول مجدداً" else "Network error, please check your connection"
            msg.contains("WEAK_PASSWORD", ignoreCase = true) ->
                if (isArabic.value) "كلمة المرور ضعيفة جداً، اختر كلمة مرور أقوى" else "Password is too weak"
            else ->
                if (isArabic.value) "تعذر إتمام العملية: ${error.localizedMessage ?: "خطأ غير متوقع"}"
                else error.localizedMessage ?: "Authentication error"
        }
    }

    fun syncCloudNow() {
        val uid = currentUser.value?.uid
        if (uid.isNullOrBlank()) {
            showAuthDialog.value = true
            return
        }
        viewModelScope.launch {
            cloudSyncStatus.value = CloudSyncStatus.Syncing
            try {
                reconcileLocalAndCloud(uid)
                if (cloudSyncJob == null || cloudSyncJob?.isActive != true) {
                    startRealTimeCloudSync(uid)
                }
                showSnackbar(
                    if (isArabic.value) "تمت المزامنة السحابية الفورية بنجاح ☁️✨"
                    else "Cloud Firestore sync complete ☁️✨"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cloudSyncStatus.value = toFriendlySyncError(e, isInitial = false)
            }
        }
    }

    internal suspend fun switchAccountDataOwnerIfNeeded(newUid: String) {
        if (newUid.isBlank()) return
        accountSwitchMutex.withLock {
            val lastOwnerUid = prefs.getString(PREF_ACTIVE_DATA_OWNER_UID, "").orEmpty()
            if (lastOwnerUid.isNotBlank() && lastOwnerUid != newUid) {
                runCatching { cloudSyncJob?.cancelAndJoin() }
                cloudSyncJob = null
                runCatching { premiumSyncJob?.cancelAndJoin() }
                premiumSyncJob = null
                runCatching { adminDataSyncJob?.cancelAndJoin() }
                adminDataSyncJob = null
                clearLocalAccountWorkspace(targetNewUid = newUid)
            } else if (lastOwnerUid != newUid) {
                commitPrefs { putString(PREF_ACTIVE_DATA_OWNER_UID, newUid) }
            }
        }
    }

    private suspend fun clearLocalAccountWorkspace(targetNewUid: String? = null) = withContext(NonCancellable) {
        val app = getApplication<Application>()
        withContext(Dispatchers.IO) {
            noteSaveMutex.withLock {
                runCatching {
                    repository.getAllNotesOnce().forEach { note ->
                        NoteReminderScheduler.cancelReminder(app, note.id)
                    }
                }
                repository.deleteAllNotes()
                noteFolderDao.deleteAllFolders()
                vaultDao.deleteAllVaultItems()
                noteVersionDao.deleteAllVersions()
                LocalDeviceStorageManager.clearAccountWorkspaceData(app)
                GoogleDriveBackupScheduler.cancelAll(app)
                GoogleDriveBackupRepository.clearAccountDrivePrefs(prefs)
                runCatching { FluffyWidgetCache.syncFromNotes(app, emptyList()) }
                lastAppliedRemoteSettingsAt = 0L
                commitPrefs {
                    remove("deleted_vault_item_ids")
                    remove("vault_sort_order_ids")
                    remove("local_settings_updated_at")
                    remove("last_remote_settings_at")
                    remove("selected_category")
                    remove("profile_first_name")
                    remove("profile_last_name")
                    remove("profile_avatar_choice")
                    remove("use_google_account_name")
                    remove("cached_admin_emails")
                    remove("is_premium")
                    putBoolean("is_guest_mode", false)
                    if (!targetNewUid.isNullOrBlank()) {
                        putString(PREF_ACTIVE_DATA_OWNER_UID, targetNewUid)
                    } else {
                        remove(PREF_ACTIVE_DATA_OWNER_UID)
                    }
                }
            }
        }
        editingNote.value = null
        isCreatingNew.value = false
        selectedFolderId.value = null
        selectedCategory.value = "ALL"
        searchQuery.value = ""
        isVaultOpen.value = false
        isVaultUnlockedForSession.value = false
        vaultSessionId.value += 1L
        pendingLockedNoteUnlock.value = null
        vaultSortOrderIds.value = emptyList()
        vaultMetaRevision.value += 1L
        profileFirstName.value = ""
        profileLastName.value = ""
        profileAvatarChoice.value = ""
        useGoogleAccountName.value = false
        pendingDriveConsentIntent.value = null
        pendingDriveAction = null
        driveBackupState.value = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
        cloudSyncStatus.value = CloudSyncStatus.Disconnected
    }

    internal suspend fun performSignOut() {
        accountSwitchMutex.withLock {
            withContext(NonCancellable) {
                runCatching { cloudSyncJob?.cancelAndJoin() }
                cloudSyncJob = null
                runCatching { premiumSyncJob?.cancelAndJoin() }
                premiumSyncJob = null
                runCatching { adminDataSyncJob?.cancelAndJoin() }
                adminDataSyncJob = null
                clearLocalAccountWorkspace(targetNewUid = null)
                runCatching { FirebaseSyncRepository.signOut(getApplication()) }
            }
        }
        currentUser.value = null
        ownPremiumRequest.value = null
        adminPremiumRequests.value = emptyList()
        secondaryAdmins.value = emptyList()
        isPrimaryAdminUser.value = false
        isAdminUser.value = false
        isPremium.value = false
        remainingFreeAiQuota.value = com.example.data.model.AiDailyQuotaTracker.getRemainingToday(
            prefs,
            false
        )
        isGuestMode.value = false
        cloudSyncStatus.value = CloudSyncStatus.Disconnected
        pendingDriveConsentIntent.value = null
        pendingDriveAction = null
        driveBackupState.value = GoogleDriveBackupRepository.loadStatusFromPrefs(prefs)
        showAuthDialog.value = false
        isSettingsDrawerOpen.value = false
        showSnackbar(
            if (isArabic.value) "تم تسجيل الخروج من حساب Google"
            else "Signed out from Google account"
        )
    }

    fun signOutFirebase() {
        viewModelScope.launch {
            performSignOut()
        }
    }

    // --- Immutable Literal Vault Operations ---

    fun saveLiteralTextToVault(title: String, literalContent: String) {
        if (title.isEmpty() && literalContent.isEmpty()) return
        viewModelScope.launch {
            val item = withContext(Dispatchers.IO) {
                val saved = LocalDeviceStorageManager.saveLiteralTextToVault(
                    context = getApplication(),
                    title = title,
                    literalContent = literalContent
                )
                vaultDao.insertImmutableItem(saved)
                saved
            }
            vaultMetaRevision.value += 1L
            currentUser.value?.uid?.let { uid ->
                launch(Dispatchers.IO) {
                    FirebaseSyncRepository.upsertVaultItemIfAbsent(getApplication(), uid, item)
                }
            }
            scheduleDebouncedDriveBackupIfEnabled()
            showSnackbar(
                if (isArabic.value) "تم الحفظ حرفياً في الـ Vault وذاكرة الهاتف 🔒"
                else "Saved verbatim in Vault & phone storage 🔒"
            )
        }
    }

    fun createRichNoteInVault(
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
        audioByteSize: Long
    ) {
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val (savedVaultItem, isOver900KbLocal) = withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    val rawNote = NoteEntity(
                        title = title,
                        content = content,
                        pagesJson = pagesJson,
                        category = category,
                        colorPreset = colorPreset,
                        backgroundId = backgroundId,
                        customColorArgb = customColorArgb,
                        isPinned = isPinned,
                        checklistJson = ChecklistItem.listToJson(checklist),
                        audioDurationSec = audioDurationSec,
                        audioFilePath = audioFilePath,
                        audioByteSize = audioByteSize,
                        createdAt = now,
                        updatedAt = now,
                        syncId = UUID.randomUUID().toString()
                    )
                    val over900Kb = NoteImageStorageManager.isNoteOverLocalLimit(rawNote)
                    val saved = LocalDeviceStorageManager.saveNoteAsVaultItem(app, rawNote)
                    vaultDao.insertImmutableItem(saved)
                    if (audioFilePath.isNotBlank() && !audioFilePath.startsWith("content://")) {
                        val oldAudio = java.io.File(audioFilePath)
                        val audioDir = AudioStorageManager.audioDir(app)
                        if (oldAudio.exists() && oldAudio.parentFile?.absolutePath == audioDir.absolutePath) {
                            oldAudio.delete()
                        }
                    }
                    saved to over900Kb
                }
                vaultMetaRevision.value += 1L

                val allowedInCloud = AudioCloudPolicy.canStoreVaultItemInCloud(savedVaultItem) && !isOver900KbLocal
                if (allowedInCloud) {
                    currentUser.value?.uid?.let { uid ->
                        launch(Dispatchers.IO) {
                            FirebaseSyncRepository.upsertVaultItem(app, uid, savedVaultItem)
                        }
                    }
                }
                scheduleDebouncedDriveBackupIfEnabled()
                val isAudio = audioDurationSec > 0 || audioFilePath.isNotBlank()
                showSnackbar(
                    if (isOver900KbLocal) {
                        translateText(
                            appLanguage.value,
                            ar = "حجم الملاحظة تخطى 900 ك.ب — تم حفظها محلياً في الهاتف فقط 🔒📱",
                            fr = "Taille > 900 Ko — enregistrée localement sur le téléphone uniquement 🔒📱",
                            en = "Note exceeds 900 KB — saved locally on your phone only 🔒📱",
                            tzm = "Tazmilt tɛedda 900 KB — tettwaḥfeḍ deg tilifun-ik kan 🔒📱"
                        )
                    } else {
                        translateText(
                            appLanguage.value,
                            ar = if (isAudio) "تم حفظ التسجيل الصوتي في الـ Vault 🎙️🔒" else "تم حفظ المدونة في الـ Vault 📝🔒",
                            fr = if (isAudio) "Note vocale enregistrée dans le Vault 🎙️🔒" else "Note enregistrée dans le Vault 📝🔒",
                            en = if (isAudio) "Voice note saved in Vault 🎙️🔒" else "Note saved in Vault 📝🔒",
                            tzm = if (isAudio) "Tira n yimesli tekles deg Vault 🎙️🔒" else "Tira tekles deg Vault 📝🔒"
                        )
                    }
                )
            } catch (e: Exception) {
                showSnackbar(
                    if (isArabic.value) "تعذر الحفظ في الـ Vault: ${e.localizedMessage}"
                    else "Unable to save in Vault: ${e.localizedMessage}"
                )
            }
        }
    }

    fun updateVaultNoteItem(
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
        reminderAt: Long = existingMeta?.reminderAt ?: 0L,
        showFeedback: Boolean = true
    ) {
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val (updated, isOver900KbLocal) = withContext(Dispatchers.IO) {
                    val decodedPages = NotePagesCodec.decodePages(content, pagesJson)
                    val over900Kb = NoteImageStorageManager.isOverLocalThreshold(
                        NoteImageStorageManager.calculateTotalNoteBytes(title, decodedPages, checklist)
                    )
                    val saved = LocalDeviceStorageManager.updateVaultNoteAndAudioItem(
                        context = app,
                        existingItem = existingItem,
                        existingMeta = existingMeta,
                        title = title,
                        content = content,
                        pagesJson = pagesJson,
                        category = category,
                        colorPreset = colorPreset,
                        backgroundId = backgroundId,
                        customColorArgb = customColorArgb,
                        isPinned = isPinned,
                        checklist = checklist,
                        audioDurationSec = audioDurationSec,
                        audioFilePath = audioFilePath,
                        audioByteSize = audioByteSize,
                        isFavorite = isFavorite,
                        reminderAt = reminderAt
                    )
                    vaultDao.upsertEditedVaultItem(saved)
                    if (reminderAt > System.currentTimeMillis()) {
                        NoteReminderScheduler.scheduleVaultReminder(app, saved.id, reminderAt)
                    } else {
                        NoteReminderScheduler.cancelVaultReminder(app, saved.id)
                    }
                    saved to over900Kb
                }
                vaultMetaRevision.value += 1L

                if (AudioCloudPolicy.canStoreVaultItemInCloud(updated) && !isOver900KbLocal) {
                    currentUser.value?.uid?.let { uid ->
                        launch(Dispatchers.IO) {
                            FirebaseSyncRepository.upsertVaultItem(app, uid, updated)
                        }
                    }
                }
                scheduleDebouncedDriveBackupIfEnabled()
                if (showFeedback) {
                    val isAudio = audioDurationSec > 0 || audioFilePath.isNotBlank()
                    showSnackbar(
                        if (isOver900KbLocal) {
                            translateText(
                                appLanguage.value,
                                ar = "حجم الملاحظة تخطى 900 ك.ب — تم حفظها محلياً في الهاتف فقط 🔒📱",
                                fr = "Taille > 900 Ko — enregistrée localement sur le téléphone uniquement 🔒📱",
                                en = "Note exceeds 900 KB — saved locally on your phone only 🔒📱",
                                tzm = "Tazmilt tɛedda 900 KB — tettwaḥfeḍ deg tilifun-ik kan 🔒📱"
                            )
                        } else {
                            translateText(
                                appLanguage.value,
                                ar = if (isAudio) "تم تحديث التسجيل الصوتي في الـ Vault ✓" else "تم تحديث المدونة في الـ Vault ✓",
                                fr = if (isAudio) "Note vocale mise à jour dans le Vault ✓" else "Note mise à jour dans le Vault ✓",
                                en = if (isAudio) "Voice note updated in Vault ✓" else "Note updated in Vault ✓",
                                tzm = if (isAudio) "Tira n yimesli ttwaseqdec deg Vault ✓" else "Tira ttwaseqdec deg Vault ✓"
                            )
                        }
                    )
                }
            } catch (e: Exception) {
                if (showFeedback) {
                    showSnackbar(
                        if (isArabic.value) "تعذر التحديث: ${e.localizedMessage}"
                        else "Update failed: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun reorderVaultItems(reorderedVisibleItems: List<VaultItemEntity>) {
        if (reorderedVisibleItems.size <= 1) return
        val allCurrent = vaultItems.value
        if (allCurrent.isEmpty()) return
        val metaMap = vaultNoteMetaMap.value
        val visibleIds = reorderedVisibleItems.map { it.id }.toHashSet()
        val queue = ArrayDeque(reorderedVisibleItems)
        val mergedGlobal = mutableListOf<VaultItemEntity>()
        for (item in allCurrent) {
            if (item.id in visibleIds && queue.isNotEmpty()) {
                mergedGlobal.add(queue.removeFirst())
            } else {
                mergedGlobal.add(item)
            }
        }
        while (queue.isNotEmpty()) {
            mergedGlobal.add(queue.removeFirst())
        }
        val partitioned = mergedGlobal.filter { metaMap[it.id]?.isPinned == true } +
            mergedGlobal.filter { metaMap[it.id]?.isPinned != true }
        val newOrderIds = partitioned.map { it.id }
        vaultSortOrderIds.value = newOrderIds
        viewModelScope.launch(Dispatchers.IO) {
            saveVaultSortOrderIds(newOrderIds)
        }
    }

    private fun updateVaultItemQuickFields(
        item: VaultItemEntity,
        transform: (NoteEntity) -> NoteEntity,
        onComplete: ((NoteEntity) -> Unit)? = null
    ) {
        val currentMeta = vaultNoteMetaMap.value[item.id]
        val isAudio = AudioCloudPolicy.isAudioFile(item.mimeType, item.fileName) ||
            ((currentMeta?.audioDurationSec ?: 0) > 0 && item.localFilePath.isNotBlank())
        val baseNote = currentMeta ?: NoteEntity(
            id = 0L,
            title = item.title,
            content = item.literalContent,
            category = when {
                isAudio -> if (isArabic.value) "تسجيل صوتي" else "Audio"
                item.fileName.isNotEmpty() -> if (isArabic.value) "ملف محمي" else "File"
                else -> if (isArabic.value) "عام" else "General"
            },
            colorPreset = when {
                isAudio -> GlassTint.ROSE.id
                item.fileName.isNotEmpty() -> GlassTint.CYAN.id
                else -> GlassTint.AMETHYST.id
            },
            audioFilePath = if (isAudio) item.localFilePath else "",
            audioByteSize = if (isAudio) item.byteSize else 0L,
            createdAt = item.createdAt,
            updatedAt = System.currentTimeMillis(),
            syncId = item.id
        )
        val nextNote = transform(baseNote)
        updateVaultNoteItem(
            existingItem = item,
            existingMeta = currentMeta,
            title = nextNote.title,
            content = nextNote.content,
            pagesJson = nextNote.pagesJson,
            category = nextNote.category,
            colorPreset = nextNote.colorPreset,
            backgroundId = nextNote.backgroundId,
            customColorArgb = nextNote.customColorArgb,
            isPinned = nextNote.isPinned,
            checklist = ChecklistItem.jsonToList(nextNote.checklistJson),
            audioDurationSec = nextNote.audioDurationSec,
            audioFilePath = nextNote.audioFilePath,
            audioByteSize = nextNote.audioByteSize,
            isFavorite = nextNote.isFavorite,
            reminderAt = nextNote.reminderAt,
            showFeedback = false
        )
        onComplete?.invoke(nextNote)
    }

    fun toggleVaultItemPin(item: VaultItemEntity) {
        updateVaultItemQuickFields(item, transform = { it.copy(isPinned = !it.isPinned) })
    }

    fun toggleVaultItemFavorite(item: VaultItemEntity) {
        updateVaultItemQuickFields(item, transform = { it.copy(isFavorite = !it.isFavorite) })
    }

    fun changeVaultItemCategory(item: VaultItemEntity, category: String) {
        val clean = category.trim().ifBlank { return }
        updateVaultItemQuickFields(item, transform = { it.copy(category = clean) })
    }

    fun pinVaultItemsBatch(items: List<VaultItemEntity>, pinned: Boolean) {
        items.forEach { item ->
            updateVaultItemQuickFields(item, transform = { it.copy(isPinned = pinned) })
        }
    }

    fun favoriteVaultItemsBatch(items: List<VaultItemEntity>, favorite: Boolean) {
        items.forEach { item ->
            updateVaultItemQuickFields(item, transform = { it.copy(isFavorite = favorite) })
        }
    }

    fun changeVaultItemsCategoryBatch(items: List<VaultItemEntity>, category: String) {
        val clean = category.trim().ifBlank { return }
        items.forEach { item ->
            updateVaultItemQuickFields(item, transform = { it.copy(category = clean) })
        }
    }

    fun deleteVaultItemsBatch(items: List<VaultItemEntity>) {
        items.forEach { deleteVaultItem(it) }
    }

    fun moveVaultItemsToNotesBatch(items: List<VaultItemEntity>) {
        items.forEach { moveVaultItemToNotes(it) }
    }

    fun toggleVaultChecklistItem(item: VaultItemEntity, itemIndex: Int) {
        updateVaultItemQuickFields(
            item = item,
            transform = { note ->
                val list = ChecklistItem.jsonToList(note.checklistJson).toMutableList()
                if (itemIndex !in list.indices) return@updateVaultItemQuickFields note
                list[itemIndex] = list[itemIndex].copy(isDone = !list[itemIndex].isDone)
                note.copy(checklistJson = ChecklistItem.listToJson(list))
            }
        )
    }

    fun setVaultItemReminder(item: VaultItemEntity, reminderAtMillis: Long) {
        val cleanReminder = reminderAtMillis.coerceAtLeast(0L)
        updateVaultItemQuickFields(
            item = item,
            transform = { it.copy(reminderAt = cleanReminder) },
            onComplete = {
                showSnackbar(
                    if (cleanReminder > 0L) {
                        val formatted = NoteReminderScheduler.formatReminderBadgeText(cleanReminder, isArabic.value)
                        translateText(
                            appLanguage.value,
                            ar = "تم ضبط التذكير: $formatted 🔔",
                            fr = "Rappel défini : $formatted 🔔",
                            en = "Reminder set: $formatted 🔔",
                            tzm = "Asmekti yettusbadu: $formatted 🔔"
                        )
                    } else {
                        translateText(
                            appLanguage.value,
                            ar = "تم إلغاء التذكير",
                            fr = "Rappel supprimé",
                            en = "Reminder cleared",
                            tzm = "Asmekti yettwakkes"
                        )
                    }
                )
            }
        )
    }

    fun saveFileToVault(uri: Uri) {
        viewModelScope.launch {
            try {
                val item = withContext(Dispatchers.IO) {
                    val saved = LocalDeviceStorageManager.saveFileUriLiterallyToVault(
                        context = getApplication(),
                        uri = uri
                    )
                    vaultDao.insertImmutableItem(saved)
                    saved
                }
                val allowedInCloud = AudioCloudPolicy.canStoreVaultItemInCloud(item)
                if (allowedInCloud) {
                    currentUser.value?.uid?.let { uid ->
                        launch(Dispatchers.IO) {
                            FirebaseSyncRepository.upsertVaultItemIfAbsent(getApplication(), uid, item)
                        }
                    }
                    scheduleDebouncedDriveBackupIfEnabled()
                    showSnackbar(
                        if (isArabic.value) "تم حفظ الملف حرفياً في ذاكرة الهاتف والـ Vault 🔒"
                        else "File saved verbatim in phone storage & Vault 🔒"
                    )
                } else {
                    showSnackbar(
                        if (isArabic.value) "التسجيل يتعدى 900 م.ب — محفوظ في الهاتف فقط ولن يُخزَّن سحابياً 🔒"
                        else "Audio > 900 MB — saved locally only, excluded from cloud 🔒"
                    )
                }
            } catch (e: Exception) {
                showSnackbar(
                    if (isArabic.value) "تعذر حفظ الملف: ${e.localizedMessage}"
                    else "Unable to save file: ${e.localizedMessage}"
                )
            }
        }
    }

    fun exportVaultItemToUri(item: VaultItemEntity, destUri: Uri) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    LocalDeviceStorageManager.exportVaultItemToUri(getApplication(), item, destUri)
                }
                showSnackbar(
                    if (isArabic.value) "تم تصدير النسخة الحرفية إلى ذاكرة الهاتف 📁"
                    else "Literal copy exported to phone storage 📁"
                )
            } catch (e: Exception) {
                showSnackbar(
                    if (isArabic.value) "تعذر التصدير: ${e.localizedMessage}"
                    else "Export failed: ${e.localizedMessage}"
                )
            }
        }
    }

    fun deleteVaultItem(item: VaultItemEntity) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val app = getApplication<Application>()
                    val existingMeta = LocalDeviceStorageManager.loadVaultNoteMetadata(app, item.id)
                    val candidateImages = existingMeta?.let { NoteImageStorageManager.extractImagePaths(it) }.orEmpty()
                    NoteReminderScheduler.cancelVaultReminder(app, item.id)
                    markVaultIdDeleted(item.id)
                    vaultDao.deleteVaultItemById(item.id)
                    LocalDeviceStorageManager.deleteVaultItemFromDisk(app, item)
                    if (candidateImages.isNotEmpty()) {
                        val remainingVaultMeta = vaultDao.getAllVaultItemsOnce().mapNotNull {
                            LocalDeviceStorageManager.loadVaultNoteMetadata(app, it.id)
                        }
                        NoteImageStorageManager.cleanupOrphanedImages(
                            context = app,
                            candidatePaths = candidateImages,
                            remainingNotes = repository.getAllNotesOnce(),
                            remainingVaultMetaNotes = remainingVaultMeta
                        )
                    }
                }
                currentUser.value?.uid?.let { uid ->
                    launch(Dispatchers.IO) {
                        FirebaseSyncRepository.deleteVaultItem(getApplication(), uid, item.id)
                    }
                }
                scheduleDebouncedDriveBackupIfEnabled()
                showSnackbar(
                    translateText(
                        appLanguage.value,
                        ar = "تم حذف المستند من الـ Vault 🗑️",
                        fr = "Document supprimé du Vault 🗑️",
                        en = "Deleted from Vault 🗑️",
                        tzm = "Yettwakkes seg Vault 🗑️"
                    )
                )
            } catch (e: Exception) {
                showSnackbar(
                    if (isArabic.value) "تعذر الحذف: ${e.localizedMessage}"
                    else "Unable to delete: ${e.localizedMessage}"
                )
            }
        }
    }

    fun moveNoteToVault(note: NoteEntity) {
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val hasAudio = note.audioDurationSec > 0 || note.audioFilePath.isNotBlank()
                val isNonEmpty = withContext(Dispatchers.Default) {
                    note.title.isNotEmpty() ||
                        NotePagesCodec.hasAnyContent(note.content, note.pagesJson) ||
                        ChecklistItem.jsonToList(note.checklistJson).any { it.text.isNotEmpty() } ||
                        hasAudio
                }
                if (!isNonEmpty) {
                    showSnackbar(
                        translateText(
                            appLanguage.value,
                            ar = "الملاحظة فارغة ولا تحتوي على محتوى للنقل",
                            fr = "La note est vide",
                            en = "Note is empty",
                            tzm = "Tira d tilemt"
                        )
                    )
                    return@launch
                }

                val savedVaultItem = withContext(Dispatchers.IO) {
                    val saved = LocalDeviceStorageManager.saveNoteAsVaultItem(app, note)
                    vaultDao.insertImmutableItem(saved)
                    if (note.id != 0L) {
                        NoteReminderScheduler.cancelReminder(getApplication(), note.id)
                        repository.deleteNote(note)
                    }
                    if (note.audioFilePath.isNotBlank() && !note.audioFilePath.startsWith("content://")) {
                        val oldAudio = java.io.File(note.audioFilePath)
                        val audioDir = AudioStorageManager.audioDir(app)
                        if (oldAudio.exists() && oldAudio.parentFile?.absolutePath == audioDir.absolutePath) {
                            oldAudio.delete()
                        }
                    }
                    saved
                }

                val uid = currentUser.value?.uid
                if (uid != null && AudioCloudPolicy.canStoreVaultItemInCloud(savedVaultItem)) {
                    launch(Dispatchers.IO) {
                        FirebaseSyncRepository.upsertVaultItemIfAbsent(app, uid, savedVaultItem)
                    }
                }
                if (note.syncId.isNotBlank()) {
                    syncNoteDeleteIfSignedIn(note.syncId)
                }
                scheduleDebouncedDriveBackupIfEnabled()
                val activeEditor = editingNote.value
                if (activeEditor != null && ((note.id != 0L && activeEditor.id == note.id) || (note.syncId.isNotBlank() && activeEditor.syncId == note.syncId))) {
                    closeEditor()
                }

                showSnackbar(
                    translateText(
                        appLanguage.value,
                        ar = if (hasAudio) "تم نقل التسجيل الصوتي إلى الـ Vault 🔒" else "تم نقل المسودة إلى الـ Vault 🔒",
                        fr = if (hasAudio) "Enregistrement déplacé vers le Vault 🔒" else "Note déplacée vers le Vault 🔒",
                        en = if (hasAudio) "Recording moved to Vault 🔒" else "Note moved to Vault 🔒",
                        tzm = if (hasAudio) "Asekles yemmutti ɣer Vault 🔒" else "Tira temmutti ɣer Vault 🔒"
                    )
                )
            } catch (e: Exception) {
                showSnackbar(
                    if (isArabic.value) "تعذر النقل إلى الـ Vault: ${e.localizedMessage}"
                    else "Unable to move to Vault: ${e.localizedMessage}"
                )
            }
        }
    }

    fun moveVaultItemToNotes(item: VaultItemEntity, editedNote: NoteEntity? = null) {
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val savedNote = withContext(Dispatchers.IO) {
                    val sourceItem = if (editedNote != null) {
                        val existingMeta = LocalDeviceStorageManager.loadVaultNoteMetadata(app, item.id)
                        LocalDeviceStorageManager.updateVaultNoteAndAudioItem(
                            context = app,
                            existingItem = item,
                            existingMeta = existingMeta,
                            title = editedNote.title,
                            content = editedNote.content,
                            pagesJson = editedNote.pagesJson,
                            category = editedNote.category,
                            colorPreset = editedNote.colorPreset,
                            backgroundId = editedNote.backgroundId,
                            customColorArgb = editedNote.customColorArgb,
                            isPinned = editedNote.isPinned,
                            checklist = ChecklistItem.jsonToList(editedNote.checklistJson),
                            audioDurationSec = editedNote.audioDurationSec,
                            audioFilePath = editedNote.audioFilePath,
                            audioByteSize = editedNote.audioByteSize,
                            isFavorite = editedNote.isFavorite,
                            reminderAt = editedNote.reminderAt
                        )
                    } else {
                        item
                    }
                    val minOrder = repository.getMinSortOrder() - 1000L
                    val restoredNote = LocalDeviceStorageManager.buildNoteFromVaultItem(
                        context = app,
                        item = sourceItem,
                        isArabic = isArabic.value,
                        targetSortOrder = minOrder
                    )
                    val insertedId = repository.insertOrUpdate(restoredNote)
                    val persisted = if (insertedId > 0L) restoredNote.copy(id = insertedId) else restoredNote
                    NoteReminderScheduler.cancelVaultReminder(app, sourceItem.id)
                    if (persisted.reminderAt > System.currentTimeMillis()) {
                        NoteReminderScheduler.scheduleReminder(app, persisted.id, persisted.reminderAt, persisted.syncId)
                    }
                    markVaultIdDeleted(sourceItem.id)
                    vaultDao.deleteVaultItemById(sourceItem.id)
                    LocalDeviceStorageManager.deleteVaultItemFromDisk(app, sourceItem)
                    persisted
                }
                syncNoteUpsertIfSignedIn(savedNote)
                currentUser.value?.uid?.let { uid ->
                    launch(Dispatchers.IO) {
                        FirebaseSyncRepository.deleteVaultItem(app, uid, item.id)
                    }
                }
                scheduleDebouncedDriveBackupIfEnabled()

                val isAudio = AudioCloudPolicy.isAudioFile(item.mimeType, item.fileName) ||
                    savedNote.audioDurationSec > 0 || savedNote.audioFilePath.isNotBlank()
                showSnackbar(
                    translateText(
                        appLanguage.value,
                        ar = if (isAudio) "تم نقل التسجيل الصوتي إلى التسجيلات ✨" else "تم نقل المسودة إلى الواجهة الرئيسية ✨",
                        fr = if (isAudio) "Enregistrement restauré depuis le Vault ✨" else "Note déplacée hors du Vault ✨",
                        en = if (isAudio) "Recording moved to Audio & Notes ✨" else "Note moved out of Vault ✨",
                        tzm = if (isAudio) "Asekles yuɣal-d seg Vault ✨" else "Tira tuɣal-d seg Vault ✨"
                    )
                )
            } catch (e: Exception) {
                showSnackbar(
                    if (isArabic.value) "تعذر النقل من الـ Vault: ${e.localizedMessage}"
                    else "Unable to move from Vault: ${e.localizedMessage}"
                )
            }
        }
    }

    // --- Google Drive Automatic AppData Backup & Restore ---

    private fun updateDriveState(transform: (GoogleDriveBackupUiState) -> GoogleDriveBackupUiState) {
        val next = transform(driveBackupState.value)
        driveBackupState.value = next
        GoogleDriveBackupRepository.saveStatusToPrefs(prefs, next)
    }

    private fun scheduleDebouncedDriveBackupIfEnabled() {
        val state = driveBackupState.value
        if (state.autoBackupEnabled && state.isAuthorized) {
            GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(getApplication())
        }
    }

    fun setDriveAutoBackupEnabled(enabled: Boolean) {
        updateDriveState {
            it.copy(
                autoBackupEnabled = enabled,
                lastError = null
            )
        }
        val app = getApplication<Application>()
        if (!enabled) {
            GoogleDriveBackupScheduler.cancelAll(app)
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "تم إيقاف النسخ التلقائي إلى Google Drive",
                    fr = "Sauvegarde automatique Google Drive désactivée",
                    en = "Google Drive auto backup disabled",
                    tzm = "Asekles awurman n Google Drive yensa"
                )
            )
            return
        }

        viewModelScope.launch {
            if (driveBackupState.value.isAuthorized) {
                GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
                GoogleDriveBackupScheduler.triggerDebouncedAutoBackup(app, delaySeconds = 4L)
                showSnackbar(
                    translateText(
                        appLanguage.value,
                        ar = "تم تفعيل النسخ الاحتياطي التلقائي إلى Google Drive ☁️✨",
                        fr = "Sauvegarde automatique Google Drive activée ☁️✨",
                        en = "Google Drive auto backup enabled ☁️✨",
                        tzm = "Asekles awurman n Google Drive yermed ☁️✨"
                    )
                )
                return@launch
            }

            when (val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(app)) {
                is DriveTokenResult.Authorized -> {
                    updateDriveState {
                        it.copy(
                            autoBackupEnabled = true,
                            isAuthorized = true,
                            needsConsent = false,
                            lastError = null
                        )
                    }
                    GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
                    performDriveBackupWithToken(tokenResult.accessToken)
                }
                is DriveTokenResult.NeedsConsent -> {
                    pendingDriveAction = DrivePendingAction.ENABLE_AUTO
                    updateDriveState {
                        it.copy(
                            autoBackupEnabled = true,
                            isAuthorized = false,
                            needsConsent = true,
                            lastError = null
                        )
                    }
                    pendingDriveConsentIntent.value = tokenResult.pendingIntent
                }
                is DriveTokenResult.Failed -> {
                    updateDriveState {
                        it.copy(
                            autoBackupEnabled = true,
                            lastError = tokenResult.message
                        )
                    }
                }
            }
        }
    }

    fun refreshGoogleDriveBackupStatus() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            when (val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(app)) {
                is DriveTokenResult.Authorized -> {
                    val info = GoogleDriveBackupRepository.findLatestBackup(tokenResult.accessToken).getOrNull()
                    updateDriveState { cur ->
                        val bestTime = maxOf(cur.lastBackupAt, info?.modifiedTimeMs ?: 0L)
                        val bestSize = info?.sizeBytes?.takeIf { it > 0L } ?: cur.lastBackupSizeBytes
                        cur.copy(
                            isAuthorized = true,
                            needsConsent = false,
                            lastBackupAt = bestTime,
                            lastBackupSizeBytes = bestSize,
                            lastError = null
                        )
                    }
                    if (driveBackupState.value.autoBackupEnabled) {
                        GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
                    }
                }
                is DriveTokenResult.NeedsConsent -> {
                    updateDriveState {
                        it.copy(isAuthorized = false, needsConsent = true)
                    }
                }
                is DriveTokenResult.Failed -> Unit
            }
        }
    }

    fun backUpToGoogleDriveNow() {
        if (driveBackupState.value.isBusy || driveBackupState.value.isRestoring) return
        viewModelScope.launch {
            val app = getApplication<Application>()
            updateDriveState { it.copy(isBusy = true, isRestoring = false, lastError = null) }
            when (val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(app)) {
                is DriveTokenResult.NeedsConsent -> {
                    pendingDriveAction = DrivePendingAction.BACKUP_NOW
                    updateDriveState {
                        it.copy(isBusy = false, isAuthorized = false, needsConsent = true)
                    }
                    pendingDriveConsentIntent.value = tokenResult.pendingIntent
                }
                is DriveTokenResult.Failed -> {
                    updateDriveState { it.copy(isBusy = false, lastError = tokenResult.message) }
                    showSnackbar(
                        translateText(
                            appLanguage.value,
                            ar = "تعذر الاتصال بـ Google Drive: ${tokenResult.message}",
                            fr = "Connexion Google Drive impossible : ${tokenResult.message}",
                            en = "Google Drive authorization failed: ${tokenResult.message}",
                            tzm = "Yella wugur deg Google Drive: ${tokenResult.message}"
                        )
                    )
                }
                is DriveTokenResult.Authorized -> {
                    performDriveBackupWithToken(tokenResult.accessToken)
                }
            }
        }
    }

    fun restoreFromGoogleDriveNow() {
        if (driveBackupState.value.isBusy || driveBackupState.value.isRestoring) return
        viewModelScope.launch {
            val app = getApplication<Application>()
            updateDriveState { it.copy(isBusy = true, isRestoring = true, lastError = null) }
            when (val tokenResult = GoogleDriveBackupRepository.requestSilentAccessToken(app)) {
                is DriveTokenResult.NeedsConsent -> {
                    pendingDriveAction = DrivePendingAction.RESTORE_NOW
                    updateDriveState {
                        it.copy(isBusy = false, isRestoring = false, isAuthorized = false, needsConsent = true)
                    }
                    pendingDriveConsentIntent.value = tokenResult.pendingIntent
                }
                is DriveTokenResult.Failed -> {
                    updateDriveState {
                        it.copy(isBusy = false, isRestoring = false, lastError = tokenResult.message)
                    }
                    showSnackbar(
                        translateText(
                            appLanguage.value,
                            ar = "تعذر الاتصال بـ Google Drive: ${tokenResult.message}",
                            fr = "Connexion Google Drive impossible : ${tokenResult.message}",
                            en = "Google Drive authorization failed: ${tokenResult.message}",
                            tzm = "Yella wugur deg Google Drive: ${tokenResult.message}"
                        )
                    )
                }
                is DriveTokenResult.Authorized -> {
                    performDriveRestoreWithToken(tokenResult.accessToken)
                }
            }
        }
    }

    fun consumePendingDriveConsentIntent() {
        pendingDriveConsentIntent.value = null
    }

    fun onGoogleDriveConsentLaunchFailed(errorMessage: String?) {
        pendingDriveAction = null
        updateDriveState {
            it.copy(
                isBusy = false,
                isRestoring = false,
                lastError = errorMessage ?: "Unable to launch Google Drive consent"
            )
        }
    }

    fun onGoogleDriveConsentResult(data: Intent?, isCancelled: Boolean) {
        val action = pendingDriveAction
        pendingDriveAction = null
        if (isCancelled || data == null) {
            updateDriveState {
                it.copy(isBusy = false, isRestoring = false)
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "تم إلغاء إذن Google Drive",
                    fr = "Autorisation Google Drive annulée",
                    en = "Google Drive permission cancelled",
                    tzm = "Tasiregt n Google Drive tettwasefsex"
                )
            )
            return
        }

        val app = getApplication<Application>()
        val tokenResult = GoogleDriveBackupRepository.extractTokenFromIntent(app, data)
        val token = tokenResult.getOrNull()
        if (token.isNullOrBlank()) {
            val msg = tokenResult.exceptionOrNull()?.localizedMessage ?: "Authorization failed"
            updateDriveState { it.copy(isBusy = false, isRestoring = false, lastError = msg) }
            showSnackbar(msg)
            return
        }

        updateDriveState {
            it.copy(
                isAuthorized = true,
                needsConsent = false,
                lastError = null
            )
        }
        if (driveBackupState.value.autoBackupEnabled) {
            GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
        }

        viewModelScope.launch {
            when (action) {
                DrivePendingAction.RESTORE_NOW -> performDriveRestoreWithToken(token)
                DrivePendingAction.BACKUP_NOW,
                DrivePendingAction.ENABLE_AUTO,
                null -> performDriveBackupWithToken(token)
            }
        }
    }

    private suspend fun performDriveBackupWithToken(accessToken: String) {
        val app = getApplication<Application>()
        updateDriveState { it.copy(isBusy = true, isRestoring = false, lastError = null) }
        try {
            val json = buildCurrentFullBackupJson()
            val info = GoogleDriveBackupRepository.uploadBackupJson(
                accessToken = accessToken,
                jsonContent = json
            ).getOrThrow()

            val now = info.modifiedTimeMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            val sizeBytes = info.sizeBytes.takeIf { it > 0L }
                ?: json.toByteArray(Charsets.UTF_8).size.toLong()
            updateDriveState {
                it.copy(
                    isAuthorized = true,
                    needsConsent = false,
                    isBusy = false,
                    isRestoring = false,
                    lastBackupAt = now,
                    lastBackupSizeBytes = sizeBytes,
                    lastError = null
                )
            }
            if (driveBackupState.value.autoBackupEnabled) {
                GoogleDriveBackupScheduler.schedulePeriodicBackup(app)
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "تم حفظ النسخة الاحتياطية في Google Drive ☁️✨",
                    fr = "Sauvegarde enregistrée sur Google Drive ☁️✨",
                    en = "Backup saved to Google Drive ☁️✨",
                    tzm = "Asekles yettwasekles deg Google Drive ☁️✨"
                )
            )
        } catch (unauth: DriveUnauthorizedException) {
            updateDriveState {
                it.copy(
                    isAuthorized = false,
                    needsConsent = true,
                    isBusy = false,
                    isRestoring = false,
                    lastError = unauth.message
                )
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "انتهت صلاحية إذن Google Drive — أعد الضغط للموافقة",
                    fr = "Autorisation Google Drive expirée — appuyez à nouveau",
                    en = "Google Drive authorization expired — tap again to reconnect",
                    tzm = "Tasiregt n Google Drive tfuk — senned tikkelt-nniḍen"
                )
            )
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Drive backup failed"
            updateDriveState {
                it.copy(
                    isAuthorized = true,
                    isBusy = false,
                    isRestoring = false,
                    lastError = msg
                )
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "تعذر النسخ إلى Google Drive: $msg",
                    fr = "Échec de sauvegarde Drive : $msg",
                    en = "Drive backup failed: $msg",
                    tzm = "Yella wugur deg usekles Drive: $msg"
                )
            )
        }
    }

    private suspend fun performDriveRestoreWithToken(accessToken: String) {
        updateDriveState { it.copy(isBusy = true, isRestoring = true, lastError = null) }
        try {
            val latest = GoogleDriveBackupRepository.findLatestBackup(accessToken).getOrThrow()
            if (latest == null || latest.fileId.isBlank()) {
                updateDriveState {
                    it.copy(
                        isAuthorized = true,
                        needsConsent = false,
                        isBusy = false,
                        isRestoring = false,
                        lastError = null
                    )
                }
                showSnackbar(
                    translateText(
                        appLanguage.value,
                        ar = "لا توجد نسخة احتياطية في Google Drive بعد",
                        fr = "Aucune sauvegarde trouvée sur Google Drive",
                        en = "No backup found in Google Drive yet",
                        tzm = "Ulac asekles deg Google Drive ar tura"
                    )
                )
                return
            }

            val json = GoogleDriveBackupRepository.downloadBackupJson(
                accessToken = accessToken,
                fileId = latest.fileId
            ).getOrThrow()

            applyRestoredBackupBundle(json)
            updateDriveState { cur ->
                cur.copy(
                    isAuthorized = true,
                    needsConsent = false,
                    isBusy = false,
                    isRestoring = false,
                    lastBackupAt = maxOf(cur.lastBackupAt, latest.modifiedTimeMs),
                    lastBackupSizeBytes = latest.sizeBytes.takeIf { it > 0L } ?: cur.lastBackupSizeBytes,
                    lastError = null
                )
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "تمت استعادة النسخة الاحتياطية من Google Drive بنجاح ✨",
                    fr = "Sauvegarde restaurée depuis Google Drive ✨",
                    en = "Restored backup from Google Drive ✨",
                    tzm = "Tririt seg Google Drive tedda akken iwata ✨"
                )
            )
        } catch (unauth: DriveUnauthorizedException) {
            updateDriveState {
                it.copy(
                    isAuthorized = false,
                    needsConsent = true,
                    isBusy = false,
                    isRestoring = false,
                    lastError = unauth.message
                )
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "انتهت صلاحية إذن Google Drive — أعد الضغط للموافقة",
                    fr = "Autorisation Google Drive expirée — appuyez à nouveau",
                    en = "Google Drive authorization expired — tap again to reconnect",
                    tzm = "Tasiregt n Google Drive tfuk — senned tikkelt-nniḍen"
                )
            )
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Drive restore failed"
            updateDriveState {
                it.copy(
                    isBusy = false,
                    isRestoring = false,
                    lastError = msg
                )
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "تعذرت الاستعادة من Google Drive: $msg",
                    fr = "Échec de restauration Drive : $msg",
                    en = "Drive restore failed: $msg",
                    tzm = "Yella wugur deg tririt Drive: $msg"
                )
            )
        }
    }

    private suspend fun buildCurrentFullBackupJson(): String = withContext(Dispatchers.IO) {
        val notes = db.noteDao().getAllNotesOnce()
        val vault = vaultDao.getAllVaultItemsOnce()
        val folders = noteFolderDao.getAllFoldersOnce()
        LocalDeviceStorageManager.buildAndPersistFullBackupJson(
            context = getApplication(),
            settings = currentSettingsSnapshot(),
            notes = notes,
            vaultItems = vault,
            folders = folders
        )
    }

    private suspend fun applyRestoredBackupBundle(jsonString: String) = withContext(Dispatchers.IO) {
        val bundle = LocalDeviceStorageManager.parseFullBackupBundle(jsonString)

        bundle.settings?.let { restoredSettings ->
            withContext(Dispatchers.Main) {
                applyRestoredSettings(restoredSettings, fromRemote = false)
            }
        }

        // Restore folders topologically (parents before children) and track ID remap for notes
        val existingFolders = noteFolderDao.getAllFoldersOnce().toMutableList()
        val folderIdRemap = HashMap<Long, Long>()
        val remainingFolders = bundle.folders.toMutableList()
        val bundleFolderIds = bundle.folders.map { it.id }.toHashSet()
        var madeProgress = true
        while (remainingFolders.isNotEmpty() && madeProgress) {
            madeProgress = false
            val iterator = remainingFolders.iterator()
            while (iterator.hasNext()) {
                val folder = iterator.next()
                val parentId = folder.parentFolderId
                val canPlace = parentId == null ||
                    folderIdRemap.containsKey(parentId) ||
                    (parentId !in bundleFolderIds)
                if (canPlace) {
                    val mappedParentId = when {
                        parentId == null -> null
                        folderIdRemap.containsKey(parentId) -> folderIdRemap[parentId]
                        else -> null
                    }
                    val existingMatch = existingFolders.firstOrNull {
                        it.name == folder.name && it.parentFolderId == mappedParentId
                    }
                    val targetId = if (existingMatch != null) {
                        existingMatch.id
                    } else {
                        val toInsert = folder.copy(id = 0L, parentFolderId = mappedParentId)
                        val newId = noteFolderDao.insertFolder(toInsert)
                        if (newId > 0L) {
                            existingFolders.add(toInsert.copy(id = newId))
                        }
                        newId
                    }
                    if (folder.id > 0L && targetId > 0L) {
                        folderIdRemap[folder.id] = targetId
                    }
                    iterator.remove()
                    madeProgress = true
                }
            }
        }
        // Any remaining cyclic/orphaned folders get attached safely at root level
        remainingFolders.forEach { folder ->
            val existingMatch = existingFolders.firstOrNull {
                it.name == folder.name && it.parentFolderId == null
            }
            val targetId = if (existingMatch != null) {
                existingMatch.id
            } else {
                val toInsert = folder.copy(id = 0L, parentFolderId = null)
                val newId = noteFolderDao.insertFolder(toInsert)
                if (newId > 0L) {
                    existingFolders.add(toInsert.copy(id = newId))
                }
                newId
            }
            if (folder.id > 0L && targetId > 0L) {
                folderIdRemap[folder.id] = targetId
            }
        }

        // Restore notes verbatim without losing or altering existing local notes
        val existingNotes = db.noteDao().getAllNotesOnce()
        val existingKeys = existingNotes.map { "${it.createdAt}|${it.title}|${it.content}" }.toHashSet()
        val existingSyncIds = existingNotes.map { it.syncId }.toHashSet()
        val uid = currentUser.value?.uid

        var nextFallbackSortOrder = (existingNotes.maxOfOrNull { it.sortOrder } ?: 0L) + 1000L
        val allBundleSortOrdersZero = bundle.notes.size > 1 && bundle.notes.all { it.sortOrder == 0L }

        bundle.notes.forEach { note ->
            val key = "${note.createdAt}|${note.title}|${note.content}"
            if (key !in existingKeys && note.syncId !in existingSyncIds) {
                val resolvedSortOrder = if (allBundleSortOrdersZero || (note.sortOrder == 0L && existingNotes.isNotEmpty())) {
                    nextFallbackSortOrder.also { nextFallbackSortOrder += 1000L }
                } else {
                    note.sortOrder
                }
                val remappedFolderId = note.folderId?.let { origId ->
                    folderIdRemap[origId] ?: origId.takeIf { id -> existingFolders.any { it.id == id } }
                }
                val prepared = note.copy(
                    id = 0L,
                    folderId = remappedFolderId,
                    sortOrder = resolvedSortOrder,
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                val insertedId = db.noteDao().insertNote(prepared)
                if (prepared.reminderAt > System.currentTimeMillis() && !prepared.isDeleted && insertedId > 0L) {
                    NoteReminderScheduler.scheduleReminder(
                        getApplication(),
                        insertedId,
                        prepared.reminderAt,
                        prepared.syncId
                    )
                }
                existingKeys.add(key)
                existingSyncIds.add(prepared.syncId)
                if (uid != null) {
                    runCatching { FirebaseSyncRepository.upsertNote(getApplication(), uid, prepared) }
                }
            }
        }

        // Restore Vault items with strict IGNORE / write-once semantics so existing Vault items never change
        bundle.vaultItems.forEach { restorable ->
            val materialized = LocalDeviceStorageManager.restoreVaultRawFileFromBase64WriteOnce(
                context = getApplication(),
                item = restorable.entity,
                base64Data = restorable.rawFileBase64
            )
            vaultDao.insertImmutableItem(materialized)
            if (uid != null) {
                runCatching { FirebaseSyncRepository.upsertVaultItemIfAbsent(getApplication(), uid, materialized) }
            }
        }
        vaultMetaRevision.value += 1L
    }

    fun setBiometricEnabled(enabled: Boolean) {
        commitPrefs { putBoolean("biometric_enabled", enabled) }
        isBiometricEnabled.value = enabled
        if (!enabled) {
            isAppLocked.value = false
        }
        persistSettingsSnapshot(syncToCloud = true)
    }

    fun setScreenshotProtectionEnabled(enabled: Boolean) {
        commitPrefs { putBoolean("non_screenshot_enabled", enabled) }
        isScreenshotProtectionEnabled.value = enabled
        persistSettingsSnapshot(syncToCloud = true)
        showSnackbar(
            translateText(
                appLanguage.value,
                ar = if (enabled) "تم تفعيل حماية منع لقطة الشاشة 🔒" else "تم إيقاف منع لقطة الشاشة",
                fr = if (enabled) "Protection anti-capture activée 🔒" else "Protection anti-capture désactivée",
                en = if (enabled) "Screenshot protection enabled 🔒" else "Screenshot protection disabled",
                tzm = if (enabled) "Ammesten mgal tuṭṭfa n ugdil yermed 🔒" else "Ammesten mgal tuṭṭfa n ugdil yensa"
            )
        )
    }

    private fun hashLegacySha256Passkey(raw: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val salted = "fluffy_vault_passkey_v1::$raw"
        return digest.digest(salted.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private fun pbkdf2HashBytes(raw: String, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): ByteArray {
        val spec = javax.crypto.spec.PBEKeySpec(raw.toCharArray(), salt, iterations, PBKDF2_KEY_BITS)
        val factory = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun hashPasskey(raw: String): String {
        val salt = ByteArray(16)
        java.security.SecureRandom().nextBytes(salt)
        val derived = pbkdf2HashBytes(raw, salt, PBKDF2_ITERATIONS)
        val saltB64 = android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP)
        val hashB64 = android.util.Base64.encodeToString(derived, android.util.Base64.NO_WRAP)
        return "$PBKDF2_V2_PREFIX$saltB64:$hashB64"
    }

    private fun verifyStoredPasskey(rawInput: String, stored: String): Boolean {
        if (stored.startsWith(PBKDF2_V2_PREFIX)) {
            val parts = stored.removePrefix(PBKDF2_V2_PREFIX).split(":")
            if (parts.size != 2) return false
            val salt = runCatching {
                android.util.Base64.decode(parts[0], android.util.Base64.NO_WRAP)
            }.getOrNull() ?: return false
            val expected = runCatching {
                android.util.Base64.decode(parts[1], android.util.Base64.NO_WRAP)
            }.getOrNull() ?: return false
            val candidate = pbkdf2HashBytes(rawInput, salt, PBKDF2_ITERATIONS)
            return java.security.MessageDigest.isEqual(candidate, expected)
        }
        // Legacy v1 SHA-256 verification + transparent PBKDF2 migration on match
        val legacyExpected = stored.toByteArray(Charsets.UTF_8)
        val legacyCandidate = hashLegacySha256Passkey(rawInput).toByteArray(Charsets.UTF_8)
        val matched = java.security.MessageDigest.isEqual(legacyCandidate, legacyExpected)
        if (matched) {
            commitPrefs { putString("vault_passkey_hash", hashPasskey(rawInput)) }
        }
        return matched
    }

    private fun resetPasskeyRateLimit() {
        commitPrefs {
            putInt("vault_passkey_fail_count", 0)
            putLong("vault_passkey_lockout_until_ms", 0L)
        }
        vaultPasskeyLockoutUntilMs.value = 0L
    }

    fun setVaultPasskey(passkey: String) {
        val clean = passkey.trim()
        if (clean.length < 4) return
        val hashed = hashPasskey(clean)
        commitPrefs {
            putString("vault_passkey_hash", hashed)
            putBoolean("vault_lock_enabled", true)
            putInt("vault_passkey_fail_count", 0)
            putLong("vault_passkey_lockout_until_ms", 0L)
        }
        vaultPasskeyLockoutUntilMs.value = 0L
        hasVaultPasskey.value = true
        isVaultLockEnabled.value = true
        persistSettingsSnapshot(syncToCloud = true)
        showSnackbar(
            translateText(
                appLanguage.value,
                ar = "تم تفعيل قفل الـ Vault بالبصمة و Passkey 🔐",
                fr = "Verrouillage Vault (Empreinte & Passkey) activé 🔐",
                en = "Vault Biometric & Passkey lock enabled 🔐",
                tzm = "Asekkeṛ n Vault s uḍad & Passkey yermed 🔐"
            )
        )
    }

    fun setVaultLockEnabled(enabled: Boolean) {
        commitPrefs { putBoolean("vault_lock_enabled", enabled) }
        isVaultLockEnabled.value = enabled
        if (!enabled) {
            isVaultUnlockedForSession.value = true
        }
        persistSettingsSnapshot(syncToCloud = true)
        showSnackbar(
            translateText(
                appLanguage.value,
                ar = if (enabled) "تم تفعيل قفل الـ Vault 🔐" else "تم إيقاف قفل الـ Vault",
                fr = if (enabled) "Verrouillage Vault activé 🔐" else "Verrouillage Vault désactivé",
                en = if (enabled) "Vault lock enabled 🔐" else "Vault lock disabled",
                tzm = if (enabled) "Asekkeṛ n Vault yermed 🔐" else "Asekkeṛ n Vault yensa"
            )
        )
    }

    private fun verifyPasskeyInternal(input: String): Boolean {
        val now = System.currentTimeMillis()
        val lockedUntil = prefs.getLong("vault_passkey_lockout_until_ms", 0L)
        if (lockedUntil > now) {
            vaultPasskeyLockoutUntilMs.value = lockedUntil
            return false
        } else if (lockedUntil > 0L) {
            // Lockout window elapsed; reset counter cleanly
            commitPrefs {
                putInt("vault_passkey_fail_count", 0)
                putLong("vault_passkey_lockout_until_ms", 0L)
            }
            vaultPasskeyLockoutUntilMs.value = 0L
        }

        val stored = prefs.getString("vault_passkey_hash", "") ?: ""
        if (stored.isBlank()) return false
        val clean = input.trim()
        val matches = verifyStoredPasskey(clean, stored)
        if (matches) {
            resetPasskeyRateLimit()
        } else {
            val fails = prefs.getInt("vault_passkey_fail_count", 0) + 1
            if (fails >= MAX_PASSKEY_ATTEMPTS) {
                val until = System.currentTimeMillis() + PASSKEY_LOCKOUT_DURATION_MS
                commitPrefs {
                    putInt("vault_passkey_fail_count", 0)
                    putLong("vault_passkey_lockout_until_ms", until)
                }
                vaultPasskeyLockoutUntilMs.value = until
            } else {
                commitPrefs { putInt("vault_passkey_fail_count", fails) }
            }
        }
        return matches
    }

    fun verifyVaultPasskey(input: String): Boolean {
        val matches = verifyPasskeyInternal(input)
        if (matches) {
            isVaultUnlockedForSession.value = true
        }
        return matches
    }

    fun verifyVaultPasskeyForAppUnlock(input: String): Boolean {
        val matches = verifyPasskeyInternal(input)
        if (matches) {
            isAppLocked.value = false
        }
        return matches
    }

    fun verifyPasskeyForNoteAccess(input: String): Boolean = verifyPasskeyInternal(input)

    fun selectFolder(folderId: Long?) {
        selectedFolderId.value = folderId
    }

    fun createFolder(name: String, parentFolderId: Long? = null, colorArgb: Long = 0L) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val existingCount = withContext(Dispatchers.IO) { noteFolderDao.getAllFoldersOnce().size }
            if (!com.example.data.model.PremiumPolicy.canCreateFolder(isPremium.value, existingCount, parentFolderId)) {
                openPremiumUpgradeDialog()
                showSnackbar(
                    translateText(
                        appLanguage.value,
                        ar = if (parentFolderId != null) {
                            "المجلدات الفرعية المتداخلة ميزة Premium 👑"
                        } else {
                            "الحد المجاني ${com.example.data.model.PremiumPolicy.FREE_MAX_FOLDERS} مجلدات — فعّل Premium لمجلدات غير محدودة 👑"
                        },
                        fr = "Dossiers imbriqués et illimités réservés à Premium 👑",
                        en = "Nested & unlimited folders require Premium 👑",
                        tzm = "Ikaramen ur nesɛi tilisa d Premium 👑"
                    )
                )
                return@launch
            }
            val createdId = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                noteFolderDao.insertFolder(
                    NoteFolderEntity(
                        name = trimmed,
                        parentFolderId = parentFolderId,
                        colorArgb = colorArgb,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            if (createdId > 0L) {
                scheduleDebouncedDriveBackupIfEnabled()
                showSnackbar(
                    translateText(
                        appLanguage.value,
                        ar = "تم إنشاء المجلد \"$trimmed\" 📁",
                        fr = "Dossier « $trimmed » créé 📁",
                        en = "Folder \"$trimmed\" created 📁",
                        tzm = "Akaram \"$trimmed\" yettwaxdem 📁"
                    )
                )
            }
        }
    }

    fun renameFolder(folder: NoteFolderEntity, newName: String, newColorArgb: Long = folder.colorArgb) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                noteFolderDao.updateFolder(
                    folder.copy(
                        name = trimmed,
                        colorArgb = newColorArgb,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            scheduleDebouncedDriveBackupIfEnabled()
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "تم تحديث المجلد",
                    fr = "Dossier mis à jour",
                    en = "Folder updated",
                    tzm = "Akaram yettwaṣeggem"
                )
            )
        }
    }

    fun deleteFolder(folder: NoteFolderEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                noteFolderDao.reparentChildren(folder.id, folder.parentFolderId)
                repository.reassignFolderForNotes(folder.id, folder.parentFolderId)
                noteFolderDao.deleteFolderById(folder.id)
            }
            scheduleDebouncedDriveBackupIfEnabled()
            if (selectedFolderId.value == folder.id) {
                selectedFolderId.value = folder.parentFolderId
            }
            if (editingNote.value?.folderId == folder.id) {
                editingNote.value = editingNote.value?.copy(folderId = folder.parentFolderId)
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "تم حذف المجلد ونقل الملاحظات للأعلى",
                    fr = "Dossier supprimé et notes déplacées",
                    en = "Folder deleted; notes moved up",
                    tzm = "Akaram yettwakkes"
                )
            )
        }
    }

    fun moveNoteToFolder(note: NoteEntity, targetFolderId: Long?) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                noteSaveMutex.withLock {
                    val current = (if (note.id > 0L) repository.getNoteByIdOnce(note.id) else null) ?: note
                    val ensuredSyncId = current.syncId.ifBlank { UUID.randomUUID().toString() }
                    val updated = current.copy(
                        folderId = targetFolderId,
                        updatedAt = System.currentTimeMillis(),
                        syncId = ensuredSyncId
                    )
                    val id = repository.insertOrUpdate(updated)
                    val persisted = if (updated.id == 0L && id > 0L) updated.copy(id = id) else updated
                    syncNoteUpsertIfSignedIn(persisted)
                    persisted
                }
            }
            if (editingNote.value?.id == saved.id || editingNote.value?.syncId == saved.syncId) {
                editingNote.value = saved
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = if (targetFolderId == null) "تمت إزالة الملاحظة من المجلد" else "تم نقل الملاحظة إلى المجلد 📁",
                    fr = if (targetFolderId == null) "Note retirée du dossier" else "Note déplacée dans le dossier 📁",
                    en = if (targetFolderId == null) "Note removed from folder" else "Note moved to folder 📁",
                    tzm = if (targetFolderId == null) "Tazmilt tettwakkes seg ukaram" else "Tazmilt tettwawezzen ɣer ukaram 📁"
                )
            )
        }
    }

    fun moveNotesToFolderBatch(notes: List<NoteEntity>, targetFolderId: Long?) {
        if (notes.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val ids = notes.map { it.id }.filter { it > 0L }
                val now = System.currentTimeMillis()
                if (ids.isNotEmpty()) {
                    repository.moveNotesToFolder(ids, targetFolderId, now)
                }
                notes.forEach { n ->
                    syncNoteUpsertIfSignedIn(n.copy(folderId = targetFolderId, updatedAt = now))
                }
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "تم نقل ${notes.size} ملاحظة إلى المجلد 📁",
                    fr = "${notes.size} notes déplacées 📁",
                    en = "Moved ${notes.size} notes to folder 📁",
                    tzm = "${notes.size} n tezmiltin ttwawezzenent 📁"
                )
            )
        }
    }

    fun toggleNoteLock(note: NoteEntity) {
        val nextLocked = !note.isLocked
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                noteSaveMutex.withLock {
                    val current = (if (note.id > 0L) repository.getNoteByIdOnce(note.id) else null) ?: note
                    val ensuredSyncId = current.syncId.ifBlank { UUID.randomUUID().toString() }
                    val updated = current.copy(
                        isLocked = nextLocked,
                        updatedAt = System.currentTimeMillis(),
                        syncId = ensuredSyncId
                    )
                    val id = repository.insertOrUpdate(updated)
                    val persisted = if (updated.id == 0L && id > 0L) updated.copy(id = id) else updated
                    syncNoteUpsertIfSignedIn(persisted)
                    persisted
                }
            }
            if (editingNote.value?.id == saved.id || editingNote.value?.syncId == saved.syncId) {
                editingNote.value = saved
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = if (nextLocked) "تم قفل الملاحظة بالبصمة 🔒" else "تم فتح قفل الملاحظة 🔓",
                    fr = if (nextLocked) "Note verrouillée par biométrie 🔒" else "Verrouillage retiré 🔓",
                    en = if (nextLocked) "Note locked with privacy lock 🔒" else "Note lock removed 🔓",
                    tzm = if (nextLocked) "Tazmilt tettwaqfel 🔒" else "Tazmilt teldi 🔓"
                )
            )
        }
    }

    fun observeNoteVersions(syncId: String): kotlinx.coroutines.flow.Flow<List<NoteVersionEntity>> {
        if (syncId.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return noteVersionDao.getVersionsForSyncId(syncId)
    }

    private suspend fun captureVersionSnapshotIfMeaningful(
        note: NoteEntity,
        isManual: Boolean,
        forceSaveTrigger: Boolean = false
    ) {
        if (note.syncId.isBlank()) return
        if (note.title.isEmpty() && !NotePagesCodec.hasAnyContent(note.content, note.pagesJson) && note.checklistJson.isBlank()) {
            return
        }
        val latest = noteVersionDao.getLatestVersionOnce(note.syncId)
        val sameAsLatest = latest != null &&
            latest.title == note.title &&
            latest.content == note.content &&
            latest.pagesJson == note.pagesJson &&
            latest.checklistJson == note.checklistJson
        if (sameAsLatest && !isManual) return

        if (!isManual && !forceSaveTrigger && latest != null) {
            val elapsedMs = System.currentTimeMillis() - latest.createdAt
            val lengthDelta = kotlin.math.abs(latest.content.length - note.content.length)
            if (elapsedMs < 120_000L && lengthDelta < 150) {
                return
            }
        }

        noteVersionDao.insertVersion(
            NoteVersionEntity(
                noteSyncId = note.syncId,
                noteId = note.id,
                title = note.title,
                content = note.content,
                pagesJson = note.pagesJson,
                checklistJson = note.checklistJson,
                category = note.category,
                isManualCheckpoint = isManual,
                createdAt = System.currentTimeMillis()
            )
        )
        noteVersionDao.trimOldVersions(note.syncId, 20)
    }

    fun saveManualVersionCheckpoint(
        note: NoteEntity,
        currentTitle: String = note.title,
        currentContent: String = note.content,
        currentPagesJson: String = note.pagesJson,
        currentChecklist: List<ChecklistItem> = ChecklistItem.jsonToList(note.checklistJson),
        currentCategory: String = note.category
    ) {
        if (!com.example.data.model.PremiumPolicy.canSaveManualCheckpoint(isPremium.value)) {
            openPremiumUpgradeDialog()
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "حفظ نقاط الاستعادة اليدوية وسجل الـ 20 نسخة ميزة Premium 👑",
                    fr = "Les instantanés manuels sont réservés à Premium 👑",
                    en = "Manual checkpoints & 20-version history require Premium 👑",
                    tzm = "Tiqsiḍin s ufus d Premium 👑"
                )
            )
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val snapshotSource = note.copy(
                    title = currentTitle,
                    content = currentContent,
                    pagesJson = currentPagesJson,
                    checklistJson = ChecklistItem.listToJson(currentChecklist.filter { it.text.isNotEmpty() }),
                    category = currentCategory,
                    syncId = note.syncId.ifBlank { UUID.randomUUID().toString() }
                )
                captureVersionSnapshotIfMeaningful(snapshotSource, isManual = true)
            }
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "تم حفظ نقطة استعادة جديدة 🕒",
                    fr = "Point de restauration enregistré 🕒",
                    en = "Checkpoint snapshot saved 🕒",
                    tzm = "Tazmilt n tuɣalin tettwaḥfeḍ 🕒"
                )
            )
        }
    }

    fun restoreNoteVersion(version: NoteVersionEntity) {
        val current = editingNote.value ?: return
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                noteSaveMutex.withLock {
                    captureVersionSnapshotIfMeaningful(current, isManual = true)
                    val updated = current.copy(
                        title = version.title,
                        content = version.content,
                        pagesJson = version.pagesJson,
                        checklistJson = version.checklistJson,
                        category = version.category.ifBlank { current.category },
                        updatedAt = System.currentTimeMillis()
                    )
                    val id = repository.insertOrUpdate(updated)
                    val persisted = if (updated.id == 0L && id > 0L) updated.copy(id = id) else updated
                    syncNoteUpsertIfSignedIn(persisted)
                    persisted
                }
            }
            editingNote.value = restored
            editorExternalSyncNonce.value = editorExternalSyncNonce.value + 1L
            showSnackbar(
                translateText(
                    appLanguage.value,
                    ar = "تمت استعادة النسخة المحددة ✨",
                    fr = "Version restaurée avec succès ✨",
                    en = "Version restored successfully ✨",
                    tzm = "Tameddurt tettwaɛawed s rrbeḥ ✨"
                )
            )
        }
    }

    fun applyAiTextToEditingNote(aiText: String, replaceExisting: Boolean = false) {
        val clean = aiText.trim()
        if (clean.isEmpty()) return
        val current = editingNote.value
        if (current == null) {
            val firstLine = clean.lineSequence().firstOrNull()?.take(60).orEmpty()
            openNewNoteWithInitialContent(initialTitle = firstLine, initialContent = clean)
            return
        }
        val currentPages = NotePagesCodec.decodeDraftPages(current.content, current.pagesJson).toMutableList()
        if (currentPages.isEmpty()) {
            currentPages.add(NotePagesCodec.DraftPage("", ""))
        }
        if (replaceExisting) {
            currentPages[0] = currentPages[0].copy(body = clean)
            val encodedEntries = listOf(NotePagesCodec.encodePageEntry(currentPages[0].title, currentPages[0].body))
            editingNote.value = current.copy(
                content = encodedEntries.firstOrNull().orEmpty(),
                pagesJson = "",
                updatedAt = System.currentTimeMillis()
            )
        } else {
            val lastIdx = currentPages.lastIndex
            val oldBody = currentPages[lastIdx].body
            val nextBody = if (oldBody.isBlank()) clean else "$oldBody\n\n$clean"
            currentPages[lastIdx] = currentPages[lastIdx].copy(body = nextBody)
            val encodedEntries = currentPages.map { NotePagesCodec.encodePageEntry(it.title, it.body) }
            editingNote.value = current.copy(
                content = encodedEntries.firstOrNull().orEmpty(),
                pagesJson = NotePagesCodec.encodeExtraPages(encodedEntries),
                updatedAt = System.currentTimeMillis()
            )
        }
        editorExternalSyncNonce.value = editorExternalSyncNonce.value + 1L
        showSnackbar(
            if (isArabic.value) "تمت إضافة رد المساعد إلى الملاحظة ✨"
            else "AI result applied to note ✨"
        )
    }

    fun applyAiChecklistToEditingNote(items: List<String>) {
        val cleanItems = items.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanItems.isEmpty()) return
        val current = editingNote.value
        if (current == null) {
            val newJson = ChecklistItem.listToJson(cleanItems.map { ChecklistItem(text = it, isDone = false) })
            val now = System.currentTimeMillis()
            editingNote.value = NoteEntity(
                title = if (isArabic.value) "قائمة مهام AI" else "AI Action Checklist",
                content = "",
                category = if (isArabic.value) "مهام" else "Todo",
                colorPreset = GlassTint.FROST.id,
                checklistJson = newJson,
                createdAt = now,
                updatedAt = now,
                syncId = UUID.randomUUID().toString(),
                folderId = selectedFolderId.value?.takeIf { it > 0L }
            )
            isCreatingNew.value = true
            return
        }
        val existing = ChecklistItem.jsonToList(current.checklistJson).toMutableList()
        cleanItems.forEach { line ->
            if (existing.none { it.text.equals(line, ignoreCase = true) }) {
                existing.add(ChecklistItem(text = line, isDone = false))
            }
        }
        editingNote.value = current.copy(
            checklistJson = ChecklistItem.listToJson(existing),
            updatedAt = System.currentTimeMillis()
        )
        editorExternalSyncNonce.value = editorExternalSyncNonce.value + 1L
        showSnackbar(
            if (isArabic.value) "تمت إضافة ${cleanItems.size} مهام إلى الملاحظة ✓"
            else "Added ${cleanItems.size} checklist items ✓"
        )
    }

    fun markVaultUnlocked() {
        resetPasskeyRateLimit()
        isVaultUnlockedForSession.value = true
    }

    fun lockApp() {
        if (isBiometricEnabled.value) {
            isAppLocked.value = true
        }
        if (isVaultLockEnabled.value) {
            isVaultUnlockedForSession.value = false
        }
    }

    fun unlockApp() {
        isAppLocked.value = false
    }

    fun openSettingsDrawer() {
        isSettingsDrawerOpen.value = true
        if (driveBackupState.value.isAuthorized) {
            refreshGoogleDriveBackupStatus()
        }
    }

    fun closeSettingsDrawer() {
        isSettingsDrawerOpen.value = false
    }

    fun openVault() {
        isSettingsDrawerOpen.value = false
        isVaultUnlockedForSession.value = !isVaultLockEnabled.value
        vaultSessionId.value = vaultSessionId.value + 1L
        isVaultOpen.value = true
    }

    fun closeVault() {
        isVaultOpen.value = false
    }

    fun showSnackbar(message: String) {
        snackbarMessage.value = message
    }

    fun clearSnackbar() {
        snackbarMessage.value = null
    }

    fun openUpdateDialog() {
        val hasUpdate = when (val current = updateState.value) {
            is UpdateUiState.Available,
            is UpdateUiState.Downloading,
            is UpdateUiState.ReadyToInstall,
            is UpdateUiState.NeedsInstallPermission -> true
            is UpdateUiState.Error -> current.info != null
            else -> false
        }
        if (hasUpdate) {
            showUpdateDialog.value = true
        }
    }

    fun checkForUpdates(isManual: Boolean) {
        val current = updateState.value
        if (current is UpdateUiState.Checking || current is UpdateUiState.Downloading) {
            if (isManual && current is UpdateUiState.Downloading) {
                showUpdateDialog.value = true
                closeSettingsDrawer()
            }
            return
        }
        if (isManual && (
                current is UpdateUiState.Available ||
                    current is UpdateUiState.ReadyToInstall ||
                    current is UpdateUiState.NeedsInstallPermission
                )
        ) {
            showUpdateDialog.value = true
            closeSettingsDrawer()
            return
        }

        viewModelScope.launch {
            updateState.value = UpdateUiState.Checking
            when (val result = AppUpdateManager.checkForUpdate()) {
                is AppUpdateManager.CheckResult.UpdateAvailable -> {
                    updateState.value = UpdateUiState.Available(result.info)
                    if (isManual) {
                        showUpdateDialog.value = true
                        closeSettingsDrawer()
                    }
                }
                is AppUpdateManager.CheckResult.AlreadyLatest -> {
                    updateState.value = UpdateUiState.UpToDate
                    if (isManual) {
                        showSnackbar(
                            if (isArabic.value) "أنت تستخدم أحدث إصدار بالفعل ✨" else "You're already on the latest version ✨"
                        )
                    }
                }
                is AppUpdateManager.CheckResult.Failure -> {
                    updateState.value = UpdateUiState.Idle
                    if (isManual) {
                        showSnackbar(if (isArabic.value) result.messageAr else result.messageEn)
                    }
                }
            }
        }
    }

    fun startUpdateDownload(info: ReleaseUpdateInfo) {
        if (updateState.value is UpdateUiState.Downloading) return
        val appContext = getApplication<Application>()

        viewModelScope.launch {
            updateState.value = UpdateUiState.Downloading(
                info = info,
                progress = 0f,
                downloadedBytes = 0L,
                totalBytes = info.apkSizeBytes
            )
            try {
                val apkFile = AppUpdateManager.downloadApk(
                    context = appContext,
                    info = info
                ) { progress, downloaded, total ->
                    updateState.value = UpdateUiState.Downloading(
                        info = info,
                        progress = progress,
                        downloadedBytes = downloaded,
                        totalBytes = total
                    )
                }

                val verification = withContext(Dispatchers.IO) {
                    AppUpdateManager.verifyDownloadedApk(appContext, apkFile, info.expectedSha256)
                }
                if (verification != AppUpdateManager.ApkVerificationResult.Verified) {
                    runCatching { apkFile.delete() }
                    updateState.value = UpdateUiState.Error(
                        messageAr = "تم رفض التحديث لأن التحقق من التوقيع أو البصمة فشل لحماية جهازك",
                        messageEn = "Update rejected: APK signature or checksum verification failed",
                        info = info
                    )
                    return@launch
                }

                if (AppUpdateManager.canInstallPackages(appContext)) {
                    updateState.value = UpdateUiState.ReadyToInstall(info, apkFile)
                    val launched = AppUpdateManager.installApk(appContext, apkFile, info.expectedSha256)
                    if (!launched) {
                        updateState.value = UpdateUiState.Error(
                            messageAr = "تعذر التحقق من ملف التحديث أو بدء التثبيت",
                            messageEn = "Could not verify or launch update installer",
                            info = info
                        )
                    }
                } else {
                    updateState.value = UpdateUiState.NeedsInstallPermission(info, apkFile)
                }
            } catch (e: Exception) {
                updateState.value = UpdateUiState.Error(
                    messageAr = "تعذر تحميل التحديث: تأكد من اتصال الإنترنت وحاول مرة أخرى",
                    messageEn = e.localizedMessage ?: "Failed to download update",
                    info = info
                )
            }
        }
    }

    fun installDownloadedUpdate() {
        val appContext = getApplication<Application>()
        val currentState = updateState.value
        val (info, file) = when (currentState) {
            is UpdateUiState.ReadyToInstall -> currentState.info to currentState.apkFile
            is UpdateUiState.NeedsInstallPermission -> currentState.info to currentState.apkFile
            else -> return
        }

        if (AppUpdateManager.canInstallPackages(appContext)) {
            if (AppUpdateManager.verifyDownloadedApk(appContext, file, info.expectedSha256) != AppUpdateManager.ApkVerificationResult.Verified) {
                runCatching { file.delete() }
                updateState.value = UpdateUiState.Error(
                    messageAr = "تم رفض التحديث لأن التحقق من التوقيع أو البصمة فشل",
                    messageEn = "Update rejected: APK signature or checksum verification failed",
                    info = info
                )
                return
            }
            updateState.value = UpdateUiState.ReadyToInstall(info, file)
            AppUpdateManager.installApk(appContext, file, info.expectedSha256)
        } else {
            updateState.value = UpdateUiState.NeedsInstallPermission(info, file)
        }
    }

    fun retryInstallAfterPermissionIfReady() {
        val currentState = updateState.value
        if (currentState is UpdateUiState.NeedsInstallPermission) {
            val appContext = getApplication<Application>()
            if (AppUpdateManager.canInstallPackages(appContext)) {
                if (AppUpdateManager.verifyDownloadedApk(appContext, currentState.apkFile, currentState.info.expectedSha256) != AppUpdateManager.ApkVerificationResult.Verified) {
                    runCatching { currentState.apkFile.delete() }
                    updateState.value = UpdateUiState.Error(
                        messageAr = "تم رفض التحديث لأن التحقق من التوقيع أو البصمة فشل",
                        messageEn = "Update rejected: APK signature or checksum verification failed",
                        info = currentState.info
                    )
                    return
                }
                updateState.value = UpdateUiState.ReadyToInstall(currentState.info, currentState.apkFile)
                AppUpdateManager.installApk(appContext, currentState.apkFile, currentState.info.expectedSha256)
            }
        }
    }

    fun dismissUpdateDialog() {
        showUpdateDialog.value = false
    }

    companion object {
        const val TRASH_RETENTION_MILLIS = 30L * 24L * 60L * 60L * 1000L
        internal const val PREF_ACTIVE_DATA_OWNER_UID = "active_data_owner_uid"
        private const val PBKDF2_V2_PREFIX = "pbkdf2v2:"
        private const val PBKDF2_ITERATIONS = 65_536
        private const val PBKDF2_KEY_BITS = 256
        const val MAX_PASSKEY_ATTEMPTS = 5
        const val PASSKEY_LOCKOUT_DURATION_MS = 30_000L
    }
}
