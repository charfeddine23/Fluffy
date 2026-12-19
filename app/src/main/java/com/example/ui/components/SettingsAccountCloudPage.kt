package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.net.Uri
import com.example.data.model.AdminAccountEntry
import com.example.data.model.AdminAccountPolicy
import com.example.data.model.CrashReportItem
import com.example.data.model.DriveAccessRequestItem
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
import com.example.viewmodel.SyncState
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
    onOpenGoogleDrive: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onOpenCloudAuth: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onClose: () -> Unit,
    adminDriveRequests: List<DriveAccessRequestItem> = emptyList(),
    reviewingDriveRequestUserId: String? = null,
    onReviewDriveRequest: ((targetUserId: String, approve: Boolean, rejectionReason: String) -> Unit)? = null,
    onDeleteDriveRequest: ((targetUserId: String) -> Unit)? = null,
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
    onOpenAdminConsole: (() -> Unit)? = null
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

    val beaconScale: Float = if (reduceMotionEnabled) {
        1.0f
    } else {
        val profileInfinite = rememberInfiniteTransition(label = "drawer_profile_lights")
        profileInfinite.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.25f,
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

    // 1. Compact Horizontal Profile Summary Card (Full detailed editor lives in AccountProfileScreen)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        lightSecondary.copy(alpha = 0.58f),
                        lightPrimary.copy(alpha = 0.22f),
                        primaryAccent.copy(alpha = 0.36f)
                    )
                ),
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = if (isLinked) GlassTint.EMERALD else GlassTint.FROST,
            shape = RoundedCornerShape(22.dp),
            borderWidth = 0.dp,
            customFill = cardTileColor,
            testTag = "account_hero_card",
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("profile_avatar_edit_trigger")
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onShowAvatarPicker() },
                        contentAlignment = Alignment.Center
                    ) {
                        ProfileAvatar(
                            photoUrl = profilePhotoUrl,
                            firstName = profileFirstName,
                            lastName = profileLastName,
                            displayName = profileDisplayName,
                            email = profileEmail,
                            isDark = effectiveDark,
                            avatarChoice = profileAvatarChoice,
                            size = 56.dp,
                            borderWidth = 2.dp,
                            fontSize = 18.sp,
                            customRingBrush = Brush.linearGradient(
                                listOf(lightSecondary, lightPrimary)
                            )
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(lightPrimary, primaryAccent)
                                    )
                                )
                                .border(1.5.dp, activePreset.surface, CircleShape),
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
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = fullProfileName,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textColor,
                                maxLines = 1,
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
                            Text(
                                text = subIdentity,
                                fontSize = 11.5.sp,
                                color = subTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(lightPrimary.copy(alpha = 0.14f))
                            .border(1.dp, lightPrimary.copy(alpha = 0.36f), CircleShape)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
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

                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minHeight = 32.dp)
                            .clip(CircleShape)
                            .background(primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f))
                            .border(0.8.dp, primaryAccent.copy(alpha = 0.38f), CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                onClick = onOpenProfile
                            )
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                            .testTag("settings_open_full_profile_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = tr("الملف الكامل", "Profil complet", "Full Profile", "Amaɣnu ummid"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryAccent
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(14.dp)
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
        } + adminDriveRequests.count {
            it.parsedStatus == PremiumRequestStatus.PENDING
        } + adminCrashReports.count { !it.isResolved }

        Spacer(modifier = Modifier.height(14.dp))
        AdminConsoleActionButton(
            pendingCount = pendingRequestsCount,
            totalCount = adminPremiumRequests.size + adminDriveRequests.size + adminCrashReports.size,
            isDark = effectiveDark,
            isArabic = isArabic,
            onClick = {
                if (onOpenAdminConsole != null) {
                    onOpenAdminConsole()
                } else {
                    showAdminConsolePage = true
                }
            }
        )

        if (onOpenAdminConsole == null) {
            AdminConsoleDialog(
                visible = showAdminConsolePage,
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
                isPrimaryAdmin = isPrimaryAdmin || AdminAccountPolicy.isPrimaryAdminEmail(profileEmail),
                secondaryAdmins = secondaryAdmins,
                isManagingAdmins = isManagingAdmins,
                onAddSecondaryAdmin = onAddSecondaryAdmin,
                onRemoveSecondaryAdmin = onRemoveSecondaryAdmin,
                onDismiss = { showAdminConsolePage = false }
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 2. Unified Cloud & Backup Frame (Google Drive + Backup & Restore + Cloud Sync Active)
    val driveSubtitle = rememberGoogleDriveEntrySubtitle(driveBackupState = driveBackupState)
    val driveEmeraldBase = if (effectiveDark) Color(0xFF10B981) else Color(0xFF059669)
    val driveEmeraldTint = if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857)
    val driveAmberTint = if (effectiveDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val driveNeedsAttention = driveBackupState.needsConsent || !driveBackupState.lastError.isNullOrBlank()
    val driveAccentTint = if (driveNeedsAttention) driveAmberTint else driveEmeraldTint

    val backupFormattedTime = remember(localBackupState.lastBackupAt, localBackupState.lastRestoreAt) {
        val latest = maxOf(localBackupState.lastBackupAt, localBackupState.lastRestoreAt)
        if (latest > 0L) {
            SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(latest))
        } else {
            ""
        }
    }
    val backupSubtitle = when {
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
        localBackupState.lastBackupAt > 0L && localBackupState.lastBackupAt >= localBackupState.lastRestoreAt -> tr(
            "آخر تصدير: $backupFormattedTime",
            "Dernier export : $backupFormattedTime",
            "Last backup: $backupFormattedTime",
            "Asekles aneggaru: $backupFormattedTime"
        )
        localBackupState.lastRestoreAt > 0L -> tr(
            "آخر استعادة: $backupFormattedTime",
            "Dernière restauration : $backupFormattedTime",
            "Last restore: $backupFormattedTime",
            "Tririt taneggarut: $backupFormattedTime"
        )
        else -> tr(
            "تصدير أو استعادة عبر ملفات الهاتف أو Drive",
            "Exporter ou restaurer via Fichiers ou Drive",
            "Export or restore via Phone Files or Drive",
            "Sifeḍ neɣ err-d s yifuyla neɣ Drive"
        )
    }

    val syncSubtitle = rememberCloudSyncSubtitle(
        isLinked = isLinked,
        isArabic = isArabic,
        cloudSyncStatus = cloudSyncStatus
    )

    SyncStatusActionStrip(
        isDark = effectiveDark,
        isOnline = isOnline,
        isSynced = isSynced,
        isSyncing = isSyncing,
        syncState = syncState,
        onRetrySync = onRetrySync,
        isCloudSignedIn = isLinked,
        badgeTestTag = "settings_offline_unsynced_badge",
        retryTestTag = "settings_sync_retry_button",
        modifier = Modifier.padding(bottom = 10.dp)
    )

    LiquidGlassCard(
        isDark = effectiveDark,
        tint = if (isLinked || driveBackupState.isAuthorized) GlassTint.EMERALD else GlassTint.FROST,
        shape = RoundedCornerShape(22.dp),
        borderWidth = 1.1.dp,
        customFill = cardTileColor,
        testTag = "settings_account_cloud_services_card",
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Item 1: Google Drive (opens dedicated Google Drive page)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .testTag("settings_drive_backup_card")
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true)
                    ) { onOpenGoogleDrive() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            (if (driveNeedsAttention) driveAmberTint else driveEmeraldBase)
                                .copy(alpha = if (effectiveDark) 0.16f else 0.12f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddToDrive,
                        contentDescription = null,
                        tint = driveAccentTint,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Google Drive",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (driveBackupState.isBusy || driveBackupState.isRestoring) {
                        CloudSyncStatusShimmerBar(
                            isDark = effectiveDark,
                            testTag = "settings_drive_shimmer_placeholder",
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else {
                        Text(
                            text = driveSubtitle,
                            fontSize = 11.5.sp,
                            color = if (driveNeedsAttention) {
                                driveAmberTint
                            } else if (driveBackupState.lastBackupAt > 0L || (driveBackupState.isAuthorized && driveBackupState.autoBackupEnabled)) {
                                driveEmeraldTint
                            } else {
                                subTextColor
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = subTextColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            HorizontalDivider(
                color = dividerColor,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            // Item 2: Backup & Restore (Files / Drive)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .testTag("settings_manual_backup_card")
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true)
                    ) { onOpenBackupRestore() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderCopy,
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(21.dp)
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
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = backupSubtitle,
                        fontSize = 11.5.sp,
                        color = if (!localBackupState.lastError.isNullOrBlank()) {
                            driveAmberTint
                        } else {
                            subTextColor
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = subTextColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            HorizontalDivider(
                color = dividerColor,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            // Item 3: Cloud Sync Active / Google Not Linked
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .testTag("settings_cloud_sync_card")
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true)
                    ) { onOpenCloudSync() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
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
                            text = syncSubtitle,
                            fontSize = 11.5.sp,
                            color = if (cloudSyncStatus is CloudSyncStatus.Error) Color(0xFFF43F5E) else subTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = subTextColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun SettingsGoogleDriveSubPage(
    effectiveDark: Boolean,
    isArabic: Boolean,
    driveBackupState: GoogleDriveBackupUiState,
    cardTileColor: Color,
    ownDriveRequest: DriveAccessRequestItem? = null,
    isAdminUser: Boolean = false,
    isSubmittingDriveRequest: Boolean = false,
    onRequestDriveAccess: (String) -> Unit = {},
    onToggleDriveAutoBackup: (Boolean) -> Unit,
    onBackupToDriveNow: () -> Unit,
    onRestoreFromDriveNow: () -> Unit,
    onChangeDriveAccount: () -> Unit
) {
    GoogleDriveSettingsContent(
        state = driveBackupState,
        isDark = effectiveDark,
        isArabic = isArabic,
        ownDriveRequest = ownDriveRequest,
        isAdminUser = isAdminUser,
        isSubmittingDriveRequest = isSubmittingDriveRequest,
        onRequestDriveAccess = onRequestDriveAccess,
        onToggleAutoBackup = onToggleDriveAutoBackup,
        onBackupNow = onBackupToDriveNow,
        onRestoreNow = onRestoreFromDriveNow,
        onChangeAccount = onChangeDriveAccount,
        cardShape = RoundedCornerShape(20.dp),
        buttonShape = RoundedCornerShape(14.dp),
        customFill = cardTileColor,
        pageTestTag = "settings_drive_backup_detail_page",
        switchTestTag = "settings_drive_auto_backup_switch",
        backupButtonTestTag = "settings_drive_backup_now",
        restoreButtonTestTag = "settings_drive_backup_restore",
        changeAccountButtonTestTag = "settings_drive_change_account_button",
        lastBackupTimeTestTag = "settings_drive_last_backup_time",
        lastBackupSizeTestTag = "settings_drive_last_backup_size"
    )
}

@Composable
private fun rememberGoogleDriveEntrySubtitle(
    driveBackupState: GoogleDriveBackupUiState
): String {
    val formattedTime = remember(driveBackupState.lastBackupAt) {
        if (driveBackupState.lastBackupAt > 0L) {
            SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
                .format(Date(driveBackupState.lastBackupAt))
        } else {
            ""
        }
    }
    val formattedSize = remember(driveBackupState.lastBackupSizeBytes) {
        formatGoogleDriveSize(driveBackupState.lastBackupSizeBytes)
    }
    return when {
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
        driveBackupState.lastBackupAt > 0L && formattedSize.isNotBlank() -> tr(
            "آخر نسخة: $formattedTime • $formattedSize",
            "Dernière : $formattedTime • $formattedSize",
            "$formattedTime • $formattedSize",
            "$formattedTime • $formattedSize"
        )
        driveBackupState.lastBackupAt > 0L -> tr(
            "آخر نسخة: $formattedTime",
            "Dernière : $formattedTime",
            "Last backup: $formattedTime",
            "Asekles aneggaru: $formattedTime"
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
}

@Composable
internal fun SettingsBackupRestoreSubPage(
    effectiveDark: Boolean,
    isArabic: Boolean,
    localBackupState: LocalFileBackupUiState,
    cardTileColor: Color,
    primaryAccent: Color,
    textColor: Color,
    subTextColor: Color,
    onExportManualBackup: (Uri) -> Unit,
    onImportManualBackup: (Uri) -> Unit,
    suggestedManualBackupFileName: () -> String
) {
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
        cardTestTag = "settings_backup_restore_detail_card",
        exportButtonTestTag = "settings_manual_backup_export",
        restoreButtonTestTag = "settings_manual_backup_restore"
    )

    Spacer(modifier = Modifier.height(14.dp))

    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(18.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = primaryAccent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tr(
                        "نسخ احتياطي محمول بالكامل",
                        "Sauvegarde portable complète",
                        "Portable Full Backup",
                        "Asekles ummid yetteddun"
                    ),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
                Text(
                    text = tr(
                        "يحفظ ملف النسخة الاحتياطية (.json) كل الملاحظات، المجلدات، الوسوم، والملفات الصوتية المرفقة لسهولة النقل بين الأجهزة.",
                        "Le fichier .json inclut toutes vos notes, dossiers et étiquettes pour un transfert facile entre appareils.",
                        "The .json backup includes all notes, folders, tags, and checklists for easy transfer across devices or Drive.",
                        "Afaylu .json yesseklas akk tira, ikaramen, d ticraḍ iwakken ad ten-tawiḍ gar yibenkan."
                    ),
                    fontSize = 11.5.sp,
                    color = subTextColor,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
internal fun SettingsCloudSyncSubPage(
    effectiveDark: Boolean,
    isArabic: Boolean,
    isCloudSignedIn: Boolean,
    cloudSyncStatus: CloudSyncStatus,
    profileEmail: String?,
    cardTileColor: Color,
    dividerColor: Color,
    textColor: Color,
    subTextColor: Color,
    onOpenCloudAuth: () -> Unit,
    onSyncCloudNow: () -> Unit,
    onSignOutFirebase: () -> Unit,
    onClose: () -> Unit,
    isOnline: Boolean = true,
    isSynced: Boolean = true,
    isSyncing: Boolean = false,
    syncState: SyncState = SyncState.IDLE,
    onRetrySync: (() -> Unit)? = null
) {
    val isLinked = isCloudSignedIn
    val isSyncBusy = cloudSyncStatus is CloudSyncStatus.Syncing
    val lightPrimary = if (isLinked) Color(0xFF10B981) else Color(0xFFEF4444)
    val lightSecondary = if (isLinked) Color(0xFF34D399) else Color(0xFFF43F5E)
    val syncSubtitle = rememberCloudSyncSubtitle(
        isLinked = isLinked,
        isArabic = isArabic,
        cloudSyncStatus = cloudSyncStatus
    )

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
                .testTag("settings_cloud_sync_detail_card")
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
                        if (isSyncBusy || isSyncing) {
                            CloudSyncStatusShimmerBar(
                                isDark = effectiveDark,
                                testTag = "settings_cloud_sync_subpage_shimmer_placeholder",
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        } else {
                            Text(
                                text = syncSubtitle,
                                fontSize = 11.5.sp,
                                color = if (cloudSyncStatus is CloudSyncStatus.Error) Color(0xFFF43F5E) else subTextColor
                            )
                        }
                        if (isLinked && !profileEmail.isNullOrBlank()) {
                            Text(
                                text = profileEmail,
                                fontSize = 11.sp,
                                color = lightSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                    badgeTestTag = "settings_subpage_offline_unsynced_badge",
                    retryTestTag = "settings_subpage_sync_retry_button"
                )

                HorizontalDivider(color = dividerColor)

                if (!isLinked) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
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
                                .defaultMinSize(minHeight = 48.dp)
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
                                .defaultMinSize(minHeight = 48.dp)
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

    Spacer(modifier = Modifier.height(14.dp))

    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(18.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = lightSecondary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isLinked) {
                        tr(
                            "مزامنة فورية عبر الأجهزة",
                            "Synchronisation en temps réel",
                            "Real-time Cross-Device Sync",
                            "Amtawi usrid gar yibenkan"
                        )
                    } else {
                        tr(
                            "الحفظ المحلي فقط",
                            "Stockage local uniquement",
                            "Local-Only Storage",
                            "Aḥraz adigan kan"
                        )
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
                Text(
                    text = if (isLinked) {
                        tr(
                            "تتم مزامنة ملاحظاتك وتعديلاتك تلقائياً مع حسابك المرتبط عند توفر الإنترنت.",
                            "Vos notes sont synchronisées automatiquement avec votre compte lié dès qu'une connexion est disponible.",
                            "Your notes and edits stay synced automatically with your linked Google account across devices.",
                            "Tira-inek ad ttwaḥrazent s wudem awurman deg umiḍan-inek yeqqnen."
                        )
                    } else {
                        tr(
                            "اربط حسابك بـ Google للوصول إلى ملاحظاتك من أي جهاز وحمايتها من الضياع.",
                            "Liez votre compte Google pour accéder à vos notes depuis n'importe quel appareil.",
                            "Link your Google account to sync notes securely across devices and avoid losing data.",
                            "Qqen amiḍan-ik Google iwakken ad tafeḍ tira-inek deg yibenkan merra."
                        )
                    },
                    fontSize = 11.5.sp,
                    color = subTextColor,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
private fun rememberCloudSyncSubtitle(
    isLinked: Boolean,
    isArabic: Boolean,
    cloudSyncStatus: CloudSyncStatus
): String {
    return if (isLinked) {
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
            "الحفظ محلي حالياً — اضغط للربط",
            "Stockage local — appuyez pour lier",
            "Local storage only — tap to link",
            "Aḥraz adigan kan — sit iwakken ad teqqneḍ"
        )
    }
}

@Composable
internal fun SettingsProfileSubPage(
    effectiveDark: Boolean,
    isArabic: Boolean,
    isCloudSignedIn: Boolean,
    isGuestMode: Boolean,
    isPremium: Boolean,
    profileDisplayName: String?,
    profileEmail: String?,
    profilePhotoUrl: String?,
    profileAvatarChoice: String,
    profileFirstName: String,
    profileLastName: String,
    useGoogleAccountName: Boolean,
    activePreset: AppThemePreset,
    cardTileColor: Color,
    dividerColor: Color,
    primaryAccent: Color,
    textColor: Color,
    subTextColor: Color,
    onShowAvatarPicker: () -> Unit,
    onUpdateProfileName: (firstName: String, lastName: String) -> Unit,
    onToggleUseGoogleAccountName: (Boolean) -> Unit,
    onOpenPremiumVip: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onOpenCloudAuth: () -> Unit,
    onSignOutFirebase: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    var firstNameInput by remember(profileFirstName) { mutableStateOf(profileFirstName) }
    var lastNameInput by remember(profileLastName) { mutableStateOf(profileLastName) }
    var savedNotice by remember { mutableStateOf(false) }

    val statusColor = if (isCloudSignedIn) Color(0xFF10B981) else Color(0xFFEF4444)
    val effectiveName = remember(
        profileFirstName,
        profileLastName,
        useGoogleAccountName,
        profileDisplayName,
        isCloudSignedIn,
        isArabic
    ) {
        val googleName = profileDisplayName?.trim().orEmpty()
        val customName = listOf(profileFirstName.trim(), profileLastName.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
        when {
            useGoogleAccountName && googleName.isNotBlank() -> googleName
            customName.isNotBlank() -> customName
            googleName.isNotBlank() -> googleName
            isCloudSignedIn -> if (isArabic) "مستخدم Fluffy" else "Fluffy User"
            else -> if (isArabic) "مستخدم ضيف" else "Guest User"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_profile_subpage"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = if (isCloudSignedIn) GlassTint.EMERALD else GlassTint.FROST,
            shape = RoundedCornerShape(22.dp),
            borderWidth = 1.dp,
            customFill = cardTileColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .testTag("drawer_profile_avatar_edit")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onShowAvatarPicker() },
                    contentAlignment = Alignment.Center
                ) {
                    ProfileAvatar(
                        photoUrl = profilePhotoUrl,
                        firstName = profileFirstName,
                        lastName = profileLastName,
                        displayName = profileDisplayName,
                        email = profileEmail,
                        isDark = effectiveDark,
                        avatarChoice = profileAvatarChoice,
                        size = 80.dp,
                        borderWidth = 2.5.dp,
                        fontSize = 24.sp,
                        customRingBrush = Brush.linearGradient(listOf(statusColor, primaryAccent))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(statusColor, primaryAccent)))
                            .border(2.dp, activePreset.surface, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = tr("تغيير الصورة", "Changer la photo", "Change Photo", "Beddel tugna"),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = effectiveName,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AccountTierBadge(
                        isPremium = isPremium,
                        isDark = effectiveDark,
                        isArabic = isArabic,
                        onClick = onOpenPremiumVip
                    )
                }

                Text(
                    text = when {
                        !profileEmail.isNullOrBlank() -> profileEmail
                        isGuestMode -> tr("وضع الضيف (محلي فقط)", "Mode invité (local)", "Guest Mode (Local only)", "Askar n inebgi")
                        else -> tr("غير مرتبط بحساب Google", "Compte Google non lié", "Not linked to Google", "Ur yeqqin ara")
                    },
                    fontSize = 12.sp,
                    color = subTextColor,
                    textAlign = TextAlign.Center
                )
            }
        }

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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = tr("الاسم الشخصي", "Nom personnel", "Personal Name", "Isem"),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )

                if (isCloudSignedIn && !profileDisplayName.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("استخدام اسم Google", "Utiliser le nom Google", "Use Google name", "Seqdec isem Google"),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )
                            Text(
                                text = profileDisplayName,
                                fontSize = 11.sp,
                                color = subTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = useGoogleAccountName,
                            onCheckedChange = onToggleUseGoogleAccountName,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = primaryAccent
                            )
                        )
                    }
                    HorizontalDivider(color = dividerColor)
                }

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = primaryAccent,
                    unfocusedBorderColor = dividerColor,
                    focusedTextColor = textColor,
                    unfocusedTextColor = textColor,
                    focusedLabelColor = primaryAccent,
                    unfocusedLabelColor = subTextColor
                )

                OutlinedTextField(
                    value = firstNameInput,
                    onValueChange = {
                        firstNameInput = it
                        savedNotice = false
                    },
                    label = { Text(tr("الاسم الأول", "Prénom", "First Name", "Isem amenzu")) },
                    singleLine = true,
                    enabled = !useGoogleAccountName || !isCloudSignedIn,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_profile_first_name_input")
                )

                OutlinedTextField(
                    value = lastNameInput,
                    onValueChange = {
                        lastNameInput = it
                        savedNotice = false
                    },
                    label = { Text(tr("اللقب", "Nom", "Last Name", "Aɣar")) },
                    singleLine = true,
                    enabled = !useGoogleAccountName || !isCloudSignedIn,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_profile_last_name_input")
                )

                Button(
                    onClick = {
                        onUpdateProfileName(firstNameInput.trim(), lastNameInput.trim())
                        savedNotice = true
                    },
                    enabled = !useGoogleAccountName || !isCloudSignedIn,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = primaryAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("drawer_profile_save_name_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (savedNotice) {
                            tr("تم الحفظ", "Enregistré", "Saved", "Yettwasekles")
                        } else {
                            tr("حفظ الاسم", "Enregistrer", "Save Name", "Sekles isem")
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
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
                    icon = Icons.Rounded.WorkspacePremium,
                    iconTint = Color(0xFFF59E0B),
                    title = "Fluffy Crown VIP",
                    subtitle = if (isPremium) {
                        tr("العضوية مفعّلة", "Membre actif", "VIP Membership Active", "Yermed")
                    } else {
                        tr("ترقية إلى الباقة الملكية", "Passer à VIP", "Upgrade to VIP", "Ali ɣer VIP")
                    },
                    badgeCount = 0,
                    textColor = textColor,
                    subTextColor = subTextColor,
                    testTag = "drawer_profile_open_vip_btn",
                    onClick = onOpenPremiumVip
                )
                HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                CalmNavigationRow(
                    icon = Icons.Rounded.Sync,
                    iconTint = statusColor,
                    title = tr("المزامنة السحابية", "Synchronisation Cloud", "Cloud Sync", "Amtawi n usigna"),
                    subtitle = if (isCloudSignedIn) {
                        tr("مرتبط بالسحابة", "Lié au cloud", "Connected to Cloud", "Yeqqen")
                    } else {
                        tr("ربط حساب Google", "Lier un compte Google", "Link Google Account", "Qqen Google")
                    },
                    badgeCount = 0,
                    textColor = textColor,
                    subTextColor = subTextColor,
                    testTag = "drawer_profile_open_sync_btn",
                    onClick = onOpenCloudSync
                )
            }
        }

        if (!isCloudSignedIn) {
            Button(
                onClick = {
                    onCloseDrawer()
                    onOpenCloudAuth()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("drawer_profile_link_google_btn")
            ) {
                Icon(imageVector = Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tr("ربط حساب Google", "Lier Google", "Link Google Account", "Qqen Google"),
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Button(
                onClick = {
                    onCloseDrawer()
                    onSignOutFirebase()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFF43F5E).copy(alpha = 0.16f),
                    contentColor = Color(0xFFF43F5E)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("drawer_profile_sign_out_btn")
            ) {
                Icon(imageVector = Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tr("تسجيل الخروج", "Déconnexion", "Sign Out", "Ffeɣ"),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

