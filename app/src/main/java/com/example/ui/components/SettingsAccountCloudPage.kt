package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.net.Uri
import com.example.data.model.AdminAccountEntry
import com.example.data.model.AdminAccountPolicy
import com.example.data.model.GlassTint
import com.example.data.model.PremiumPlanDuration
import com.example.data.model.PremiumRequestItem
import com.example.data.model.PremiumRequestStatus
import com.example.data.repository.CloudSyncStatus
import com.example.data.repository.GoogleDriveBackupUiState
import com.example.data.repository.LocalFileBackupUiState
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SettingsAccountCloudPage(
    effectiveDark: Boolean,
    isArabic: Boolean,
    reduceMotionEnabled: Boolean,
    isCloudSignedIn: Boolean,
    isGuestMode: Boolean,
    isPremium: Boolean,
    ownPremiumRequest: PremiumRequestItem?,
    isSubmittingPremiumRequest: Boolean,
    isAdminUser: Boolean,
    isPrimaryAdmin: Boolean,
    adminPremiumRequests: List<PremiumRequestItem>,
    reviewingRequestUserId: String?,
    secondaryAdmins: List<AdminAccountEntry>,
    isManagingAdmins: Boolean,
    cloudSyncStatus: CloudSyncStatus,
    profileDisplayName: String?,
    profileEmail: String?,
    profilePhotoUrl: String?,
    profileAvatarChoice: String,
    profileFirstName: String,
    profileLastName: String,
    useGoogleAccountName: Boolean,
    driveBackupState: GoogleDriveBackupUiState,
    localBackupState: LocalFileBackupUiState,
    activePreset: AppThemePreset,
    cardTileColor: Color,
    dividerColor: Color,
    primaryAccent: Color,
    textColor: Color,
    subTextColor: Color,
    onShowAvatarPicker: () -> Unit,
    onOpenPremiumUpgrade: () -> Unit,
    onSubmitPremiumRequest: (String) -> Unit,
    onSubmitPremiumRequestWithPlan: ((note: String, plan: PremiumPlanDuration) -> Unit)?,
    onReviewPremiumRequest: (targetUserId: String, approve: Boolean) -> Unit,
    onReviewPremiumRequestDetailed: ((targetUserId: String, approve: Boolean, rejectionReason: String, planDuration: PremiumPlanDuration) -> Unit)?,
    onDeletePremiumRequest: ((targetUserId: String) -> Unit)?,
    onAddSecondaryAdmin: (String) -> Unit,
    onRemoveSecondaryAdmin: (String) -> Unit,
    onToggleDriveAutoBackup: (Boolean) -> Unit,
    onBackupToDriveNow: () -> Unit,
    onRestoreFromDriveNow: () -> Unit,
    onChangeDriveAccount: () -> Unit,
    onExportManualBackup: (Uri) -> Unit,
    onImportManualBackup: (Uri) -> Unit,
    suggestedManualBackupFileName: () -> String,
    onOpenCloudAuth: () -> Unit,
    onSyncCloudNow: () -> Unit,
    onSignOutFirebase: () -> Unit,
    onClose: () -> Unit
) {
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

    val haloRotation: Float
    val auraPulse: Float
    val beaconScale: Float
    if (reduceMotionEnabled) {
        haloRotation = 0f
        auraPulse = 0.94f
        beaconScale = 1.0f
    } else {
        val profileInfinite = rememberInfiniteTransition(label = "drawer_profile_lights")
        haloRotation = profileInfinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "drawer_halo_rotation"
        ).value
        auraPulse = profileInfinite.animateFloat(
            initialValue = 0.80f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "drawer_aura_pulse"
        ).value
        beaconScale = profileInfinite.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "drawer_beacon_scale"
        ).value
    }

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

    // 1. Unified Profile Hero Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("الملف الشخصي", "Profil", "Profile", "Amaɣnu"),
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

                    Box(
                        modifier = Modifier
                            .size(102.dp)
                            .testTag("profile_avatar_edit_trigger")
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onShowAvatarPicker() },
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
                }
            }
        }
    }

    if (!isPremium) {
        Spacer(modifier = Modifier.height(14.dp))

        LuxuryPremiumProfileCard(
            isPremium = false,
            isDark = effectiveDark,
            isArabic = isArabic,
            isCloudLinked = isLinked,
            ownRequest = ownPremiumRequest,
            isSubmittingRequest = isSubmittingPremiumRequest,
            onRequestAuth = {
                onClose()
                onOpenCloudAuth()
            },
            onSubmitActivationRequest = onSubmitPremiumRequest,
            onSubmitActivationRequestWithPlan = onSubmitPremiumRequestWithPlan,
            onOpenFullDetails = onOpenPremiumUpgrade
        )
    }

    val showAdminConsoleButton = isAdminUser ||
        AdminAccountPolicy.isAdminEmail(profileEmail, secondaryAdmins.map { it.email }.toSet())
    if (showAdminConsoleButton) {
        var showAdminConsolePage by remember { mutableStateOf(false) }
        val pendingRequestsCount = adminPremiumRequests.count {
            it.parsedStatus == PremiumRequestStatus.PENDING
        }

        Spacer(modifier = Modifier.height(14.dp))
        AdminConsoleActionButton(
            pendingCount = pendingRequestsCount,
            totalCount = adminPremiumRequests.size,
            isDark = effectiveDark,
            isArabic = isArabic,
            onClick = { showAdminConsolePage = true }
        )

        AdminConsoleDialog(
            visible = showAdminConsolePage,
            requests = adminPremiumRequests,
            reviewingUserId = reviewingRequestUserId,
            isDark = effectiveDark,
            isArabic = isArabic,
            onReviewRequest = onReviewPremiumRequest,
            onReviewRequestDetailed = onReviewPremiumRequestDetailed,
            onDeleteRequest = onDeletePremiumRequest,
            isPrimaryAdmin = isPrimaryAdmin || AdminAccountPolicy.isPrimaryAdminEmail(profileEmail),
            secondaryAdmins = secondaryAdmins,
            isManagingAdmins = isManagingAdmins,
            onAddSecondaryAdmin = onAddSecondaryAdmin,
            onRemoveSecondaryAdmin = onRemoveSecondaryAdmin,
            onDismiss = { showAdminConsolePage = false }
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 2. Google Drive Auto Backup Card (appDataFolder)
    GoogleDriveBackupCard(
        state = driveBackupState,
        isDark = effectiveDark,
        isArabic = isArabic,
        onToggleAutoBackup = onToggleDriveAutoBackup,
        onBackupNow = onBackupToDriveNow,
        onRestoreNow = onRestoreFromDriveNow,
        onChangeAccount = onChangeDriveAccount,
        cardShape = RoundedCornerShape(20.dp),
        cardPadding = 16.dp,
        borderWidth = 1.dp,
        customFill = cardTileColor,
        usePillButtons = false,
        cardTestTag = "settings_drive_backup_card",
        switchTestTag = "settings_drive_auto_backup_switch",
        backupButtonTestTag = "settings_drive_backup_now",
        restoreButtonTestTag = "settings_drive_backup_restore",
        changeAccountButtonTestTag = "settings_drive_change_account_button"
    )

    Spacer(modifier = Modifier.height(14.dp))

    // 2B. Traditional Manual Backup & Restore (.json via Device Files or Google Drive picker)
    ManualBackupRestoreCard(
        state = localBackupState,
        isDark = effectiveDark,
        isArabic = isArabic,
        onExportToUri = onExportManualBackup,
        onImportFromUri = onImportManualBackup,
        suggestedFileName = suggestedManualBackupFileName,
        cardShape = RoundedCornerShape(20.dp),
        cardPadding = 16.dp,
        borderWidth = 1.dp,
        customFill = cardTileColor,
        usePillButtons = false,
        cardTestTag = "settings_manual_backup_card",
        exportButtonTestTag = "settings_manual_backup_export",
        restoreButtonTestTag = "settings_manual_backup_restore"
    )

    Spacer(modifier = Modifier.height(14.dp))

    // 3. Cloud Sync & Link Account Card (Bottom of Account & Cloud Container)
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
                                .adaptiveGlassButtonSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    isDark = effectiveDark,
                                    accentTint = Color(0xFF10B981),
                                    fallbackBackground = Color(0xFF10B981).copy(alpha = 0.16f),
                                    fallbackBorderColor = Color(0xFF10B981).copy(alpha = 0.40f)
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
                                .adaptiveGlassButtonSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    isDark = effectiveDark,
                                    accentTint = Color(0xFFF43F5E),
                                    fallbackBackground = Color(0xFFF43F5E).copy(alpha = 0.15f),
                                    fallbackBorderColor = Color(0xFFF43F5E).copy(alpha = 0.35f)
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
}
