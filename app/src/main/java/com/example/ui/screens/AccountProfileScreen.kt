package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AdminAccountEntry
import com.example.data.model.AdminAccountPolicy
import com.example.data.model.CrashReportItem
import com.example.data.model.DriveAccessRequestItem
import com.example.data.model.GlassTint
import com.example.data.model.PremiumPlanDuration
import com.example.data.model.PremiumRequestItem
import com.example.data.model.PremiumRequestStatus
import com.example.data.repository.CloudSyncStatus
import com.example.data.repository.FirebaseUserInfo
import com.example.data.repository.GoogleDriveBackupUiState
import com.example.data.repository.LocalFileBackupUiState
import com.example.ui.components.AccountTierBadge
import com.example.ui.components.AdminConsoleActionButton
import com.example.ui.components.AdminConsoleDialog
import com.example.ui.components.AvatarPickerSheet
import com.example.ui.components.CloudSyncStatusShimmerBar
import com.example.ui.components.GoogleDriveSettingsContent
import com.example.ui.components.LuxuryPremiumProfileCard
import com.example.ui.components.ManualBackupRestoreCard
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SyncStatusActionStrip
import com.example.ui.components.formatGoogleDriveSize
import com.example.ui.glass.FrostedBackdrop
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.glass.liquidGlass
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr
import com.example.viewmodel.SyncState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AccountProfileScreen(
    currentUser: FirebaseUserInfo?,
    isGuestMode: Boolean,
    firstName: String,
    lastName: String,
    avatarChoice: String,
    useGoogleAccountName: Boolean,
    cloudSyncStatus: CloudSyncStatus,
    isDark: Boolean,
    isArabic: Boolean,
    isPremium: Boolean = false,
    ownPremiumRequest: PremiumRequestItem? = null,
    isSubmittingPremiumRequest: Boolean = false,
    isAdminUser: Boolean = AdminAccountPolicy.isAdminEmail(currentUser?.email),
    isPrimaryAdmin: Boolean = AdminAccountPolicy.isPrimaryAdminEmail(currentUser?.email),
    adminPremiumRequests: List<PremiumRequestItem> = emptyList(),
    reviewingRequestUserId: String? = null,
    secondaryAdmins: List<AdminAccountEntry> = emptyList(),
    isManagingAdmins: Boolean = false,
    onOpenPremiumUpgrade: () -> Unit = {},
    onSubmitPremiumRequest: (String) -> Unit = {},
    onSubmitPremiumRequestWithPlan: ((note: String, plan: PremiumPlanDuration) -> Unit)? = null,
    onReviewPremiumRequest: (targetUserId: String, approve: Boolean) -> Unit = { _, _ -> },
    onReviewPremiumRequestDetailed: ((targetUserId: String, approve: Boolean, rejectionReason: String, planDuration: PremiumPlanDuration) -> Unit)? = null,
    onDeletePremiumRequest: ((targetUserId: String) -> Unit)? = null,
    onAddSecondaryAdmin: (String) -> Unit = {},
    onRemoveSecondaryAdmin: (String) -> Unit = {},
    onUpdateProfileName: (firstName: String, lastName: String) -> Unit,
    onToggleUseGoogleAccountName: (Boolean) -> Unit,
    onSelectCustomPhoto: (android.net.Uri) -> Unit,
    onSelectPresetAvatar: (String) -> Unit,
    onUseGooglePhoto: () -> Unit,
    onUseInitialsAvatar: () -> Unit,
    onOpenAuthDialog: () -> Unit,
    onSyncCloudNow: () -> Unit,
    onSignOutFirebase: () -> Unit,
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
    onExportManualBackup: (android.net.Uri) -> Unit = {},
    onImportManualBackup: (android.net.Uri) -> Unit = {},
    suggestedManualBackupFileName: () -> String = { "Fluffy_Backup.json" },
    snackbarMessage: String? = null,
    onClearSnackbar: () -> Unit = {},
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
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearSnackbar()
        }
    }

    val activePreset = LocalAppThemePreset.current
    val textColor = activePreset.onBackground
    val metaColor = activePreset.onSurfaceVariant
    val isLinked = currentUser != null

    var showAvatarPicker by remember { mutableStateOf(false) }
    var showGoogleDrivePage by remember { mutableStateOf(false) }
    var showBackupRestoreSheet by remember { mutableStateOf(false) }
    var showCloudSyncSheet by remember { mutableStateOf(false) }
    var contentVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        contentVisible = true
    }

    val effectiveDark = activePreset.isDark
    val emeraldTint = if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857)
    val emeraldBase = if (effectiveDark) Color(0xFF10B981) else Color(0xFF059669)
    val roseTint = if (effectiveDark) Color(0xFFF43F5E) else Color(0xFFBE123C)
    val amberTint = if (effectiveDark) Color(0xFFFBBF24) else Color(0xFFB45309)

    // Dynamic atmospheric lighting palette tied to Google link safety status:
    // Linked -> Emerald Green (Safe & Synced), Unlinked -> Crimson Red (Danger)
    val lightPrimary by animateColorAsState(
        targetValue = if (isLinked) emeraldBase else Color(0xFFDC2626),
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "status_light_primary"
    )
    val lightSecondary by animateColorAsState(
        targetValue = if (isLinked) emeraldTint else roseTint,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "status_light_secondary"
    )
    val lightDeep by animateColorAsState(
        targetValue = if (isLinked) Color(0xFF059669) else Color(0xFF991B1B),
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "status_light_deep"
    )

    // Continuous smooth motion transitions (disabled when reduceMotionEnabled is active)
    val reduceMotion = LocalAppearanceConfig.current.reduceMotionEnabled
    val haloRotation: Float
    val orbPhase: Float
    val auraPulse: Float
    val beaconScale: Float
    if (reduceMotion) {
        haloRotation = 0f
        orbPhase = 0f
        auraPulse = 0.95f
        beaconScale = 1.0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "profile_luxury_lights")
        haloRotation = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "halo_rotation"
        ).value
        orbPhase = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_phase"
        ).value
        auraPulse = infiniteTransition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "aura_pulse"
        ).value
        beaconScale = infiniteTransition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.32f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "beacon_scale"
        ).value
    }

    val fullDisplayName = remember(firstName, lastName, useGoogleAccountName, currentUser, isGuestMode, isArabic) {
        val googleName = currentUser?.displayName?.trim().orEmpty()
        val customFull = listOf(firstName.trim(), lastName.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
        when {
            useGoogleAccountName && googleName.isNotBlank() -> googleName
            customFull.isNotBlank() -> customFull
            googleName.isNotBlank() -> googleName
            currentUser != null -> if (isArabic) "مستخدم Fluffy" else "Fluffy User"
            else -> if (isArabic) "مستخدم ضيف" else "Guest User"
        }
    }

    FrostedBackdrop(isDark = isDark, modifier = modifier) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Dynamic Luxury Atmospheric Aurora Lighting Layer (Green when Linked, Red Danger when Unlinked)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val driftX = cos(orbPhase) * (w * 0.08f)
                val driftY = sin(orbPhase) * (h * 0.04f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            lightPrimary.copy(alpha = (if (isDark) 0.34f else 0.22f) * auraPulse.coerceAtMost(1.05f)),
                            lightDeep.copy(alpha = if (isDark) 0.14f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f + driftX, h * 0.24f + driftY),
                        radius = w * 0.88f
                    ),
                    radius = w * 0.95f,
                    center = Offset(w * 0.5f + driftX, h * 0.24f + driftY)
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            lightSecondary.copy(alpha = if (isDark) 0.20f else 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.2f - driftX * 0.6f, h * 0.66f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.7f,
                    center = Offset(w * 0.2f - driftX * 0.6f, h * 0.66f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                // Minimal Luxury Top Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("account_back_button")
                            .liquidGlass(
                                isDark = isDark,
                                tint = GlassTint.FROST,
                                shape = CircleShape,
                                borderWidth = 1.2.dp
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                onClick = onBack
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isArabic) "رجوع" else "Back",
                            tint = textColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Text(
                        text = if (isArabic) "الملف الشخصي" else "Profile",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = textColor
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    // Minimal Pulsing Status Dot Pill
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(lightPrimary.copy(alpha = 0.16f))
                            .border(1.dp, lightPrimary.copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .scale(beaconScale)
                                .clip(CircleShape)
                                .background(lightSecondary)
                        )
                        Text(
                            text = if (isLinked) {
                                if (isArabic) "مرتبط" else "Linked"
                            } else {
                                if (isArabic) "غير مرتبط" else "Unlinked"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = lightSecondary
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // 1. MINIMAL LUXURY ANIMATED HERO PROFILE CARD
                    AnimatedVisibility(
                        visible = contentVisible,
                        enter = fadeIn(tween(420)) + slideInVertically(
                            initialOffsetY = { -40 },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 520.dp)
                                .clip(RoundedCornerShape(32.dp))
                                .border(
                                    width = 1.6.dp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            lightSecondary.copy(alpha = 0.72f),
                                            lightPrimary.copy(alpha = 0.25f),
                                            activePreset.primary.copy(alpha = 0.45f),
                                            lightPrimary.copy(alpha = 0.72f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(32.dp)
                                )
                        ) {
                            LiquidGlassCard(
                                isDark = isDark,
                                tint = if (isLinked) GlassTint.EMERALD else GlassTint.FROST,
                                shape = RoundedCornerShape(32.dp),
                                borderWidth = 0.dp,
                                customFill = activePreset.surface.copy(alpha = if (isDark) 0.76f else 0.90f),
                                testTag = "account_hero_card",
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    // Soft atmospheric radial aura inside hero card
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp)
                                    ) {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    lightPrimary.copy(alpha = if (isDark) 0.28f else 0.16f),
                                                    Color.Transparent
                                                ),
                                                center = Offset(size.width / 2f, size.height * 0.48f),
                                                radius = size.width * 0.56f
                                            ),
                                            radius = size.width * 0.56f,
                                            center = Offset(size.width / 2f, size.height * 0.48f)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        // Tap Circular Profile Picture -> Opens Photo/50-Avatars + Name & Surname + Google Naming Sheet
                                        Box(
                                            modifier = Modifier
                                                .size(128.dp)
                                                .testTag("profile_avatar_edit_trigger")
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) { showAvatarPicker = true },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Canvas(
                                                modifier = Modifier
                                                    .size(126.dp)
                                                    .scale(auraPulse)
                                            ) {
                                                drawCircle(
                                                    brush = Brush.radialGradient(
                                                        colors = listOf(
                                                            lightPrimary.copy(alpha = 0.36f),
                                                            lightSecondary.copy(alpha = 0.14f),
                                                            Color.Transparent
                                                        )
                                                    )
                                                )
                                            }

                                            Canvas(
                                                modifier = Modifier
                                                    .size(114.dp)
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
                                                    style = Stroke(width = 3.2.dp.toPx())
                                                )
                                            }

                                            ProfileAvatar(
                                                avatarChoice = avatarChoice,
                                                photoUrl = currentUser?.photoUrl,
                                                firstName = firstName,
                                                lastName = lastName,
                                                displayName = currentUser?.displayName,
                                                email = currentUser?.email,
                                                isDark = isDark,
                                                size = 102.dp,
                                                borderWidth = 2.dp,
                                                fontSize = 33.sp,
                                                customRingBrush = Brush.linearGradient(
                                                    listOf(lightSecondary, lightPrimary)
                                                )
                                            )

                                            // Edit Photo / Profile Badge
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(5.dp)
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(lightPrimary, activePreset.primary)
                                                        )
                                                    )
                                                    .border(2.dp, activePreset.surface, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CameraAlt,
                                                    contentDescription = if (isArabic) "تعديل الصورة والاسم" else "Edit Photo & Name",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(16.dp))

                                        // Full Display Name + Clickable Free / Premium Tier Badge beside username
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(
                                                space = 10.dp,
                                                alignment = Alignment.CenterHorizontally
                                            ),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = fullDisplayName,
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 23.sp,
                                                    color = textColor,
                                                    textAlign = TextAlign.Center
                                                ),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            AccountTierBadge(
                                                isPremium = isPremium,
                                                isDark = isDark,
                                                isArabic = isArabic,
                                                onClick = onOpenPremiumUpgrade
                                            )
                                        }

                                        val subIdentity = when {
                                            !currentUser?.email.isNullOrBlank() -> currentUser?.email.orEmpty()
                                            isGuestMode -> if (isArabic) "وضع الضيف" else "Guest Mode"
                                            else -> ""
                                        }
                                        if (subIdentity.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(5.dp))
                                            Text(
                                                text = subIdentity,
                                                fontSize = 12.5.sp,
                                                color = metaColor,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1B. FLUFFY CROWN VIP CARD (Non-Premium accounts only)
                    if (!isPremium) {
                        AnimatedVisibility(
                            visible = contentVisible,
                            enter = fadeIn(tween(470, delayMillis = 50)) + slideInVertically(
                                initialOffsetY = { 30 },
                                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)
                            )
                        ) {
                            LuxuryPremiumProfileCard(
                                isPremium = false,
                                isDark = isDark,
                                isArabic = isArabic,
                                isCloudLinked = isLinked,
                                ownRequest = ownPremiumRequest,
                                isSubmittingRequest = isSubmittingPremiumRequest,
                                onRequestAuth = onOpenAuthDialog,
                                onSubmitActivationRequest = onSubmitPremiumRequest,
                                onSubmitActivationRequestWithPlan = onSubmitPremiumRequestWithPlan,
                                onOpenFullDetails = onOpenPremiumUpgrade,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 520.dp)
                            )
                        }
                    }

                    val showAdminConsole = isAdminUser ||
                        AdminAccountPolicy.isAdminEmail(currentUser?.email, secondaryAdmins.map { it.email }.toSet())
                    if (showAdminConsole) {
                        var showAdminConsolePage by remember { mutableStateOf(false) }
                        val pendingRequestsCount = adminPremiumRequests.count {
                            it.parsedStatus == PremiumRequestStatus.PENDING
                        } + adminDriveRequests.count {
                            it.parsedStatus == PremiumRequestStatus.PENDING
                        } + adminCrashReports.count { !it.isResolved }

                        AnimatedVisibility(
                            visible = contentVisible,
                            enter = fadeIn(tween(500, delayMillis = 70)) + slideInVertically(
                                initialOffsetY = { 40 },
                                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)
                            )
                        ) {
                            AdminConsoleActionButton(
                                pendingCount = pendingRequestsCount,
                                totalCount = adminPremiumRequests.size + adminDriveRequests.size + adminCrashReports.size,
                                isDark = isDark,
                                isArabic = isArabic,
                                onClick = { showAdminConsolePage = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 520.dp)
                            )
                        }

                        AdminConsoleDialog(
                            visible = showAdminConsolePage,
                            requests = adminPremiumRequests,
                            reviewingUserId = reviewingRequestUserId,
                            isDark = isDark,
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
                            onDismiss = { showAdminConsolePage = false }
                        )
                    }

                    // 2. UNIFIED CLOUD & BACKUP FRAME (Google Drive + Backup & Restore + Cloud Sync Active)
                    AnimatedVisibility(
                        visible = contentVisible,
                        enter = fadeIn(tween(550, delayMillis = 110)) + slideInVertically(
                            initialOffsetY = { 55 },
                            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)
                        )
                    ) {
                        val driveTime = remember(driveBackupState.lastBackupAt) {
                            if (driveBackupState.lastBackupAt > 0L) {
                                SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
                                    .format(Date(driveBackupState.lastBackupAt))
                            } else ""
                        }
                        val driveSize = remember(driveBackupState.lastBackupSizeBytes) {
                            formatGoogleDriveSize(driveBackupState.lastBackupSizeBytes)
                        }
                        val driveNeedsAttention = driveBackupState.needsConsent || !driveBackupState.lastError.isNullOrBlank()
                        val driveEntrySubtitle = when {
                            driveBackupState.isRestoring -> tr(
                                "جاري الاستعادة من Google Drive...",
                                "Restauration depuis Google Drive...",
                                "Restoring from Google Drive...",
                                "Tririt seg Google Drive..."
                            )
                            driveBackupState.isBusy -> tr(
                                "جاري النسخ إلى Google Drive...",
                                "Sauvegarde sur Google Drive...",
                                "Backing up to Google Drive...",
                                "Asekles ɣer Google Drive..."
                            )
                            !driveBackupState.lastError.isNullOrBlank() -> driveBackupState.lastError
                            driveBackupState.needsConsent -> tr(
                                "يتطلب إذن الوصول إلى Drive",
                                "Autorisation Drive requise",
                                "Tap to grant Drive permission",
                                "Yesra tasiregt n Drive"
                            )
                            driveBackupState.lastBackupAt > 0L && driveSize.isNotBlank() ->
                                "$driveTime • $driveSize"
                            driveBackupState.lastBackupAt > 0L -> tr(
                                "آخر نسخة: $driveTime",
                                "Dernière : $driveTime",
                                "Last backup: $driveTime",
                                "Asekles aneggaru: $driveTime"
                            )
                            driveBackupState.autoBackupEnabled && driveBackupState.isAuthorized -> tr(
                                "النسخ التلقائي مفعّل • 15 GB مجانية",
                                "Sauvegarde auto active • 15 Go",
                                "Auto-backup active • 15 GB",
                                "Asekles awurman yermed"
                            )
                            else -> tr(
                                "حفظ تلقائي للملاحظات والملفات في Drive",
                                "Sauvegarde auto notes et fichiers sur Drive",
                                "Auto-backup notes & files to Drive",
                                "Asekles awurman deg Google Drive"
                            )
                        }

                        val backupStatusSubtitle = when {
                            localBackupState.isExporting -> tr(
                                "جاري تجهيز وحفظ ملف النسخة الاحتياطية...",
                                "Création et exportation du fichier...",
                                "Creating and saving backup file...",
                                "Aheggi d usekles n ufaylu..."
                            )
                            localBackupState.isImporting -> tr(
                                "جاري قراءة واستعادة البيانات...",
                                "Lecture et restauration du fichier...",
                                "Reading and restoring backup file...",
                                "Taɣuri d tririt seg ufaylu..."
                            )
                            !localBackupState.lastError.isNullOrBlank() -> localBackupState.lastError
                            localBackupState.lastBackupAt > 0L -> {
                                val t = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
                                    .format(Date(localBackupState.lastBackupAt))
                                tr(
                                    "آخر تصدير: $t",
                                    "Dernier export : $t",
                                    "Last backup: $t",
                                    "Asekles aneggaru: $t"
                                )
                            }
                            else -> tr(
                                "تصدير أو استعادة عبر ملفات الهاتف أو Drive",
                                "Exporter ou restaurer via Fichiers ou Drive",
                                "Export or restore via Phone Files or Drive",
                                "Sifeḍ neɣ err-d s yifuyla neɣ Drive"
                            )
                        }

                        val subText = if (isLinked) {
                            when (cloudSyncStatus) {
                                CloudSyncStatus.Syncing ->
                                    if (isArabic) "جاري المزامنة الفورية..." else "Syncing..."
                                is CloudSyncStatus.Synced -> {
                                    val formatted = SimpleDateFormat("HH:mm", Locale.getDefault())
                                        .format(Date(cloudSyncStatus.lastSyncAt))
                                    if (isArabic)
                                        "${cloudSyncStatus.syncedCount} ملاحظة • $formatted"
                                    else
                                        "${cloudSyncStatus.syncedCount} notes • $formatted"
                                }
                                is CloudSyncStatus.Error ->
                                    if (isArabic) cloudSyncStatus.messageAr else cloudSyncStatus.messageEn
                                CloudSyncStatus.Disconnected ->
                                    if (isArabic) "متصل بالسحابة" else "Connected"
                            }
                        } else {
                            if (isArabic) "الحفظ محلي حالياً — اضغط للربط" else "Local storage only — tap to link"
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 520.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SyncStatusActionStrip(
                                isDark = effectiveDark,
                                isOnline = isOnline,
                                isSynced = isSynced,
                                isSyncing = isSyncing,
                                syncState = syncState,
                                onRetrySync = onRetrySync,
                                isCloudSignedIn = isLinked,
                                badgeTestTag = "account_offline_unsynced_badge",
                                retryTestTag = "account_sync_retry_button"
                            )
                            LiquidGlassCard(
                                isDark = isDark,
                                tint = if (isLinked || driveBackupState.isAuthorized) GlassTint.EMERALD else GlassTint.FROST,
                                shape = RoundedCornerShape(26.dp),
                                borderWidth = 1.4.dp,
                                customFill = activePreset.surface.copy(alpha = if (isDark) 0.76f else 0.90f),
                                testTag = "account_cloud_services_card",
                                modifier = Modifier.fillMaxWidth()
                            ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Item 1: Google Drive
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 68.dp)
                                        .testTag("account_drive_backup_card")
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(bounded = true)
                                        ) { showGoogleDrivePage = true }
                                        .padding(horizontal = 18.dp, vertical = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                (if (driveNeedsAttention) amberTint else emeraldBase)
                                                    .copy(alpha = if (effectiveDark) 0.16f else 0.12f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddToDrive,
                                            contentDescription = null,
                                            tint = if (driveNeedsAttention) amberTint else emeraldTint,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Google Drive",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (driveBackupState.isBusy || driveBackupState.isRestoring) {
                                            CloudSyncStatusShimmerBar(
                                                isDark = effectiveDark,
                                                testTag = "account_drive_shimmer_placeholder",
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        } else {
                                            Text(
                                                text = driveEntrySubtitle,
                                                fontSize = 11.5.sp,
                                                color = if (driveNeedsAttention) {
                                                    amberTint
                                                } else if (driveBackupState.lastBackupAt > 0L || (driveBackupState.isAuthorized && driveBackupState.autoBackupEnabled)) {
                                                    emeraldTint
                                                } else {
                                                    metaColor
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = metaColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                HorizontalDivider(
                                    color = metaColor.copy(alpha = 0.14f),
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                )

                                // Item 2: Backup & Restore (Files / Drive)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 68.dp)
                                        .testTag("account_manual_backup_card")
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(bounded = true)
                                        ) { showBackupRestoreSheet = true }
                                        .padding(horizontal = 18.dp, vertical = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(activePreset.primary.copy(alpha = if (effectiveDark) 0.16f else 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FolderCopy,
                                            contentDescription = null,
                                            tint = activePreset.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tr(
                                                "النسخ والاستعادة (ملفات / Drive)",
                                                "Sauvegarde & Restauration (Fichiers / Drive)",
                                                "Backup & Restore (Files / Drive)",
                                                "Asekles & Tririt (Ifuyla / Drive)"
                                            ),
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = backupStatusSubtitle,
                                            fontSize = 11.5.sp,
                                            color = if (!localBackupState.lastError.isNullOrBlank()) amberTint else metaColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = metaColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                HorizontalDivider(
                                    color = metaColor.copy(alpha = 0.14f),
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                )

                                // Item 3: Cloud Sync Active / Google Not Linked
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 68.dp)
                                        .testTag("account_cloud_sync_card")
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(bounded = true)
                                        ) { showCloudSyncSheet = true }
                                        .padding(horizontal = 18.dp, vertical = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(lightPrimary.copy(alpha = 0.18f))
                                            .border(
                                                width = 1.dp,
                                                color = lightPrimary.copy(alpha = 0.40f),
                                                shape = RoundedCornerShape(14.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isLinked) Icons.Default.CloudDone else Icons.Default.GppBad,
                                            contentDescription = null,
                                            tint = lightSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isLinked) {
                                                if (isArabic) "مرتبط بالسحابة" else "Cloud Sync Active"
                                            } else {
                                                if (isArabic) "غير مرتبط بحساب Google" else "Google Not Linked"
                                            },
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (cloudSyncStatus is CloudSyncStatus.Syncing || isSyncing) {
                                            CloudSyncStatusShimmerBar(
                                                isDark = effectiveDark,
                                                testTag = "cloud_sync_shimmer_placeholder",
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        } else {
                                            Text(
                                                text = subText,
                                                fontSize = 11.5.sp,
                                                color = if (cloudSyncStatus is CloudSyncStatus.Error) roseTint else metaColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = metaColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            // Floating Liquid Glass Snackbar Feedback
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) { data ->
                LiquidGlassCard(
                    isDark = isDark,
                    tint = GlassTint.FROST,
                    shape = RoundedCornerShape(18.dp),
                    borderWidth = 1.2.dp
                ) {
                    Text(
                        text = data.visuals.message,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
            }
        }

        if (showGoogleDrivePage) {
            Dialog(
                onDismissRequest = { showGoogleDrivePage = false },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                BackHandler { showGoogleDrivePage = false }

                FrostedBackdrop(
                    isDark = effectiveDark,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("account_drive_backup_detail_page")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("account_drive_back_button")
                                    .adaptiveGlassButtonSurface(
                                        shape = CircleShape,
                                        isDark = effectiveDark,
                                        fallbackBackground = activePreset.surfaceVariant.copy(alpha = 0.72f),
                                        fallbackBorderColor = metaColor.copy(alpha = 0.25f)
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = ripple(bounded = true)
                                    ) { showGoogleDrivePage = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = tr("رجوع", "Retour", "Back", "Uɣal"),
                                    tint = textColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Google Drive",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 20.sp,
                                        color = textColor
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tr(
                                        "الحساب والسحابة",
                                        "Compte & Cloud",
                                        "Account & Cloud",
                                        "Amiḍan & Usigna"
                                    ),
                                    fontSize = 12.sp,
                                    color = metaColor
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GoogleDriveSettingsContent(
                                state = driveBackupState,
                                isDark = effectiveDark,
                                isArabic = isArabic,
                                ownDriveRequest = ownDriveAccessRequest,
                                isAdminUser = isAdminUser,
                                isSubmittingDriveRequest = isSubmittingDriveAccessRequest,
                                onRequestDriveAccess = onRequestDriveAccess,
                                onToggleAutoBackup = onToggleDriveAutoBackup,
                                onBackupNow = onBackupToDriveNow,
                                onRestoreNow = onRestoreFromDriveNow,
                                onChangeAccount = onChangeDriveAccount,
                                cardShape = RoundedCornerShape(24.dp),
                                buttonShape = CircleShape,
                                customFill = activePreset.surface.copy(alpha = if (effectiveDark) 0.80f else 0.92f),
                                pageTestTag = "account_drive_backup_detail_content",
                                switchTestTag = "account_drive_auto_backup_switch",
                                backupButtonTestTag = "drive_backup_now_button",
                                restoreButtonTestTag = "drive_backup_restore_button",
                                changeAccountButtonTestTag = "account_drive_change_account_button",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 520.dp)
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                }
            }
        }

        if (showBackupRestoreSheet) {
            Dialog(
                onDismissRequest = { showBackupRestoreSheet = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .widthIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(activePreset.surface.copy(alpha = 0.92f))
                                .border(1.dp, metaColor.copy(alpha = 0.24f), CircleShape)
                                .clickable { showBackupRestoreSheet = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isArabic) "إغلاق" else "Close",
                                tint = textColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    ManualBackupRestoreCard(
                        state = localBackupState,
                        isDark = isDark,
                        isArabic = isArabic,
                        onExportToUri = onExportManualBackup,
                        onImportFromUri = onImportManualBackup,
                        suggestedFileName = suggestedManualBackupFileName,
                        cardShape = RoundedCornerShape(26.dp),
                        cardPadding = 18.dp,
                        borderWidth = 1.4.dp,
                        customFill = activePreset.surface.copy(alpha = if (isDark) 0.92f else 0.96f),
                        usePillButtons = true,
                        cardTestTag = "account_manual_backup_detail_card",
                        exportButtonTestTag = "account_manual_backup_export_button",
                        restoreButtonTestTag = "account_manual_backup_restore_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (showCloudSyncSheet) {
            val isSyncBusy = cloudSyncStatus is CloudSyncStatus.Syncing
            Dialog(
                onDismissRequest = { showCloudSyncSheet = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .widthIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(activePreset.surface.copy(alpha = 0.92f))
                                .border(1.dp, metaColor.copy(alpha = 0.24f), CircleShape)
                                .clickable { showCloudSyncSheet = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isArabic) "إغلاق" else "Close",
                                tint = textColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .border(
                                width = 1.4.dp,
                                color = lightPrimary.copy(alpha = 0.42f),
                                shape = RoundedCornerShape(26.dp)
                            )
                            .testTag("account_cloud_sync_detail_card")
                    ) {
                        LiquidGlassCard(
                            isDark = isDark,
                            tint = if (isLinked) GlassTint.EMERALD else GlassTint.FROST,
                            shape = RoundedCornerShape(26.dp),
                            borderWidth = 0.dp,
                            customFill = activePreset.surface.copy(alpha = if (isDark) 0.92f else 0.96f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(15.dp))
                                            .background(lightPrimary.copy(alpha = 0.18f))
                                            .border(
                                                width = 1.dp,
                                                color = lightPrimary.copy(alpha = 0.40f),
                                                shape = RoundedCornerShape(15.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isLinked) Icons.Default.CloudDone else Icons.Default.GppBad,
                                            contentDescription = null,
                                            tint = lightSecondary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isLinked) {
                                                if (isArabic) "مرتبط بالسحابة" else "Cloud Sync Active"
                                            } else {
                                                if (isArabic) "غير مرتبط بحساب Google" else "Google Not Linked"
                                            },
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor
                                        )
                                        if (isSyncBusy || isSyncing) {
                                            CloudSyncStatusShimmerBar(
                                                isDark = effectiveDark,
                                                testTag = "account_cloud_sync_sheet_shimmer_placeholder",
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        } else {
                                            Text(
                                                text = if (isLinked) {
                                                    when (cloudSyncStatus) {
                                                        CloudSyncStatus.Syncing ->
                                                            if (isArabic) "جاري المزامنة الفورية..." else "Syncing..."
                                                        is CloudSyncStatus.Synced -> {
                                                            val formatted = SimpleDateFormat("HH:mm", Locale.getDefault())
                                                                .format(Date(cloudSyncStatus.lastSyncAt))
                                                            if (isArabic)
                                                                "${cloudSyncStatus.syncedCount} ملاحظة • $formatted"
                                                            else
                                                                "${cloudSyncStatus.syncedCount} notes • $formatted"
                                                        }
                                                        is CloudSyncStatus.Error ->
                                                            if (isArabic) cloudSyncStatus.messageAr else cloudSyncStatus.messageEn
                                                        CloudSyncStatus.Disconnected ->
                                                            if (isArabic) "متصل" else "Connected"
                                                    }
                                                } else {
                                                    if (isArabic) "الحفظ محلي حالياً" else "Local storage only"
                                                },
                                                fontSize = 11.5.sp,
                                                color = if (cloudSyncStatus is CloudSyncStatus.Error) roseTint else metaColor
                                            )
                                        }
                                    }
                                }

                                SyncStatusActionStrip(
                                    isDark = effectiveDark,
                                    isOnline = isOnline,
                                    isSynced = isSynced,
                                    isSyncing = isSyncing || isSyncBusy,
                                    syncState = syncState,
                                    onRetrySync = onRetrySync,
                                    isCloudSignedIn = isLinked,
                                    badgeTestTag = "account_sheet_offline_unsynced_badge",
                                    retryTestTag = "account_sheet_sync_retry_button"
                                )

                                HorizontalDivider(color = metaColor.copy(alpha = 0.16f))

                                if (!isLinked) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("firebase_auth_open_button")
                                            .clip(CircleShape)
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        roseTint.copy(alpha = if (effectiveDark) 0.22f else 0.14f),
                                                        emeraldBase.copy(alpha = if (effectiveDark) 0.22f else 0.14f)
                                                    )
                                                )
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = lightPrimary.copy(alpha = 0.45f),
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                showCloudSyncSheet = false
                                                onOpenAuthDialog()
                                            }
                                            .padding(horizontal = 14.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Login,
                                            contentDescription = null,
                                            tint = emeraldTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (isArabic) "ربط الحساب بـ Google" else "Link Google Account",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("firebase_sync_now_button")
                                                .clip(CircleShape)
                                                .background(emeraldBase.copy(alpha = if (effectiveDark) 0.18f else 0.13f))
                                                .border(1.dp, emeraldBase.copy(alpha = 0.42f), CircleShape)
                                                .clickable(enabled = !isSyncBusy, onClick = onSyncCloudNow)
                                                .padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            if (isSyncBusy) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = emeraldTint
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Sync,
                                                    contentDescription = "Sync Now",
                                                    tint = emeraldTint,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (isArabic) "مزامنة الآن" else "Sync Now",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = emeraldTint
                                            )
                                        }

                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("firebase_sign_out_button")
                                                .clip(CircleShape)
                                                .background(roseTint.copy(alpha = if (effectiveDark) 0.16f else 0.11f))
                                                .border(1.dp, roseTint.copy(alpha = 0.35f), CircleShape)
                                                .clickable {
                                                    showCloudSyncSheet = false
                                                    onSignOutFirebase()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Logout,
                                                contentDescription = "Sign Out",
                                                tint = roseTint,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (isArabic) "تسجيل الخروج" else "Sign Out",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = roseTint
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

        // Profile Picture, 50 Avatars, Name & Surname & Google Naming Sheet (Opened by tapping circular profile photo)
        AvatarPickerSheet(
            visible = showAvatarPicker,
            currentAvatarChoice = avatarChoice,
            googlePhotoUrl = currentUser?.photoUrl,
            firstName = firstName,
            lastName = lastName,
            displayName = currentUser?.displayName,
            email = currentUser?.email,
            useGoogleAccountName = useGoogleAccountName,
            isGoogleLinked = isLinked,
            statusGlowColor = lightSecondary,
            isDark = isDark,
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
    }
}
