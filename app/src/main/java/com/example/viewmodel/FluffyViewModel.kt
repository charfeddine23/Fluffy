package com.example.viewmodel

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.FluffyDatabase
import com.example.data.model.AdminAccountEntry
import com.example.data.model.AdminAccountPolicy
import com.example.data.model.ChecklistItem
import com.example.data.model.DriveAccessRequestItem
import com.example.data.model.FabMenuStyle
import com.example.data.model.FolderTreeHelper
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
import com.example.data.repository.FirebaseSyncRepository
import com.example.data.repository.FirebaseUserInfo
import com.example.data.repository.GoogleDriveBackupRepository
import com.example.data.storage.LocalDeviceStorageManager
import com.example.data.storage.NoteImageStorageManager
import com.example.reminders.NoteReminderScheduler
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.AppearanceConfig
import com.example.ui.theme.BackdropOrbMode
import com.example.ui.theme.CardCornerStyle
import com.example.ui.theme.CardPreviewDensity
import com.example.ui.theme.ThemeModeOption
import com.example.update.ReleaseUpdateInfo
import com.example.update.UpdateUiState
import com.example.widget.FluffyWidgetCache
import com.example.workers.GoogleDriveBackupScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

enum class SyncState {
    IDLE,
    SYNCING,
    SYNCED,
    NO_SYNC_OFFLINE,
    ERROR
}

class FluffyViewModel(application: Application) : AndroidViewModel(application) {

    internal val db = FluffyDatabase.getDatabase(application)
    internal val repository = com.example.data.repository.NoteRepository(db.noteDao())
    internal val vaultDao = db.vaultDao()
    internal val noteFolderDao = db.noteFolderDao()
    internal val noteVersionDao = db.noteVersionDao()
    internal val prefs = application.getSharedPreferences("fluffy_prefs", android.content.Context.MODE_PRIVATE)

