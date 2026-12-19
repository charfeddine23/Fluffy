package com.example.ui.components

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
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.model.GlassTint
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.tr

internal enum class SettingsPage {
    ROOT,
    ACCOUNT_CLOUD,
    GOOGLE_DRIVE,
    BACKUP_RESTORE,
    CLOUD_SYNC,
    ADMIN_CONSOLE,
    PREMIUM_VIP,
    PROFILE,
    TRASH,
    ARCHIVE,
    INSIGHTS,
    APPEARANCE,
    THEMES,
    FAB_MENU_DESIGN,
    FONT_SELECTION,
    SECURITY,
    LANGUAGE
}

@Composable
internal fun SettingsRootPage(
    effectiveDark: Boolean,
    isArabic: Boolean,
    isCloudSignedIn: Boolean,
    isBiometricEnabled: Boolean,
    isCheckingUpdates: Boolean,
    hasPendingUpdate: Boolean,
    pendingAdminRequestsCount: Int,
    trashedCount: Int,
    archivedCount: Int,
    profileAvatarChoice: String,
    profilePhotoUrl: String?,
    profileFirstName: String,
    profileLastName: String,
    profileDisplayName: String?,
    profileEmail: String?,
    currentPreset: AppThemePreset,
    currentLanguage: AppLanguage,
    lastUpdatedText: String,
    cardTileColor: Color,
    dividerColor: Color,
    primaryAccent: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    textColor: Color,
    subTextColor: Color,
    onNavigateToPage: (SettingsPage) -> Unit,
    onClose: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenStats: () -> Unit,
    onCheckForUpdates: () -> Unit
) {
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
                    onNavigateToPage(SettingsPage.ACCOUNT_CLOUD)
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
                        text = tr("الحساب والسحابة", "Compte & Cloud", "Account & Cloud", "Amiḍan & Usigna"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                    Text(
                        text = if (isCloudSignedIn) {
                            tr("مرتبط بالسحابة", "Sync cloud active", "Cloud Sync Active", "Amtawi n usigna yermed")
                        } else {
                            tr(
                                "الملف الشخصي والنسخ الاحتياطي في Drive",
                                "Profil et sauvegarde Google Drive",
                                "Sync, Profile & Drive Backup",
                                "Amaɣnu & Usekles n Google Drive"
                            )
                        },
                        fontSize = 11.5.sp,
                        color = if (isCloudSignedIn) Color(0xFF10B981) else subTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (pendingAdminRequestsCount > 0) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF59E0B).copy(alpha = 0.22f))
                            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.65f), CircleShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                            .testTag("settings_admin_pending_badge"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (pendingAdminRequestsCount > 99) "99+" else pendingAdminRequestsCount.toString(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFF59E0B)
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
            CalmNavigationRow(
                icon = Icons.Rounded.DeleteOutline,
                iconTint = tertiaryAccent,
                title = tr("سلة المهملات", "Corbeille", "Trash", "Taqecwalt"),
                subtitle = tr(
                    "تحذف تلقائياً خلال 30 يوماً",
                    "Suppression auto sous 30 jours",
                    "Auto-deleted in 30 days",
                    "Tukksa tawurmant deg 30 wussan"
                ),
                badgeCount = trashedCount,
                textColor = textColor,
                subTextColor = subTextColor,
                testTag = "settings_trash_button",
                onClick = {
                    onNavigateToPage(SettingsPage.TRASH)
                }
            )

            HorizontalDivider(
                color = dividerColor,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            CalmNavigationRow(
                icon = Icons.Rounded.Archive,
                iconTint = primaryAccent,
                title = tr("الأرشيف", "Archives", "Archives", "Aɣbar"),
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
                    onNavigateToPage(SettingsPage.ARCHIVE)
                }
            )

            HorizontalDivider(
                color = dividerColor,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            CalmNavigationRow(
                icon = Icons.Rounded.Palette,
                iconTint = secondaryAccent,
                title = tr("المظهر", "Apparence", "Appearance", "Timeẓri"),
                subtitle = currentPreset.name,
                badgeCount = 0,
                textColor = textColor,
                subTextColor = subTextColor,
                testTag = "settings_appearance_button",
                onClick = { onNavigateToPage(SettingsPage.APPEARANCE) }
            )

            HorizontalDivider(
                color = dividerColor,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            CalmNavigationRow(
                icon = Icons.Rounded.Security,
                iconTint = primaryAccent,
                title = tr("الأمان", "Sécurité", "Security", "Taɣellist"),
                subtitle = if (isBiometricEnabled) {
                    tr("قفل البصمة • مفعّل", "Verrouillage • Activé", "Biometric Lock • Enabled", "Asekkeṛ • Yermed")
                } else {
                    tr("قفل البصمة • متوقف", "Verrouillage • Désactivé", "Biometric Lock • Off", "Asekkeṛ • Yensa")
                },
                badgeCount = 0,
                textColor = textColor,
                subTextColor = subTextColor,
                testTag = "settings_security_button",
                onClick = { onNavigateToPage(SettingsPage.SECURITY) }
            )
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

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
        Column(modifier = Modifier.fillMaxWidth()) {
            CalmNavigationRow(
                icon = Icons.Rounded.Insights,
                iconTint = secondaryAccent,
                title = "Insights",
                subtitle = tr(
                    "إحصائيات وتحليلات الملاحظات",
                    "Statistiques et analyses",
                    "Fluffy Insights & analytics",
                    "Tidaddanin n tira"
                ),
                badgeCount = 0,
                textColor = textColor,
                subTextColor = subTextColor,
                testTag = "settings_insights_button",
                onClick = {
                    onNavigateToPage(SettingsPage.INSIGHTS)
                }
            )

            HorizontalDivider(
                color = dividerColor,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            CalmNavigationRow(
                icon = Icons.Rounded.Language,
                iconTint = primaryAccent,
                title = tr("اللغة", "Langue", "Language", "Tutlayt"),
                subtitle = currentLanguage.nativeName,
                badgeCount = 0,
                textColor = textColor,
                subTextColor = subTextColor,
                testTag = "settings_language_button",
                onClick = { onNavigateToPage(SettingsPage.LANGUAGE) }
            )
        }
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
                        contentDescription = tr("التحقق من التحديثات", "Mises à jour", "Check for Updates", "Senqed ileqman"),
                        tint = primaryAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("التحقق من التحديثات", "Mises à jour", "Check for Updates", "Senqed ileqman"),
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

@Composable
internal fun CalmSectionLabel(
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
internal fun CalmNavigationRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeCount: Int,
    textColor: Color,
    subTextColor: Color,
    testTag: String = "",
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
