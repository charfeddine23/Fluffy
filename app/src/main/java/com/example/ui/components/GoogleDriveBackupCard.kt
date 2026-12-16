package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.data.repository.GoogleDriveBackupUiState
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GoogleDriveBackupCard(
    state: GoogleDriveBackupUiState,
    isDark: Boolean,
    isArabic: Boolean,
    onToggleAutoBackup: (Boolean) -> Unit,
    onBackupNow: () -> Unit,
    onRestoreNow: () -> Unit,
    onChangeAccount: () -> Unit = {},
    modifier: Modifier = Modifier,
    cardShape: Shape = RoundedCornerShape(20.dp),
    cardPadding: Dp = 16.dp,
    borderWidth: Dp = 1.dp,
    customFill: Color? = null,
    usePillButtons: Boolean = false,
    cardTestTag: String = "drive_backup_card",
    switchTestTag: String = "drive_auto_backup_switch",
    backupButtonTestTag: String = "drive_backup_now_button",
    restoreButtonTestTag: String = "drive_backup_restore_button",
    changeAccountButtonTestTag: String = "drive_change_account_button"
) {
    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val textColor = activePreset.onBackground
    val metaColor = activePreset.onSurfaceVariant
    val dividerColor = metaColor.copy(alpha = 0.16f)
    val emeraldBase = if (effectiveDark) Color(0xFF10B981) else Color(0xFF059669)
    val emeraldTint = if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857)
    val amberTint = if (effectiveDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val blueTint = if (effectiveDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val appLanguage = LocalAppLanguage.current

    val formattedTime = remember(state.lastBackupAt, appLanguage) {
        if (state.lastBackupAt > 0L) {
            SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(state.lastBackupAt))
        } else {
            ""
        }
    }
    val formattedSize = remember(state.lastBackupSizeBytes) {
        formatDriveBytes(state.lastBackupSizeBytes)
    }

    val statusLine = when {
        state.isRestoring -> tr(
            "جاري استعادة النسخة من Google Drive...",
            "Restauration depuis Google Drive...",
            "Restoring backup from Google Drive...",
            "Tririt seg Google Drive..."
        )
        state.isBusy -> tr(
            "جاري رفع النسخة الاحتياطية إلى Google Drive...",
            "Sauvegarde vers Google Drive...",
            "Backing up to Google Drive...",
            "Asekles ɣer Google Drive..."
        )
        !state.lastError.isNullOrBlank() -> state.lastError
        state.needsConsent -> tr(
            "اضغط «نسخ الآن» لمنح صلاحية مجلد التطبيقات في Google Drive",
            "Appuyez sur « Sauvegarder » pour autoriser Google Drive",
            "Tap Back up Now to grant private Google Drive access",
            "Senned ɣef « Sekles » i wakken ad tefkeḍ tasiregt i Google Drive"
        )
        state.lastBackupAt > 0L && formattedSize.isNotBlank() -> tr(
            "آخر نسخة: $formattedTime • $formattedSize",
            "Dernière sauvegarde : $formattedTime • $formattedSize",
            "Last backup: $formattedTime • $formattedSize",
            "Asekles aneggaru: $formattedTime • $formattedSize"
        )
        state.lastBackupAt > 0L -> tr(
            "آخر نسخة: $formattedTime",
            "Dernière sauvegarde : $formattedTime",
            "Last backup: $formattedTime",
            "Asekles aneggaru: $formattedTime"
        )
        state.autoBackupEnabled && state.isAuthorized -> tr(
            "مساحة 15 GB مجانية",
            "Quota gratuit de 15 Go",
            "Free 15 GB quota",
            "15 GB baṭel"
        )
        else -> tr(
            "نسخ تلقائي للملاحظات والخزنة وملفات Doc Scanner في Google Drive",
            "Sauvegarde auto des notes, coffre et Doc Scanner sur Google Drive",
            "Auto-backup notes, vault & Doc Scanner files to Google Drive",
            "Asekles awurman i tizmilin, Vault d Doc Scanner deg Google Drive"
        )
    }

    val statusColor = when {
        !state.lastError.isNullOrBlank() || state.needsConsent -> amberTint
        state.lastBackupAt > 0L || (state.isAuthorized && state.autoBackupEnabled) -> emeraldTint
        else -> metaColor
    }

    val buttonShape = if (usePillButtons) CircleShape else RoundedCornerShape(14.dp)

    LiquidGlassCard(
        isDark = isDark,
        tint = if (state.isAuthorized) GlassTint.EMERALD else GlassTint.FROST,
        shape = cardShape,
        borderWidth = borderWidth,
        customFill = customFill ?: activePreset.surface.copy(alpha = if (effectiveDark) 0.76f else 0.90f),
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            (if (state.needsConsent) amberTint else emeraldBase)
                                .copy(alpha = if (effectiveDark) 0.16f else 0.12f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddToDrive,
                        contentDescription = null,
                        tint = if (state.needsConsent) amberTint else emeraldTint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Google Drive",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (state.isAuthorized && state.autoBackupEnabled) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = if (isArabic) "مفعل" else "Connected",
                                tint = emeraldTint,
                                modifier = Modifier.size(15.dp)
                            )
                        } else if (state.needsConsent) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = if (isArabic) "يتطلب إذن" else "Permission needed",
                                tint = amberTint,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Text(
                        text = statusLine,
                        fontSize = 11.5.sp,
                        color = statusColor,
                        maxLines = if (!state.lastError.isNullOrBlank()) 4 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = state.autoBackupEnabled,
                    onCheckedChange = onToggleAutoBackup,
                    enabled = !state.isBusy && !state.isRestoring,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = emeraldBase,
                        uncheckedThumbColor = metaColor,
                        uncheckedTrackColor = metaColor.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.testTag(switchTestTag)
                )
            }

            HorizontalDivider(color = dividerColor)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag(backupButtonTestTag)
                        .clip(buttonShape)
                        .background(emeraldBase.copy(alpha = if (effectiveDark) 0.16f else 0.12f))
                        .border(1.dp, emeraldBase.copy(alpha = 0.36f), buttonShape)
                        .clickable(enabled = !state.isBusy && !state.isRestoring) { onBackupNow() }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (state.isBusy && !state.isRestoring) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = emeraldTint
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Backup,
                            contentDescription = null,
                            tint = emeraldTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr(
                            "نسخ احتياطي الآن",
                            "Sauvegarder",
                            "Back up Now",
                            "Sekles tura"
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = emeraldTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag(restoreButtonTestTag)
                        .clip(buttonShape)
                        .background(blueTint.copy(alpha = if (effectiveDark) 0.16f else 0.12f))
                        .border(1.dp, blueTint.copy(alpha = 0.36f), buttonShape)
                        .clickable(enabled = !state.isBusy && !state.isRestoring) { onRestoreNow() }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (state.isRestoring) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = blueTint
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = blueTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr(
                            "استعادة من Drive",
                            "Restaurer",
                            "Restore Drive",
                            "Err-d seg Drive"
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = blueTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val linkedEmail = state.linkedAccountEmail?.trim().orEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag(changeAccountButtonTestTag)
                    .clip(buttonShape)
                    .background(metaColor.copy(alpha = if (effectiveDark) 0.12f else 0.08f))
                    .border(1.dp, metaColor.copy(alpha = 0.24f), buttonShape)
                    .clickable(enabled = !state.isBusy && !state.isRestoring) { onChangeAccount() }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (linkedEmail.isNotEmpty()) {
                        tr(
                            "تغيير الحساب ($linkedEmail)",
                            "Changer de compte ($linkedEmail)",
                            "Switch account ($linkedEmail)",
                            "Beddel amiḍan ($linkedEmail)"
                        )
                    } else {
                        tr(
                            "تغيير حساب المزامنة",
                            "Changer le compte Drive",
                            "Change Drive account",
                            "Beddel amiḍan n Drive"
                        )
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val disabledUrl = state.disabledProjectUrl?.trim().orEmpty()
            if (disabledUrl.isNotEmpty()) {
                val uriHandler = LocalUriHandler.current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("drive_enable_api_button")
                        .clip(buttonShape)
                        .background(amberTint.copy(alpha = if (effectiveDark) 0.16f else 0.12f))
                        .border(1.dp, amberTint.copy(alpha = 0.42f), buttonShape)
                        .clickable { runCatching { uriHandler.openUri(disabledUrl) } }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = amberTint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr(
                            "فتح صفحة تفعيل Drive API للمشروع",
                            "Activer Google Drive API",
                            "Enable Google Drive API",
                            "Ssermed Google Drive API"
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = amberTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatDriveBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
