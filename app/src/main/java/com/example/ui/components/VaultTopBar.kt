package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NotesSortOrder
import com.example.data.model.NotesViewMode
import com.example.data.model.VaultItemEntity
import com.example.data.storage.AudioCloudPolicy
import com.example.ui.glass.LocalLiquidGlassButtonsEnabled
import com.example.ui.glass.LocalSecondLiquidGlassEnabled
import com.example.ui.glass.SecondLiquidGlassPillShape
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.glass.liquidGlass
import com.example.ui.glass.liquidGlassButtonSurface
import com.example.ui.glass.liquidGlassOverlayContainerColor
import com.example.ui.glass.secondLiquidGlass
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr

@Composable
fun VaultTopBar(
    itemCount: Int,
    isDark: Boolean,
    isArabic: Boolean,
    viewMode: NotesViewMode,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSelectViewMode: (NotesViewMode) -> Unit,
    onOpenStats: () -> Unit,
    onBack: () -> Unit,
    selectedItem: VaultItemEntity? = null,
    selectedItemMeta: NoteEntity? = null,
    selectedItemEditable: Boolean = false,
    selectedCount: Int = if (selectedItem != null) 1 else 0,
    totalItemsCount: Int = itemCount,
    sortOrder: NotesSortOrder = NotesSortOrder.CUSTOM,
    onSelectSortOrder: (NotesSortOrder) -> Unit = {},
    onOpenSpotlight: (() -> Unit)? = null,
    onClearSelection: () -> Unit = {},
    onSelectAll: () -> Unit = {},
    onToggleSelectedPin: (VaultItemEntity) -> Unit = {},
    onToggleSelectedFavorite: (VaultItemEntity) -> Unit = {},
    onReminderSelected: (VaultItemEntity) -> Unit = {},
    onMoveSelectedToNotes: (VaultItemEntity) -> Unit = {},
    onEditSelected: (VaultItemEntity) -> Unit = {},
    onExportSelected: (VaultItemEntity) -> Unit = {},
    onDeleteSelected: (VaultItemEntity) -> Unit = {},
    onBatchPin: (() -> Unit)? = null,
    onBatchFavorite: (() -> Unit)? = null,
    onBatchCategory: ((String) -> Unit)? = null,
    onBatchMoveToNotes: (() -> Unit)? = null,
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
        selectedItem != null -> 1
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
        label = "vault_topbar_mode_swap"
    ) { modeKey ->
        if (modeKey == 2) {
            BatchSelectionTopBar(
                selectedCount = selectedCount,
                totalCount = totalItemsCount,
                isDark = isDark,
                isArabic = isArabic,
                onClearSelection = onClearSelection,
                onSelectAll = onSelectAll,
                onPinSelected = onBatchPin,
                onFavoriteSelected = onBatchFavorite,
                onMoveCategorySelected = onBatchCategory,
                onMoveVaultSelected = onBatchMoveToNotes,
                moveVaultLabel = tr("للمسودات", "Notes", "To Notes", "Ɣer tazmilt"),
                moveVaultToNotes = true,
                onDeleteSelected = onBatchDelete,
                accentColor = Color(0xFFC084FC)
            )
        } else if (modeKey == 1 && selectedItem != null) {
            val activeSelected = selectedItem
            VaultContextualTopActionBar(
                item = activeSelected,
                metaNote = selectedItemMeta,
                isArabic = isArabic,
                isEditable = selectedItemEditable,
                isDark = isDark,
                textColor = textColor,
                totalItemsCount = totalItemsCount,
                onSelectAll = onSelectAll,
                onDismiss = onClearSelection,
                onTogglePin = {
                    onClearSelection()
                    onToggleSelectedPin(activeSelected)
                },
                onToggleFavorite = {
                    onClearSelection()
                    onToggleSelectedFavorite(activeSelected)
                },
                onReminder = {
                    onClearSelection()
                    onReminderSelected(activeSelected)
                },
                onMoveToNotes = {
                    onClearSelection()
                    onMoveSelectedToNotes(activeSelected)
                },
                onEdit = {
                    onClearSelection()
                    onEditSelected(activeSelected)
                },
                onExport = {
                    onClearSelection()
                    onExportSelected(activeSelected)
                },
                onDelete = {
                    onClearSelection()
                    onDeleteSelected(activeSelected)
                }
            )
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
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
                        val backInteraction = remember { MutableInteractionSource() }
                        val backPressed by backInteraction.collectIsPressedAsState()
                        val liquidGlassBtns = LocalLiquidGlassButtonsEnabled.current || LocalAppearanceConfig.current.liquidGlassLab.enabled
                        val secondGlass = LocalSecondLiquidGlassEnabled.current
                        val backScale by animateFloatAsState(
                            targetValue = if ((liquidGlassBtns || secondGlass) && backPressed) 0.92f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f),
                            label = "vault_back_btn_scale"
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("vault_back_button")
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = backInteraction,
                                    indication = ripple(bounded = true),
                                    onClick = onBack
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .graphicsLayer {
                                        scaleX = backScale
                                        scaleY = backScale
                                    }
                                    .then(
                                        when {
                                            secondGlass -> Modifier.secondLiquidGlass(
                                                shape = CircleShape,
                                                isSelected = backPressed
                                            )
                                            liquidGlassBtns -> Modifier.liquidGlassButtonSurface(
                                                shape = RoundedCornerShape(13.dp),
                                                isDark = isDark,
                                                isPressed = backPressed,
                                                elevation = 10.dp
                                            )
                                            else -> Modifier.liquidGlass(
                                                isDark = isDark,
                                                tint = GlassTint.FROST,
                                                shape = RoundedCornerShape(13.dp),
                                                borderWidth = 1.2.dp
                                            )
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = tr("رجوع", "Retour", "Back", "Uɣal"),
                                    tint = textColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (itemCount > 0) "Vault ($itemCount)" else "Vault",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 22.sp,
                                        color = textColor
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = Color(0xFFC084FC),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = tr(
                                    "الخزنة المحمية • ${activePreset.name}",
                                    "Coffre sécurisé • ${activePreset.name}",
                                    "${activePreset.name} Vault",
                                    "Vault yettwammesten • ${activePreset.name}"
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = hintColor,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VaultGlassIconAction(
                            icon = Icons.Default.Insights,
                            contentDescription = tr("الإحصائيات", "Statistiques", "Statistics", "Tidaddanin"),
                            isDark = isDark,
                            testTag = "vault_stats_button",
                            onClick = onOpenStats
                        )

                        Box {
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
                            VaultGlassIconAction(
                                icon = activeModeIcon,
                                contentDescription = tr("تبديل طريقة العرض", "Changer l'affichage", "View Mode", "Beddel timeẓri"),
                                isDark = isDark,
                                testTag = "vault_view_mode_toggle",
                                onClick = { showViewModeMenu = true }
                            )

                            val viewLab = LocalAppearanceConfig.current.liquidGlassLab
                            DropdownMenu(
                                expanded = showViewModeMenu,
                                onDismissRequest = { showViewModeMenu = false },
                                containerColor = liquidGlassOverlayContainerColor(activePreset.surface),
                                shape = RoundedCornerShape(if (viewLab.enabled) viewLab.cornerRadiusDp.dp else 18.dp)
                            ) {
                                NotesViewMode.entries.forEach { mode ->
                                    val selected = mode == viewMode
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
                                        NotesViewMode.GRID -> tr("شبكة • Grid View", "Vue grille", "Grid View", "Timeẓri n tferkit")
                                        NotesViewMode.LIST -> tr("قائمة • List View", "Vue liste", "List View", "Timeẓri n tebdart")
                                        NotesViewMode.GALLERY -> tr("معرض • Gallery View", "Gallery View", "Gallery View", "Gallery View")
                                        NotesViewMode.MAGAZINE -> tr("مجلة • Magazine View", "Magazine View", "Magazine View", "Magazine View")
                                        NotesViewMode.COMPACT -> tr("مضغوط • Compact View", "Compact View", "Compact View", "Compact View")
                                        NotesViewMode.TIMELINE -> tr("خط زمني • Timeline View", "Timeline View", "Timeline View", "Timeline View")
                                        NotesViewMode.KANBAN -> tr("لوحة كانبان • Kanban Board", "Tableau Kanban", "Kanban Board", "Kanban Board")
                                        NotesViewMode.CALENDAR -> tr("تقويم وجدول • Calendar", "Calendrier", "Calendar & Agenda", "Awitay")
                                        NotesViewMode.FOCUS_DECK -> tr("بطاقات تركيز • Focus Deck", "Cartes Focus", "Focus Deck", "Focus Deck")
                                        NotesViewMode.STACKS -> tr("مجموعات ذكية • Smart Stacks", "Piles intelligentes", "Smart Stacks", "Smart Stacks")
                                    }
                                    DropdownMenuItem(
                                        modifier = Modifier.testTag("vault_view_mode_option_${mode.id}"),
                                        text = {
                                            Text(
                                                text = optionLabel,
                                                color = if (selected) activePreset.primary else textColor,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 14.sp
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = optionIcon,
                                                contentDescription = null,
                                                tint = if (selected) activePreset.primary else hintColor
                                            )
                                        },
                                        trailingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = activePreset.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            showViewModeMenu = false
                                            onSelectViewMode(mode)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Floating Liquid Glass Search Bar matching Home
                val secondGlassVaultSearch = LocalSecondLiquidGlassEnabled.current
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .then(
                            if (secondGlassVaultSearch) {
                                Modifier.secondLiquidGlass(shape = SecondLiquidGlassPillShape)
                            } else {
                                Modifier.liquidGlass(
                                    isDark = isDark,
                                    tint = GlassTint.FROST,
                                    shape = RoundedCornerShape(24.dp),
                                    borderWidth = 1.2.dp,
                                    isOverlaySurface = true
                                )
                            }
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
                                        "ابحث في الخزنة والمهام والأقسام...",
                                        "Rechercher dans le Vault...",
                                        "Search vault, checklists, tags...",
                                        "Nadi deg Vault..."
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
                                    .testTag("vault_search_text_field"),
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

                        Box {
                            val vaultSortActive = sortOrder != NotesSortOrder.CUSTOM
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .adaptiveGlassButtonSurface(
                                        shape = CircleShape,
                                        isDark = isDark,
                                        accentTint = if (vaultSortActive) Color(0xFFC084FC) else null,
                                        fallbackBackground = if (vaultSortActive) Color(0xFFC084FC).copy(alpha = 0.22f)
                                        else Color.Transparent,
                                        isOutlined = !vaultSortActive
                                    )
                                    .clickable { showSortMenu = true }
                                    .testTag("vault_sort_toggle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapVert,
                                    contentDescription = tr("ترتيب عناصر الخزنة", "Trier le coffre", "Sort vault items", "Smizzwer Vault"),
                                    tint = if (vaultSortActive) Color(0xFFC084FC) else hintColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            val vaultLab = LocalAppearanceConfig.current.liquidGlassLab
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = liquidGlassOverlayContainerColor(activePreset.surface),
                                shape = RoundedCornerShape(if (vaultLab.enabled) vaultLab.cornerRadiusDp.dp else 18.dp)
                            ) {
                                NotesSortOrder.entries.forEach { order ->
                                    val isSelected = order == sortOrder
                                    val label = when (order) {
                                        NotesSortOrder.CUSTOM -> tr("الترتيب اليدوي", "Personnalisé", "Custom Order", "Amizzwer udmawan")
                                        NotesSortOrder.UPDATED_DESC -> tr("آخر تعديل", "Modifié récemment", "Recently Updated", "Tira tiniggura")
                                        NotesSortOrder.CREATED_DESC -> tr("الأحدث إنشاءً", "Plus récentes", "Newest First", "Amaynut d amezwaru")
                                        NotesSortOrder.OLDEST_FIRST -> tr("الأقدم أولاً", "Plus anciennes", "Oldest First", "Aqbur d amezwaru")
                                        NotesSortOrder.TITLE_ASC -> tr("أبجدي (أ - ي)", "Titre (A-Z)", "Title (A–Z)", "Azwel (A–Z)")
                                        NotesSortOrder.MOST_CHECKLISTS -> tr("الأكثر مهام", "Plus de tâches", "Most Checklists", "Ugar n tmahalin")
                                        NotesSortOrder.LARGEST_SIZE -> tr("الأكبر حجماً", "Plus grandes", "Largest Size", "Meqqren")
                                    }
                                    DropdownMenuItem(
                                        modifier = Modifier.testTag("vault_sort_option_${order.id}"),
                                        text = {
                                            Text(
                                                text = label,
                                                color = if (isSelected) Color(0xFFC084FC) else textColor,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 13.5.sp
                                            )
                                        },
                                        trailingIcon = if (isSelected) {
                                            { Icon(Icons.Default.Check, null, tint = Color(0xFFC084FC), modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        onClick = {
                                            showSortMenu = false
                                            onSelectSortOrder(order)
                                        }
                                    )
                                }
                            }
                        }

                        if (onOpenSpotlight != null) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .adaptiveGlassButtonSurface(
                                        shape = CircleShape,
                                        isDark = isDark,
                                        accentTint = Color(0xFFC084FC),
                                        fallbackBackground = Color(0xFFC084FC).copy(alpha = 0.16f)
                                    )
                                    .clickable(onClick = onOpenSpotlight)
                                    .testTag("vault_spotlight_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = tr("بحث سريع", "Spotlight", "Spotlight", "Spotlight"),
                                    tint = Color(0xFFC084FC),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = searchQuery.isNotEmpty(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .size(24.dp)
                                    .testTag("vault_search_clear")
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
        }
    }
}

@Composable
private fun VaultContextualTopActionBar(
    item: VaultItemEntity,
    metaNote: NoteEntity?,
    isArabic: Boolean,
    isEditable: Boolean,
    isDark: Boolean,
    textColor: Color,
    totalItemsCount: Int = 0,
    onSelectAll: () -> Unit = {},
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onReminder: () -> Unit,
    onMoveToNotes: () -> Unit,
    onEdit: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val isPinned = metaNote?.isPinned == true
    val isFavorite = metaNote?.isFavorite == true
    val reminderAt = metaNote?.reminderAt ?: 0L
    val isAudio = AudioCloudPolicy.isAudioFile(item.mimeType, item.fileName) ||
        ((metaNote?.audioDurationSec ?: 0) > 0)
    val category = metaNote?.category?.takeIf { it.isNotBlank() } ?: when {
        isAudio -> if (isArabic) "تسجيل صوتي" else "Audio"
        item.fileName.isNotEmpty() -> if (isArabic) "ملف محمي" else "File"
        else -> "Vault"
    }
    val displayTitle = item.title.ifBlank {
        item.fileName.ifBlank {
            tr("مسودة بدون عنوان", "Note sans titre", "Untitled Draft", "Tira war azwel")
        }
    }
    val deleteRed = Color(0xFFEF4444)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_contextual_top_bar")
    ) {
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
                val useLiquidGlassButtons = LocalLiquidGlassButtonsEnabled.current || LocalAppearanceConfig.current.liquidGlassLab.enabled
                val useSecondGlass = LocalSecondLiquidGlassEnabled.current
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("vault_contextual_close")
                        .then(
                            when {
                                useSecondGlass -> Modifier.secondLiquidGlass(shape = CircleShape)
                                useLiquidGlassButtons -> Modifier.liquidGlassButtonSurface(
                                    shape = RoundedCornerShape(13.dp),
                                    isDark = isDark,
                                    accentTint = null,
                                    elevation = 10.dp
                                )
                                else -> Modifier.liquidGlass(
                                    isDark = isDark,
                                    tint = GlassTint.FROST,
                                    shape = RoundedCornerShape(13.dp),
                                    borderWidth = 1.2.dp
                                )
                            }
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
                            "تم تحديد العنصر • $category",
                            "Sélectionné • $category",
                            "1 selected • $category",
                            "1 yettwafren • $category"
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFFC084FC),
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
                if (totalItemsCount > 1) {
                    Box(
                        modifier = Modifier
                            .adaptiveGlassButtonSurface(
                                shape = CircleShape,
                                isDark = isDark,
                                accentTint = Color(0xFFC084FC),
                                fallbackBackground = Color(0xFFC084FC).copy(alpha = if (isDark) 0.22f else 0.14f),
                                fallbackBorderColor = Color(0xFFC084FC).copy(alpha = 0.45f)
                            )
                            .clickable(onClick = onSelectAll)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("vault_popup_select_all")
                    ) {
                        Text(
                            text = tr("الكل", "Tout", "All", "Akk"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC084FC)
                        )
                    }
                }
                if (isPinned) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFFBBF24).copy(alpha = if (isDark) 0.22f else 0.14f))
                            .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = tr("مثبّت", "Épinglé", "Pinned", "Yenteḍ"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFBBF24)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val useSecondGlassVaultStrip = LocalSecondLiquidGlassEnabled.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .then(
                    if (useSecondGlassVaultStrip) {
                        Modifier.secondLiquidGlass(shape = SecondLiquidGlassPillShape)
                    } else {
                        Modifier.liquidGlass(
                            isDark = isDark,
                            tint = GlassTint.FROST,
                            shape = RoundedCornerShape(24.dp),
                            borderWidth = 1.2.dp,
                            isOverlaySurface = true
                        )
                    }
                )
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            VaultContextualActionPill(
                icon = Icons.Default.PushPin,
                label = if (isPinned) {
                    tr("إلغاء", "Retirer", "Unpin", "Kkes")
                } else {
                    tr("تثبيت", "Épingler", "Pin", "Senteḍ")
                },
                contentDescription = if (isPinned) "Unpin from top" else "Pin to top",
                tint = Color(0xFFFBBF24),
                labelColor = textColor,
                fillColor = Color.Transparent,
                testTag = "vault_popup_pin",
                onClick = onTogglePin,
                modifier = Modifier.defaultMinSize(minWidth = 64.dp)
            )

            VaultContextualActionPill(
                icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                label = tr("مفضلة", "Favori", "Favorite", "Anurif"),
                contentDescription = "Toggle Favorite",
                tint = Color(0xFFF43F5E),
                labelColor = textColor,
                fillColor = if (isFavorite) Color(0xFFF43F5E).copy(alpha = if (isDark) 0.18f else 0.12f) else Color.Transparent,
                testTag = "vault_popup_favorite",
                onClick = onToggleFavorite,
                modifier = Modifier.defaultMinSize(minWidth = 68.dp)
            )

            VaultContextualActionPill(
                icon = Icons.Default.NotificationsActive,
                label = tr("تذكير", "Rappel", "Remind", "Asmekti"),
                contentDescription = tr("ضبط تذكير", "Définir un rappel", "Set Reminder", "Sers asmekti"),
                tint = Color(0xFFF59E0B),
                labelColor = textColor,
                fillColor = if (reminderAt > 0L) Color(0xFFF59E0B).copy(alpha = if (isDark) 0.18f else 0.12f) else Color.Transparent,
                testTag = "vault_popup_reminder",
                onClick = onReminder,
                modifier = Modifier.defaultMinSize(minWidth = 68.dp)
            )

            VaultContextualActionPill(
                icon = Icons.Default.LockOpen,
                label = tr("للمسودات", "Notes", "To Notes", "Ɣer tazmilt"),
                contentDescription = "Move to Notes",
                tint = Color(0xFF10B981),
                labelColor = textColor,
                fillColor = Color.Transparent,
                testTag = "vault_popup_move_to_notes",
                onClick = onMoveToNotes,
                modifier = Modifier.defaultMinSize(minWidth = 72.dp)
            )

            if (isEditable) {
                VaultContextualActionPill(
                    icon = Icons.Default.Edit,
                    label = tr("تعديل", "Modifier", "Edit", "Ẓreg"),
                    contentDescription = "Edit in Vault",
                    tint = Color(0xFFC084FC),
                    labelColor = textColor,
                    fillColor = Color.Transparent,
                    testTag = "vault_popup_edit",
                    onClick = onEdit,
                    modifier = Modifier.defaultMinSize(minWidth = 64.dp)
                )
            }

            VaultContextualActionPill(
                icon = Icons.Default.Download,
                label = tr("تصدير", "Exporter", "Export", "Sifeḍ"),
                contentDescription = "Export",
                tint = Color(0xFF38BDF8),
                labelColor = textColor,
                fillColor = Color.Transparent,
                testTag = "vault_popup_export",
                onClick = onExport,
                modifier = Modifier.defaultMinSize(minWidth = 64.dp)
            )

            VaultContextualActionPill(
                icon = Icons.Default.DeleteOutline,
                label = tr("حذف", "Suppr.", "Delete", "Kkes"),
                contentDescription = "Delete",
                tint = deleteRed,
                labelColor = deleteRed,
                fillColor = deleteRed.copy(alpha = if (isDark) 0.18f else 0.11f),
                testTag = "vault_popup_delete",
                onClick = onDelete,
                modifier = Modifier.defaultMinSize(minWidth = 64.dp)
            )
        }
    }
}

@Composable
private fun VaultContextualActionPill(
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
private fun VaultGlassIconAction(
    icon: ImageVector,
    contentDescription: String,
    isDark: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val iconColor = LocalAppThemePreset.current.onBackground
    val labEnabled = LocalAppearanceConfig.current.liquidGlassLab.enabled
    val liquidGlassBtns = LocalLiquidGlassButtonsEnabled.current || labEnabled
    val secondGlass = LocalSecondLiquidGlassEnabled.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if ((liquidGlassBtns || secondGlass) && pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f),
        label = "vault_topbar_icon_scale"
    )
    val actionShape = if (labEnabled) {
        RoundedCornerShape((LocalAppearanceConfig.current.liquidGlassLab.cornerRadiusDp * 0.72f).coerceIn(8f, 20f).dp)
    } else {
        CircleShape
    }
    Box(
        modifier = Modifier
            .size(38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag(testTag)
            .then(
                when {
                    secondGlass -> Modifier.secondLiquidGlass(
                        shape = CircleShape,
                        isSelected = pressed
                    )
                    liquidGlassBtns -> Modifier.liquidGlassButtonSurface(
                        shape = actionShape,
                        isDark = isDark,
                        isPressed = pressed,
                        elevation = 10.dp
                    )
                    else -> Modifier.liquidGlass(
                        isDark = isDark,
                        tint = GlassTint.FROST,
                        shape = actionShape,
                        borderWidth = 1.2.dp
                    )
                }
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