    internal inline fun commitPrefsIo(block: android.content.SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).commit()
    }

    internal inline fun applyPrefs(block: android.content.SharedPreferences.Editor.() -> Unit) {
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
    val isColoredBordersEnabled = MutableStateFlow(prefs.getBoolean("colored_container_borders", false))
    val isFloatingGlassDockEnabled = MutableStateFlow(prefs.getBoolean("floating_glass_dock_enabled", false))
    val notesSortOrder = MutableStateFlow(NotesSortOrder.fromId(prefs.getString("notes_sort_order", NotesSortOrder.CUSTOM.id)))
    val vaultSortOrder = MutableStateFlow(NotesSortOrder.fromId(prefs.getString("vault_sort_order", NotesSortOrder.CUSTOM.id)))
    val fabMenuStyle = MutableStateFlow(
        FabMenuStyle.fromId(prefs.getString("fab_menu_style", FabMenuStyle.VERTICAL_STACK.id))
    )
    @Volatile
    internal var lastCustomFabMenuStyle: FabMenuStyle = run {
        val stored = FabMenuStyle.fromId(
            prefs.getString("last_custom_fab_menu_style", FabMenuStyle.VERTICAL_STACK.id)
        )
        if (stored.isCustomEnabled) stored else FabMenuStyle.VERTICAL_STACK
    }
    val selectedFontId = MutableStateFlow(
        com.example.ui.theme.AppFontCatalog.resolve(
            prefs.getString(
                "selected_font_id",
                com.example.ui.theme.AppFontCatalog.defaultFontForLanguage(initialIsArabic).id
            )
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

    private var openedTrashFromSettings = false
    private var openedArchiveFromSettings = false
    private var openedThemesFromSettings = false

    // Settings Drawer, Themes Gallery, Trash, Archive, Scanner Hub
    val isSettingsDrawerOpen = MutableStateFlow(false)
    val requestedSettingsPage = MutableStateFlow<String?>(null)
    val isThemesScreenOpen = MutableStateFlow(false)
    val isTrashScreenOpen = MutableStateFlow(false)
    val isArchiveScreenOpen = MutableStateFlow(false)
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
    val ownDriveAccessRequest = MutableStateFlow<DriveAccessRequestItem?>(null)
    val isSubmittingDriveAccessRequest = MutableStateFlow(false)
    val adminDriveAccessRequests = MutableStateFlow<List<DriveAccessRequestItem>>(emptyList())
    val secondaryAdmins = MutableStateFlow<List<AdminAccountEntry>>(emptyList())
    val adminCrashReports = MutableStateFlow<List<com.example.data.model.CrashReportItem>>(emptyList())
    val updatingCrashReportId = MutableStateFlow<String?>(null)
    val isManagingAdmins = MutableStateFlow(false)
    val reviewingRequestUserId = MutableStateFlow<String?>(null)
    val reviewingDriveRequestUserId = MutableStateFlow<String?>(null)
    val pendingAdminRequestsCount: StateFlow<Int> = combine(
        isAdminUser,
        adminPremiumRequests,
        adminDriveAccessRequests
    ) { admin, premiumList, driveList ->
        if (!admin) 0 else {
            premiumList.count { it.parsedStatus == PremiumRequestStatus.PENDING } +
                driveList.count { it.parsedStatus == PremiumRequestStatus.PENDING }
        }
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

    internal enum class DrivePendingAction { BACKUP_NOW, RESTORE_NOW, ENABLE_AUTO, SWITCH_ACCOUNT }
    val driveBackupState = MutableStateFlow(GoogleDriveBackupRepository.loadStatusFromPrefs(prefs))
    val localBackupState = MutableStateFlow(GoogleDriveBackupRepository.loadLocalBackupStatusFromPrefs(prefs))
    val pendingDriveConsentIntent = MutableStateFlow<PendingIntent?>(null)
    val pendingDriveAccountPicker = MutableStateFlow(false)
    internal var pendingDriveAction: DrivePendingAction? = null

    private val connectivityManager: ConnectivityManager? =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private fun readSystemOnline(): Boolean = runCatching {
        val cm = connectivityManager ?: return@runCatching false
        val network = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    internal val _isOnline = MutableStateFlow(readSystemOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    internal val hasLoadedInitialNotes = MutableStateFlow(false)
    internal val hasLoadedInitialVault = MutableStateFlow(false)
    internal val hasLoadedInitialArchive = MutableStateFlow(false)
    internal val hasLoadedInitialTrash = MutableStateFlow(false)
    val lastKnownHomeNotesCount = MutableStateFlow(prefs.getInt("last_known_home_notes_count", -1))
    val lastKnownVaultItemsCount = MutableStateFlow(prefs.getInt("last_known_vault_items_count", -1))
    val lastKnownArchiveNotesCount = MutableStateFlow(prefs.getInt("last_known_archive_notes_count", -1))
    val lastKnownTrashNotesCount = MutableStateFlow(prefs.getInt("last_known_trash_notes_count", -1))
    internal val hasSyncedCache = MutableStateFlow(
        prefs.getBoolean(PREF_HAS_SYNCED_ONCE, false) || driveBackupState.value.lastBackupAt > 0L
    )

    private fun updateLastKnownCount(flow: MutableStateFlow<Int>, key: String, count: Int) {
        if (flow.value != count) {
            flow.value = count
            applyPrefs { putInt(key, count) }
        }
    }

    val isSyncing: StateFlow<Boolean> = combine(
        cloudSyncStatus,
        driveBackupState,
        hasLoadedInitialNotes
    ) { cloud, drive, loaded ->
        cloud is CloudSyncStatus.Syncing || drive.isBusy || drive.isRestoring || !loaded
    }.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val isSynced: StateFlow<Boolean> = combine(
        cloudSyncStatus,
        driveBackupState,
        hasSyncedCache
    ) { cloud, drive, cached ->
        cloud is CloudSyncStatus.Synced || drive.lastBackupAt > 0L || cached
    }.stateIn(viewModelScope, SharingStarted.Eagerly, hasSyncedCache.value)

    val syncState: StateFlow<SyncState> = combine(
        isSyncing,
        isOnline,
        isSynced,
        cloudSyncStatus,
        currentUser
    ) { syncing, online, synced, cloud, user ->
        when {
            syncing -> SyncState.SYNCING
            !online && !synced -> SyncState.NO_SYNC_OFFLINE
            !synced && cloud is CloudSyncStatus.Error -> SyncState.NO_SYNC_OFFLINE
            !synced && user != null && cloud is CloudSyncStatus.Disconnected -> SyncState.NO_SYNC_OFFLINE
            synced -> SyncState.SYNCED
            cloud is CloudSyncStatus.Error -> SyncState.ERROR
            else -> SyncState.IDLE
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SyncState.SYNCING)

    private var networkCallbackRegistered = false
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = readSystemOnline()
        }

        override fun onLost(network: Network) {
            _isOnline.value = readSystemOnline()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _isOnline.value = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
                readSystemOnline()
        }

        override fun onUnavailable() {
            _isOnline.value = readSystemOnline()
        }
    }

    internal var cloudSyncJob: Job? = null
    internal var premiumSyncJob: Job? = null
    internal var adminDataSyncJob: Job? = null
    internal var settingsPersistDebounceJob: Job? = null
    @Volatile
    internal var lastAppliedRemoteSettingsAt = prefs.getLong("last_remote_settings_at", 0L)
    internal val noteSaveMutex = Mutex()
    internal val accountSwitchMutex = Mutex()

    // Modular delegates (lazily initialized in init block after all flows are ready)
    internal val settingsDelegate = FluffyAppearanceAndSettingsDelegate(this)
    internal val authSyncDelegate = FluffyAuthCloudSyncDelegate(this)
    internal val premiumAdminDelegate = FluffyPremiumAdminDelegate(this)
    internal val notesCrudDelegate = FluffyNotesCrudDelegate(this)
    internal val foldersDelegate = FluffyFoldersAndVersionsDelegate(this)
    internal val vaultDelegate = FluffyVaultOperationsDelegate(this)
    internal val driveDelegate = FluffyDriveBackupDelegate(this)
    internal val securityUpdateDelegate = FluffySecurityAndUpdateDelegate(this)

    private val rawVaultItems = vaultDao.getAllVaultItems()
    internal val vaultMetaRevision = MutableStateFlow(0L)
    internal val vaultSortOrderIds = MutableStateFlow(vaultDelegate.loadVaultSortOrderIds())

    val vaultNoteMetaMap: StateFlow<Map<String, NoteEntity>> = combine(
        rawVaultItems,
        vaultMetaRevision
    ) { _, _ ->
        withContext(Dispatchers.IO) {
            LocalDeviceStorageManager.loadAllVaultNoteMetadata(getApplication())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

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
        val sortedItems = if (sortMode != NotesSortOrder.CUSTOM) {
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
        hasLoadedInitialVault.value = true
        updateLastKnownCount(lastKnownVaultItemsCount, "last_known_vault_items_count", sortedItems.size)
        sortedItems
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val archivedNotes: StateFlow<List<NoteEntity>> = repository.archivedNotes
        .onEach { list ->
            hasLoadedInitialArchive.value = true
            updateLastKnownCount(lastKnownArchiveNotesCount, "last_known_archive_notes_count", list.size)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val trashedNotes: StateFlow<List<NoteEntity>> = repository.trashedNotes
        .onEach { list ->
            hasLoadedInitialTrash.value = true
            updateLastKnownCount(lastKnownTrashNotesCount, "last_known_trash_notes_count", list.size)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allActiveNotes: StateFlow<List<NoteEntity>> = repository.allNotes
        .onEach { list ->
            hasLoadedInitialNotes.value = true
            updateLastKnownCount(lastKnownHomeNotesCount, "last_known_home_notes_count", list.size)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allDiscoveredTags: StateFlow<List<Pair<String, Int>>> = repository.allNotes
        .map { notes -> NoteTagExtractor.collectAllTags(notes) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
                    note.title.lowercase().contains(q) || note.category.lowercase().contains(q)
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
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val homeFeedUiState: StateFlow<FeedUiState<NoteEntity>> = combine(
        hasLoadedInitialNotes,
        allActiveNotes,
        filteredNotes,
        combine(searchQuery, selectedCategory, selectedFolderId) { q, cat, fid -> Triple(q, cat, fid) }
    ) { loaded, active, filtered, (query, category, folderId) ->
        val hasFilter = query.isNotBlank() ||
            !category.equals("ALL", ignoreCase = true) ||
            folderId != null
        when {
            !loaded -> FeedUiState.Loading
            active.isNotEmpty() && filtered.isEmpty() && !hasFilter -> FeedUiState.Loading
            filtered.isNotEmpty() -> FeedUiState.Content(filtered)
            else -> FeedUiState.Empty(isFiltered = hasFilter)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, FeedUiState.Loading)

    val shouldShowHomeLoadingSkeleton: StateFlow<Boolean> = homeFeedUiState
        .map { it is FeedUiState.Loading }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val allNotesCount: StateFlow<Int> = repository.allNotes.combine(searchQuery) { notes, _ ->
        notes.size
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val pendingLockedNoteUnlock = MutableStateFlow<NoteEntity?>(null)
    internal val pendingLockedNoteRemovesLock = MutableStateFlow(false)
    val editorExternalSyncNonce = MutableStateFlow(0L)

    init {
        com.example.utils.CrashReporter.installGlobalHandler(application)
        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
            networkCallbackRegistered = true
        }
        viewModelScope.launch {
            launch(Dispatchers.IO) {
                com.example.utils.CrashReporter.flushPendingReports(application)
            }

            launch {
                combine(cloudSyncStatus, driveBackupState) { cloud, drive ->
                    cloud is CloudSyncStatus.Synced || drive.lastBackupAt > 0L
                }.collect { syncedNow ->
                    if (syncedNow && !hasSyncedCache.value) {
                        hasSyncedCache.value = true
                        applyPrefs { putBoolean(PREF_HAS_SYNCED_ONCE, true) }
                    }
                }
            }

            launch {
                var wasOnline = _isOnline.value
                isOnline.collect { nowOnline ->
                    if (!wasOnline && nowOnline) {
                        val uid = currentUser.value?.uid
                        if (!uid.isNullOrBlank()) {
                            launch(Dispatchers.IO) {
                                com.example.utils.CrashReporter.flushPendingReports(getApplication())
                            }
                            if (cloudSyncStatus.value !is CloudSyncStatus.Syncing) {
                                authSyncDelegate.syncCloudNow()
                            }
                        }
                    }
                    wasOnline = nowOnline
                }
            }

            val startupAuthUid = initialAuthUser?.uid?.takeIf { it.isNotBlank() }
            if (startupAuthUid != null) {
                if (!prefs.contains(PREF_ACTIVE_DATA_OWNER_UID)) {
                    applyPrefs { putString(PREF_ACTIVE_DATA_OWNER_UID, startupAuthUid) }
                } else {
                    authSyncDelegate.switchAccountDataOwnerIfNeeded(startupAuthUid)
                }
            } else {
                val leftoverOwnerUid = prefs.getString(PREF_ACTIVE_DATA_OWNER_UID, "").orEmpty()
                if (leftoverOwnerUid.isNotBlank()) {
                    authSyncDelegate.clearLocalAccountWorkspace(targetNewUid = null)
                }
            }

            authSyncDelegate.recoverLiteralStorageIfNeeded()
            settingsDelegate.persistSettingsSnapshot(syncToCloud = false)
            authSyncDelegate.backfillMissingSyncIds()
            authSyncDelegate.backfillSortOrderIfNeeded()
            authSyncDelegate.purgeExpiredTrashNotes()
            launch(Dispatchers.IO) {
                NoteReminderScheduler.ensureNotificationChannel(getApplication())
                NoteReminderScheduler.rescheduleAllActiveReminders(getApplication())
            }

            launch {
                FirebaseSyncRepository.observeAuthState(getApplication()).collect { user ->
                    if (user != null && user.uid.isNotBlank()) {
                        authSyncDelegate.switchAccountDataOwnerIfNeeded(user.uid)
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
                            val uidPremium = prefs.getBoolean(premiumAdminDelegate.premiumPrefKeyForUid(user.uid), false)
                            isPremium.value = uidPremium
                            remainingFreeAiQuota.value = com.example.data.model.AiDailyQuotaTracker.getRemainingToday(
                                prefs,
                                uidPremium
                            )
                        }
                        settingsDelegate.syncProfileNameFromUser(user.displayName, forceIfGoogleNaming = useGoogleAccountName.value)
                        if (isGuestMode.value) {
                            isGuestMode.value = false
                            applyPrefs { putBoolean("is_guest_mode", false) }
                        }
                        if (previousUid != user.uid || cloudSyncJob == null || cloudSyncJob?.isActive != true) {
                            authSyncDelegate.startRealTimeCloudSync(user.uid)
                        }
                        if (previousUid != user.uid || premiumSyncJob == null || premiumSyncJob?.isActive != true) {
                            premiumAdminDelegate.startPremiumRequestSync(user.uid, user.email)
                        }
                        launch(Dispatchers.IO) {
                            com.example.utils.CrashReporter.flushPendingReports(getApplication())
                        }
                        if (driveBackupState.value.autoBackupEnabled && driveBackupState.value.isAuthorized) {
                            GoogleDriveBackupScheduler.schedulePeriodicBackup(getApplication())
                        }
                    } else {
                        if (!driveBackupState.value.autoBackupEnabled) {
                            GoogleDriveBackupScheduler.cancelAll(getApplication())
                        } else if (driveBackupState.value.isAuthorized) {
                            GoogleDriveBackupScheduler.schedulePeriodicBackup(getApplication())
                        }
                        cloudSyncJob?.cancel()
                        cloudSyncJob = null
                        premiumSyncJob?.cancel()
                        premiumSyncJob = null
                        adminDataSyncJob?.cancel()
                        adminDataSyncJob = null
                        ownPremiumRequest.value = null
                        adminPremiumRequests.value = emptyList()
                        ownDriveAccessRequest.value = null
                        adminDriveAccessRequests.value = emptyList()
                        adminCrashReports.value = emptyList()
                        secondaryAdmins.value = emptyList()
                        isPrimaryAdminUser.value = false
                        isAdminUser.value = false
                        isPremium.value = false
                        remainingFreeAiQuota.value = com.example.data.model.AiDailyQuotaTracker.getRemainingToday(
                            prefs,
                            false
                        )
                        if (previousUid != null || cloudSyncStatus.value !is CloudSyncStatus.Syncing) {
                            cloudSyncStatus.value = CloudSyncStatus.Disconnected
                        }
                    }
                }
            }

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
        if (!android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            checkForUpdates(isManual = false)
        }
    }

    // --- Theme, Appearance, Language & Profile ---
    fun toggleDarkMode() = settingsDelegate.toggleDarkMode()
    fun selectTheme(preset: AppThemePreset) = settingsDelegate.selectTheme(preset)
    fun setThemeMode(mode: ThemeModeOption, systemIsDark: Boolean) = settingsDelegate.setThemeMode(mode, systemIsDark)
    fun syncSystemDarkModeIfNeeded(systemIsDark: Boolean) = settingsDelegate.syncSystemDarkModeIfNeeded(systemIsDark)
    fun setAppFontScale(scale: Float) = settingsDelegate.setAppFontScale(scale)
    fun setLineHeightMultiplier(multiplier: Float) = settingsDelegate.setLineHeightMultiplier(multiplier)
    fun setCardCornerStyle(style: CardCornerStyle) = settingsDelegate.setCardCornerStyle(style)
    fun setBackdropOrbMode(mode: BackdropOrbMode) = settingsDelegate.setBackdropOrbMode(mode)
    fun setCustomWallpaperUri(uri: Uri) = settingsDelegate.setCustomWallpaperUri(uri)
    fun clearCustomWallpaper() = settingsDelegate.clearCustomWallpaper()
    fun setWallpaperDimAlpha(alpha: Float) = settingsDelegate.setWallpaperDimAlpha(alpha)
    fun setWallpaperBlurEnabled(enabled: Boolean) = settingsDelegate.setWallpaperBlurEnabled(enabled)
    fun setCardPreviewDensity(density: CardPreviewDensity) = settingsDelegate.setCardPreviewDensity(density)
    fun setCardShowImagePreview(show: Boolean) = settingsDelegate.setCardShowImagePreview(show)
    fun setCardShowChecklistPreview(show: Boolean) = settingsDelegate.setCardShowChecklistPreview(show)
    fun setCardShowDateFooter(show: Boolean) = settingsDelegate.setCardShowDateFooter(show)
    fun setUseDynamicColor(enabled: Boolean) = settingsDelegate.setUseDynamicColor(enabled)
    fun setCustomAccentArgb(argb: Long) = settingsDelegate.setCustomAccentArgb(argb)
    fun setReduceMotionEnabled(enabled: Boolean) = settingsDelegate.setReduceMotionEnabled(enabled)
    fun resetAppearanceToDefaults() = settingsDelegate.resetAppearanceToDefaults()
    fun setColoredBordersEnabled(enabled: Boolean) = settingsDelegate.setColoredBordersEnabled(enabled)
    fun setFloatingGlassDockEnabled(enabled: Boolean) = settingsDelegate.setFloatingGlassDockEnabled(enabled)
    fun setNotesSortOrder(order: NotesSortOrder) = settingsDelegate.setNotesSortOrder(order)
    fun setVaultSortOrder(order: NotesSortOrder) = settingsDelegate.setVaultSortOrder(order)
    fun setFabMenuStyle(style: FabMenuStyle) = settingsDelegate.setFabMenuStyle(style)
    fun setCustomFabMenuEnabled(enabled: Boolean) = settingsDelegate.setCustomFabMenuEnabled(enabled)
    fun selectFont(font: com.example.ui.theme.AppFontOption) = settingsDelegate.selectFont(font)
    fun setEditorFontSizeSp(sizeSp: Float) = settingsDelegate.setEditorFontSizeSp(sizeSp)
    fun setEditorTextAlign(alignKey: String) = settingsDelegate.setEditorTextAlign(alignKey)
    fun setUseGoogleAccountName(enabled: Boolean) = settingsDelegate.setUseGoogleAccountName(enabled)
    fun updateProfileName(firstName: String, lastName: String) = settingsDelegate.updateProfileName(firstName, lastName)
    fun selectPresetAvatar(presetId: String) = settingsDelegate.selectPresetAvatar(presetId)
    fun useGoogleProfilePhoto() = settingsDelegate.useGoogleProfilePhoto()
    fun resetProfileAvatarToInitials() = settingsDelegate.resetProfileAvatarToInitials()
    fun selectCustomProfilePhoto(uri: Uri) = settingsDelegate.selectCustomProfilePhoto(uri)
    fun setAppLanguage(language: AppLanguage) = settingsDelegate.setAppLanguage(language)
    fun toggleLanguage() = settingsDelegate.toggleLanguage()
    fun setViewMode(mode: NotesViewMode) = settingsDelegate.setViewMode(mode)
    fun toggleViewMode() = settingsDelegate.toggleViewMode()
    fun setVaultViewMode(mode: NotesViewMode) = settingsDelegate.setVaultViewMode(mode)
    fun setSearch(query: String) = settingsDelegate.setSearch(query)
    fun selectCategory(cat: String) = settingsDelegate.selectCategory(cat)

    // --- Navigation & Drawers ---
    fun openThemesScreen(fromSettings: Boolean = false) {
        openedThemesFromSettings = fromSettings || isSettingsDrawerOpen.value
        isSettingsDrawerOpen.value = false
        isTrashScreenOpen.value = false
        isArchiveScreenOpen.value = false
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
        isTrashScreenOpen.value = true
        viewModelScope.launch { authSyncDelegate.purgeExpiredTrashNotes() }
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
        requestedSettingsPage.value = "ACCOUNT_CLOUD"
        isSettingsDrawerOpen.value = true
        if (driveBackupState.value.isAuthorized) {
            refreshGoogleDriveBackupStatus()
        }
    }

    fun openScannerHub() {
        isSettingsDrawerOpen.value = false
        isThemesScreenOpen.value = false
        isTrashScreenOpen.value = false
        isArchiveScreenOpen.value = false
        isScannerHubOpen.value = true
    }

    fun closeScannerHub() {
        isScannerHubOpen.value = false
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

    // --- Premium, Admin & AI Quota ---
    fun openPremiumUpgradeDialog() {
        showPremiumUpgradeDialog.value = true
    }

    fun closePremiumUpgradeDialog() {
        showPremiumUpgradeDialog.value = false
    }

    fun submitPremiumActivationRequest(
        note: String = "",
        planDuration: PremiumPlanDuration = PremiumPlanDuration.LIFETIME
    ) = premiumAdminDelegate.submitPremiumActivationRequest(note, planDuration)

    fun reviewPremiumRequest(
        targetUserId: String,
        approve: Boolean,
        rejectionReason: String = "",
        planDuration: PremiumPlanDuration = PremiumPlanDuration.LIFETIME
    ) = premiumAdminDelegate.reviewPremiumRequest(targetUserId, approve, rejectionReason, planDuration)

    fun deletePremiumRequest(targetUserId: String) = premiumAdminDelegate.deletePremiumRequest(targetUserId)

    fun submitDriveAccessRequest(note: String = "") =
        premiumAdminDelegate.submitDriveAccessRequest(note)

    fun reviewDriveAccessRequest(
        targetUserId: String,
        approve: Boolean,
        rejectionReason: String = ""
    ) = premiumAdminDelegate.reviewDriveAccessRequest(targetUserId, approve, rejectionReason)

    fun deleteDriveAccessRequest(targetUserId: String) =
        premiumAdminDelegate.deleteDriveAccessRequest(targetUserId)

    fun addSecondaryAdmin(targetEmail: String) = premiumAdminDelegate.addSecondaryAdmin(targetEmail)
    fun removeSecondaryAdmin(targetEmail: String) = premiumAdminDelegate.removeSecondaryAdmin(targetEmail)
    fun toggleCrashReportResolved(reportId: String, resolved: Boolean) =
        premiumAdminDelegate.toggleCrashReportResolved(reportId, resolved)

    fun deleteCrashReport(reportId: String) =
        premiumAdminDelegate.deleteCrashReport(reportId)

    fun consumeAiQuotaIfAllowed(): Boolean = premiumAdminDelegate.consumeAiQuotaIfAllowed()

    // --- Notes CRUD, Editor, Trash & Archive ---
    fun saveQuickScannedNote(title: String, content: String) = notesCrudDelegate.saveQuickScannedNote(title, content)
    fun openNewNote(initialCategory: String = "أفكار", startWithChecklist: Boolean = false) =
        notesCrudDelegate.openNewNote(initialCategory, startWithChecklist)

    fun openNewNoteWithInitialContent(
        initialTitle: String = "",
        initialContent: String = "",
        initialReminderAt: Long = 0L,
        initialFolderId: Long? = selectedFolderId.value?.takeIf { it > 0L },
        initialCategory: String? = null
    ) = notesCrudDelegate.openNewNoteWithInitialContent(
        initialTitle,
        initialContent,
        initialReminderAt,
        initialFolderId,
        initialCategory
    )

    fun openNewNoteFromTemplate(template: NoteTemplateOption) = notesCrudDelegate.openNewNoteFromTemplate(template)

    fun openExistingNote(note: NoteEntity) {
        editingNote.value = note
        isCreatingNew.value = false
    }

    fun requestOpenNote(note: NoteEntity) {
        if (note.isLocked) {
            pendingLockedNoteRemovesLock.value = false
            pendingLockedNoteUnlock.value = note
        } else {
            openExistingNote(note)
        }
    }

    fun requestToggleNoteLock(note: NoteEntity) {
        if (note.isLocked) {
            pendingLockedNoteRemovesLock.value = true
            pendingLockedNoteUnlock.value = note
        } else {
            toggleNoteLock(note)
        }
    }

    fun dismissPendingLockedNoteUnlock() {
        pendingLockedNoteUnlock.value = null
        pendingLockedNoteRemovesLock.value = false
    }

    fun completeLockedNoteUnlock(note: NoteEntity) {
        val shouldRemoveLock = pendingLockedNoteRemovesLock.value
        pendingLockedNoteUnlock.value = null
        pendingLockedNoteRemovesLock.value = false
        if (shouldRemoveLock) {
            if (note.isLocked) {
                toggleNoteLock(note)
            }
        } else {
            openExistingNote(note)
        }
    }

    fun closeEditor() {
        editingNote.value = null
        isCreatingNew.value = false
    }

    fun openNoteById(noteId: Long) = notesCrudDelegate.openNoteById(noteId)
    fun setNoteReminder(note: NoteEntity, reminderAtMillis: Long) = notesCrudDelegate.setNoteReminder(note, reminderAtMillis)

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
    ) = notesCrudDelegate.autoSaveNote(
        title, content, pagesJson, category, colorPreset, backgroundId, customColorArgb,
        isPinned, isFavorite, checklist, audioDurationSec, audioFilePath, audioByteSize, reminderAt
    )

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
    ) = notesCrudDelegate.saveNote(
        title, content, pagesJson, category, colorPreset, backgroundId, customColorArgb,
        isPinned, isFavorite, checklist, audioDurationSec, audioFilePath, audioByteSize, reminderAt
    )

    fun reorderNotes(reorderedVisibleNotes: List<NoteEntity>) = notesCrudDelegate.reorderNotes(reorderedVisibleNotes)
    fun deleteCurrentNote() = notesCrudDelegate.deleteCurrentNote()
    fun deleteNoteDirectly(note: NoteEntity) = notesCrudDelegate.deleteNoteDirectly(note)
    fun restoreFromTrash(note: NoteEntity) = notesCrudDelegate.restoreFromTrash(note)
    fun deletePermanentlyFromTrash(note: NoteEntity) = notesCrudDelegate.deletePermanentlyFromTrash(note)
    fun emptyTrash() = notesCrudDelegate.emptyTrash()
    fun toggleArchive(note: NoteEntity) = notesCrudDelegate.toggleArchive(note)
    fun togglePin(note: NoteEntity) = notesCrudDelegate.togglePin(note)
    fun toggleFavorite(note: NoteEntity) = notesCrudDelegate.toggleFavorite(note)
    fun toggleChecklistItem(note: NoteEntity, itemIndex: Int) = notesCrudDelegate.toggleChecklistItem(note, itemIndex)
    fun changeNoteCategory(note: NoteEntity, category: String) = notesCrudDelegate.changeNoteCategory(note, category)
    fun pinNotesBatch(notes: List<NoteEntity>, pinned: Boolean) = notesCrudDelegate.pinNotesBatch(notes, pinned)
    fun favoriteNotesBatch(notes: List<NoteEntity>, favorite: Boolean) = notesCrudDelegate.favoriteNotesBatch(notes, favorite)
    fun changeNotesCategoryBatch(notes: List<NoteEntity>, category: String) = notesCrudDelegate.changeNotesCategoryBatch(notes, category)
    fun archiveNotesBatch(notes: List<NoteEntity>, archived: Boolean) = notesCrudDelegate.archiveNotesBatch(notes, archived)
    fun deleteNotesBatch(notes: List<NoteEntity>) = notesCrudDelegate.deleteNotesBatch(notes)
    fun restoreNotesBatch(notes: List<NoteEntity>) = notesCrudDelegate.restoreNotesBatch(notes)
    fun deleteNotesForeverBatch(notes: List<NoteEntity>) = notesCrudDelegate.deleteNotesForeverBatch(notes)
    fun moveNotesToVaultBatch(notes: List<NoteEntity>) {
        if (notes.isEmpty()) return
        notes.forEach { moveNoteToVault(it) }
    }

    // --- Authentication & Cloud Firestore Sync ---
    fun openAuthDialog() {
        showAuthDialog.value = true
    }

    fun closeAuthDialog() {
        showAuthDialog.value = false
    }

    fun clearAuthMessages() {
        authErrorMessage.value = null
        authInfoMessage.value = null
    }

    fun enterGuestMode(guestName: String = "") = authSyncDelegate.enterGuestMode(guestName)
    fun signInWithGoogleIdToken(idToken: String) = authSyncDelegate.signInWithGoogleIdToken(idToken)
    fun signInWithEmailPassword(email: String, password: String) = authSyncDelegate.signInWithEmailPassword(email, password)
    fun signUpWithEmailPassword(username: String, email: String, password: String, confirmPassword: String) =
        authSyncDelegate.signUpWithEmailPassword(username, email, password, confirmPassword)

    fun sendPasswordResetEmail(email: String) = authSyncDelegate.sendPasswordResetEmail(email)
    fun syncCloudNow() = authSyncDelegate.syncCloudNow()

    fun refreshConnectivity(): Boolean {
        val online = readSystemOnline()
        _isOnline.value = online
        return online
    }

    fun retrySync() {
        if (isSyncing.value) return
        val onlineNow = refreshConnectivity()
        val uid = currentUser.value?.uid
        if (!onlineNow) {
            showSnackbar(
                if (isArabic.value) "لا يوجد اتصال بالإنترنت — تحقق من الشبكة ثم أعد المحاولة"
                else "No internet connection — check your network and try again"
            )
            return
        }
        when {
            !uid.isNullOrBlank() -> syncCloudNow()
            driveBackupState.value.isAuthorized -> refreshGoogleDriveBackupStatus()
            else -> openAuthDialog()
        }
    }

    internal suspend fun switchAccountDataOwnerIfNeeded(newUid: String) = authSyncDelegate.switchAccountDataOwnerIfNeeded(newUid)
    internal suspend fun performSignOut() = authSyncDelegate.performSignOut()
    fun signOutFirebase() {
        viewModelScope.launch { authSyncDelegate.performSignOut() }
    }

    // --- Immutable Literal Vault Operations ---
    fun saveLiteralTextToVault(title: String, literalContent: String) = vaultDelegate.saveLiteralTextToVault(title, literalContent)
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
    ) = vaultDelegate.createRichNoteInVault(
        title, content, pagesJson, category, colorPreset, backgroundId,
        customColorArgb, isPinned, checklist, audioDurationSec, audioFilePath, audioByteSize
    )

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
    ) = vaultDelegate.updateVaultNoteItem(
        existingItem, existingMeta, title, content, pagesJson, category, colorPreset, backgroundId,
        customColorArgb, isPinned, checklist, audioDurationSec, audioFilePath, audioByteSize,
        isFavorite, reminderAt, showFeedback
    )

    fun reorderVaultItems(reorderedVisibleItems: List<VaultItemEntity>) = vaultDelegate.reorderVaultItems(reorderedVisibleItems)
    fun toggleVaultItemPin(item: VaultItemEntity) = vaultDelegate.toggleVaultItemPin(item)
    fun toggleVaultItemFavorite(item: VaultItemEntity) = vaultDelegate.toggleVaultItemFavorite(item)
    fun changeVaultItemCategory(item: VaultItemEntity, category: String) = vaultDelegate.changeVaultItemCategory(item, category)
    fun pinVaultItemsBatch(items: List<VaultItemEntity>, pinned: Boolean) = vaultDelegate.pinVaultItemsBatch(items, pinned)
    fun favoriteVaultItemsBatch(items: List<VaultItemEntity>, favorite: Boolean) = vaultDelegate.favoriteVaultItemsBatch(items, favorite)
    fun changeVaultItemsCategoryBatch(items: List<VaultItemEntity>, category: String) = vaultDelegate.changeVaultItemsCategoryBatch(items, category)
    fun deleteVaultItemsBatch(items: List<VaultItemEntity>) = vaultDelegate.deleteVaultItemsBatch(items)
    fun moveVaultItemsToNotesBatch(items: List<VaultItemEntity>) = vaultDelegate.moveVaultItemsToNotesBatch(items)
    fun toggleVaultChecklistItem(item: VaultItemEntity, itemIndex: Int) = vaultDelegate.toggleVaultChecklistItem(item, itemIndex)
    fun setVaultItemReminder(item: VaultItemEntity, reminderAtMillis: Long) = vaultDelegate.setVaultItemReminder(item, reminderAtMillis)
    fun saveFileToVault(uri: Uri) = vaultDelegate.saveFileToVault(uri)
    fun exportVaultItemToUri(item: VaultItemEntity, destUri: Uri) = vaultDelegate.exportVaultItemToUri(item, destUri)
    fun deleteVaultItem(item: VaultItemEntity) = vaultDelegate.deleteVaultItem(item)
    fun moveNoteToVault(note: NoteEntity) = vaultDelegate.moveNoteToVault(note)
    fun moveVaultItemToNotes(item: VaultItemEntity, editedNote: NoteEntity? = null) = vaultDelegate.moveVaultItemToNotes(item, editedNote)

    // --- Google Drive Automatic AppData Backup & Restore ---
    internal fun scheduleDebouncedDriveBackupIfEnabled() = driveDelegate.scheduleDebouncedDriveBackupIfEnabled()
    fun setDriveAutoBackupEnabled(enabled: Boolean) = driveDelegate.setDriveAutoBackupEnabled(enabled)
    fun refreshGoogleDriveBackupStatus() = driveDelegate.refreshGoogleDriveBackupStatus()
    fun backUpToGoogleDriveNow() = driveDelegate.backUpToGoogleDriveNow()
    fun restoreFromGoogleDriveNow() = driveDelegate.restoreFromGoogleDriveNow()
    fun consumePendingDriveConsentIntent() {
        pendingDriveConsentIntent.value = null
    }

    fun changeGoogleDriveAccount() = driveDelegate.changeGoogleDriveAccount()
    fun consumePendingDriveAccountPicker() {
        pendingDriveAccountPicker.value = false
    }

    fun onGoogleDriveAccountSelected(email: String?) = driveDelegate.onGoogleDriveAccountSelected(email)
    fun onGoogleDriveAccountPickerCancelled() = driveDelegate.onGoogleDriveAccountPickerCancelled()
    fun onGoogleDriveAccountPickerLaunchFailed(errorMessage: String?) = driveDelegate.onGoogleDriveAccountPickerLaunchFailed(errorMessage)
    fun onGoogleDriveConsentLaunchFailed(errorMessage: String?) = driveDelegate.onGoogleDriveConsentLaunchFailed(errorMessage)
    fun onGoogleDriveConsentResult(data: Intent?, isCancelled: Boolean) = driveDelegate.onGoogleDriveConsentResult(data, isCancelled)
    internal suspend fun applyRestoredBackupBundle(jsonString: String) = driveDelegate.applyRestoredBackupBundle(jsonString)

    // --- Manual File Backup & Restore (Device Storage / Drive Document Picker) ---
    fun suggestedManualBackupFileName(): String = driveDelegate.suggestedManualBackupFileName()
    fun exportManualBackupToUri(destUri: Uri) = driveDelegate.exportManualBackupToUri(destUri)
    fun importManualBackupFromUri(srcUri: Uri) = driveDelegate.importManualBackupFromUri(srcUri)

    // --- Security, Biometrics & Passkey ---
    fun setBiometricEnabled(enabled: Boolean) = securityUpdateDelegate.setBiometricEnabled(enabled)
    fun setScreenshotProtectionEnabled(enabled: Boolean) = securityUpdateDelegate.setScreenshotProtectionEnabled(enabled)
    fun setVaultPasskey(passkey: String) = securityUpdateDelegate.setVaultPasskey(passkey)
    fun setVaultLockEnabled(enabled: Boolean) = securityUpdateDelegate.setVaultLockEnabled(enabled)
    fun verifyVaultPasskey(input: String): Boolean =
        securityUpdateDelegate.verifyPasskeyInternal(input).also { if (it) isVaultUnlockedForSession.value = true }

    fun verifyVaultPasskeyForAppUnlock(input: String): Boolean =
        securityUpdateDelegate.verifyPasskeyInternal(input).also { if (it) isAppLocked.value = false }

    fun verifyPasskeyForNoteAccess(input: String): Boolean = securityUpdateDelegate.verifyPasskeyInternal(input)

    fun markVaultUnlocked() {
        securityUpdateDelegate.resetPasskeyRateLimit()
        isVaultUnlockedForSession.value = true
    }

    fun lockApp() {
        if (isBiometricEnabled.value) isAppLocked.value = true
        if (isVaultLockEnabled.value) isVaultUnlockedForSession.value = false
    }

    fun unlockApp() {
        isAppLocked.value = false
    }

    // --- Folders, Version History & AI Insertion ---
    fun selectFolder(folderId: Long?) {
        selectedFolderId.value = folderId
    }

    fun createFolder(name: String, parentFolderId: Long? = null, colorArgb: Long = 0L) =
        foldersDelegate.createFolder(name, parentFolderId, colorArgb)

    fun renameFolder(folder: NoteFolderEntity, newName: String, newColorArgb: Long = folder.colorArgb) =
        foldersDelegate.renameFolder(folder, newName, newColorArgb)

    fun deleteFolder(folder: NoteFolderEntity) = foldersDelegate.deleteFolder(folder)
    fun moveNoteToFolder(note: NoteEntity, targetFolderId: Long?) = foldersDelegate.moveNoteToFolder(note, targetFolderId)
    fun moveNotesToFolderBatch(notes: List<NoteEntity>, targetFolderId: Long?) = foldersDelegate.moveNotesToFolderBatch(notes, targetFolderId)
    fun toggleNoteLock(note: NoteEntity) = foldersDelegate.toggleNoteLock(note)
    fun observeNoteVersions(syncId: String): Flow<List<NoteVersionEntity>> = foldersDelegate.observeNoteVersions(syncId)
    fun saveManualVersionCheckpoint(
        note: NoteEntity,
        currentTitle: String = note.title,
        currentContent: String = note.content,
        currentPagesJson: String = note.pagesJson,
        currentChecklist: List<ChecklistItem> = ChecklistItem.jsonToList(note.checklistJson),
        currentCategory: String = note.category
    ) = foldersDelegate.saveManualVersionCheckpoint(
        note, currentTitle, currentContent, currentPagesJson, currentChecklist, currentCategory
    )

    fun restoreNoteVersion(version: NoteVersionEntity) = foldersDelegate.restoreNoteVersion(version)
    fun applyAiTextToEditingNote(aiText: String, replaceExisting: Boolean = false) =
        foldersDelegate.applyAiTextToEditingNote(aiText, replaceExisting)

    fun applyAiChecklistToEditingNote(items: List<String>) = foldersDelegate.applyAiChecklistToEditingNote(items)

    // --- In-App OTA App Updates ---
    fun openUpdateDialog() = securityUpdateDelegate.openUpdateDialog()
    fun checkForUpdates(isManual: Boolean) = securityUpdateDelegate.checkForUpdates(isManual)
    fun startUpdateDownload(info: ReleaseUpdateInfo) = securityUpdateDelegate.startUpdateDownload(info)
    fun installDownloadedUpdate() = securityUpdateDelegate.installDownloadedUpdate()
    fun retryInstallAfterPermissionIfReady() = securityUpdateDelegate.retryInstallAfterPermissionIfReady()
    fun dismissUpdateDialog() {
        showUpdateDialog.value = false
    }

    override fun onCleared() {
        if (networkCallbackRegistered) {
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
            networkCallbackRegistered = false
        }
        super.onCleared()
    }

    companion object {
        const val TRASH_RETENTION_MILLIS = 30L * 24L * 60L * 60L * 1000L
        internal const val PREF_ACTIVE_DATA_OWNER_UID = "active_data_owner_uid"
        internal const val PREF_HAS_SYNCED_ONCE = "has_synced_once_cache"
        internal const val PBKDF2_V2_PREFIX = "pbkdf2v2:"
        internal const val PBKDF2_ITERATIONS = 65_536
        internal const val PBKDF2_KEY_BITS = 256
        const val MAX_PASSKEY_ATTEMPTS = 5
        const val PASSKEY_LOCKOUT_DURATION_MS = 30_000L
    }
}
