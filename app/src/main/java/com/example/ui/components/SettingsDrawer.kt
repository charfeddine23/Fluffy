package com.example.ui.components

import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdminAccountEntry
import com.example.data.model.CrashReportItem
import com.example.data.model.DriveAccessRequestItem
import com.example.data.model.FabMenuStyle
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NotesViewMode
import com.example.data.model.PremiumPlanDuration
import com.example.data.model.PremiumRequestItem
import com.example.data.repository.CloudSyncStatus
import com.example.data.repository.GoogleDriveBackupUiState
import com.example.data.repository.LocalFileBackupUiState
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.glass.liquidGlass
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.ThemesContent
import com.example.ui.screens.TrashScreen
import com.example.ui.theme.AppFontCatalog
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.AppearanceConfig
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr
import com.example.viewmodel.SyncState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SmoothEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun SettingsDrawer(
    isOpen: Boolean,
    onClose: () -> Unit,
    isDark: Boolean,
    isArabic: Boolean,
    isGridView: Boolean,
    viewMode: NotesViewMode = if (isGridView) NotesViewMode.GRID else NotesViewMode.LIST,
    isBiometricEnabled: Boolean,
    onToggleBiometric: (Boolean) -> Unit,
    onLockAppNow: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onToggleViewMode: () -> Unit,
    onSelectViewMode: (NotesViewMode) -> Unit = { _ -> onToggleViewMode() },
    selectedThemeId: String = "ayu_dark",
    isColoredBordersEnabled: Boolean = true,
    onToggleColoredBorders: (Boolean) -> Unit = {},
    isFloatingGlassDockEnabled: Boolean = false,
    onToggleFloatingGlassDock: (Boolean) -> Unit = {},
    fabMenuStyle: FabMenuStyle = FabMenuStyle.VERTICAL_STACK,
    onSelectFabMenuStyle: (FabMenuStyle) -> Unit = {},
    onToggleCustomFabMenu: (Boolean) -> Unit = {},
    selectedFontId: String = AppFontCatalog.DEFAULT_FONT_ID,
    onSelectFont: (AppFontOption) -> Unit = {},
    onOpenThemes: () -> Unit = {},
    trashedCount: Int = 0,
    archivedCount: Int = 0,
    onOpenTrash: () -> Unit = {},
    onOpenArchive: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    isScreenshotProtectionEnabled: Boolean = false,
    onToggleScreenshotProtection: (Boolean) -> Unit = {},
    isVaultLockEnabled: Boolean = false,
    hasVaultPasskey: Boolean = false,
    onToggleVaultLock: (Boolean) -> Unit = {},
    onSetVaultPasskey: (String) -> Unit = {},
    isCheckingUpdates: Boolean = false,
    hasPendingUpdate: Boolean = false,
    onCheckForUpdates: () -> Unit = {},
    isCloudSignedIn: Boolean = false,
    isGuestMode: Boolean = false,
    isPremium: Boolean = false,
    ownPremiumRequest: PremiumRequestItem? = null,
    isSubmittingPremiumRequest: Boolean = false,
    isAdminUser: Boolean = false,
    isPrimaryAdmin: Boolean = false,
    pendingAdminRequestsCount: Int = 0,
    adminPremiumRequests: List<PremiumRequestItem> = emptyList(),
    reviewingRequestUserId: String? = null,
    secondaryAdmins: List<AdminAccountEntry> = emptyList(),
    isManagingAdmins: Boolean = false,
    cloudSyncStatus: CloudSyncStatus = CloudSyncStatus.Disconnected,
    profileDisplayName: String? = null,
    profileEmail: String? = null,
    profilePhotoUrl: String? = null,
    profileAvatarChoice: String = "",
    profileFirstName: String = "",
    profileLastName: String = "",
    useGoogleAccountName: Boolean = false,
    onOpenProfile: () -> Unit = {},
    onOpenPremiumUpgrade: () -> Unit = {},
    onSubmitPremiumRequest: (String) -> Unit = {},
    onSubmitPremiumRequestWithPlan: ((note: String, plan: PremiumPlanDuration) -> Unit)? = null,
    onReviewPremiumRequest: (targetUserId: String, approve: Boolean) -> Unit = { _, _ -> },
    onReviewPremiumRequestDetailed: ((targetUserId: String, approve: Boolean, rejectionReason: String, planDuration: PremiumPlanDuration) -> Unit)? = null,
    onDeletePremiumRequest: ((targetUserId: String) -> Unit)? = null,
    onAddSecondaryAdmin: (String) -> Unit = {},
    onRemoveSecondaryAdmin: (String) -> Unit = {},
    onUpdateProfileName: (firstName: String, lastName: String) -> Unit = { _, _ -> },
    onToggleUseGoogleAccountName: (Boolean) -> Unit = {},
    onSelectCustomPhoto: (Uri) -> Unit = {},
    onSelectPresetAvatar: (String) -> Unit = {},
    onUseGooglePhoto: () -> Unit = {},
    onUseInitialsAvatar: () -> Unit = {},
    onOpenCloudAuth: () -> Unit = {},
    onSyncCloudNow: () -> Unit = {},
    onSignOutFirebase: () -> Unit = {},
    driveBackupState: GoogleDriveBackupUiState = GoogleDriveBackupUiState(),
    onToggleDriveAutoBackup: (Boolean) -> Unit = {},
    onBackupToDriveNow: () -> Unit = {},
    onRestoreFromDriveNow: () -> Unit = {},
    onChangeDriveAccount: () -> Unit = {},
    ownDriveAccessRequest: DriveAccessRequestItem? = null,
    isSubmittingDriveAccessRequest: Boolean = false,
    onRequestDriveAccess: (String) -> Unit = {},
    adminDriveRequests: List<DriveAccessRequestItem> = emptyList(),
    reviewingDriveRequestUserId: String? = null,
    onReviewDriveRequest: ((targetUserId: String, approve: Boolean, rejectionReason: String) -> Unit)? = null,
    onDeleteDriveRequest: ((targetUserId: String) -> Unit)? = null,
    localBackupState: LocalFileBackupUiState = LocalFileBackupUiState(),
    onExportManualBackup: (Uri) -> Unit = {},
    onImportManualBackup: (Uri) -> Unit = {},
    suggestedManualBackupFileName: () -> String = { "Fluffy_Backup.json" },
    initialSubPage: String? = null,
    onConsumeInitialSubPage: () -> Unit = {},
    appearanceConfig: AppearanceConfig = LocalAppearanceConfig.current,
    appearanceCallbacks: AppearanceCallbacks = AppearanceCallbacks(),
    isOnline: Boolean = true,
    isSynced: Boolean = true,
    isSyncing: Boolean = false,
    syncState: SyncState = SyncState.IDLE,
    onRetrySync: (() -> Unit)? = null,
    adminCrashReports: List<CrashReportItem> = emptyList(),
    updatingCrashReportId: String? = null,
    onToggleCrashReportResolved: ((reportId: String, resolved: Boolean) -> Unit)? = null,
    onDeleteCrashReport: ((reportId: String) -> Unit)? = null,
    onCrashReportCopied: ((String) -> Unit)? = null,
    notes: List<NoteEntity> = emptyList(),
    archivedNotes: List<NoteEntity> = emptyList(),
    trashedNotes: List<NoteEntity> = emptyList(),
    vaultItemCount: Int = 0,
    hasLoadedInitialTrash: Boolean = true,
    hasLoadedInitialArchive: Boolean = true,
    lastKnownTrashCount: Int = -1,
    lastKnownArchiveCount: Int = -1,
    onOpenNote: (NoteEntity) -> Unit = {},
    onRestoreNote: (NoteEntity) -> Unit = {},
    onDeletePermanently: (NoteEntity) -> Unit = {},
    onRestoreTrashBatch: ((List<NoteEntity>) -> Unit)? = null,
    onDeleteForeverTrashBatch: ((List<NoteEntity>) -> Unit)? = null,
    onEmptyTrash: () -> Unit = {},
    onUnarchiveNote: (NoteEntity) -> Unit = {},
    onMoveArchiveToVault: (NoteEntity) -> Unit = {},
    onMoveArchiveToTrash: (NoteEntity) -> Unit = {},
    onUnarchiveBatch: ((List<NoteEntity>) -> Unit)? = null,
    onMoveArchiveToVaultBatch: ((List<NoteEntity>) -> Unit)? = null,
    onMoveArchiveToTrashBatch: ((List<NoteEntity>) -> Unit)? = null,
    onSelectTheme: (AppThemePreset) -> Unit = {},
    onSelectStatsCategoryFilter: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    fun resolveSettingsPage(key: String?): SettingsPage = when (key) {
        "APPEARANCE" -> SettingsPage.APPEARANCE
        "THEMES" -> SettingsPage.THEMES
        "FAB_MENU_DESIGN" -> SettingsPage.FAB_MENU_DESIGN
        "FONT_SELECTION" -> SettingsPage.FONT_SELECTION
        "SECURITY" -> SettingsPage.SECURITY
        "ACCOUNT_CLOUD" -> SettingsPage.ACCOUNT_CLOUD
        "GOOGLE_DRIVE" -> SettingsPage.GOOGLE_DRIVE
        "BACKUP_RESTORE" -> SettingsPage.BACKUP_RESTORE
        "CLOUD_SYNC" -> SettingsPage.CLOUD_SYNC
        "ADMIN_CONSOLE" -> SettingsPage.ADMIN_CONSOLE
        "PREMIUM_VIP" -> SettingsPage.PREMIUM_VIP
        "PROFILE" -> SettingsPage.PROFILE
        "TRASH" -> SettingsPage.TRASH
        "ARCHIVE" -> SettingsPage.ARCHIVE
        "INSIGHTS" -> SettingsPage.INSIGHTS
        "LANGUAGE" -> SettingsPage.LANGUAGE
        else -> SettingsPage.ROOT
    }

    var currentPage by remember {
        mutableStateOf(resolveSettingsPage(initialSubPage))
    }
    var selectedAppearanceTab by remember { mutableStateOf(AppearanceTab.COLORS) }
    var isAppearancePreviewExpanded by remember { mutableStateOf(true) }
    var showPasskeySetupDialog by remember { mutableStateOf(false) }
    var showAvatarPicker by remember { mutableStateOf(false) }
    val currentLanguage = LocalAppLanguage.current

    LaunchedEffect(isOpen, initialSubPage) {
        if (isOpen && initialSubPage != null) {
            currentPage = resolveSettingsPage(initialSubPage)
            onConsumeInitialSubPage()
        } else if (!isOpen) {
            currentPage = SettingsPage.ROOT
            selectedAppearanceTab = AppearanceTab.COLORS
            isAppearancePreviewExpanded = true
            showPasskeySetupDialog = false
            showAvatarPicker = false
        }
    }

    if (isOpen) {
        BackHandler {
            when (currentPage) {
                SettingsPage.FAB_MENU_DESIGN,
                SettingsPage.FONT_SELECTION,
                SettingsPage.THEMES -> currentPage = SettingsPage.APPEARANCE
                SettingsPage.GOOGLE_DRIVE,
                SettingsPage.BACKUP_RESTORE,
                SettingsPage.CLOUD_SYNC,
                SettingsPage.ADMIN_CONSOLE,
                SettingsPage.PREMIUM_VIP,
                SettingsPage.PROFILE -> currentPage = SettingsPage.ACCOUNT_CLOUD
                SettingsPage.ROOT -> onClose()
                else -> currentPage = SettingsPage.ROOT
            }
        }
    }

    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val lastUpdatedText = remember(context) {
        val timestamp = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                ).lastUpdateTime
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
            }
        }.getOrDefault(0L)
        val effectiveMs = if (timestamp > 0L) timestamp else System.currentTimeMillis()
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(effectiveMs))
    }

    val drawerBackground by animateColorAsState(
        targetValue = activePreset.background.copy(alpha = 0.98f),
        animationSpec = tween(320),
        label = "drawer_surface"
    )
    val cardTileColor by animateColorAsState(
        targetValue = activePreset.surface.copy(alpha = 0.94f),
        animationSpec = tween(320),
        label = "drawer_tile"
    )
    val textColor by animateColorAsState(
        targetValue = activePreset.onSurface,
        animationSpec = tween(280),
        label = "drawer_text"
    )
    val subTextColor by animateColorAsState(
        targetValue = activePreset.onSurfaceVariant,
        animationSpec = tween(280),
        label = "drawer_subtext"
    )
    val dividerColor = if (effectiveDark) {
        activePreset.onSurface.copy(alpha = 0.09f)
    } else {
        activePreset.onSurface.copy(alpha = 0.07f)
    }

    val primaryAccent by animateColorAsState(
        targetValue = activePreset.primary,
        animationSpec = tween(320),
        label = "drawer_primary"
    )
    val secondaryAccent by animateColorAsState(
        targetValue = activePreset.secondary,
        animationSpec = tween(320),
        label = "drawer_secondary"
    )
    val tertiaryAccent by animateColorAsState(
        targetValue = activePreset.tertiary,
        animationSpec = tween(320),
        label = "drawer_tertiary"
    )

    val dragOffset = remember { Animatable(0f) }
    LaunchedEffect(isOpen) {
        if (isOpen) {
            dragOffset.snapTo(0f)
        }
    }

    AnimatedVisibility(
        visible = isOpen,
        enter = fadeIn(animationSpec = tween(320, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(260, easing = FastOutSlowInEasing))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    (if (effectiveDark) Color.Black else activePreset.onBackground)
                        .copy(alpha = if (effectiveDark) 0.50f else 0.22f)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose
                )
        )
    }

    AnimatedVisibility(
        visible = isOpen,
        enter = slideInHorizontally(
            animationSpec = tween(durationMillis = 360, easing = SmoothEaseOut),
            initialOffsetX = { fullWidth -> if (isArabic) fullWidth else -fullWidth }
        ),
        exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth -> if (isArabic) fullWidth else -fullWidth }
        ),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.CenterStart
        ) {
            val panelCorner = 28.dp
            val panelShape = RoundedCornerShape(
                topStart = 0.dp,
                bottomStart = 0.dp,
                topEnd = panelCorner,
                bottomEnd = panelCorner
            )
            val dismissThresholdPx = with(density) { 96.dp.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.85f)
                    .widthIn(max = 352.dp)
                    .graphicsLayer {
                        translationX = dragOffset.value
                    }
                    .liquidGlass(
                        isDark = effectiveDark,
                        tint = GlassTint.FROST,
                        shape = panelShape,
                        borderWidth = 1.4.dp,
                        customFill = drawerBackground
                    )
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    activePreset.orb1.copy(alpha = 0.16f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.18f, size.height * 0.12f),
                                radius = size.width * 0.78f
                            ),
                            center = Offset(size.width * 0.18f, size.height * 0.12f),
                            radius = size.width * 0.78f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    activePreset.orb2.copy(alpha = 0.14f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.85f, size.height * 0.76f),
                                radius = size.width * 0.75f
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.76f),
                            radius = size.width * 0.75f
                        )
                    }
                    .pointerInput(isArabic) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    val shouldClose = if (isArabic) {
                                        dragOffset.value > dismissThresholdPx
                                    } else {
                                        dragOffset.value < -dismissThresholdPx
                                    }
                                    if (shouldClose) {
                                        onClose()
                                    } else {
                                        dragOffset.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    dragOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                }
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                scope.launch {
                                    val next = if (isArabic) {
                                        (dragOffset.value + dragAmount).coerceAtLeast(0f)
                                    } else {
                                        (dragOffset.value + dragAmount).coerceAtMost(0f)
                                    }
                                    dragOffset.snapTo(next)
                                }
                            }
                        )
                    }
                    .testTag("settings_drawer_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (currentPage != SettingsPage.ROOT) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("settings_subpage_back")
                                        .adaptiveGlassButtonSurface(
                                            shape = CircleShape,
                                            isDark = effectiveDark,
                                            fallbackBackground = activePreset.surfaceVariant.copy(alpha = 0.72f),
                                            fallbackBorderColor = dividerColor
                                        )
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(bounded = true)
                                        ) {
                                            currentPage = when (currentPage) {
                                                SettingsPage.FAB_MENU_DESIGN,
                                                SettingsPage.FONT_SELECTION,
                                                SettingsPage.THEMES -> SettingsPage.APPEARANCE
                                                SettingsPage.GOOGLE_DRIVE,
                                                SettingsPage.BACKUP_RESTORE,
                                                SettingsPage.CLOUD_SYNC,
                                                SettingsPage.ADMIN_CONSOLE,
                                                SettingsPage.PREMIUM_VIP,
                                                SettingsPage.PROFILE -> SettingsPage.ACCOUNT_CLOUD
                                                else -> SettingsPage.ROOT
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = if (isArabic) "رجوع" else "Back",
                                        tint = textColor,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                            }

                            Column {
                                Text(
                                    text = when (currentPage) {
                                        SettingsPage.ROOT -> tr("الإعدادات", "Paramètres", "Settings", "Iɣewwaṛen")
                                        SettingsPage.ACCOUNT_CLOUD -> tr("الحساب والسحابة", "Compte & Cloud", "Account & Cloud", "Amiḍan & Usigna")
                                        SettingsPage.GOOGLE_DRIVE -> "Google Drive"
                                        SettingsPage.BACKUP_RESTORE -> tr(
                                            "النسخ والاستعادة",
                                            "Sauvegarde & Restauration",
                                            "Backup & Restore",
                                            "Asekles & Tririt"
                                        )
                                        SettingsPage.CLOUD_SYNC -> tr(
                                            "المزامنة السحابية",
                                            "Synchronisation Cloud",
                                            "Cloud Sync",
                                            "Amtawi n usigna"
                                        )
                                        SettingsPage.ADMIN_CONSOLE -> tr("لوحة المشرف", "Console Admin", "Admin Console", "Tanaka n unebdal")
                                        SettingsPage.PREMIUM_VIP -> "Fluffy Crown VIP"
                                        SettingsPage.PROFILE -> tr("الملف الشخصي", "Profil complet", "Full Profile", "Amaɣnu ummid")
                                        SettingsPage.TRASH -> tr("سلة المهملات", "Corbeille", "Trash", "Taqecwalt")
                                        SettingsPage.ARCHIVE -> tr("الأرشيف", "Archives", "Archives", "Aɣbar")
                                        SettingsPage.INSIGHTS -> "Insights"
                                        SettingsPage.APPEARANCE -> tr("المظهر", "Apparence", "Appearance", "Timeẓri")
                                        SettingsPage.THEMES -> tr("السمات", "Thèmes", "Themes", "Isental")
                                        SettingsPage.FAB_MENU_DESIGN -> tr(
                                            "تصميم قائمة زر (+)",
                                            "Menu du bouton (+)",
                                            "Add (+) Menu Design",
                                            "Aɣanib n tqeffalt (+)"
                                        )
                                        SettingsPage.FONT_SELECTION -> tr(
                                            "خطوط التطبيق والكتابة",
                                            "Polices du texte",
                                            "App & Editor Fonts",
                                            "Tisefsa n usnas"
                                        )
                                        SettingsPage.SECURITY -> tr("الأمان", "Sécurité", "Security", "Taɣellist")
                                        SettingsPage.LANGUAGE -> tr("اللغة", "Langue", "Language", "Tutlayt")
                                    },
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp,
                                        color = textColor
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (currentPage != SettingsPage.ROOT) {
                                    Text(
                                        text = when (currentPage) {
                                            SettingsPage.FAB_MENU_DESIGN,
                                            SettingsPage.FONT_SELECTION,
                                            SettingsPage.THEMES -> tr("المظهر", "Apparence", "Appearance", "Timeẓri")
                                            SettingsPage.GOOGLE_DRIVE,
                                            SettingsPage.BACKUP_RESTORE,
                                            SettingsPage.CLOUD_SYNC,
                                            SettingsPage.ADMIN_CONSOLE,
                                            SettingsPage.PREMIUM_VIP,
                                            SettingsPage.PROFILE -> tr("الحساب والسحابة", "Compte & Cloud", "Account & Cloud", "Amiḍan & Usigna")
                                            else -> tr("الإعدادات", "Paramètres", "Settings", "Iɣewwaṛen")
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = subTextColor
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .adaptiveGlassButtonSurface(
                                    shape = CircleShape,
                                    isDark = effectiveDark,
                                    fallbackBackground = activePreset.surfaceVariant.copy(alpha = 0.72f),
                                    fallbackBorderColor = dividerColor
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true),
                                    onClick = onClose
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isArabic) "إغلاق" else "Close",
                                tint = subTextColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    val currentPreset = AppThemeRegistry.resolve(selectedThemeId, isDark)

                    AnimatedContent(
                        targetState = currentPage,
                        transitionSpec = {
                            val forward = targetState == SettingsPage.FAB_MENU_DESIGN ||
                                targetState == SettingsPage.FONT_SELECTION ||
                                targetState == SettingsPage.THEMES ||
                                targetState == SettingsPage.GOOGLE_DRIVE ||
                                targetState == SettingsPage.BACKUP_RESTORE ||
                                targetState == SettingsPage.CLOUD_SYNC ||
                                targetState == SettingsPage.ADMIN_CONSOLE ||
                                targetState == SettingsPage.PREMIUM_VIP ||
                                targetState == SettingsPage.PROFILE ||
                                (initialState == SettingsPage.ROOT && targetState != SettingsPage.ROOT)
                            val dir = if (forward) 1 else -1
                            (slideInHorizontally(tween(240, easing = SmoothEaseOut)) { it * dir / 3 } +
                                fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(200)) { -it * dir / 4 } +
                                    fadeOut(tween(180)))
                        },
                        label = "settings_page_transition",
                        modifier = Modifier.weight(1f)
                    ) { page ->
                        val managesOwnScroll = page == SettingsPage.APPEARANCE ||
                            page == SettingsPage.TRASH ||
                            page == SettingsPage.ARCHIVE ||
                            page == SettingsPage.THEMES ||
                            page == SettingsPage.ADMIN_CONSOLE
                        val pageContainerModifier = if (managesOwnScroll) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        }
                        Column(modifier = pageContainerModifier) {
                            when (page) {
                                SettingsPage.ROOT -> {
                                    SettingsRootPage(
                                        effectiveDark = effectiveDark,
                                        isArabic = isArabic,
                                        isCloudSignedIn = isCloudSignedIn,
                                        isBiometricEnabled = isBiometricEnabled,
                                        isCheckingUpdates = isCheckingUpdates,
                                        hasPendingUpdate = hasPendingUpdate,
                                        pendingAdminRequestsCount = pendingAdminRequestsCount,
                                        trashedCount = trashedCount,
                                        archivedCount = archivedCount,
                                        profileAvatarChoice = profileAvatarChoice,
                                        profilePhotoUrl = profilePhotoUrl,
                                        profileFirstName = profileFirstName,
                                        profileLastName = profileLastName,
                                        profileDisplayName = profileDisplayName,
                                        profileEmail = profileEmail,
                                        currentPreset = currentPreset,
                                        currentLanguage = currentLanguage,
                                        lastUpdatedText = lastUpdatedText,
                                        cardTileColor = cardTileColor,
                                        dividerColor = dividerColor,
                                        primaryAccent = primaryAccent,
                                        secondaryAccent = secondaryAccent,
                                        tertiaryAccent = tertiaryAccent,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        onNavigateToPage = { currentPage = it },
                                        onClose = onClose,
                                        onOpenTrash = onOpenTrash,
                                        onOpenArchive = onOpenArchive,
                                        onOpenStats = onOpenStats,
                                        onCheckForUpdates = onCheckForUpdates
                                    )
                                }

                                SettingsPage.ACCOUNT_CLOUD -> {
                                    SettingsAccountCloudPage(
                                        effectiveDark = effectiveDark,
                                        isArabic = isArabic,
                                        reduceMotionEnabled = appearanceConfig.reduceMotionEnabled,
                                        isCloudSignedIn = isCloudSignedIn,
                                        isGuestMode = isGuestMode,
                                        isPremium = isPremium,
                                        ownPremiumRequest = ownPremiumRequest,
                                        isSubmittingPremiumRequest = isSubmittingPremiumRequest,
                                        isAdminUser = isAdminUser,
                                        isPrimaryAdmin = isPrimaryAdmin,
                                        adminPremiumRequests = adminPremiumRequests,
                                        reviewingRequestUserId = reviewingRequestUserId,
                                        secondaryAdmins = secondaryAdmins,
                                        isManagingAdmins = isManagingAdmins,
                                        cloudSyncStatus = cloudSyncStatus,
                                        profileDisplayName = profileDisplayName,
                                        profileEmail = profileEmail,
                                        profilePhotoUrl = profilePhotoUrl,
                                        profileAvatarChoice = profileAvatarChoice,
                                        profileFirstName = profileFirstName,
                                        profileLastName = profileLastName,
                                        useGoogleAccountName = useGoogleAccountName,
                                        driveBackupState = driveBackupState,
                                        localBackupState = localBackupState,
                                        activePreset = activePreset,
                                        cardTileColor = cardTileColor,
                                        dividerColor = dividerColor,
                                        primaryAccent = primaryAccent,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        onShowAvatarPicker = { showAvatarPicker = true },
                                        onOpenPremiumUpgrade = { currentPage = SettingsPage.PREMIUM_VIP },
                                        onSubmitPremiumRequest = onSubmitPremiumRequest,
                                        onSubmitPremiumRequestWithPlan = onSubmitPremiumRequestWithPlan,
                                        onReviewPremiumRequest = onReviewPremiumRequest,
                                        onReviewPremiumRequestDetailed = onReviewPremiumRequestDetailed,
                                        onDeletePremiumRequest = onDeletePremiumRequest,
                                        onAddSecondaryAdmin = onAddSecondaryAdmin,
                                        onRemoveSecondaryAdmin = onRemoveSecondaryAdmin,
                                        onOpenGoogleDrive = { currentPage = SettingsPage.GOOGLE_DRIVE },
                                        onOpenBackupRestore = { currentPage = SettingsPage.BACKUP_RESTORE },
                                        onOpenCloudSync = { currentPage = SettingsPage.CLOUD_SYNC },
                                        onOpenCloudAuth = onOpenCloudAuth,
                                        onOpenProfile = { currentPage = SettingsPage.PROFILE },
                                        onClose = onClose,
                                        adminDriveRequests = adminDriveRequests,
                                        reviewingDriveRequestUserId = reviewingDriveRequestUserId,
                                        onReviewDriveRequest = onReviewDriveRequest,
                                        onDeleteDriveRequest = onDeleteDriveRequest,
                                        isOnline = isOnline,
                                        isSynced = isSynced,
                                        isSyncing = isSyncing,
                                        syncState = syncState,
                                        onRetrySync = onRetrySync,
                                        adminCrashReports = adminCrashReports,
                                        updatingCrashReportId = updatingCrashReportId,
                                        onToggleCrashReportResolved = onToggleCrashReportResolved,
                                        onDeleteCrashReport = onDeleteCrashReport,
                                        onCrashReportCopied = onCrashReportCopied,
                                        onOpenAdminConsole = { currentPage = SettingsPage.ADMIN_CONSOLE }
                                    )
                                }

                                SettingsPage.GOOGLE_DRIVE -> {
                                    SettingsGoogleDriveSubPage(
                                        effectiveDark = effectiveDark,
                                        isArabic = isArabic,
                                        driveBackupState = driveBackupState,
                                        cardTileColor = cardTileColor,
                                        ownDriveRequest = ownDriveAccessRequest,
                                        isAdminUser = isAdminUser,
                                        isSubmittingDriveRequest = isSubmittingDriveAccessRequest,
                                        onRequestDriveAccess = onRequestDriveAccess,
                                        onToggleDriveAutoBackup = onToggleDriveAutoBackup,
                                        onBackupToDriveNow = onBackupToDriveNow,
                                        onRestoreFromDriveNow = onRestoreFromDriveNow,
                                        onChangeDriveAccount = onChangeDriveAccount
                                    )
                                }

                                SettingsPage.BACKUP_RESTORE -> {
                                    SettingsBackupRestoreSubPage(
                                        effectiveDark = effectiveDark,
                                        isArabic = isArabic,
                                        localBackupState = localBackupState,
                                        cardTileColor = cardTileColor,
                                        primaryAccent = primaryAccent,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        onExportManualBackup = onExportManualBackup,
                                        onImportManualBackup = onImportManualBackup,
                                        suggestedManualBackupFileName = suggestedManualBackupFileName
                                    )
                                }

                                SettingsPage.CLOUD_SYNC -> {
                                    SettingsCloudSyncSubPage(
                                        effectiveDark = effectiveDark,
                                        isArabic = isArabic,
                                        isCloudSignedIn = isCloudSignedIn,
                                        cloudSyncStatus = cloudSyncStatus,
                                        profileEmail = profileEmail,
                                        cardTileColor = cardTileColor,
                                        dividerColor = dividerColor,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        onOpenCloudAuth = onOpenCloudAuth,
                                        onSyncCloudNow = onSyncCloudNow,
                                        onSignOutFirebase = onSignOutFirebase,
                                        onClose = onClose,
                                        isOnline = isOnline,
                                        isSynced = isSynced,
                                        isSyncing = isSyncing,
                                        syncState = syncState,
                                        onRetrySync = onRetrySync
                                    )
                                }

                                SettingsPage.APPEARANCE -> {
                                    AppearanceSettingsSection(
                                        appearanceConfig = appearanceConfig,
                                        callbacks = appearanceCallbacks,
                                        activePreset = activePreset,
                                        effectiveDark = effectiveDark,
                                        isArabic = isArabic,
                                        viewMode = viewMode,
                                        fabMenuStyle = fabMenuStyle,
                                        selectedFontId = selectedFontId,
                                        isColoredBordersEnabled = isColoredBordersEnabled,
                                        isFloatingGlassDockEnabled = isFloatingGlassDockEnabled,
                                        cardTileColor = cardTileColor,
                                        dividerColor = dividerColor,
                                        primaryAccent = primaryAccent,
                                        secondaryAccent = secondaryAccent,
                                        tertiaryAccent = tertiaryAccent,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        selectedTab = selectedAppearanceTab,
                                        onSelectTab = { selectedAppearanceTab = it },
                                        isPreviewExpanded = isAppearancePreviewExpanded,
                                        onTogglePreviewExpanded = {
                                            isAppearancePreviewExpanded = !isAppearancePreviewExpanded
                                        },
                                        onOpenThemes = {
                                            currentPage = SettingsPage.THEMES
                                        },
                                        onSelectViewMode = onSelectViewMode,
                                        onToggleColoredBorders = onToggleColoredBorders,
                                        onToggleFloatingGlassDock = onToggleFloatingGlassDock,
                                        onOpenFabMenuDesign = {
                                            currentPage = SettingsPage.FAB_MENU_DESIGN
                                        },
                                        onOpenFontSelection = {
                                            currentPage = SettingsPage.FONT_SELECTION
                                        }
                                    )
                                }

                                SettingsPage.ADMIN_CONSOLE -> {
                                    AdminConsoleContent(
                                        requests = adminPremiumRequests,
                                        reviewingUserId = reviewingRequestUserId,
                                        isDark = effectiveDark,
                                        isArabic = isArabic,
                                        onReviewRequest = onReviewPremiumRequest,
                                        onReviewRequestDetailed = onReviewPremiumRequestDetailed,
                                        onDeleteRequest = onDeletePremiumRequest,
                                        driveRequests = adminDriveRequests,
                                        reviewingDriveUserId = reviewingDriveRequestUserId,
                                        onReviewDriveRequest = onReviewDriveRequest,
                                        onDeleteDriveRequest = onDeleteDriveRequest,
                                        crashReports = adminCrashReports,
                                        updatingCrashReportId = updatingCrashReportId,
                                        onToggleCrashReportResolved = onToggleCrashReportResolved,
                                        onDeleteCrashReport = onDeleteCrashReport,
                                        onCrashReportCopied = onCrashReportCopied,
                                        isPrimaryAdmin = isPrimaryAdmin,
                                        secondaryAdmins = secondaryAdmins,
                                        isManagingAdmins = isManagingAdmins,
                                        onAddSecondaryAdmin = onAddSecondaryAdmin,
                                        onRemoveSecondaryAdmin = onRemoveSecondaryAdmin,
                                        onDismiss = { currentPage = SettingsPage.ACCOUNT_CLOUD },
                                        showTopBar = false
                                    )
                                }

                                SettingsPage.PREMIUM_VIP -> {
                                    PremiumUpgradeContent(
                                        isPremium = isPremium,
                                        isDark = effectiveDark,
                                        isArabic = isArabic,
                                        isCloudLinked = isCloudSignedIn,
                                        ownRequest = ownPremiumRequest,
                                        isSubmittingRequest = isSubmittingPremiumRequest,
                                        onRequestAuth = {
                                            onClose()
                                            onOpenCloudAuth()
                                        },
                                        onSubmitActivationRequest = onSubmitPremiumRequest,
                                        onSubmitActivationRequestWithPlan = onSubmitPremiumRequestWithPlan,
                                        onDismiss = { currentPage = SettingsPage.ACCOUNT_CLOUD },
                                        showTopBar = false
                                    )
                                }

                                SettingsPage.PROFILE -> {
                                    SettingsProfileSubPage(
                                        effectiveDark = effectiveDark,
                                        isArabic = isArabic,
                                        isCloudSignedIn = isCloudSignedIn,
                                        isGuestMode = isGuestMode,
                                        isPremium = isPremium,
                                        profileDisplayName = profileDisplayName,
                                        profileEmail = profileEmail,
                                        profilePhotoUrl = profilePhotoUrl,
                                        profileAvatarChoice = profileAvatarChoice,
                                        profileFirstName = profileFirstName,
                                        profileLastName = profileLastName,
                                        useGoogleAccountName = useGoogleAccountName,
                                        activePreset = activePreset,
                                        cardTileColor = cardTileColor,
                                        dividerColor = dividerColor,
                                        primaryAccent = primaryAccent,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        onShowAvatarPicker = { showAvatarPicker = true },
                                        onUpdateProfileName = onUpdateProfileName,
                                        onToggleUseGoogleAccountName = onToggleUseGoogleAccountName,
                                        onOpenPremiumVip = { currentPage = SettingsPage.PREMIUM_VIP },
                                        onOpenCloudSync = { currentPage = SettingsPage.CLOUD_SYNC },
                                        onOpenCloudAuth = onOpenCloudAuth,
                                        onSignOutFirebase = onSignOutFirebase,
                                        onCloseDrawer = onClose
                                    )
                                }

                                SettingsPage.TRASH -> {
                                    TrashScreen(
                                        trashedNotes = trashedNotes,
                                        isDark = effectiveDark,
                                        isArabic = isArabic,
                                        onRestoreNote = onRestoreNote,
                                        onDeletePermanently = onDeletePermanently,
                                        onRestoreBatch = onRestoreTrashBatch,
                                        onDeleteForeverBatch = onDeleteForeverTrashBatch,
                                        onEmptyTrash = onEmptyTrash,
                                        onBack = { currentPage = SettingsPage.ROOT },
                                        isOnline = isOnline,
                                        isSynced = isSynced,
                                        isSyncing = isSyncing,
                                        syncState = syncState,
                                        isCloudSignedIn = isCloudSignedIn,
                                        isInitialLoading = !hasLoadedInitialTrash,
                                        lastKnownItemCount = lastKnownTrashCount,
                                        onRetrySync = onRetrySync,
                                        embeddedInDrawer = true
                                    )
                                }

                                SettingsPage.ARCHIVE -> {
                                    ArchiveScreen(
                                        archivedNotes = archivedNotes,
                                        isDark = effectiveDark,
                                        isArabic = isArabic,
                                        onOpenNote = { note ->
                                            onClose()
                                            onOpenNote(note)
                                        },
                                        onUnarchiveNote = onUnarchiveNote,
                                        onMoveToVault = onMoveArchiveToVault,
                                        onMoveToTrash = onMoveArchiveToTrash,
                                        onUnarchiveBatch = onUnarchiveBatch,
                                        onMoveToVaultBatch = onMoveArchiveToVaultBatch,
                                        onMoveToTrashBatch = onMoveArchiveToTrashBatch,
                                        onBack = { currentPage = SettingsPage.ROOT },
                                        isOnline = isOnline,
                                        isSynced = isSynced,
                                        isSyncing = isSyncing,
                                        syncState = syncState,
                                        isCloudSignedIn = isCloudSignedIn,
                                        isInitialLoading = !hasLoadedInitialArchive,
                                        lastKnownItemCount = lastKnownArchiveCount,
                                        onRetrySync = onRetrySync,
                                        embeddedInDrawer = true
                                    )
                                }

                                SettingsPage.INSIGHTS -> {
                                    StatsInsightsContent(
                                        notes = notes,
                                        isDark = effectiveDark,
                                        isArabic = isArabic,
                                        vaultItemCount = vaultItemCount,
                                        onSelectCategoryFilter = { category ->
                                            onSelectStatsCategoryFilter?.invoke(category)
                                            onClose()
                                        },
                                        onDismiss = { currentPage = SettingsPage.ROOT },
                                        showHeader = false
                                    )
                                }

                                SettingsPage.THEMES -> {
                                    ThemesContent(
                                        selectedThemeId = selectedThemeId,
                                        isDark = effectiveDark,
                                        isArabic = isArabic,
                                        isPremium = isPremium,
                                        onRequestPremiumUpgrade = { currentPage = SettingsPage.PREMIUM_VIP },
                                        onSelectTheme = onSelectTheme,
                                        onBack = { currentPage = SettingsPage.APPEARANCE },
                                        showTopBar = false
                                    )
                                }

                                SettingsPage.FAB_MENU_DESIGN -> {
                                    SettingsFabMenuDesignPage(
                                        effectiveDark = effectiveDark,
                                        fabMenuStyle = fabMenuStyle,
                                        activePreset = activePreset,
                                        cardTileColor = cardTileColor,
                                        dividerColor = dividerColor,
                                        primaryAccent = primaryAccent,
                                        secondaryAccent = secondaryAccent,
                                        tertiaryAccent = tertiaryAccent,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        onToggleCustomFabMenu = onToggleCustomFabMenu,
                                        onSelectFabMenuStyle = onSelectFabMenuStyle
                                    )
                                }

                                SettingsPage.FONT_SELECTION -> {
                                    SettingsFontSelectionPage(
                                        selectedFontId = selectedFontId,
                                        effectiveDark = effectiveDark,
                                        isArabic = isArabic,
                                        appearanceConfig = appearanceConfig,
                                        appearanceCallbacks = appearanceCallbacks,
                                        activePreset = activePreset,
                                        cardTileColor = cardTileColor,
                                        dividerColor = dividerColor,
                                        primaryAccent = primaryAccent,
                                        secondaryAccent = secondaryAccent,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        onSelectFont = onSelectFont
                                    )
                                }

                                SettingsPage.SECURITY -> {
                                    SettingsSecurityPage(
                                        effectiveDark = effectiveDark,
                                        isBiometricEnabled = isBiometricEnabled,
                                        isScreenshotProtectionEnabled = isScreenshotProtectionEnabled,
                                        isVaultLockEnabled = isVaultLockEnabled,
                                        hasVaultPasskey = hasVaultPasskey,
                                        activePreset = activePreset,
                                        cardTileColor = cardTileColor,
                                        primaryAccent = primaryAccent,
                                        secondaryAccent = secondaryAccent,
                                        tertiaryAccent = tertiaryAccent,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        onToggleBiometric = onToggleBiometric,
                                        onClose = onClose,
                                        onLockAppNow = onLockAppNow,
                                        onToggleScreenshotProtection = onToggleScreenshotProtection,
                                        onToggleVaultLock = onToggleVaultLock,
                                        onShowPasskeySetupDialog = { showPasskeySetupDialog = true }
                                    )
                                }

                                SettingsPage.LANGUAGE -> {
                                    SettingsLanguageSubPage(
                                        currentLanguage = currentLanguage,
                                        effectiveDark = effectiveDark,
                                        cardTileColor = cardTileColor,
                                        surfaceVariantColor = activePreset.surfaceVariant,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        primaryAccent = primaryAccent,
                                        dividerColor = dividerColor,
                                        onSelectLanguage = onSelectLanguage
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPasskeySetupDialog) {
        VaultPasskeySetupDialog(
            hasExistingPasskey = hasVaultPasskey,
            effectiveDark = effectiveDark,
            surfaceColor = activePreset.surface,
            textColor = textColor,
            subTextColor = subTextColor,
            primaryAccent = secondaryAccent,
            onSavePasskey = { newPasskey ->
                onSetVaultPasskey(newPasskey)
                showPasskeySetupDialog = false
            },
            onDismiss = { showPasskeySetupDialog = false }
        )
    }

    AvatarPickerSheet(
        visible = showAvatarPicker,
        currentAvatarChoice = profileAvatarChoice,
        googlePhotoUrl = profilePhotoUrl,
        firstName = profileFirstName,
        lastName = profileLastName,
        displayName = profileDisplayName,
        email = profileEmail,
        useGoogleAccountName = useGoogleAccountName,
        isGoogleLinked = isCloudSignedIn,
        statusGlowColor = if (isCloudSignedIn) Color(0xFF34D399) else Color(0xFFF43F5E),
        isDark = effectiveDark,
        isArabic = isArabic,
        onDismiss = { showAvatarPicker = false },
        onUpdateProfileName = onUpdateProfileName,
        onToggleUseGoogleAccountName = onToggleUseGoogleAccountName,
        onPickCustomPhoto = onSelectCustomPhoto,
        onSelectPresetAvatar = { presetId ->
            onSelectPresetAvatar(presetId)
            showAvatarPicker = false
        },
        onUseGooglePhoto = onUseGooglePhoto,
        onUseInitials = onUseInitialsAvatar
    )
}
