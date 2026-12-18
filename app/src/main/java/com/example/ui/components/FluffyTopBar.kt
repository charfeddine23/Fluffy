package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.LocalAppearanceConfig
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.example.data.model.FolderTreeHelper
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.NotesSortOrder
import com.example.data.model.NotesViewMode
import com.example.ui.glass.LiquidGlassPill
import com.example.ui.glass.liquidGlass
import com.example.ui.glass.liquidGlassOverlayContainerColor
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import com.example.ui.theme.translateText
import com.example.update.UpdateUiState
import com.example.viewmodel.SyncState

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FluffyTopBar(
    isDark: Boolean,
    isArabic: Boolean,
    isGridView: Boolean,
    viewMode: NotesViewMode = if (isGridView) NotesViewMode.GRID else NotesViewMode.LIST,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onToggleLanguage: (() -> Unit)? = null,
    onToggleViewMode: () -> Unit,
    onSelectViewMode: (NotesViewMode) -> Unit = { _ -> onToggleViewMode() },
    updateState: UpdateUiState = UpdateUiState.Idle,
    onOpenUpdate: () -> Unit = {},
    onOpenSettings: () -> Unit,
    profilePhotoUrl: String? = null,
    profileAvatarChoice: String = "",
    profileFirstName: String = "",
    profileLastName: String = "",
    profileDisplayName: String? = null,
    profileEmail: String? = null,
    isCloudSignedIn: Boolean = false,
    isGuestMode: Boolean = false,
    isOnline: Boolean = true,
    isSynced: Boolean = true,
    isSyncing: Boolean = false,
    syncState: SyncState = SyncState.IDLE,
    onRetrySync: (() -> Unit)? = null,
    pendingAdminRequestsCount: Int = 0,
    onOpenCloudAuth: () -> Unit = {},
    selectedNote: NoteEntity? = null,
    selectedCount: Int = if (selectedNote != null) 1 else 0,
    totalNotesCount: Int = 0,
    sortOrder: NotesSortOrder = NotesSortOrder.CUSTOM,
    onSelectSortOrder: (NotesSortOrder) -> Unit = {},
    selectedCategory: String = "ALL",
    onSelectCategory: (String) -> Unit = {},
    discoveredTags: List<Pair<String, Int>> = emptyList(),
    folders: List<NoteFolderEntity> = emptyList(),
    folderNotes: List<NoteEntity> = emptyList(),
    selectedFolderId: Long? = null,
    onSelectFolder: ((Long?) -> Unit)? = null,
    onOpenFolderManager: (() -> Unit)? = null,
    onOpenKnowledgeGraph: (() -> Unit)? = null,
    onClearSelection: () -> Unit = {},
    onSelectAll: () -> Unit = {},
    onToggleSelectedPin: (NoteEntity) -> Unit = {},
    onReminderSelected: (NoteEntity) -> Unit = {},
    onMoveSelectedToFolder: ((NoteEntity) -> Unit)? = null,
    onToggleSelectedLock: ((NoteEntity) -> Unit)? = null,
    onMoveSelectedToVault: (NoteEntity) -> Unit = {},
    onArchiveSelected: (NoteEntity) -> Unit = {},
    onDeleteSelected: (NoteEntity) -> Unit = {},
    onBatchPin: (() -> Unit)? = null,
    onBatchFavorite: (() -> Unit)? = null,
    onBatchCategory: ((String) -> Unit)? = null,
    onBatchMoveToFolder: (() -> Unit)? = null,
    onBatchMoveToVault: (() -> Unit)? = null,
    onBatchArchive: (() -> Unit)? = null,
    onBatchDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val activePreset = LocalAppThemePreset.current
    val textColor = activePreset.onBackground
    val hintColor = activePreset.onSurfaceVariant
    var showViewModeMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    val selectionKey = when {
        selectedCount > 1 -> 2
        selectedNote != null -> 1
        else -> 0
    }

    AnimatedContent(
        targetState = selectionKey,
        transitionSpec = {
            (fadeIn(tween(200)) + slideInVertically(tween(200)) { -it / 8 }) togetherWith
                (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 8 })
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        label = "fluffy_topbar_mode_swap"
    ) { modeKey ->
        if (modeKey == 2) {
            BatchSelectionTopBar(
                selectedCount = selectedCount,
                totalCount = totalNotesCount,
                isDark = isDark,
                isArabic = isArabic,
                onClearSelection = onClearSelection,
                onSelectAll = onSelectAll,
                onPinSelected = onBatchPin,
                onFavoriteSelected = onBatchFavorite,
                onMoveCategorySelected = onBatchCategory,
                onMoveFolderSelected = onBatchMoveToFolder,
                onMoveVaultSelected = onBatchMoveToVault,
                onArchiveSelected = onBatchArchive,
                onDeleteSelected = onBatchDelete,
                accentColor = activePreset.primary
            )
        } else if (modeKey == 1 && selectedNote != null) {
            val activeSelected = selectedNote
            ContextualTopActionBar(
                note = activeSelected,
                isDark = isDark,
                textColor = textColor,
                hintColor = hintColor,
                accentColor = activePreset.primary,
                totalNotesCount = totalNotesCount,
                onSelectAll = onSelectAll,
                onDismiss = onClearSelection,
                onTogglePin = {
                    onClearSelection()
                    onToggleSelectedPin(activeSelected)
                },
                onReminder = {
                    onClearSelection()
                    onReminderSelected(activeSelected)
                },
                onMoveToFolder = onMoveSelectedToFolder?.let { handler ->
                    {
                        onClearSelection()
                        handler(activeSelected)
                    }
                },
                onToggleLock = onToggleSelectedLock?.let { handler ->
                    {
                        onClearSelection()
                        handler(activeSelected)
                    }
                },
                onMoveToVault = {
                    onClearSelection()
                    onMoveSelectedToVault(activeSelected)
                },
                onArchive = {
                    onClearSelection()
                    onArchiveSelected(activeSelected)
                },
                onDelete = {
                    onClearSelection()
                    onDeleteSelected(activeSelected)
                }
            )
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                // App Header: Title with Chromatic glow & Action Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                // Menu / Settings Hamburger Button (+ Admin Pending Requests Badge)
                val menuInteraction = remember { MutableInteractionSource() }
                Box(modifier = Modifier.size(40.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("menu_drawer_button")
                            .liquidGlass(
                                isDark = isDark,
                                tint = GlassTint.FROST,
                                shape = RoundedCornerShape(13.dp),
                                borderWidth = 1.2.dp
                            )
                            .clickable(
                                interactionSource = menuInteraction,
                                indication = ripple(bounded = true),
                                onClick = onOpenSettings
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = tr("الإعدادات", "Paramètres", "Settings", "Iɣewwaṛen"),
                            tint = textColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (pendingAdminRequestsCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 4.dp, y = (-4).dp)
                                .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF59E0B))
                                .border(1.5.dp, if (isDark) Color(0xFF0F172A) else Color.White, CircleShape)
                                .padding(horizontal = 4.dp)
                                .testTag("topbar_admin_pending_badge"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (pendingAdminRequestsCount > 99) "99+" else pendingAdminRequestsCount.toString(),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1C1003),
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = "Fluffy",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            color = textColor
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onOpenSettings
                        )
                    )
                    Text(
                        text = "${activePreset.name} Notes",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = hintColor,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("topbar_theme_subtitle")
                    )
                }
            }

            // Quick Glass Control Actions (Theme, Language, Grid, Stats)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Luxury Update Arrow shown in top bar only when an update is available (Insights moved to Settings)
                val hasAvailableUpdate = when (updateState) {
                    is UpdateUiState.Available,
                    is UpdateUiState.Downloading,
                    is UpdateUiState.ReadyToInstall,
                    is UpdateUiState.NeedsInstallPermission -> true
                    is UpdateUiState.Error -> updateState.info != null
                    else -> false
                }
                AnimatedVisibility(
                    visible = hasAvailableUpdate,
                    enter = scaleIn(
                        initialScale = 0.78f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f)
                    ) + fadeIn(tween(220)),
                    exit = scaleOut(targetScale = 0.82f, animationSpec = tween(160)) + fadeOut(tween(150))
                ) {
                    LuxuryUpdateArrowAction(
                        updateState = updateState,
                        isDark = isDark,
                        isArabic = isArabic,
                        onClick = onOpenUpdate
                    )
                }

                if (onOpenKnowledgeGraph != null) {
                    GlassIconAction(
                        icon = Icons.Default.Hub,
                        contentDescription = tr("خريطة المعرفة", "Graphe de connaissances", "Knowledge Graph", "Azeṭṭa"),
                        isDark = isDark,
                        testTag = "knowledge_graph_button",
                        onClick = onOpenKnowledgeGraph
                    )
                }

                // View Mode Picker (Opens Categorized Visual Bottom Sheet)
                val activeModeIcon = when (viewMode) {
                    NotesViewMode.GRID -> Icons.Default.GridView
                    NotesViewMode.LIST -> Icons.Default.ViewAgenda
                    NotesViewMode.GALLERY -> Icons.Default.AutoAwesomeMosaic
                    NotesViewMode.MAGAZINE -> Icons.Default.MenuBook
                    NotesViewMode.COMPACT -> Icons.Default.ViewHeadline
                    NotesViewMode.TIMELINE -> Icons.Default.Timeline
                    NotesViewMode.KANBAN -> Icons.Default.ViewKanban
                    NotesViewMode.CALENDAR -> Icons.Default.CalendarMonth
                    NotesViewMode.FOCUS_DECK -> Icons.Default.ViewCarousel
                    NotesViewMode.STACKS -> Icons.Default.Layers
                }
                GlassIconAction(
                    icon = activeModeIcon,
                    contentDescription = tr("تبديل طريقة العرض", "Changer l'affichage", "View Mode", "Beddel timeẓri"),
                    isDark = isDark,
                    testTag = "view_mode_toggle",
                    onClick = { showViewModeMenu = true }
                )

                // Circular Profile Photo + Live Cloud/Guest Status Indicator (Opens Account & Profile screen)
                val profileActionLabel = tr("الحساب والملف الشخصي", "Compte et profil", "Account & Profile", "Amiḍan d umaɣnu")
                val profileInteraction = remember { MutableInteractionSource() }
                val profileDotColor = when {
                    isCloudSignedIn -> if (activePreset.isDark) Color(0xFF34D399) else Color(0xFF059669)
                    isGuestMode -> if (activePreset.isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
                    else -> Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .testTag("topbar_profile_button")
                        .clickable(
                            interactionSource = profileInteraction,
                            indication = ripple(bounded = true),
                            onClickLabel = profileActionLabel,
                            onClick = onOpenProfile
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    ProfileAvatar(
                        avatarChoice = profileAvatarChoice,
                        photoUrl = profilePhotoUrl,
                        firstName = profileFirstName,
                        lastName = profileLastName,
                        displayName = profileDisplayName,
                        email = profileEmail,
                        isDark = activePreset.isDark,
                        size = 40.dp,
                        borderWidth = 1.8.dp,
                        fontSize = 14.sp
                    )
                    if (isCloudSignedIn || isGuestMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(profileDotColor)
                                .border(1.8.dp, activePreset.background, CircleShape)
                                .testTag("topbar_profile_status_dot")
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Floating Liquid Glass Search Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .liquidGlass(
                    isDark = isDark,
                    tint = GlassTint.FROST,
                    shape = RoundedCornerShape(24.dp),
                    borderWidth = 1.2.dp,
                    isOverlaySurface = true
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = tr("بحث", "Rechercher", "Search", "Nadi"),
                    tint = hintColor,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = tr(
                                "ابحث في الملاحظات والمهام والأقسام...",
                                "Rechercher notes, tâches, tags...",
                                "Search notes, checklists, tags...",
                                "Nadi di tira, timahalin, tags..."
                            ),
                            style = TextStyle(
                                fontSize = 14.sp,
                                color = hintColor
                            )
                        )
                    }

                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_text_field"),
                        textStyle = TextStyle(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Normal,
                            color = textColor
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(activePreset.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Unified Sort + Category/Type + Folders Filter Dropdown inside Search Bar
                Box {
                    val hasFilterActive = !selectedCategory.equals("ALL", ignoreCase = true) || selectedFolderId != null
                    val sortActive = sortOrder != NotesSortOrder.CUSTOM || hasFilterActive
                    val lang = LocalAppLanguage.current
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .adaptiveGlassButtonSurface(
                                shape = CircleShape,
                                isDark = isDark,
                                accentTint = if (sortActive) activePreset.primary else null,
                                fallbackBackground = if (sortActive) activePreset.primary.copy(alpha = 0.20f) else Color.Transparent,
                                isOutlined = !sortActive
                            )
                            .clickable { showSortMenu = true }
                            .testTag("notes_sort_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = tr(
                                "ترتيب وتصفية الملاحظات",
                                "Trier et filtrer les notes",
                                "Sort & filter notes",
                                "Smizzwer tira"
                            ),
                            tint = if (sortActive) activePreset.primary else hintColor,
                            modifier = Modifier.size(18.dp)
                        )
                        if (hasFilterActive) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-3).dp, y = 3.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(activePreset.primary)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        containerColor = liquidGlassOverlayContainerColor(activePreset.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .widthIn(min = 276.dp, max = 328.dp)
                            .heightIn(max = 480.dp)
                    ) {
                        val baseTextColor = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
                        val selectedTextColor = if (isDark) Color.White else Color(0xFF0F172A)

                        // Header with optional Reset pill
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr(
                                    "العرض حسب الصنف والنوع",
                                    "Filtrer par type et catégorie",
                                    "Display by Category & Type",
                                    "Tawsit d wanaw"
                                ),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = hintColor
                            )
                            if (sortActive) {
                                Text(
                                    text = tr("إعادة ضبط", "Réinitialiser", "Reset", "Wennez"),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = activePreset.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onSelectCategory("ALL")
                                            onSelectFolder?.invoke(null)
                                            onSelectSortOrder(NotesSortOrder.CUSTOM)
                                            showSortMenu = false
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .testTag("notes_sort_reset_filters")
                                )
                            }
                        }

                        // Compact Category & Type Chips Grid
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            defaultCategories.forEach { option ->
                                val isSelected = selectedCategory.equals(option.id, ignoreCase = true)
                                val label = translateText(
                                    lang,
                                    ar = option.labelAr,
                                    fr = option.labelFr,
                                    en = option.labelEn,
                                    tzm = option.labelTzm
                                )
                                val chipTextColor = if (isSelected) selectedTextColor else baseTextColor
                                LiquidGlassPill(
                                    isDark = isDark,
                                    isSelected = isSelected,
                                    tint = option.tint,
                                    onClick = {
                                        val nextCat = if (isSelected && option.id != "ALL") "ALL" else option.id
                                        onSelectCategory(nextCat)
                                        showSortMenu = false
                                    },
                                    testTag = "category_chip_${option.id}"
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = option.icon,
                                            contentDescription = label,
                                            tint = if (isSelected) option.tint.accentColor else chipTextColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = chipTextColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Folders Section inside the unified menu
                        if (onSelectFolder != null || onOpenFolderManager != null) {
                            val breadcrumbs = remember(selectedFolderId, folders) {
                                if (selectedFolderId != null && selectedFolderId > 0L) {
                                    FolderTreeHelper.buildBreadcrumbs(selectedFolderId, folders)
                                } else emptyList()
                            }
                            val visibleChildFolders = remember(selectedFolderId, folders) {
                                val parentKey = selectedFolderId?.takeIf { it > 0L }
                                folders.filter { it.parentFolderId == parentKey }
                            }
                            val countsByFolder = remember(folderNotes, folders) {
                                HashMap<Long, Int>().apply {
                                    folders.forEach { folder ->
                                        val allowed = FolderTreeHelper.collectDescendantIds(folder.id, folders)
                                        this[folder.id] = folderNotes.count { it.folderId in allowed }
                                    }
                                }
                            }

                            HorizontalDivider(
                                color = textColor.copy(alpha = 0.08f),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )

                            Text(
                                text = tr("المجلدات", "Dossiers", "Folders", "Ikaramen"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = hintColor,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                            )

                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (breadcrumbs.isNotEmpty() && onSelectFolder != null) {
                                    LiquidGlassPill(
                                        isDark = isDark,
                                        isSelected = false,
                                        tint = GlassTint.FROST,
                                        onClick = {
                                            onSelectFolder(null)
                                            showSortMenu = false
                                        },
                                        testTag = "folder_chip_all"
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.FolderOpen,
                                                contentDescription = null,
                                                tint = GlassTint.CYAN.accentColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = tr("كل المجلدات", "Tous dossiers", "All Folders", "Ikaramen"),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = baseTextColor
                                            )
                                        }
                                    }

                                    breadcrumbs.forEach { crumb ->
                                        val isCurrent = crumb.id == selectedFolderId
                                        val crumbColor = if (crumb.colorArgb != 0L) Color(crumb.colorArgb.toInt()) else GlassTint.CYAN.accentColor
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = baseTextColor.copy(alpha = 0.6f),
                                            modifier = Modifier
                                                .align(Alignment.CenterVertically)
                                                .size(14.dp)
                                        )
                                        LiquidGlassPill(
                                            isDark = isDark,
                                            isSelected = isCurrent,
                                            tint = GlassTint.CYAN,
                                            onClick = {
                                                onSelectFolder(if (isCurrent) crumb.parentFolderId else crumb.id)
                                                showSortMenu = false
                                            },
                                            testTag = "folder_chip_${crumb.id}"
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.FolderOpen,
                                                    contentDescription = null,
                                                    tint = if (isCurrent) crumbColor else baseTextColor,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "${crumb.name} (${countsByFolder[crumb.id] ?: 0})",
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCurrent) selectedTextColor else baseTextColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                if (onSelectFolder != null) {
                                    visibleChildFolders.forEach { folder ->
                                        val isFolderSelected = selectedFolderId == folder.id
                                        val folderColor = if (folder.colorArgb != 0L) Color(folder.colorArgb.toInt()) else GlassTint.CYAN.accentColor
                                        LiquidGlassPill(
                                            isDark = isDark,
                                            isSelected = isFolderSelected,
                                            tint = GlassTint.CYAN,
                                            onClick = {
                                                onSelectFolder(if (isFolderSelected) folder.parentFolderId else folder.id)
                                                showSortMenu = false
                                            },
                                            testTag = "folder_chip_${folder.id}"
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Folder,
                                                    contentDescription = folder.name,
                                                    tint = folderColor,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "${folder.name} (${countsByFolder[folder.id] ?: 0})",
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isFolderSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isFolderSelected) selectedTextColor else baseTextColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    if (folders.isNotEmpty() && (selectedFolderId == null || selectedFolderId == -1L)) {
                                        val unfiledSelected = selectedFolderId == -1L
                                        val unfiledCount = folderNotes.count { it.folderId == null }
                                        LiquidGlassPill(
                                            isDark = isDark,
                                            isSelected = unfiledSelected,
                                            tint = GlassTint.FROST,
                                            onClick = {
                                                onSelectFolder(if (unfiledSelected) null else -1L)
                                                showSortMenu = false
                                            },
                                            testTag = "folder_chip_unfiled"
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Folder,
                                                    contentDescription = null,
                                                    tint = if (unfiledSelected) GlassTint.FROST.accentColor else baseTextColor,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "${tr("بدون مجلد", "Sans dossier", "Unfiled", "War akaram")} ($unfiledCount)",
                                                    fontSize = 12.sp,
                                                    fontWeight = if (unfiledSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (unfiledSelected) selectedTextColor else baseTextColor,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }

                                if (onOpenFolderManager != null) {
                                    val foldersLabel = if (folders.isEmpty()) {
                                        tr("المجلدات", "Dossiers", "Folders", "Ikaramen")
                                    } else {
                                        tr("إدارة المجلدات", "Gérer", "Folders", "Ikaramen")
                                    }
                                    LiquidGlassPill(
                                        isDark = isDark,
                                        isSelected = false,
                                        tint = GlassTint.AMBER,
                                        onClick = {
                                            showSortMenu = false
                                            onOpenFolderManager()
                                        },
                                        testTag = "folder_manage_button"
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CreateNewFolder,
                                                contentDescription = foldersLabel,
                                                tint = GlassTint.AMBER.accentColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = foldersLabel,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = baseTextColor,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Discovered Tags Section (if any)
                        if (discoveredTags.isNotEmpty()) {
                            HorizontalDivider(
                                color = textColor.copy(alpha = 0.08f),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            Text(
                                text = tr("الوسوم", "Tags", "Tags", "Tags"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = hintColor,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                            )
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                discoveredTags.take(12).forEach { (tagName, count) ->
                                    val tagFilterId = "TAG:$tagName"
                                    val isSelected = selectedCategory.equals(tagFilterId, ignoreCase = true)
                                    val chipTextColor = if (isSelected) selectedTextColor else baseTextColor
                                    LiquidGlassPill(
                                        isDark = isDark,
                                        isSelected = isSelected,
                                        tint = GlassTint.AMETHYST,
                                        onClick = {
                                            onSelectCategory(if (isSelected) "ALL" else tagFilterId)
                                            showSortMenu = false
                                        },
                                        testTag = "category_chip_tag_$tagName"
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Tag,
                                                contentDescription = "#$tagName",
                                                tint = if (isSelected) GlassTint.AMETHYST.accentColor else chipTextColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "$tagName ($count)",
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = chipTextColor
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            color = textColor.copy(alpha = 0.08f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )

                        Text(
                            text = tr("الترتيب حسب", "Trier par", "Sort by", "Smizzwer s"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = hintColor,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
                        )

                        NotesSortOrder.entries.forEach { order ->
                            val isSelected = order == sortOrder
                            val label = when (order) {
                                NotesSortOrder.CUSTOM -> tr("الترتيب اليدوي", "Personnalisé", "Custom Order", "Amizzwer udmawan")
                                NotesSortOrder.UPDATED_DESC -> tr("آخر تعديل", "Modifié récemment", "Recently Updated", "Tira tiniggura")
                                NotesSortOrder.CREATED_DESC -> tr("الأحدث إنشاءً", "Plus récentes", "Newest First", "Amaynut d amezwaru")
                                NotesSortOrder.OLDEST_FIRST -> tr("الأقدم أولاً", "Plus anciennes", "Oldest First", "Aqbur d amezwaru")
                                NotesSortOrder.TITLE_ASC -> tr("أبجدي (أ - ي)", "Titre (A-Z)", "Title (A–Z)", "Azwel (A–Z)")
                                NotesSortOrder.MOST_CHECKLISTS -> tr("الأكثر مهام", "Plus de tâches", "Most Checklists", "Ugar n tmahalin")
                                NotesSortOrder.LARGEST_SIZE -> tr("الأكبر محتوى", "Plus grandes", "Largest Content", "Tira meqqren")
                            }
                            DropdownMenuItem(
                                modifier = Modifier.testTag("notes_sort_option_${order.id}"),
                                text = {
                                    Text(
                                        text = label,
                                        color = if (isSelected) activePreset.primary else textColor,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.5.sp
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(Icons.Default.Check, null, tint = activePreset.primary, modifier = Modifier.size(16.dp))
                                    }
                                } else null,
                                onClick = {
                                    showSortMenu = false
                                    onSelectSortOrder(order)
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                if (searchQuery.isEmpty()) {
                    val emeraldTone = if (activePreset.isDark) Color(0xFF34D399) else Color(0xFF047857)
                    val skyTone = if (activePreset.isDark) Color(0xFF38BDF8) else Color(0xFF0369A1)
                    val amberTone = if (activePreset.isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
                    val isOfflineOrUnsynced = !isOnline ||
                        syncState == SyncState.NO_SYNC_OFFLINE ||
                        syncState == SyncState.ERROR
                    val cloudPillColor = when {
                        isSyncing -> skyTone
                        isOfflineOrUnsynced -> amberTone
                        isCloudSignedIn -> emeraldTone
                        else -> skyTone
                    }
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("topbar_cloud_auth_button")
                            .clip(RoundedCornerShape(16.dp))
                            .background(cloudPillColor.copy(alpha = if (isCloudSignedIn || isOfflineOrUnsynced) 0.16f else 0.14f))
                            .clickable(onClick = onOpenCloudAuth)
                            .padding(horizontal = if (!isCloudSignedIn && isGuestMode) 10.dp else 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isSyncing -> Icons.Default.Sync
                                isOfflineOrUnsynced -> Icons.Default.CloudOff
                                isCloudSignedIn -> Icons.Default.CloudDone
                                isGuestMode -> Icons.Default.PersonOutline
                                else -> Icons.Default.CloudQueue
                            },
                            contentDescription = if (isArabic) "الحساب السحابي أو وضع الضيف" else "Cloud Account or Guest Mode",
                            tint = cloudPillColor,
                            modifier = Modifier.size(16.dp)
                        )
                        if (!isCloudSignedIn && isGuestMode) {
                            Text(
                                text = tr("ضيف", "Invité", "Guest", "Inebgi"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = cloudPillColor
                            )
                        }
                    }
                } else {
                    AnimatedVisibility(
                        visible = searchQuery.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .adaptiveGlassButtonSurface(
                                    shape = CircleShape,
                                    isDark = isDark,
                                    fallbackBackground = if (isDark) Color(0x33FFFFFF) else Color(0x22000000),
                                    isOutlined = true
                                )
                                .clickable { onSearchChange("") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear",
                                tint = textColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Compact Offline / Unsynced Status Badge + Clean Retry Action near Sync Control
        SyncStatusActionStrip(
            isDark = isDark,
            isOnline = isOnline,
            isSynced = isSynced,
            isSyncing = isSyncing,
            syncState = syncState,
            onRetrySync = onRetrySync,
            isCloudSignedIn = isCloudSignedIn,
            modifier = Modifier.padding(top = 8.dp)
        )

        // Active Filter / Folder / Sort Quick-Dismiss Pills Strip
        val hasCategoryFilter = !selectedCategory.equals("ALL", ignoreCase = true)
        val hasFolderFilter = selectedFolderId != null
        val hasSortFilter = sortOrder != NotesSortOrder.CUSTOM
        val activeFilterCount = (if (hasCategoryFilter) 1 else 0) +
            (if (hasFolderFilter) 1 else 0) +
            (if (hasSortFilter) 1 else 0)

        AnimatedVisibility(
            visible = activeFilterCount > 0,
            enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { -it / 4 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 4 }
        ) {
            val lang = LocalAppLanguage.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .horizontalScroll(rememberScrollState())
                    .testTag("active_filter_chips_bar"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasCategoryFilter) {
                    val catOption = defaultCategories.firstOrNull {
                        it.id.equals(selectedCategory, ignoreCase = true)
                    }
                    val catLabel = when {
                        catOption != null -> translateText(
                            lang,
                            ar = catOption.labelAr,
                            fr = catOption.labelFr,
                            en = catOption.labelEn,
                            tzm = catOption.labelTzm
                        )
                        selectedCategory.startsWith("TAG:", ignoreCase = true) ->
                            "#${selectedCategory.substringAfter(':')}"
                        else -> selectedCategory
                    }
                    ActiveFilterDismissChip(
                        icon = catOption?.icon ?: Icons.Default.Tag,
                        label = catLabel,
                        accentColor = catOption?.tint?.accentColor ?: activePreset.primary,
                        isDark = isDark,
                        textColor = textColor,
                        testTag = "active_filter_category_pill",
                        onClear = { onSelectCategory("ALL") }
                    )
                }

                if (hasFolderFilter && onSelectFolder != null) {
                    val folderLabel = if (selectedFolderId == -1L) {
                        tr("بدون مجلد", "Sans dossier", "Unfiled", "War akaram")
                    } else {
                        folders.firstOrNull { it.id == selectedFolderId }?.name
                            ?: tr("مجلد", "Dossier", "Folder", "Akaram")
                    }
                    ActiveFilterDismissChip(
                        icon = Icons.Default.FolderOpen,
                        label = folderLabel,
                        accentColor = GlassTint.CYAN.accentColor,
                        isDark = isDark,
                        textColor = textColor,
                        testTag = "active_filter_folder_pill",
                        onClear = { onSelectFolder(null) }
                    )
                }

                if (hasSortFilter) {
                    val sortLabel = when (sortOrder) {
                        NotesSortOrder.CUSTOM -> ""
                        NotesSortOrder.UPDATED_DESC -> tr("آخر تعديل", "Modifié récemment", "Recently Updated", "Tira tiniggura")
                        NotesSortOrder.CREATED_DESC -> tr("الأحدث", "Plus récentes", "Newest", "Amaynut")
                        NotesSortOrder.OLDEST_FIRST -> tr("الأقدم", "Plus anciennes", "Oldest", "Aqbur")
                        NotesSortOrder.TITLE_ASC -> tr("أ - ي", "A–Z", "A–Z", "A–Z")
                        NotesSortOrder.MOST_CHECKLISTS -> tr("الأكثر مهام", "Plus de tâches", "Most Tasks", "Timahalin")
                        NotesSortOrder.LARGEST_SIZE -> tr("الأكبر", "Plus grandes", "Largest", "Meqqren")
                    }
                    ActiveFilterDismissChip(
                        icon = Icons.Default.SwapVert,
                        label = sortLabel,
                        accentColor = activePreset.secondary,
                        isDark = isDark,
                        textColor = textColor,
                        testTag = "active_filter_sort_pill",
                        onClear = { onSelectSortOrder(NotesSortOrder.CUSTOM) }
                    )
                }

                if (activeFilterCount >= 2) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(activePreset.primary.copy(alpha = if (isDark) 0.18f else 0.12f))
                            .border(1.dp, activePreset.primary.copy(alpha = 0.35f), CircleShape)
                            .clickable {
                                onSelectCategory("ALL")
                                onSelectFolder?.invoke(null)
                                onSelectSortOrder(NotesSortOrder.CUSTOM)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("active_filter_reset_all_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = tr("مسح الكل", "Tout effacer", "Clear all", "Sfeḍ akk"),
                            tint = activePreset.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = tr("مسح الكل", "Tout effacer", "Clear all", "Sfeḍ akk"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = activePreset.primary
                        )
                    }
                }
            }
        }
            }
        }
    }

    if (showViewModeMenu) {
        CategorizedViewModeSheet(
            currentViewMode = viewMode,
            isDark = isDark,
            textColor = textColor,
            hintColor = hintColor,
            accentColor = activePreset.primary,
            surfaceColor = activePreset.surface,
            onSelectMode = { mode ->
                showViewModeMenu = false
                onSelectViewMode(mode)
            },
            onDismiss = { showViewModeMenu = false }
        )
    }
}

@Composable
private fun ActiveFilterDismissChip(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    isDark: Boolean,
    textColor: Color,
    testTag: String,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(accentColor.copy(alpha = if (isDark) 0.18f else 0.12f))
            .border(1.dp, accentColor.copy(alpha = 0.42f), CircleShape)
            .clickable(onClick = onClear)
            .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = tr("إزالة الفلتر", "Supprimer filtre", "Clear filter", "Kkes amzizdeg"),
            tint = accentColor,
            modifier = Modifier.size(13.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategorizedViewModeSheet(
    currentViewMode: NotesViewMode,
    isDark: Boolean,
    textColor: Color,
    hintColor: Color,
    accentColor: Color,
    surfaceColor: Color,
    onSelectMode: (NotesViewMode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val categories = remember {
        listOf(
            Triple(
                "essential",
                listOf(NotesViewMode.GRID, NotesViewMode.LIST, NotesViewMode.COMPACT),
                Triple("أساسي", "Essentiel", "Essential")
            ),
            Triple(
                "productivity",
                listOf(NotesViewMode.KANBAN, NotesViewMode.CALENDAR, NotesViewMode.TIMELINE, NotesViewMode.STACKS),
                Triple("إنتاجي وتنظيمي", "Productivité", "Productivity")
            ),
            Triple(
                "creative",
                listOf(NotesViewMode.GALLERY, NotesViewMode.MAGAZINE, NotesViewMode.FOCUS_DECK),
                Triple("إبداعي وتركيز", "Créatif & Focus", "Creative & Focus")
            )
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = liquidGlassOverlayContainerColor(surfaceColor, fallbackAlpha = 1f),
        contentColor = textColor,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("view_mode_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("طريقة عرض الملاحظات", "Mode d'affichage", "Choose View Mode", "Fren timeẓri"),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(textColor.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = tr("إغلاق", "Fermer", "Close", "Mdel"),
                        tint = hintColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            categories.forEach { (_, modes, titles) ->
                Text(
                    text = tr(titles.first, titles.second, titles.third, titles.third),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = hintColor
                )

                val colsPerRow = if (modes.size == 3) 3 else 2
                val rows = remember(modes, colsPerRow) { modes.chunked(colsPerRow) }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { mode ->
                                val selected = mode == currentViewMode
                                val optionIcon = when (mode) {
                                    NotesViewMode.GRID -> Icons.Default.GridView
                                    NotesViewMode.LIST -> Icons.Default.ViewAgenda
                                    NotesViewMode.GALLERY -> Icons.Default.AutoAwesomeMosaic
                                    NotesViewMode.MAGAZINE -> Icons.Default.MenuBook
                                    NotesViewMode.COMPACT -> Icons.Default.ViewHeadline
                                    NotesViewMode.TIMELINE -> Icons.Default.Timeline
                                    NotesViewMode.KANBAN -> Icons.Default.ViewKanban
                                    NotesViewMode.CALENDAR -> Icons.Default.CalendarMonth
                                    NotesViewMode.FOCUS_DECK -> Icons.Default.ViewCarousel
                                    NotesViewMode.STACKS -> Icons.Default.Layers
                                }
                                val optionLabel = when (mode) {
                                    NotesViewMode.GRID -> tr("شبكة", "Vue grille", "Grid View", "Tiferkit")
                                    NotesViewMode.LIST -> tr("قائمة", "Vue liste", "List View", "Tabdart")
                                    NotesViewMode.GALLERY -> tr("معرض", "Galerie", "Gallery View", "Gallery View")
                                    NotesViewMode.MAGAZINE -> tr("مجلة", "Magazine", "Magazine View", "Magazine View")
                                    NotesViewMode.COMPACT -> tr("مضغوط", "Compact", "Compact View", "Compact View")
                                    NotesViewMode.TIMELINE -> tr("خط زمني", "Chronologie", "Timeline View", "Timeline View")
                                    NotesViewMode.KANBAN -> tr("كانبان", "Kanban", "Kanban Board", "Kanban Board")
                                    NotesViewMode.CALENDAR -> tr("التقويم", "Calendrier", "Calendar & Agenda", "Awitay")
                                    NotesViewMode.FOCUS_DECK -> tr("تركيز", "Focus", "Focus Deck", "Focus Deck")
                                    NotesViewMode.STACKS -> tr("مجموعات", "Piles", "Smart Stacks", "Smart Stacks")
                                }
                                val tileBg = if (selected) {
                                    accentColor.copy(alpha = if (isDark) 0.22f else 0.14f)
                                } else {
                                    textColor.copy(alpha = if (isDark) 0.06f else 0.04f)
                                }
                                val tileBorder = if (selected) {
                                    accentColor.copy(alpha = 0.65f)
                                } else {
                                    textColor.copy(alpha = if (isDark) 0.10f else 0.08f)
                                }

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(tileBg)
                                        .border(1.dp, tileBorder, RoundedCornerShape(13.dp))
                                        .clickable { onSelectMode(mode) }
                                        .padding(horizontal = if (colsPerRow == 3) 7.dp else 10.dp, vertical = 7.dp)
                                        .testTag("view_mode_option_${mode.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(if (colsPerRow == 3) 5.dp else 8.dp)
                                ) {
                                    Icon(
                                        imageVector = optionIcon,
                                        contentDescription = null,
                                        tint = if (selected) accentColor else hintColor,
                                        modifier = Modifier.size(if (colsPerRow == 3) 16.dp else 18.dp)
                                    )
                                    Text(
                                        text = optionLabel,
                                        color = if (selected) accentColor else textColor,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = if (colsPerRow == 3) 11.sp else 12.sp,
                                        lineHeight = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected && colsPerRow == 2) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextualTopActionBar(
    note: NoteEntity,
    isDark: Boolean,
    textColor: Color,
    hintColor: Color,
    accentColor: Color,
    totalNotesCount: Int = 0,
    onSelectAll: () -> Unit = {},
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onReminder: () -> Unit,
    onMoveToFolder: (() -> Unit)? = null,
    onToggleLock: (() -> Unit)? = null,
    onMoveToVault: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val displayTitle = remember(note.id, note.title, note.content, note.pagesJson, note.isLocked) {
        if (note.isLocked) {
            note.title
        } else {
            note.title.ifBlank {
                NotePagesCodec.plainTextSnippet(note).lineSequence().firstOrNull().orEmpty()
            }
        }
    }.ifBlank {
        if (note.isLocked) tr("ملاحظة مقفلة 🔒", "Note verrouillée 🔒", "Locked Note 🔒", "Tazmilt tettwaqfel 🔒")
        else tr("مسودة بدون عنوان", "Note sans titre", "Untitled Draft", "Tira war azwel")
    }
    val effectiveDark = LocalAppThemePreset.current.isDark
    val pinAmber = if (effectiveDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val remindAmber = if (effectiveDark) Color(0xFFF59E0B) else Color(0xFFD97706)
    val vaultViolet = if (effectiveDark) Color(0xFFC084FC) else Color(0xFF7E22CE)
    val deleteRed = if (effectiveDark) Color(0xFFF87171) else Color(0xFFDC2626)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("contextual_top_app_bar")
    ) {
        // Top Header Row: exact same height (~46.dp) and spacing as default Fluffy header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 46.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("note_contextual_close")
                        .liquidGlass(
                            isDark = effectiveDark,
                            tint = GlassTint.FROST,
                            shape = RoundedCornerShape(13.dp),
                            borderWidth = 1.2.dp
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true),
                            onClick = onDismiss
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = tr("إلغاء التحديد", "Annuler", "Cancel selection", "Sefsex"),
                        tint = textColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = textColor
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tr(
                            "تم تحديد المسودة • ${note.category}",
                            "Sélectionné • ${note.category}",
                            "1 selected • ${note.category}",
                            "1 yettwafren • ${note.category}"
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (totalNotesCount > 1) {
                    Box(
                        modifier = Modifier
                            .adaptiveGlassButtonSurface(
                                shape = CircleShape,
                                isDark = effectiveDark,
                                accentTint = accentColor,
                                fallbackBackground = accentColor.copy(alpha = if (effectiveDark) 0.22f else 0.14f),
                                fallbackBorderColor = accentColor.copy(alpha = 0.45f)
                            )
                            .clickable(onClick = onSelectAll)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("note_popup_select_all")
                    ) {
                        Text(
                            text = tr("الكل", "Tout", "All", "Akk"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
                if (note.isPinned) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(pinAmber.copy(alpha = if (effectiveDark) 0.22f else 0.14f))
                            .border(1.dp, pinAmber.copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = tr("مثبّت", "Épinglé", "Pinned", "Yenteḍ"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = pinAmber
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Floating Carbon Blur Glass Contextual Action Strip (horizontal scroll ensures zero crowding on any screen width)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .liquidGlass(
                    isDark = effectiveDark,
                    tint = GlassTint.FROST,
                    shape = RoundedCornerShape(24.dp),
                    borderWidth = 1.2.dp,
                    isOverlaySurface = true
                )
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ContextualTopActionPill(
                icon = Icons.Default.PushPin,
                label = if (note.isPinned) {
                    tr("إلغاء", "Retirer", "Unpin", "Kkes")
                } else {
                    tr("تثبيت", "Épingler", "Pin", "Senteḍ")
                },
                contentDescription = if (note.isPinned) "Unpin from top" else "Pin to top",
                tint = pinAmber,
                labelColor = textColor,
                fillColor = Color.Transparent,
                testTag = "note_popup_pin",
                onClick = onTogglePin,
                modifier = Modifier.defaultMinSize(minWidth = 64.dp)
            )

            ContextualTopActionPill(
                icon = Icons.Default.NotificationsActive,
                label = tr("تذكير", "Rappel", "Remind", "Asmekti"),
                contentDescription = tr("ضبط تذكير", "Définir un rappel", "Set Reminder", "Sers asmekti"),
                tint = remindAmber,
                labelColor = textColor,
                fillColor = if (note.reminderAt > 0L) remindAmber.copy(alpha = if (effectiveDark) 0.18f else 0.12f) else Color.Transparent,
                testTag = "note_popup_reminder",
                onClick = onReminder,
                modifier = Modifier.defaultMinSize(minWidth = 68.dp)
            )

            if (onMoveToFolder != null) {
                ContextualTopActionPill(
                    icon = Icons.Default.DriveFileMove,
                    label = tr("مجلد", "Dossier", "Folder", "Akaram"),
                    contentDescription = "Move to Folder",
                    tint = Color(0xFF818CF8),
                    labelColor = textColor,
                    fillColor = Color.Transparent,
                    testTag = "note_popup_folder",
                    onClick = onMoveToFolder,
                    modifier = Modifier.defaultMinSize(minWidth = 64.dp)
                )
            }

            if (onToggleLock != null) {
                ContextualTopActionPill(
                    icon = if (note.isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                    label = if (note.isLocked) tr("فك القفل", "Déverr.", "Unlock", "Ldi") else tr("قفل", "Verrou", "Lock", "Qfel"),
                    contentDescription = if (note.isLocked) "Unlock Note" else "Lock Note",
                    tint = if (note.isLocked) Color(0xFF10B981) else vaultViolet,
                    labelColor = textColor,
                    fillColor = Color.Transparent,
                    testTag = "note_popup_lock",
                    onClick = onToggleLock,
                    modifier = Modifier.defaultMinSize(minWidth = 60.dp)
                )
            }

            ContextualTopActionPill(
                icon = Icons.Default.Shield,
                label = tr("الخزنة", "Coffre", "Vault", "Vault"),
                contentDescription = "Move Draft to Vault",
                tint = vaultViolet,
                labelColor = textColor,
                fillColor = Color.Transparent,
                testTag = "note_popup_vault",
                onClick = onMoveToVault,
                modifier = Modifier.defaultMinSize(minWidth = 64.dp)
            )

            ContextualTopActionPill(
                icon = if (note.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                label = if (note.isArchived) {
                    tr("استعادة", "Restaurer", "Restore", "Rred")
                } else {
                    tr("أرشفة", "Archiver", "Archive", "Aɣbar")
                },
                contentDescription = if (note.isArchived) "Unarchive" else "Archive",
                tint = accentColor,
                labelColor = textColor,
                fillColor = Color.Transparent,
                testTag = "note_popup_archive",
                onClick = onArchive,
                modifier = Modifier.defaultMinSize(minWidth = 68.dp)
            )

            ContextualTopActionPill(
                icon = Icons.Default.DeleteOutline,
                label = tr("حذف", "Suppr.", "Delete", "Kkes"),
                contentDescription = "Delete",
                tint = deleteRed,
                labelColor = deleteRed,
                fillColor = deleteRed.copy(alpha = if (effectiveDark) 0.18f else 0.11f),
                testTag = "note_popup_delete",
                onClick = onDelete,
                modifier = Modifier.defaultMinSize(minWidth = 64.dp)
            )
        }
    }
}

@Composable
private fun ContextualTopActionPill(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    tint: Color,
    labelColor: Color,
    fillColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .adaptiveGlassButtonSurface(
                shape = RoundedCornerShape(18.dp),
                isDark = LocalAppThemePreset.current.isDark,
                accentTint = if (fillColor != Color.Transparent) tint else null,
                fallbackBackground = fillColor,
                isOutlined = fillColor == Color.Transparent
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = tint),
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .padding(horizontal = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GlassIconAction(
    icon: ImageVector,
    contentDescription: String,
    isDark: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val iconColor = LocalAppThemePreset.current.onBackground
    val interaction = remember { MutableInteractionSource() }
    val actionShape = CircleShape
    Box(
        modifier = Modifier
            .size(38.dp)
            .testTag(testTag)
            .liquidGlass(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = actionShape,
                borderWidth = 1.2.dp
            )
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconColor,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun LuxuryUpdateArrowAction(
    updateState: UpdateUiState,
    isDark: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val primary = activePreset.primary
    val secondary = activePreset.secondary
    val tertiary = activePreset.tertiary
    val isDownloading = updateState is UpdateUiState.Downloading
    val downloadProgress = (updateState as? UpdateUiState.Downloading)?.progress ?: 0f

    val reduceMotion = LocalAppearanceConfig.current.reduceMotionEnabled
    val arrowFloat: Float
    val shimmerAngle: Float
    val haloPulse: Float
    if (reduceMotion) {
        arrowFloat = 0f
        shimmerAngle = 45f
        haloPulse = 0.65f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "luxury_update_arrow")
        arrowFloat = infiniteTransition.animateFloat(
            initialValue = -2.2f,
            targetValue = 2.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(if (isDownloading) 550 else 1150, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "arrow_float"
        ).value
        shimmerAngle = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "border_shimmer"
        ).value
        haloPulse = infiniteTransition.animateFloat(
            initialValue = 0.38f,
            targetValue = 0.88f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "halo_pulse"
        ).value
    }

    val pillShape = RoundedCornerShape(19.dp)
    val statusLabel = when (updateState) {
        is UpdateUiState.Downloading -> "${(downloadProgress * 100).toInt().coerceIn(0, 100)}%"
        is UpdateUiState.ReadyToInstall,
        is UpdateUiState.NeedsInstallPermission -> tr("تثبيت", "Installer", "Install", "Sebded")
        else -> tr("تحديث", "MàJ", "Update", "Aleqqem")
    }
    val contentDesc = if (isArabic) "تحديث جديد متاح" else "New update available"

    val bgBrush = remember(primary, secondary, tertiary, effectiveDark) {
        Brush.linearGradient(
            colors = listOf(
                primary.copy(alpha = if (effectiveDark) 0.28f else 0.20f),
                secondary.copy(alpha = if (effectiveDark) 0.24f else 0.16f),
                tertiary.copy(alpha = if (effectiveDark) 0.20f else 0.14f)
            )
        )
    }
    val trayBrush = remember(primary, secondary, tertiary) {
        Brush.horizontalGradient(listOf(primary, secondary, tertiary))
    }
    val sweepBrush = remember(primary, secondary, tertiary) {
        Brush.sweepGradient(listOf(primary, secondary, tertiary, primary))
    }
    val borderSweepBrush = remember(primary, secondary, tertiary) {
        Brush.sweepGradient(
            listOf(
                primary.copy(alpha = 0.92f),
                Color.White.copy(alpha = 0.82f),
                secondary.copy(alpha = 0.92f),
                tertiary.copy(alpha = 0.85f),
                primary.copy(alpha = 0.92f)
            )
        )
    }
    val haloBrush = remember(primary, secondary) {
        Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.36f),
                secondary.copy(alpha = 0.18f),
                Color.Transparent
            )
        )
    }
    val trackColor = activePreset.onBackground.copy(alpha = 0.18f)
    val trayPath = remember { Path() }
    val headPath = remember { Path() }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("topbar_update_button")
            .clip(pillShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = primary),
                onClickLabel = contentDesc,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .shadow(
                    elevation = 10.dp,
                    shape = pillShape,
                    ambientColor = primary.copy(alpha = 0.45f),
                    spotColor = secondary.copy(alpha = 0.45f)
                )
                .height(38.dp)
                .clip(pillShape)
                .background(brush = bgBrush)
                .drawBehind {
                    val strokePx = 1.4.dp.toPx()
                    val radiusPx = 19.dp.toPx()
                    rotate(degrees = shimmerAngle, pivot = center) {
                        drawRoundRect(
                            brush = borderSweepBrush,
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            alpha = 0.65f + haloPulse * 0.35f,
                            style = Stroke(width = strokePx)
                        )
                    }
                }
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier.size(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = size.minDimension / 2f

                        // Soft radial jewel halo
                        drawCircle(
                            brush = haloBrush,
                            radius = r,
                            center = Offset(cx, cy),
                            alpha = haloPulse
                        )

                        if (isDownloading) {
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                                size = Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()),
                                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = sweepBrush,
                                startAngle = -90f,
                                sweepAngle = 360f * downloadProgress.coerceIn(0.05f, 1f),
                                useCenter = false,
                                topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                                size = Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        } else {
                            trayPath.reset()
                            trayPath.moveTo(cx - r * 0.54f, cy + r * 0.38f)
                            trayPath.quadraticTo(cx, cy + r * 0.72f, cx + r * 0.54f, cy + r * 0.38f)
                            drawPath(
                                path = trayPath,
                                brush = trayBrush,
                                style = Stroke(
                                    width = 1.9.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        // Floating luxury downward arrow
                        val yOff = arrowFloat.dp.toPx() * 0.68f
                        val shaftTop = cy - r * 0.52f + yOff
                        val tipY = cy + r * 0.24f + yOff
                        val wingDx = r * 0.36f
                        val wingY = tipY - r * 0.34f

                        val arrowGradient = Brush.verticalGradient(
                            colors = listOf(Color.White, primary, secondary),
                            startY = shaftTop,
                            endY = tipY
                        )

                        drawLine(
                            brush = arrowGradient,
                            start = Offset(cx, shaftTop),
                            end = Offset(cx, tipY),
                            strokeWidth = 2.1.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        headPath.reset()
                        headPath.moveTo(cx - wingDx, wingY)
                        headPath.lineTo(cx, tipY)
                        headPath.lineTo(cx + wingDx, wingY)
                        drawPath(
                            path = headPath,
                            brush = arrowGradient,
                            style = Stroke(
                                width = 2.1.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // Tiny glowing top-end beacon dot
                        drawCircle(
                            color = tertiary.copy(alpha = haloPulse),
                            radius = 2.1.dp.toPx(),
                            center = Offset(size.width - 2.6.dp.toPx(), 2.6.dp.toPx())
                        )
                    }
                }

                Text(
                    text = statusLabel,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = activePreset.onBackground,
                    maxLines = 1
                )
            }
        }
    }
}
