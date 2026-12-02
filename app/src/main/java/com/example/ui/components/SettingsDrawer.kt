package com.example.ui.components

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.data.model.FabMenuStyle
import com.example.data.model.GlassTint
import com.example.data.model.NotesViewMode
import com.example.data.repository.CloudSyncStatus
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.LocalLiquidGlassButtonsEnabled
import com.example.ui.glass.liquidGlass
import com.example.ui.theme.AppFontCatalog
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemeRegistry
import com.example.ui.theme.FontCategory
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SmoothEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private enum class SettingsPage {
    ROOT,
    ACCOUNT_CLOUD,
    APPEARANCE,
    FAB_MENU_DESIGN,
    FONT_SELECTION,
    SECURITY
}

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
    isLiquidGlassButtonsEnabled: Boolean = false,
    onToggleLiquidGlassButtons: (Boolean) -> Unit = {},
    isSecondLiquidGlassEnabled: Boolean = false,
    onToggleSecondLiquidGlass: (Boolean) -> Unit = {},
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
    onUpdateProfileName: (firstName: String, lastName: String) -> Unit = { _, _ -> },
    onToggleUseGoogleAccountName: (Boolean) -> Unit = {},
    onSelectCustomPhoto: (Uri) -> Unit = {},
    onSelectPresetAvatar: (String) -> Unit = {},
    onUseGooglePhoto: () -> Unit = {},
    onUseInitialsAvatar: () -> Unit = {},
    onOpenCloudAuth: () -> Unit = {},
    onSyncCloudNow: () -> Unit = {},
    onSignOutFirebase: () -> Unit = {},
    onExportLocalBackup: (Uri) -> Unit = {},
    onImportLocalBackup: (Uri) -> Unit = {},
    initialSubPage: String? = null,
    onConsumeInitialSubPage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var currentPage by remember {
        mutableStateOf(
            when (initialSubPage) {
                "APPEARANCE" -> SettingsPage.APPEARANCE
                "FAB_MENU_DESIGN" -> SettingsPage.FAB_MENU_DESIGN
                "FONT_SELECTION" -> SettingsPage.FONT_SELECTION
                "SECURITY" -> SettingsPage.SECURITY
                "ACCOUNT_CLOUD" -> SettingsPage.ACCOUNT_CLOUD
                else -> SettingsPage.ROOT
            }
        )
    }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showPasskeySetupDialog by remember { mutableStateOf(false) }
    var showAvatarPicker by remember { mutableStateOf(false) }
    val currentLanguage = LocalAppLanguage.current

    LaunchedEffect(isOpen, initialSubPage) {
        if (isOpen && initialSubPage != null) {
            currentPage = when (initialSubPage) {
                "APPEARANCE" -> SettingsPage.APPEARANCE
                "FAB_MENU_DESIGN" -> SettingsPage.FAB_MENU_DESIGN
                "FONT_SELECTION" -> SettingsPage.FONT_SELECTION
                "SECURITY" -> SettingsPage.SECURITY
                "ACCOUNT_CLOUD" -> SettingsPage.ACCOUNT_CLOUD
                else -> SettingsPage.ROOT
            }
            onConsumeInitialSubPage()
        } else if (!isOpen) {
            currentPage = SettingsPage.ROOT
            showLanguageDialog = false
            showPasskeySetupDialog = false
            showAvatarPicker = false
        }
    }

    if (isOpen) {
        BackHandler {
            when (currentPage) {
                SettingsPage.FAB_MENU_DESIGN, SettingsPage.FONT_SELECTION -> currentPage = SettingsPage.APPEARANCE
                SettingsPage.ROOT -> onClose()
                else -> currentPage = SettingsPage.ROOT
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let(onExportLocalBackup)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(onImportLocalBackup)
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

    // Dynamic palette derived strictly from the active AppThemePreset
    val drawerBackground by animateColorAsState(
        targetValue = activePreset.background.copy(
            alpha = if (activePreset.isGlassStyle) 0.92f else 0.98f
        ),
        animationSpec = tween(320),
        label = "drawer_surface"
    )
    val cardTileColor by animateColorAsState(
        targetValue = activePreset.surface.copy(
            alpha = when {
                activePreset.isGlassStyle && effectiveDark -> 0.68f
                activePreset.isGlassStyle && !effectiveDark -> 0.86f
                else -> 0.94f
            }
        ),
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

    // Active theme accent tokens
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

    // Scrim backdrop tinted softly with the active theme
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

    // Edge-Docked Flush Drawer Panel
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
            val panelShape = RoundedCornerShape(
                topStart = 0.dp,
                bottomStart = 0.dp,
                topEnd = 28.dp,
                bottomEnd = 28.dp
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
                                    activePreset.orb1.copy(alpha = if (activePreset.isGlassStyle) 0.28f else 0.16f),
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
                                    activePreset.orb2.copy(alpha = if (activePreset.isGlassStyle) 0.24f else 0.14f),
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
                    // Header with optional Sub-Page Back Navigation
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
                                        .clip(CircleShape)
                                        .background(activePreset.surfaceVariant.copy(alpha = 0.72f))
                                        .border(1.dp, dividerColor, CircleShape)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(bounded = true)
                                        ) {
                                            currentPage = if (currentPage == SettingsPage.FAB_MENU_DESIGN || currentPage == SettingsPage.FONT_SELECTION) {
                                                SettingsPage.APPEARANCE
                                            } else {
                                                SettingsPage.ROOT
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
                                        SettingsPage.ACCOUNT_CLOUD -> "Account & Cloud"
                                        SettingsPage.APPEARANCE -> tr("المظهر", "Apparence", "Appearance", "Timeẓri")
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
                                        SettingsPage.SECURITY -> "Security"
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
                                        text = if (currentPage == SettingsPage.FAB_MENU_DESIGN ||
                                            currentPage == SettingsPage.FONT_SELECTION
                                        ) {
                                            tr("المظهر", "Apparence", "Appearance", "Timeẓri")
                                        } else {
                                            tr("الإعدادات", "Paramètres", "Settings", "Iɣewwaṛen")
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
                                .clip(CircleShape)
                                .background(activePreset.surfaceVariant.copy(alpha = 0.72f))
                                .border(1.dp, dividerColor, CircleShape)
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
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        ) {
                            when (page) {
                                SettingsPage.ROOT -> {
                                    // 1. Topmost Button: Account & Cloud
                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 56.dp)
                                                .testTag("settings_account_cloud_button")
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = ripple(bounded = true)
                                                ) {
                                                    currentPage = SettingsPage.ACCOUNT_CLOUD
                                                }
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                if (isCloudSignedIn) {
                                                    ProfileAvatar(
                                                        avatarChoice = profileAvatarChoice,
                                                        photoUrl = profilePhotoUrl,
                                                        firstName = profileFirstName,
                                                        lastName = profileLastName,
                                                        displayName = profileDisplayName,
                                                        email = profileEmail,
                                                        isDark = effectiveDark,
                                                        size = 38.dp,
                                                        borderWidth = 1.5.dp,
                                                        fontSize = 13.sp
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(38.dp)
                                                            .clip(CircleShape)
                                                            .background(primaryAccent.copy(alpha = 0.14f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.ManageAccounts,
                                                            contentDescription = null,
                                                            tint = primaryAccent,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column {
                                                    Text(
                                                        text = "Account & Cloud",
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = textColor
                                                    )
                                                    Text(
                                                        text = if (isCloudSignedIn) {
                                                            "Cloud Sync Active"
                                                        } else {
                                                            if (isArabic) "الملف الشخصي والنسخ الاحتياطي" else "Sync, Profile & Local Backup"
                                                        },
                                                        fontSize = 11.5.sp,
                                                        color = if (isCloudSignedIn) Color(0xFF10B981) else subTextColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = subTextColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // Ordered Core Menu: Trash -> Archives -> Appearance -> Security
                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            // 2. Trash
                                            CalmNavigationRow(
                                                icon = Icons.Rounded.DeleteOutline,
                                                iconTint = tertiaryAccent,
                                                title = "Trash",
                                                subtitle = tr(
                                                    "سلة المهملات • تحذف خلال 30 يوماً",
                                                    "Suppression auto sous 30 jours",
                                                    "Auto-deleted in 30 days",
                                                    "Tukksa tawurmant deg 30 wussan"
                                                ),
                                                badgeCount = trashedCount,
                                                textColor = textColor,
                                                subTextColor = subTextColor,
                                                testTag = "settings_trash_button",
                                                onClick = {
                                                    onClose()
                                                    onOpenTrash()
                                                }
                                            )

                                            HorizontalDivider(
                                                color = dividerColor,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )

                                            // 3. Archives
                                            CalmNavigationRow(
                                                icon = Icons.Rounded.Archive,
                                                iconTint = primaryAccent,
                                                title = "Archives",
                                                subtitle = tr(
                                                    "الملاحظات المؤرشفة",
                                                    "Notes archivées",
                                                    "Archived notes",
                                                    "Tira yettwaɣebren"
                                                ),
                                                badgeCount = archivedCount,
                                                textColor = textColor,
                                                subTextColor = subTextColor,
                                                testTag = "settings_archive_button",
                                                onClick = {
                                                    onClose()
                                                    onOpenArchive()
                                                }
                                            )

                                            HorizontalDivider(
                                                color = dividerColor,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )

                                            // 4. Appearance
                                            CalmNavigationRow(
                                                icon = Icons.Rounded.Palette,
                                                iconTint = secondaryAccent,
                                                title = "Appearance",
                                                subtitle = currentPreset.name,
                                                badgeCount = 0,
                                                textColor = textColor,
                                                subTextColor = subTextColor,
                                                testTag = "settings_appearance_button",
                                                onClick = {
                                                    currentPage = SettingsPage.APPEARANCE
                                                }
                                            )

                                            HorizontalDivider(
                                                color = dividerColor,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )

                                            // 5. Security
                                            CalmNavigationRow(
                                                icon = Icons.Rounded.Security,
                                                iconTint = primaryAccent,
                                                title = "Security",
                                                subtitle = if (isBiometricEnabled) {
                                                    tr("Biometric Lock • مفعّل", "Verrouillage • Activé", "Biometric Lock • Enabled", "Asekkeṛ • Yermed")
                                                } else {
                                                    tr("Biometric Lock • متوقف", "Verrouillage • Désactivé", "Biometric Lock • Off", "Asekkeṛ • Yensa")
                                                },
                                                badgeCount = 0,
                                                textColor = textColor,
                                                subTextColor = subTextColor,
                                                testTag = "settings_security_button",
                                                onClick = {
                                                    currentPage = SettingsPage.SECURITY
                                                }
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(18.dp))

                                    // Secondary Utilities (Language)
                                    CalmSectionLabel(
                                        title = tr("المزيد", "Plus", "More", "Ugar"),
                                        color = subTextColor
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))

                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        CalmNavigationRow(
                                            icon = Icons.Rounded.Language,
                                            iconTint = primaryAccent,
                                            title = tr("اللغة", "Langue", "Language", "Tutlayt"),
                                            subtitle = currentLanguage.nativeName,
                                            badgeCount = 0,
                                            textColor = textColor,
                                            subTextColor = subTextColor,
                                            testTag = "settings_language_button",
                                            onClick = { showLanguageDialog = true }
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // Check for Updates
                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        onClick = if (!isCheckingUpdates) onCheckForUpdates else null,
                                        testTag = "check_updates_button",
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 52.dp)
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(primaryAccent.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isCheckingUpdates) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp,
                                                        color = primaryAccent
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Rounded.SystemUpdate,
                                                        contentDescription = "Check for Updates",
                                                        tint = primaryAccent,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Check for Updates",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = textColor
                                                )
                                                Text(
                                                    text = when {
                                                        isCheckingUpdates ->
                                                            if (isArabic) "جاري الفحص..." else "Checking..."
                                                        hasPendingUpdate ->
                                                            if (isArabic) "يتوفر إصدار جديد" else "Update available"
                                                        else ->
                                                            if (isArabic) "تحقق من توفر تحديث جديد" else "Tap to check latest release"
                                                    },
                                                    fontSize = 11.5.sp,
                                                    color = if (hasPendingUpdate) primaryAccent else subTextColor
                                                )
                                            }

                                            if (hasPendingUpdate && !isCheckingUpdates) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(primaryAccent)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // Developer, Version & Last Update Info
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("settings_developer_info")
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(cardTileColor.copy(alpha = if (effectiveDark) 0.55f else 0.72f))
                                            .border(1.dp, dividerColor, RoundedCornerShape(18.dp))
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Developed by Charfeddine Ka",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textColor
                                        )
                                        Text(
                                            text = if (isArabic) {
                                                "الإصدار ${BuildConfig.VERSION_NAME} • آخر تحديث $lastUpdatedText"
                                            } else {
                                                "Version ${BuildConfig.VERSION_NAME} • Last updated $lastUpdatedText"
                                            },
                                            fontSize = 11.sp,
                                            color = subTextColor
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
                                }

                                SettingsPage.ACCOUNT_CLOUD -> {
                                    val isLinked = isCloudSignedIn
                                    val lightPrimary by animateColorAsState(
                                        targetValue = if (isLinked) Color(0xFF10B981) else Color(0xFFEF4444),
                                        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                                        label = "account_status_primary"
                                    )
                                    val lightSecondary by animateColorAsState(
                                        targetValue = if (isLinked) Color(0xFF34D399) else Color(0xFFF43F5E),
                                        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                                        label = "account_status_secondary"
                                    )

                                    val profileInfinite = rememberInfiniteTransition(label = "drawer_profile_lights")
                                    val haloRotation by profileInfinite.animateFloat(
                                        initialValue = 0f,
                                        targetValue = 360f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(durationMillis = 7500, easing = LinearEasing),
                                            repeatMode = RepeatMode.Restart
                                        ),
                                        label = "drawer_halo_rotation"
                                    )
                                    val auraPulse by profileInfinite.animateFloat(
                                        initialValue = 0.80f,
                                        targetValue = 1.08f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                                            repeatMode = RepeatMode.Reverse
                                        ),
                                        label = "drawer_aura_pulse"
                                    )
                                    val beaconScale by profileInfinite.animateFloat(
                                        initialValue = 0.85f,
                                        targetValue = 1.28f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                                            repeatMode = RepeatMode.Reverse
                                        ),
                                        label = "drawer_beacon_scale"
                                    )

                                    val fullProfileName = remember(
                                        profileFirstName,
                                        profileLastName,
                                        useGoogleAccountName,
                                        profileDisplayName,
                                        isCloudSignedIn,
                                        isGuestMode,
                                        isArabic
                                    ) {
                                        val googleName = profileDisplayName?.trim().orEmpty()
                                        val customFull = listOf(profileFirstName.trim(), profileLastName.trim())
                                            .filter { it.isNotBlank() }
                                            .joinToString(" ")
                                        when {
                                            useGoogleAccountName && googleName.isNotBlank() -> googleName
                                            customFull.isNotBlank() -> customFull
                                            googleName.isNotBlank() -> googleName
                                            isCloudSignedIn -> if (isArabic) "مستخدم Fluffy" else "Fluffy User"
                                            else -> if (isArabic) "مستخدم ضيف" else "Guest User"
                                        }
                                    }

                                    // 1. Unified Profile Hero Card (Redesigned for Settings Drawer)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(24.dp))
                                            .border(
                                                width = 1.4.dp,
                                                brush = Brush.linearGradient(
                                                    listOf(
                                                        lightSecondary.copy(alpha = 0.65f),
                                                        lightPrimary.copy(alpha = 0.24f),
                                                        primaryAccent.copy(alpha = 0.40f),
                                                        lightPrimary.copy(alpha = 0.62f)
                                                    )
                                                ),
                                                shape = RoundedCornerShape(24.dp)
                                            )
                                    ) {
                                        LiquidGlassCard(
                                            isDark = effectiveDark,
                                            tint = if (isLinked) GlassTint.EMERALD else GlassTint.FROST,
                                            shape = RoundedCornerShape(24.dp),
                                            borderWidth = 0.dp,
                                            customFill = cardTileColor,
                                            testTag = "account_hero_card",
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                // Soft radial aura inside top of hero card
                                                Canvas(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(145.dp)
                                                ) {
                                                    drawCircle(
                                                        brush = Brush.radialGradient(
                                                            colors = listOf(
                                                                lightPrimary.copy(alpha = if (effectiveDark) 0.24f else 0.14f),
                                                                Color.Transparent
                                                            ),
                                                            center = Offset(size.width / 2f, size.height * 0.50f),
                                                            radius = size.width * 0.56f
                                                        ),
                                                        radius = size.width * 0.56f,
                                                        center = Offset(size.width / 2f, size.height * 0.50f)
                                                    )
                                                }

                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 16.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    // Top Status Bar inside Hero Card: Account Mode + Pulsing Linked/Unlinked Dot
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = tr(
                                                                "الملف الشخصي",
                                                                "Profil",
                                                                "Profile",
                                                                "Amaɣnu"
                                                            ),
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = subTextColor
                                                        )

                                                        Row(
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .background(lightPrimary.copy(alpha = 0.16f))
                                                                .border(1.dp, lightPrimary.copy(alpha = 0.42f), CircleShape)
                                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(7.dp)
                                                                    .scale(beaconScale)
                                                                    .clip(CircleShape)
                                                                    .background(lightSecondary)
                                                            )
                                                            Text(
                                                                text = if (isLinked) {
                                                                    tr("مرتبط", "Lié", "Linked", "Yeqqen")
                                                                } else {
                                                                    tr("غير مرتبط", "Non lié", "Unlinked", "Ur yeqqin ara")
                                                                },
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = lightSecondary
                                                            )
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.height(10.dp))

                                                    // Interactive Avatar Cluster with Animated Aura, Rotating Ring & Camera Badge
                                                    Box(
                                                        modifier = Modifier
                                                            .size(102.dp)
                                                            .testTag("profile_avatar_edit_trigger")
                                                            .clickable(
                                                                interactionSource = remember { MutableInteractionSource() },
                                                                indication = null
                                                            ) { showAvatarPicker = true },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Canvas(
                                                            modifier = Modifier
                                                                .size(100.dp)
                                                                .scale(auraPulse)
                                                        ) {
                                                            drawCircle(
                                                                brush = Brush.radialGradient(
                                                                    colors = listOf(
                                                                        lightPrimary.copy(alpha = 0.34f),
                                                                        lightSecondary.copy(alpha = 0.14f),
                                                                        Color.Transparent
                                                                    )
                                                                )
                                                            )
                                                        }

                                                        Canvas(
                                                            modifier = Modifier
                                                                .size(92.dp)
                                                                .graphicsLayer { rotationZ = haloRotation }
                                                        ) {
                                                            drawCircle(
                                                                brush = Brush.sweepGradient(
                                                                    colors = listOf(
                                                                        lightSecondary,
                                                                        lightPrimary.copy(alpha = 0.22f),
                                                                        Color.White.copy(alpha = 0.88f),
                                                                        lightPrimary.copy(alpha = 0.22f),
                                                                        lightSecondary
                                                                    )
                                                                ),
                                                                style = Stroke(width = 2.6.dp.toPx())
                                                            )
                                                        }

                                                        ProfileAvatar(
                                                            photoUrl = profilePhotoUrl,
                                                            firstName = profileFirstName,
                                                            lastName = profileLastName,
                                                            displayName = profileDisplayName,
                                                            email = profileEmail,
                                                            isDark = effectiveDark,
                                                            avatarChoice = profileAvatarChoice,
                                                            size = 82.dp,
                                                            borderWidth = 2.dp,
                                                            fontSize = 26.sp,
                                                            customRingBrush = Brush.linearGradient(
                                                                listOf(lightSecondary, lightPrimary)
                                                            )
                                                        )

                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.BottomEnd)
                                                                .padding(4.dp)
                                                                .size(28.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    Brush.linearGradient(
                                                                        listOf(lightPrimary, primaryAccent)
                                                                    )
                                                                )
                                                                .border(2.dp, activePreset.surface, CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.CameraAlt,
                                                                contentDescription = tr(
                                                                    "تعديل الصورة والاسم",
                                                                    "Modifier photo et nom",
                                                                    "Edit Photo & Name",
                                                                    "Beddel tugna d yisem"
                                                                ),
                                                                tint = Color.White,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.height(12.dp))

                                                    // Full Display Name + Clickable Free / Premium Tier Badge
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(
                                                            space = 8.dp,
                                                            alignment = Alignment.CenterHorizontally
                                                        ),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = fullProfileName,
                                                            fontSize = 18.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = textColor,
                                                            textAlign = TextAlign.Center,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        AccountTierBadge(
                                                            isPremium = isPremium,
                                                            isDark = effectiveDark,
                                                            isArabic = isArabic,
                                                            onClick = onOpenPremiumUpgrade
                                                        )
                                                    }

                                                    val subIdentity = when {
                                                        !profileEmail.isNullOrBlank() -> profileEmail
                                                        isGuestMode -> tr("وضع الضيف", "Mode invité", "Guest Mode", "Askar n inebgi")
                                                        else -> ""
                                                    }
                                                    if (subIdentity.isNotBlank()) {
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text(
                                                            text = subIdentity,
                                                            fontSize = 12.sp,
                                                            color = subTextColor,
                                                            textAlign = TextAlign.Center,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.height(14.dp))

                                                    // Compact Edit Photo & Name Pill inside Hero Card
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .defaultMinSize(minHeight = 44.dp)
                                                            .testTag("settings_profile_button")
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .background(secondaryAccent.copy(alpha = 0.14f))
                                                            .border(
                                                                width = 1.dp,
                                                                color = secondaryAccent.copy(alpha = 0.30f),
                                                                shape = RoundedCornerShape(14.dp)
                                                            )
                                                            .clickable(
                                                                interactionSource = remember { MutableInteractionSource() },
                                                                indication = ripple(bounded = true)
                                                            ) {
                                                                showAvatarPicker = true
                                                            }
                                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Person,
                                                            contentDescription = null,
                                                            tint = secondaryAccent,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = tr(
                                                                "تعديل الصورة والاسم",
                                                                "Modifier photo et nom",
                                                                "Edit Photo & Name",
                                                                "Beddel tugna d yisem"
                                                            ),
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = secondaryAccent
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // 2. Cloud Sync & Link Account Card
                                    val isSyncBusy = cloudSyncStatus is CloudSyncStatus.Syncing

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(20.dp))
                                            .border(
                                                width = 1.1.dp,
                                                color = lightPrimary.copy(alpha = 0.38f),
                                                shape = RoundedCornerShape(20.dp)
                                            )
                                    ) {
                                        LiquidGlassCard(
                                            isDark = effectiveDark,
                                            tint = if (isLinked) GlassTint.EMERALD else GlassTint.FROST,
                                            shape = RoundedCornerShape(20.dp),
                                            borderWidth = 0.dp,
                                            customFill = cardTileColor,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("settings_cloud_sync_card")
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(42.dp)
                                                            .clip(RoundedCornerShape(13.dp))
                                                            .background(lightPrimary.copy(alpha = 0.16f))
                                                            .border(
                                                                width = 1.dp,
                                                                color = lightPrimary.copy(alpha = 0.36f),
                                                                shape = RoundedCornerShape(13.dp)
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isLinked) Icons.Rounded.CloudDone else Icons.Rounded.GppBad,
                                                            contentDescription = null,
                                                            tint = lightSecondary,
                                                            modifier = Modifier.size(21.dp)
                                                        )
                                                    }

                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = if (isLinked) {
                                                                tr(
                                                                    "مرتبط بالسحابة",
                                                                    "Sync cloud active",
                                                                    "Cloud Sync Active",
                                                                    "Amtawi n usigna yermed"
                                                                )
                                                            } else {
                                                                tr(
                                                                    "غير مرتبط بحساب Google",
                                                                    "Compte Google non lié",
                                                                    "Google Not Linked",
                                                                    "Amiḍan Google ur yeqqin ara"
                                                                )
                                                            },
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = textColor
                                                        )
                                                        val syncSubtitle = if (isLinked) {
                                                            when (cloudSyncStatus) {
                                                                CloudSyncStatus.Syncing ->
                                                                    tr("جاري المزامنة الفورية...", "Synchronisation...", "Syncing...", "Amtawi yetteddu...")
                                                                is CloudSyncStatus.Synced -> {
                                                                    val t = SimpleDateFormat("HH:mm", Locale.getDefault())
                                                                        .format(Date(cloudSyncStatus.lastSyncAt))
                                                                    tr(
                                                                        "${cloudSyncStatus.syncedCount} ملاحظة • $t",
                                                                        "${cloudSyncStatus.syncedCount} notes • $t",
                                                                        "${cloudSyncStatus.syncedCount} notes • $t",
                                                                        "${cloudSyncStatus.syncedCount} tira • $t"
                                                                    )
                                                                }
                                                                is CloudSyncStatus.Error ->
                                                                    if (isArabic) cloudSyncStatus.messageAr else cloudSyncStatus.messageEn
                                                                CloudSyncStatus.Disconnected ->
                                                                    tr("متصل بالسحابة", "Connecté", "Connected", "Yeqqen")
                                                            }
                                                        } else {
                                                            tr(
                                                                "الحفظ محلي حالياً — اربط حسابك للمزامنة",
                                                                "Stockage local — liez votre compte",
                                                                "Local storage only — link to sync",
                                                                "Aḥraz adigan kan — qqen amiḍan"
                                                            )
                                                        }
                                                        Text(
                                                            text = syncSubtitle,
                                                            fontSize = 11.5.sp,
                                                            color = if (cloudSyncStatus is CloudSyncStatus.Error) Color(0xFFF43F5E) else subTextColor
                                                        )
                                                    }
                                                }

                                                HorizontalDivider(color = dividerColor)

                                                if (!isLinked) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .defaultMinSize(minHeight = 46.dp)
                                                            .testTag("firebase_auth_open_button")
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .background(
                                                                Brush.horizontalGradient(
                                                                    listOf(
                                                                        Color(0xFFEF4444).copy(alpha = 0.20f),
                                                                        Color(0xFF10B981).copy(alpha = 0.22f)
                                                                    )
                                                                )
                                                            )
                                                            .border(
                                                                width = 1.dp,
                                                                color = lightPrimary.copy(alpha = 0.45f),
                                                                shape = RoundedCornerShape(14.dp)
                                                            )
                                                            .clickable(
                                                                interactionSource = remember { MutableInteractionSource() },
                                                                indication = ripple(bounded = true)
                                                            ) {
                                                                onClose()
                                                                onOpenCloudAuth()
                                                            }
                                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Login,
                                                            contentDescription = null,
                                                            tint = Color(0xFF34D399),
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = tr(
                                                                "ربط الحساب بـ Google",
                                                                "Lier un compte Google",
                                                                "Link Google Account",
                                                                "Qqen amiḍan Google"
                                                            ),
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = textColor
                                                        )
                                                    }
                                                } else {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .defaultMinSize(minHeight = 44.dp)
                                                                .testTag("firebase_sync_now_button")
                                                                .clip(RoundedCornerShape(14.dp))
                                                                .background(Color(0xFF10B981).copy(alpha = 0.16f))
                                                                .border(
                                                                    1.dp,
                                                                    Color(0xFF10B981).copy(alpha = 0.40f),
                                                                    RoundedCornerShape(14.dp)
                                                                )
                                                                .clickable(
                                                                    enabled = !isSyncBusy,
                                                                    interactionSource = remember { MutableInteractionSource() },
                                                                    indication = ripple(bounded = true)
                                                                ) { onSyncCloudNow() }
                                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.Center
                                                        ) {
                                                            if (isSyncBusy) {
                                                                CircularProgressIndicator(
                                                                    modifier = Modifier.size(15.dp),
                                                                    strokeWidth = 2.dp,
                                                                    color = Color(0xFF34D399)
                                                                )
                                                            } else {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Sync,
                                                                    contentDescription = tr("مزامنة الآن", "Synchroniser", "Sync Now", "Mtawi"),
                                                                    tint = Color(0xFF34D399),
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text(
                                                                text = tr("مزامنة الآن", "Synchroniser", "Sync Now", "Mtawi"),
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color(0xFF34D399),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }

                                                        Row(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .defaultMinSize(minHeight = 44.dp)
                                                                .testTag("firebase_sign_out_button")
                                                                .clip(RoundedCornerShape(14.dp))
                                                                .background(Color(0xFFF43F5E).copy(alpha = 0.15f))
                                                                .border(
                                                                    1.dp,
                                                                    Color(0xFFF43F5E).copy(alpha = 0.35f),
                                                                    RoundedCornerShape(14.dp)
                                                                )
                                                                .clickable(
                                                                    interactionSource = remember { MutableInteractionSource() },
                                                                    indication = ripple(bounded = true)
                                                                ) {
                                                                    onClose()
                                                                    onSignOutFirebase()
                                                                }
                                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Logout,
                                                                contentDescription = tr("تسجيل الخروج", "Déconnexion", "Sign Out", "Ffeɣ"),
                                                                tint = Color(0xFFF43F5E),
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text(
                                                                text = tr("تسجيل الخروج", "Déconnexion", "Sign Out", "Ffeɣ"),
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color(0xFFF43F5E),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // 3. Local Backup Card
                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("settings_local_backup_card")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(Color(0xFF10B981).copy(alpha = 0.14f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.SdStorage,
                                                        contentDescription = null,
                                                        tint = Color(0xFF34D399),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = tr(
                                                            "النسخ الاحتياطي المحلي",
                                                            "Sauvegarde locale",
                                                            "Local Backup",
                                                            "Aḥraz adigan"
                                                        ),
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = textColor
                                                    )
                                                    Text(
                                                        text = tr(
                                                            "حفظ واستعادة نسخة احتياطية على الهاتف",
                                                            "Sauvegarder et restaurer sur l'appareil",
                                                            "Save & restore backup on device",
                                                            "Sekles d tririt n tɣellist deg tmacint"
                                                        ),
                                                        fontSize = 11.5.sp,
                                                        color = subTextColor
                                                    )
                                                }
                                            }

                                            HorizontalDivider(color = dividerColor)

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .defaultMinSize(minHeight = 44.dp)
                                                        .testTag("settings_local_backup_export")
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(Color(0xFF10B981).copy(alpha = 0.15f))
                                                        .border(
                                                            1.dp,
                                                            Color(0xFF10B981).copy(alpha = 0.34f),
                                                            RoundedCornerShape(14.dp)
                                                        )
                                                        .clickable {
                                                            exportBackupLauncher.launch(
                                                                "Fluffy_Backup_${System.currentTimeMillis()}.json"
                                                            )
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Save,
                                                        contentDescription = null,
                                                        tint = Color(0xFF10B981),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = tr("حفظ نسخة", "Sauvegarder", "Save", "Sekles"),
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFF10B981),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .defaultMinSize(minHeight = 44.dp)
                                                        .testTag("settings_local_backup_import")
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(Color(0xFFF59E0B).copy(alpha = 0.15f))
                                                        .border(
                                                            1.dp,
                                                            Color(0xFFF59E0B).copy(alpha = 0.34f),
                                                            RoundedCornerShape(14.dp)
                                                        )
                                                        .clickable {
                                                            importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.FolderOpen,
                                                        contentDescription = null,
                                                        tint = Color(0xFFF59E0B),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = tr("استعادة", "Restaurer", "Restore", "Err-d"),
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFFF59E0B),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                SettingsPage.APPEARANCE -> {
                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            // 1. Themes
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 56.dp)
                                                    .testTag("settings_themes_button")
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = ripple(bounded = true)
                                                    ) {
                                                        onClose()
                                                        onOpenThemes()
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .background(secondaryAccent.copy(alpha = 0.14f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Palette,
                                                            contentDescription = null,
                                                            tint = secondaryAccent,
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column {
                                                        Text(
                                                            text = "Themes",
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = textColor
                                                        )
                                                        Text(
                                                            text = currentPreset.name,
                                                            fontSize = 11.5.sp,
                                                            color = subTextColor
                                                        )
                                                    }
                                                }

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    listOf(
                                                        currentPreset.primary,
                                                        currentPreset.secondary,
                                                        currentPreset.tertiary
                                                    ).forEach { dot ->
                                                        Box(
                                                            modifier = Modifier
                                                                .size(7.dp)
                                                                .clip(CircleShape)
                                                                .background(dot.copy(alpha = 0.9f))
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                        contentDescription = null,
                                                        tint = subTextColor,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }

                                            HorizontalDivider(
                                                color = dividerColor,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )

                                            // 2. Theme Mode
                                            CalmSettingRow(
                                                icon = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                                iconTint = primaryAccent,
                                                title = "Theme Mode",
                                                subtitle = if (isDark) {
                                                    tr("الوضع الليلي", "Mode sombre", "Dark Mode", "Askar abarkan")
                                                } else {
                                                    tr("الوضع النهاري", "Mode clair", "Light Mode", "Askar aceɛlal")
                                                },
                                                textColor = textColor,
                                                subTextColor = subTextColor,
                                                onClick = onToggleTheme
                                            )

                                            HorizontalDivider(
                                                color = dividerColor,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )

                                            // 3. Notes Layout (10 View Modes)
                                            val currentLayoutIcon = when (viewMode) {
                                                NotesViewMode.GRID -> Icons.Rounded.GridView
                                                NotesViewMode.LIST -> Icons.Rounded.ViewAgenda
                                                NotesViewMode.GALLERY -> Icons.Rounded.AutoAwesomeMosaic
                                                NotesViewMode.MAGAZINE -> Icons.Rounded.MenuBook
                                                NotesViewMode.COMPACT -> Icons.Rounded.ViewHeadline
                                                NotesViewMode.TIMELINE -> Icons.Rounded.Timeline
                                                NotesViewMode.KANBAN -> Icons.Rounded.ViewKanban
                                                NotesViewMode.CALENDAR -> Icons.Rounded.CalendarMonth
                                                NotesViewMode.FOCUS_DECK -> Icons.Rounded.ViewCarousel
                                                NotesViewMode.STACKS -> Icons.Rounded.Layers
                                            }
                                            val currentLayoutLabel = when (viewMode) {
                                                NotesViewMode.GRID -> tr("شبكة عمودين • Grid View", "Vue grille", "Grid View", "Timeẓri n tferkit")
                                                NotesViewMode.LIST -> tr("قائمة عمودية • List View", "Vue liste", "List View", "Timeẓri n tebdart")
                                                NotesViewMode.GALLERY -> tr("معرض • Gallery View", "Gallery View", "Gallery View", "Gallery View")
                                                NotesViewMode.MAGAZINE -> tr("مجلة • Magazine View", "Magazine View", "Magazine View", "Magazine View")
                                                NotesViewMode.COMPACT -> tr("مضغوط • Compact View", "Compact View", "Compact View", "Compact View")
                                                NotesViewMode.TIMELINE -> tr("خط زمني • Timeline View", "Timeline View", "Timeline View", "Timeline View")
                                                NotesViewMode.KANBAN -> tr("لوحة كانبان • Kanban Board", "Tableau Kanban", "Kanban Board", "Kanban Board")
                                                NotesViewMode.CALENDAR -> tr("تقويم وجدول • Calendar", "Calendrier", "Calendar & Agenda", "Awitay")
                                                NotesViewMode.FOCUS_DECK -> tr("بطاقات تركيز • Focus Deck", "Cartes Focus", "Focus Deck", "Focus Deck")
                                                NotesViewMode.STACKS -> tr("مجموعات ذكية • Smart Stacks", "Piles intelligentes", "Smart Stacks", "Smart Stacks")
                                            }
                                            CalmSettingRow(
                                                icon = currentLayoutIcon,
                                                iconTint = tertiaryAccent,
                                                title = "Notes Layout",
                                                subtitle = currentLayoutLabel,
                                                textColor = textColor,
                                                subTextColor = subTextColor,
                                                onClick = { onSelectViewMode(viewMode.next()) }
                                            )

                                            // Quick View Mode Picker Chips inside Appearance
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                val rows = NotesViewMode.entries.chunked(2)
                                                rows.forEach { pair ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        pair.forEach { mode ->
                                                            val isSelected = mode == viewMode
                                                            val chipIcon = when (mode) {
                                                                NotesViewMode.GRID -> Icons.Rounded.GridView
                                                                NotesViewMode.LIST -> Icons.Rounded.ViewAgenda
                                                                NotesViewMode.GALLERY -> Icons.Rounded.AutoAwesomeMosaic
                                                                NotesViewMode.MAGAZINE -> Icons.Rounded.MenuBook
                                                                NotesViewMode.COMPACT -> Icons.Rounded.ViewHeadline
                                                                NotesViewMode.TIMELINE -> Icons.Rounded.Timeline
                                                                NotesViewMode.KANBAN -> Icons.Rounded.ViewKanban
                                                                NotesViewMode.CALENDAR -> Icons.Rounded.CalendarMonth
                                                                NotesViewMode.FOCUS_DECK -> Icons.Rounded.ViewCarousel
                                                                NotesViewMode.STACKS -> Icons.Rounded.Layers
                                                            }
                                                            val chipLabel = when (mode) {
                                                                NotesViewMode.GRID -> tr("شبكة", "Grille", "Grid View", "Taferkit")
                                                                NotesViewMode.LIST -> tr("قائمة", "Liste", "List View", "Tabdart")
                                                                NotesViewMode.GALLERY -> "Gallery View"
                                                                NotesViewMode.MAGAZINE -> "Magazine View"
                                                                NotesViewMode.COMPACT -> "Compact View"
                                                                NotesViewMode.TIMELINE -> "Timeline View"
                                                                NotesViewMode.KANBAN -> "Kanban"
                                                                NotesViewMode.CALENDAR -> "Calendar"
                                                                NotesViewMode.FOCUS_DECK -> "Focus Deck"
                                                                NotesViewMode.STACKS -> "Stacks"
                                                            }
                                                            Row(
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .defaultMinSize(minHeight = 42.dp)
                                                                    .clip(RoundedCornerShape(14.dp))
                                                                    .background(
                                                                        if (isSelected) tertiaryAccent.copy(alpha = if (isDark) 0.24f else 0.14f)
                                                                        else currentPreset.surfaceVariant.copy(alpha = 0.55f)
                                                                    )
                                                                    .border(
                                                                        width = if (isSelected) 1.3.dp else 0.8.dp,
                                                                        color = if (isSelected) tertiaryAccent.copy(alpha = 0.72f)
                                                                        else dividerColor,
                                                                        shape = RoundedCornerShape(14.dp)
                                                                    )
                                                                    .clickable(
                                                                        interactionSource = remember { MutableInteractionSource() },
                                                                        indication = ripple(bounded = true)
                                                                    ) { onSelectViewMode(mode) }
                                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = chipIcon,
                                                                    contentDescription = chipLabel,
                                                                    tint = if (isSelected) tertiaryAccent else subTextColor,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                                Spacer(modifier = Modifier.width(6.dp))
                                                                Text(
                                                                    text = chipLabel,
                                                                    fontSize = 12.sp,
                                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                                    color = if (isSelected) textColor else subTextColor,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            HorizontalDivider(
                                                color = dividerColor,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )

                                            // 4. Frame & Container Border Colors Toggle
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 56.dp)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = ripple(bounded = true)
                                                    ) {
                                                        onToggleColoredBorders(!isColoredBordersEnabled)
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .background(secondaryAccent.copy(alpha = 0.14f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.AutoAwesome,
                                                            contentDescription = null,
                                                            tint = secondaryAccent,
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column {
                                                        Text(
                                                            text = tr(
                                                                "ألوان حواف الإطارات",
                                                                "Couleurs des bordures",
                                                                "Frame Border Colors",
                                                                "Initen n yirawen"
                                                            ),
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = textColor
                                                        )
                                                        Text(
                                                            text = tr(
                                                                "تشغيل أو إيقاف الألوان في حواف الإطارات والحاويات",
                                                                "Activer/désactiver les couleurs des cadres et conteneurs",
                                                                "Toggle colors on frame & container edges",
                                                                "Rmed neɣ sens initen ɣef yirawen n tkerrayin"
                                                            ),
                                                            fontSize = 11.5.sp,
                                                            color = subTextColor
                                                        )
                                                    }
                                                }

                                                Switch(
                                                    checked = isColoredBordersEnabled,
                                                    onCheckedChange = onToggleColoredBorders,
                                                    modifier = Modifier.testTag("colored_borders_switch"),
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                                                        checkedTrackColor = primaryAccent,
                                                        uncheckedThumbColor = subTextColor,
                                                        uncheckedTrackColor = activePreset.surfaceVariant
                                                    )
                                                )
                                            }

                                            HorizontalDivider(
                                                color = dividerColor,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )

                                            // 5. Global iOS Liquid Glass Buttons Toggle (applies across the entire app)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 58.dp)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = ripple(bounded = true)
                                                    ) {
                                                        onToggleLiquidGlassButtons(!isLiquidGlassButtonsEnabled)
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .background(primaryAccent.copy(alpha = 0.16f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.BlurOn,
                                                            contentDescription = null,
                                                            tint = primaryAccent,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column {
                                                        Text(
                                                            text = tr(
                                                                "أزرار Liquid Glass",
                                                                "Boutons Liquid Glass",
                                                                "Liquid Glass Buttons",
                                                                "Tiqeffalin n Liquid Glass"
                                                            ),
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = textColor
                                                        )
                                                    }
                                                }

                                                 Switch(
                                                    checked = isLiquidGlassButtonsEnabled,
                                                    onCheckedChange = onToggleLiquidGlassButtons,
                                                    modifier = Modifier.testTag("liquid_glass_buttons_switch"),
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                                                        checkedTrackColor = primaryAccent,
                                                        uncheckedThumbColor = subTextColor,
                                                        uncheckedTrackColor = activePreset.surfaceVariant
                                                    )
                                                )
                                            }

                                            HorizontalDivider(
                                                color = dividerColor,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )

                                            // 6. Second Liquid Glass Toggle (Real Backdrop Blur + #26FFFFFF + 1dp #40FFFFFF)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 58.dp)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = ripple(bounded = true)
                                                    ) {
                                                        onToggleSecondLiquidGlass(!isSecondLiquidGlassEnabled)
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .background(primaryAccent.copy(alpha = 0.16f))
                                                            .clickable {
                                                                runCatching {
                                                                    context.startActivity(
                                                                        Intent(
                                                                            context,
                                                                            com.example.ui.glass.SecondLiquidGlassActivity::class.java
                                                                        )
                                                                    )
                                                                }
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.AutoAwesome,
                                                            contentDescription = tr(
                                                                "معاينة الزجاج السائل الثاني",
                                                                "Aperçu Liquid Glass 2",
                                                                "Preview Second Liquid Glass",
                                                                "Askan n Liquid Glass wis sin"
                                                            ),
                                                            tint = primaryAccent,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Text(
                                                        text = tr(
                                                            "الزجاج السائل الثاني",
                                                            "Liquid Glass 2",
                                                            "Second Liquid Glass",
                                                            "Liquid Glass wis sin"
                                                        ),
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = textColor
                                                    )
                                                }

                                                Switch(
                                                    checked = isSecondLiquidGlassEnabled,
                                                    onCheckedChange = onToggleSecondLiquidGlass,
                                                    modifier = Modifier.testTag("second_liquid_glass_switch"),
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                                                        checkedTrackColor = primaryAccent,
                                                        uncheckedThumbColor = subTextColor,
                                                        uncheckedTrackColor = activePreset.surfaceVariant
                                                    )
                                                )
                                            }

                                            HorizontalDivider(
                                                color = dividerColor,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { onToggleFloatingGlassDock(!isFloatingGlassDockEnabled) }
                                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .background(secondaryAccent.copy(alpha = 0.16f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.ViewCarousel,
                                                            contentDescription = null,
                                                            tint = secondaryAccent,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column {
                                                        Text(
                                                            text = tr(
                                                                "شريط الزجاج العائم السفلي",
                                                                "Dock flottant en verre",
                                                                "Floating Glass Dock",
                                                                "Dock n zzujaj"
                                                            ),
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = textColor
                                                        )
                                                        Text(
                                                            text = tr(
                                                                "تنقل سريع مع Spotlight و الخزنة",
                                                                "Navigation rapide + Spotlight",
                                                                "Quick capsule dock + Spotlight",
                                                                "Anig arurad + Spotlight"
                                                            ),
                                                            fontSize = 11.5.sp,
                                                            color = subTextColor
                                                        )
                                                    }
                                                }

                                                Switch(
                                                    checked = isFloatingGlassDockEnabled,
                                                    onCheckedChange = onToggleFloatingGlassDock,
                                                    modifier = Modifier.testTag("floating_glass_dock_switch"),
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                                                        checkedTrackColor = primaryAccent,
                                                        uncheckedThumbColor = subTextColor,
                                                        uncheckedTrackColor = activePreset.surfaceVariant
                                                    )
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // 6. Navigation Entry to Add (+) Menu Design Settings, Fonts & Liquid Glass Preview
                                    val activeFabStyleLabel = when (fabMenuStyle) {
                                        FabMenuStyle.ORIGINAL -> tr("الأصلي (معطّل)", "Original (Désactivé)", "Original (Disabled)", "Aneṣli (Yensa)")
                                        FabMenuStyle.VERTICAL_STACK -> tr("العمود العائم (افتراضي)", "Pile flottante (Défaut)", "Floating Stack (Default)", "Tigejdit (Amezwar)")
                                        FabMenuStyle.CONSTELLATION -> tr("الكوكبة المضيئة", "Constellation", "Constellation", "Itriyen")
                                        FabMenuStyle.ORBITAL_ARC -> tr("القرص الحلقي", "Cadran orbital", "Orbital Dial", "Adebzi")
                                        FabMenuStyle.DIAMOND_MOSAIC -> tr("فسيفساء الكريستال", "Mosaïque Bento", "Crystal Bento", "Takristalt")
                                    }

                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            CalmNavigationRow(
                                                icon = Icons.Rounded.AddCircleOutline,
                                                iconTint = primaryAccent,
                                                title = tr(
                                                    "تصميم قائمة زر الإضافة (+)",
                                                    "Design du menu d'ajout (+)",
                                                    "Add (+) Menu Design",
                                                    "Aɣanib n umuɣ n tmerniwt (+)"
                                                ),
                                                subtitle = activeFabStyleLabel,
                                                badgeCount = 0,
                                                textColor = textColor,
                                                subTextColor = subTextColor,
                                                testTag = "settings_fab_menu_design_button",
                                                onClick = {
                                                    currentPage = SettingsPage.FAB_MENU_DESIGN
                                                }
                                            )

                                            HorizontalDivider(
                                                color = dividerColor,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )

                                            val currentFontOption = AppFontCatalog.resolve(selectedFontId)
                                            CalmNavigationRow(
                                                icon = Icons.Rounded.TextFields,
                                                iconTint = secondaryAccent,
                                                title = tr(
                                                    "الخطوط ونمط الكتابة",
                                                    "Polices d'écriture",
                                                    "Font Style & Typefaces",
                                                    "Tisefsa n tira"
                                                ),
                                                subtitle = currentFontOption.displayName,
                                                badgeCount = 0,
                                                textColor = textColor,
                                                subTextColor = subTextColor,
                                                testTag = "settings_font_style_button",
                                                onClick = {
                                                    currentPage = SettingsPage.FONT_SELECTION
                                                }
                                            )
                                        }
                                    }
                                }

                                SettingsPage.FAB_MENU_DESIGN -> {
                                    // 1. Master Enable/Disable Switch (Disable reverts to Original)
                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 60.dp)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = ripple(bounded = true)
                                                ) {
                                                    onToggleCustomFabMenu(!fabMenuStyle.isCustomEnabled)
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(primaryAccent.copy(alpha = 0.14f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AddCircleOutline,
                                                        contentDescription = null,
                                                        tint = primaryAccent,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column {
                                                    Text(
                                                        text = tr(
                                                            "تفعيل التصاميم المخصصة",
                                                            "Activer les styles personnalisés",
                                                            "Enable Custom Designs",
                                                            "Rmed iɣaniben udmawanen"
                                                        ),
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = textColor
                                                    )
                                                    Text(
                                                        text = if (fabMenuStyle.isCustomEnabled) {
                                                            tr(
                                                                "أوقف التفعيل للعودة إلى التصميم الأصلي",
                                                                "Désactivez pour revenir au style original",
                                                                "Turn off to revert to Original dock",
                                                                "Sens akken ad tuɣaleḍ ɣer uneṣli"
                                                            )
                                                        } else {
                                                            tr(
                                                                "معطّل حالياً — التصميم الأصلي نشط",
                                                                "Désactivé — design original actif",
                                                                "Disabled — Original capsule active",
                                                                "Yensa — aɣanib aneṣli yermed"
                                                            )
                                                        },
                                                        fontSize = 11.5.sp,
                                                        color = subTextColor
                                                    )
                                                }
                                            }

                                            Switch(
                                                checked = fabMenuStyle.isCustomEnabled,
                                                onCheckedChange = onToggleCustomFabMenu,
                                                modifier = Modifier.testTag("custom_fab_design_switch"),
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                                                    checkedTrackColor = primaryAccent,
                                                    uncheckedThumbColor = subTextColor,
                                                    uncheckedTrackColor = activePreset.surfaceVariant
                                                )
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // 2. Full Menu List of All 5 Styles
                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            val orderedStyles = listOf(
                                                FabMenuStyle.VERTICAL_STACK,
                                                FabMenuStyle.CONSTELLATION,
                                                FabMenuStyle.ORBITAL_ARC,
                                                FabMenuStyle.DIAMOND_MOSAIC,
                                                FabMenuStyle.ORIGINAL
                                            )
                                            orderedStyles.forEachIndexed { idx, style ->
                                                val isSelected = fabMenuStyle == style
                                                val styleIcon = when (style) {
                                                    FabMenuStyle.VERTICAL_STACK -> Icons.Rounded.ViewStream
                                                    FabMenuStyle.CONSTELLATION -> Icons.Rounded.AutoAwesome
                                                    FabMenuStyle.ORBITAL_ARC -> Icons.Rounded.DonutLarge
                                                    FabMenuStyle.DIAMOND_MOSAIC -> Icons.Rounded.Widgets
                                                    FabMenuStyle.ORIGINAL -> Icons.Rounded.Tune
                                                }
                                                val styleAccent = when (style) {
                                                    FabMenuStyle.VERTICAL_STACK -> primaryAccent
                                                    FabMenuStyle.CONSTELLATION -> secondaryAccent
                                                    FabMenuStyle.ORBITAL_ARC -> tertiaryAccent
                                                    FabMenuStyle.DIAMOND_MOSAIC -> Color(0xFF10B981)
                                                    FabMenuStyle.ORIGINAL -> subTextColor
                                                }
                                                val styleTitle = when (style) {
                                                    FabMenuStyle.VERTICAL_STACK -> tr(
                                                        "العمود العائم (افتراضي)",
                                                        "Pile flottante (Défaut)",
                                                        "Floating Stack (Default)",
                                                        "Tigejdit (Amezwar)"
                                                    )
                                                    FabMenuStyle.CONSTELLATION -> tr(
                                                        "الكوكبة المضيئة",
                                                        "Constellation lumineuse",
                                                        "Crystal Constellation",
                                                        "Itriyen imerɣanen"
                                                    )
                                                    FabMenuStyle.ORBITAL_ARC -> tr(
                                                        "القرص الحلقي",
                                                        "Cadran orbital",
                                                        "Orbital Radial Dial",
                                                        "Adebzi amesɣan"
                                                    )
                                                    FabMenuStyle.DIAMOND_MOSAIC -> tr(
                                                        "فسيفساء الكريستال",
                                                        "Mosaïque Bento",
                                                        "Crystal Bento Grid",
                                                        "Takristalt 2×2"
                                                    )
                                                    FabMenuStyle.ORIGINAL -> tr(
                                                        "التصميم الأصلي (تعطيل المخصص)",
                                                        "Design original (Désactiver)",
                                                        "Original Capsule (Disable Custom)",
                                                        "Aneṣli (Sens udmawan)"
                                                    )
                                                }
                                                val styleSubtitle = when (style) {
                                                    FabMenuStyle.VERTICAL_STACK -> tr(
                                                        "بطاقات زجاجية عائمة مرتفعة عمودياً بعناوين واضحة",
                                                        "Piles de cartes en verre au-dessus du bouton",
                                                        "Vertical rising glass pill cards with crisp labels",
                                                        "Tikarḍiwin n zzaj s tefses s ufella n tqeffalt"
                                                    )
                                                    FabMenuStyle.CONSTELLATION -> tr(
                                                        "كوكبة ربع دائرية شفافة وخيوط ضوئية منحنية",
                                                        "Constellation transparente à filaments courbés",
                                                        "Frameless quarter-circle with curved light filaments",
                                                        "Tamnaḍt tafrawant s yizirigen n tafat"
                                                    )
                                                    FabMenuStyle.ORBITAL_ARC -> tr(
                                                        "قرص زاوية زجاجي مقسم شعاعياً بحلقة دوّارة",
                                                        "Cadran d'angle givré avec anneau rotatif",
                                                        "Frosted corner dial with radial sectors & glow ring",
                                                        "Adebzi n teɣmert s temlellayt yettazzalen"
                                                    )
                                                    FabMenuStyle.DIAMOND_MOSAIC -> tr(
                                                        "شبكة كريستال 2×2 عائمة بإضاءة حواف متدرجة",
                                                        "Grille Bento 2×2 translucide flottante",
                                                        "Floating 2×2 translucent prism bento tiles",
                                                        "Taferkit 2×2 n tkristalin yettwaɛlaqen"
                                                    )
                                                    FabMenuStyle.ORIGINAL -> tr(
                                                        "الشريط الكبسولي المركزي الكلاسيكي في الأسفل",
                                                        "Barre capsule centrée classique en bas",
                                                        "Classic centered horizontal glass capsule dock",
                                                        "Afeggag aneṣli deg tlemmast n wadda"
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .defaultMinSize(minHeight = 64.dp)
                                                        .background(
                                                            if (isSelected) primaryAccent.copy(alpha = if (effectiveDark) 0.14f else 0.08f)
                                                            else Color.Transparent
                                                        )
                                                        .testTag("fab_style_${style.id}")
                                                        .clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = ripple(bounded = true)
                                                        ) { onSelectFabMenuStyle(style) }
                                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .padding(end = 10.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(40.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    styleAccent.copy(alpha = if (isSelected) 0.22f else 0.12f)
                                                                )
                                                                .border(
                                                                    width = if (isSelected) 1.3.dp else 0.dp,
                                                                    color = if (isSelected) styleAccent.copy(alpha = 0.7f) else Color.Transparent,
                                                                    shape = CircleShape
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = styleIcon,
                                                                contentDescription = styleTitle,
                                                                tint = styleAccent,
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column {
                                                            Text(
                                                                text = styleTitle,
                                                                fontSize = 13.5.sp,
                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                                color = textColor,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Spacer(modifier = Modifier.height(2.dp))
                                                            Text(
                                                                text = styleSubtitle,
                                                                fontSize = 11.5.sp,
                                                                color = subTextColor,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }

                                                    if (isSelected) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(26.dp)
                                                                .clip(CircleShape)
                                                                .background(primaryAccent),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Check,
                                                                contentDescription = null,
                                                                tint = if (effectiveDark) activePreset.background else Color.White,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                if (idx < orderedStyles.lastIndex) {
                                                    HorizontalDivider(
                                                        color = dividerColor,
                                                        modifier = Modifier.padding(horizontal = 16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                SettingsPage.FONT_SELECTION -> {
                                    val activeFontOption = AppFontCatalog.resolve(selectedFontId)

                                    // 1. Live Font + Italic Specimen Card
                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = tr(
                                                    "معاينة مباشرة للخط والمائل",
                                                    "Aperçu en direct",
                                                    "Live Font & Italic Preview",
                                                    "Taskant srid n tsefsit"
                                                ),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryAccent
                                            )
                                            RichContentView(
                                                rawText = if (isArabic) {
                                                    "**${activeFontOption.displayName}**\nنص عادي • *نص مائل بوضوح* • *Italic Sample*"
                                                } else {
                                                    "**${activeFontOption.displayName}**\nNormal text • *Crisp Slanted Italic* • *نص مائل*"
                                                },
                                                fontSizeSp = 14.5f,
                                                isDark = effectiveDark,
                                                isArabic = isArabic,
                                                accentColor = primaryAccent,
                                                textColor = textColor,
                                                bodyColor = textColor,
                                                metaColor = subTextColor
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    val systemFonts = AppFontCatalog.allFonts.filter { it.category == FontCategory.SYSTEM }
                                    val customFonts = AppFontCatalog.allFonts.filter { it.category != FontCategory.SYSTEM }

                                    FontSectionHeader(
                                        title = tr(
                                            "الخطوط الأساسية (النظام)",
                                            "Polices système",
                                            "System Font Families",
                                            "Tisefsa n unagraw"
                                        ),
                                        accentColor = primaryAccent
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FontOptionsListCard(
                                        fonts = systemFonts,
                                        selectedFontId = activeFontOption.id,
                                        effectiveDark = effectiveDark,
                                        isArabic = isArabic,
                                        cardTileColor = cardTileColor,
                                        dividerColor = dividerColor,
                                        primaryAccent = primaryAccent,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        checkTint = if (effectiveDark) activePreset.background else Color.White,
                                        onSelectFont = onSelectFont
                                    )

                                    Spacer(modifier = Modifier.height(14.dp))

                                    FontSectionHeader(
                                        title = tr(
                                            "خطوط عربية وعالمية مخصصة",
                                            "Polices artistiques & modernes",
                                            "Curated Arabic & Studio Fonts",
                                            "Tisefsa n tsekla d tmazirt"
                                        ),
                                        accentColor = secondaryAccent
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FontOptionsListCard(
                                        fonts = customFonts,
                                        selectedFontId = activeFontOption.id,
                                        effectiveDark = effectiveDark,
                                        isArabic = isArabic,
                                        cardTileColor = cardTileColor,
                                        dividerColor = dividerColor,
                                        primaryAccent = secondaryAccent,
                                        textColor = textColor,
                                        subTextColor = subTextColor,
                                        checkTint = if (effectiveDark) activePreset.background else Color.White,
                                        onSelectFont = onSelectFont
                                    )
                                }

                                SettingsPage.SECURITY -> {
                                    // 1. App Biometric Lock
                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp)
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
                                                    Box(
                                                        modifier = Modifier
                                                            .size(38.dp)
                                                            .clip(CircleShape)
                                                            .background(primaryAccent.copy(alpha = 0.14f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Fingerprint,
                                                            contentDescription = null,
                                                            tint = primaryAccent,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column {
                                                        Text(
                                                            text = "Biometric Lock",
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = textColor
                                                        )
                                                        Text(
                                                            text = tr(
                                                                "حماية الملاحظات عند الفتح",
                                                                "Protéger les notes au lancement",
                                                                "Protect notes on launch",
                                                                "Mmesten tira mi ara yeldi"
                                                            ),
                                                            fontSize = 11.5.sp,
                                                            color = subTextColor
                                                        )
                                                    }
                                                }

                                                Switch(
                                                    checked = isBiometricEnabled,
                                                    onCheckedChange = onToggleBiometric,
                                                    modifier = Modifier.testTag("biometric_switch"),
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                                                        checkedTrackColor = primaryAccent,
                                                        uncheckedThumbColor = subTextColor,
                                                        uncheckedTrackColor = activePreset.surfaceVariant
                                                    )
                                                )
                                            }

                                            AnimatedVisibility(
                                                visible = isBiometricEnabled,
                                                enter = expandVertically() + fadeIn(),
                                                exit = shrinkVertically() + fadeOut()
                                            ) {
                                                Column {
                                                    Spacer(modifier = Modifier.height(12.dp))
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .defaultMinSize(minHeight = 44.dp)
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .background(primaryAccent.copy(alpha = 0.12f))
                                                            .clickable(
                                                                interactionSource = remember { MutableInteractionSource() },
                                                                indication = ripple(bounded = true)
                                                            ) {
                                                                onClose()
                                                                onLockAppNow()
                                                            }
                                                            .padding(vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Lock,
                                                            contentDescription = null,
                                                            tint = primaryAccent,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = tr(
                                                                "قفل التطبيق الآن",
                                                                "Verrouiller l'application",
                                                                "Lock App Now",
                                                                "Sekkeṛ asnas tura"
                                                            ),
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = primaryAccent
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // 2. Non-Screenshot Protection (FLAG_SECURE)
                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(tertiaryAccent.copy(alpha = 0.14f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.VisibilityOff,
                                                        contentDescription = null,
                                                        tint = tertiaryAccent,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column {
                                                    Text(
                                                        text = tr(
                                                            "منع لقطة الشاشة (Non-Screenshot)",
                                                            "Anti-Capture d'écran",
                                                            "Non-Screenshot Protection",
                                                            "Tagdelt n tuṭṭfa n ugdil"
                                                        ),
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = textColor
                                                    )
                                                    Text(
                                                        text = tr(
                                                            "حظر التصوير والتسجيل للشاشة داخل التطبيق",
                                                            "Bloque les captures et l'enregistrement vidéo",
                                                            "Block screenshots & screen recording",
                                                            "Gdel tuṭṭfa akked usekles n ugdil"
                                                        ),
                                                        fontSize = 11.sp,
                                                        color = subTextColor
                                                    )
                                                }
                                            }

                                            Switch(
                                                checked = isScreenshotProtectionEnabled,
                                                onCheckedChange = onToggleScreenshotProtection,
                                                modifier = Modifier.testTag("non_screenshot_switch"),
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                                                    checkedTrackColor = tertiaryAccent,
                                                    uncheckedThumbColor = subTextColor,
                                                    uncheckedTrackColor = activePreset.surfaceVariant
                                                )
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // 3. Vault Lock (Biometric + Passkey)
                                    LiquidGlassCard(
                                        isDark = effectiveDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(20.dp),
                                        borderWidth = 1.dp,
                                        customFill = cardTileColor,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                                    Box(
                                                        modifier = Modifier
                                                            .size(38.dp)
                                                            .clip(CircleShape)
                                                            .background(secondaryAccent.copy(alpha = 0.14f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Shield,
                                                            contentDescription = null,
                                                            tint = secondaryAccent,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column {
                                                        Text(
                                                            text = tr(
                                                                "قفل الـ Vault (البصمة و Passkey)",
                                                                "Verrouillage Vault (Empreinte & Passkey)",
                                                                "Vault Lock (Biometric & Passkey)",
                                                                "Asekkeṛ n Vault (Aḍad & Passkey)"
                                                            ),
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = textColor
                                                        )
                                                        Text(
                                                            text = if (hasVaultPasskey) {
                                                                tr(
                                                                    "البصمة + Passkey مهيّأ",
                                                                    "Empreinte + Passkey configuré",
                                                                    "Biometric + Passkey ready",
                                                                    "Aḍad + Passkey yemmed"
                                                                )
                                                            } else {
                                                                tr(
                                                                    "يتطلب بصمة أو Passkey عند فتح الـ Vault",
                                                                    "Protège l'accès au coffre Vault",
                                                                    "Require Biometric or Passkey for Vault",
                                                                    "Yesra aḍad neɣ Passkey i Vault"
                                                                )
                                                            },
                                                            fontSize = 11.sp,
                                                            color = subTextColor
                                                        )
                                                    }
                                                }

                                                Switch(
                                                    checked = isVaultLockEnabled,
                                                    onCheckedChange = { enable ->
                                                        if (enable && !hasVaultPasskey) {
                                                            showPasskeySetupDialog = true
                                                        } else {
                                                            onToggleVaultLock(enable)
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("vault_lock_switch"),
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                                                        checkedTrackColor = secondaryAccent,
                                                        uncheckedThumbColor = subTextColor,
                                                        uncheckedTrackColor = activePreset.surfaceVariant
                                                    )
                                                )
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 44.dp)
                                                    .testTag("change_vault_passkey_button")
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(secondaryAccent.copy(alpha = 0.14f))
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = ripple(bounded = true)
                                                    ) {
                                                        showPasskeySetupDialog = true
                                                    }
                                                    .padding(vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Key,
                                                    contentDescription = null,
                                                    tint = secondaryAccent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (hasVaultPasskey) {
                                                        tr(
                                                            "تغيير Passkey للخزنة",
                                                            "Modifier le Passkey du Vault",
                                                            "Change Vault Passkey",
                                                            "Beddel Passkey n Vault"
                                                        )
                                                    } else {
                                                        tr(
                                                            "تعيين Passkey للخزنة",
                                                            "Configurer le Passkey du Vault",
                                                            "Set Vault Passkey",
                                                            "Sbadu Passkey n Vault"
                                                        )
                                                    },
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = secondaryAccent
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
    }

    // 4-Language Selector Dialog (Arabic, French, English, Algerian Amazigh)
    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentLanguage = currentLanguage,
            effectiveDark = effectiveDark,
            surfaceColor = activePreset.surface,
            textColor = textColor,
            subTextColor = subTextColor,
            primaryAccent = primaryAccent,
            dividerColor = dividerColor,
            onSelect = { selected ->
                onSelectLanguage(selected)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    // Vault Passkey Setup / Update Dialog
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

    // Profile Avatar, 50 Avatars, First/Last Name & Google Naming Sheet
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

@Composable
private fun LanguagePickerDialog(
    currentLanguage: AppLanguage,
    effectiveDark: Boolean,
    surfaceColor: Color,
    textColor: Color,
    subTextColor: Color,
    primaryAccent: Color,
    dividerColor: Color,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.FROST,
            shape = RoundedCornerShape(26.dp),
            borderWidth = 1.4.dp,
            customFill = surfaceColor.copy(alpha = 0.96f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("language_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(primaryAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = tr("اختر اللغة", "Choisir la langue", "Choose Language", "Fren tutlayt"),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Text(
                            text = tr(
                                "4 لغات متوفرة",
                                "4 langues disponibles",
                                "4 languages available",
                                "4 n tutlayin yellan"
                            ),
                            fontSize = 11.5.sp,
                            color = subTextColor
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = lang == currentLanguage
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("language_option_${lang.code}")
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (selected) primaryAccent.copy(alpha = 0.16f)
                                    else subTextColor.copy(alpha = 0.08f)
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 0.75.dp,
                                    color = if (selected) primaryAccent else dividerColor,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onSelect(lang) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) primaryAccent else subTextColor.copy(alpha = 0.16f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = lang.shortBadge,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else textColor
                                    )
                                }
                                Column {
                                    Text(
                                        text = lang.nativeName,
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = textColor
                                    )
                                    Text(
                                        text = lang.localizedSubtitle(currentLanguage),
                                        fontSize = 11.5.sp,
                                        color = subTextColor
                                    )
                                }
                            }

                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = primaryAccent,
                                    modifier = Modifier.size(20.dp)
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
private fun VaultPasskeySetupDialog(
    hasExistingPasskey: Boolean,
    effectiveDark: Boolean,
    surfaceColor: Color,
    textColor: Color,
    subTextColor: Color,
    primaryAccent: Color,
    onSavePasskey: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var passkey by remember { mutableStateOf("") }
    var confirmPasskey by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.FROST,
            shape = RoundedCornerShape(26.dp),
            borderWidth = 1.4.dp,
            customFill = surfaceColor.copy(alpha = 0.96f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vault_passkey_setup_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(primaryAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (hasExistingPasskey) {
                                tr("تغيير Passkey للخزنة", "Modifier le Passkey", "Change Vault Passkey", "Beddel Passkey n Vault")
                            } else {
                                tr("إعداد Passkey للخزنة", "Configurer le Passkey", "Set Vault Passkey", "Sbadu Passkey n Vault")
                            },
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Text(
                            text = tr(
                                "أدخل 4 رموز أو أرقام على الأقل",
                                "Au moins 4 caractères",
                                "Minimum 4 characters or digits",
                                "Mačči ddaw 4 yisekkilen"
                            ),
                            fontSize = 11.5.sp,
                            color = subTextColor
                        )
                    }
                }

                OutlinedTextField(
                    value = passkey,
                    onValueChange = {
                        passkey = it
                        errorMsg = null
                    },
                    label = {
                        Text(tr("Passkey الجديد", "Nouveau Passkey", "New Passkey", "Passkey amaynut"))
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryAccent,
                        focusedLabelColor = primaryAccent,
                        focusedTextColor = textColor,
                        unfocusedTextColor = textColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_passkey_input")
                )

                OutlinedTextField(
                    value = confirmPasskey,
                    onValueChange = {
                        confirmPasskey = it
                        errorMsg = null
                    },
                    label = {
                        Text(tr("تأكيد Passkey", "Confirmer le Passkey", "Confirm Passkey", "Sentem Passkey"))
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryAccent,
                        focusedLabelColor = primaryAccent,
                        focusedTextColor = textColor,
                        unfocusedTextColor = textColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_passkey_confirm_input")
                )

                val err = errorMsg
                if (!err.isNullOrBlank()) {
                    Text(
                        text = err,
                        fontSize = 12.sp,
                        color = Color(0xFFEF4444)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = tr("إلغاء", "Annuler", "Cancel", "Sefsex"),
                            color = subTextColor
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    val saveBtnFg = if (LocalLiquidGlassButtonsEnabled.current && !LocalAppThemePreset.current.isDark) {
                        Color(0xFF0F172A)
                    } else {
                        Color.White
                    }
                    FluffyButton(
                        onClick = {
                            val clean = passkey.trim()
                            when {
                                clean.length < 4 -> errorMsg = "Min 4 characters required"
                                clean != confirmPasskey.trim() -> errorMsg = "Passkeys do not match"
                                else -> onSavePasskey(clean)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = primaryAccent),
                        shape = RoundedCornerShape(14.dp),
                        accentTint = primaryAccent,
                        modifier = Modifier.testTag("vault_passkey_save_button")
                    ) {
                        Text(
                            text = tr("حفظ وتفعيل", "Enregistrer", "Save & Enable", "Sekles"),
                            color = saveBtnFg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalmSectionLabel(
    title: String,
    color: Color
) {
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier.padding(horizontal = 6.dp)
    )
}

@Composable
private fun CalmNavigationRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeCount: Int,
    textColor: Color,
    subTextColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .testTag(testTag)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor
                )
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = subTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(iconTint.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeCount.toString(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = iconTint
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = subTextColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CalmSettingRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    textColor: Color,
    subTextColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = subTextColor
            )
        }
    }
}

@Composable
private fun FontSectionHeader(
    title: String,
    accentColor: Color
) {
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = accentColor,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun FontOptionsListCard(
    fonts: List<AppFontOption>,
    selectedFontId: String,
    effectiveDark: Boolean,
    isArabic: Boolean,
    cardTileColor: Color,
    dividerColor: Color,
    primaryAccent: Color,
    textColor: Color,
    subTextColor: Color,
    checkTint: Color,
    onSelectFont: (AppFontOption) -> Unit
) {
    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            fonts.forEachIndexed { idx, font ->
                val isSelected = font.id == selectedFontId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .background(
                            if (isSelected) primaryAccent.copy(alpha = if (effectiveDark) 0.14f else 0.08f)
                            else Color.Transparent
                        )
                        .testTag("font_option_${font.id}")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true)
                        ) { onSelectFont(font) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    if (isSelected) primaryAccent.copy(alpha = 0.22f)
                                    else subTextColor.copy(alpha = 0.10f)
                                )
                                .border(
                                    width = if (isSelected) 1.3.dp else 0.7.dp,
                                    color = if (isSelected) primaryAccent.copy(alpha = 0.72f) else dividerColor,
                                    shape = RoundedCornerShape(13.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "أب" else "Aa",
                                fontFamily = font.fontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) primaryAccent else textColor
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = font.displayName,
                                fontFamily = font.fontFamily,
                                fontSize = 14.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isArabic) font.subtitleAr else font.subtitleEn,
                                fontFamily = font.fontFamily,
                                fontSize = 11.5.sp,
                                color = subTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(primaryAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = checkTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (idx < fonts.lastIndex) {
                    HorizontalDivider(
                        color = dividerColor,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

