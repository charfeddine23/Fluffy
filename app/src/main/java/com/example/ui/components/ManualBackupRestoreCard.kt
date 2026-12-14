package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.RestorePage
import androidx.compose.material.icons.rounded.UploadFile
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.data.repository.LocalFileBackupUiState
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import com.example.utils.AppLockSuppression
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ManualBackupRestoreCard(
    state: LocalFileBackupUiState,
    isDark: Boolean,
    isArabic: Boolean,
    onExportToUri: (Uri) -> Unit,
    onImportFromUri: (Uri) -> Unit,
    suggestedFileName: () -> String = { "Fluffy_Backup.json" },
    modifier: Modifier = Modifier,
    cardShape: Shape = RoundedCornerShape(20.dp),
    cardPadding: Dp = 16.dp,
    borderWidth: Dp = 1.dp,
    customFill: Color? = null,
    usePillButtons: Boolean = false,
    cardTestTag: String = "manual_backup_card",
    exportButtonTestTag: String = "manual_backup_export_button",
    restoreButtonTestTag: String = "manual_backup_restore_button"
) {
    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val textColor = activePreset.onBackground
    val metaColor = activePreset.onSurfaceVariant
    val dividerColor = metaColor.copy(alpha = 0.16f)
    val emeraldBase = if (effectiveDark) Color(0xFF10B981) else Color(0xFF059669)
    val emeraldTint = if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857)
    val blueTint = if (effectiveDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val amberTint = if (effectiveDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val accentTint = activePreset.primary
    val appLanguage = LocalAppLanguage.current

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        AppLockSuppression.clearOnResume()
        if (uri != null) {
            onExportToUri(uri)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        AppLockSuppression.clearOnResume()
        if (uri != null) {
            onImportFromUri(uri)
        }
    }

    val formattedTime = remember(state.lastBackupAt, state.lastRestoreAt, appLanguage) {
        val latest = maxOf(state.lastBackupAt, state.lastRestoreAt)
        if (latest > 0L) {
            SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(latest))
        } else {
            ""
        }
    }
    val formattedSize = remember(state.lastBackupSizeBytes) {
        formatLocalBackupBytes(state.lastBackupSizeBytes)
    }

    val statusLine = when {
        state.isExporting -> tr(
            "جاري تجهيز وحفظ ملف النسخة الاحتياطية...",
            "Création et exportation du fichier...",
            "Creating and saving backup file...",
            "Aheggi d usekles n ufaylu..."
        )
        state.isImporting -> tr(
            "جاري قراءة واستعادة البيانات من الملف...",
            "Lecture et restauration du fichier...",
            "Reading and restoring backup file...",
            "Taɣuri d tririt seg ufaylu..."
        )
        !state.lastError.isNullOrBlank() -> state.lastError
        state.lastBackupAt > 0L && state.lastBackupAt >= state.lastRestoreAt && formattedSize.isNotBlank() -> tr(
            "آخر تصدير: $formattedTime • $formattedSize",
            "Dernier export : $formattedTime • $formattedSize",
            "Last file backup: $formattedTime • $formattedSize",
            "Asekles aneggaru: $formattedTime • $formattedSize"
        )
        state.lastRestoreAt > 0L -> tr(
            "آخر استعادة من ملف: $formattedTime",
            "Dernière restauration : $formattedTime",
            "Last file restore: $formattedTime",
            "Tririt taneggarut: $formattedTime"
        )
        else -> tr(
            "نسخ أو استعادة يدوية كاملة (.json) عبر ملفات الهاتف أو Drive",
            "Sauvegarde/restauration manuelle (.json) via téléphone ou Drive",
            "Manual full backup & restore (.json) via phone files or Drive",
            "Asekles d tririt s ufus (.json) deg tiliɣri neɣ Google Drive"
        )
    }

    val statusColor = when {
        !state.lastError.isNullOrBlank() -> amberTint
        state.lastBackupAt > 0L || state.lastRestoreAt > 0L -> emeraldTint
        else -> metaColor
    }

    val buttonShape = if (usePillButtons) CircleShape else RoundedCornerShape(14.dp)
    val isBusy = state.isExporting || state.isImporting

    LiquidGlassCard(
        isDark = isDark,
        tint = GlassTint.FROST,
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
                        .background(accentTint.copy(alpha = if (effectiveDark) 0.16f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderCopy,
                        contentDescription = null,
                        tint = accentTint,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr(
                            "النسخ والاستعادة اليدوية (ملفات / Drive)",
                            "Sauvegarde manuelle (Fichiers / Drive)",
                            "Manual Backup & Restore (Files / Drive)",
                            "Asekles & Tririt s ufus (Ifuyla / Drive)"
                        ),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = statusLine,
                        fontSize = 11.5.sp,
                        color = statusColor,
                        maxLines = if (!state.lastError.isNullOrBlank()) 4 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = dividerColor)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(exportButtonTestTag)
                        .clip(buttonShape)
                        .background(emeraldBase.copy(alpha = if (effectiveDark) 0.16f else 0.12f))
                        .border(1.dp, emeraldBase.copy(alpha = 0.36f), buttonShape)
                        .clickable(
                            enabled = !isBusy,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true)
                        ) {
                            AppLockSuppression.markExternalSystemFlow()
                            createBackupLauncher.launch(suggestedFileName())
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (state.isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = emeraldTint
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = null,
                            tint = emeraldTint,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr(
                            "حفظ كملف",
                            "Exporter",
                            "Backup File",
                            "Sekles afaylu"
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
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(restoreButtonTestTag)
                        .clip(buttonShape)
                        .background(blueTint.copy(alpha = if (effectiveDark) 0.16f else 0.12f))
                        .border(1.dp, blueTint.copy(alpha = 0.36f), buttonShape)
                        .clickable(
                            enabled = !isBusy,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true)
                        ) {
                            AppLockSuppression.markExternalSystemFlow()
                            openBackupLauncher.launch(
                                arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (state.isImporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = blueTint
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.RestorePage,
                            contentDescription = null,
                            tint = blueTint,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr(
                            "استعادة ملف",
                            "Restaurer",
                            "Restore File",
                            "Err-d afaylu"
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = blueTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = tr(
                    "يمكنك في نافذة اختيار الملف حفظ أو فتح النسخة من ذاكرة الهاتف أو من Google Drive مباشرة.",
                    "Dans le sélecteur système, choisissez le stockage du téléphone ou Google Drive pour votre fichier .json.",
                    "In the file picker, choose Phone storage or Google Drive to save or restore your .json backup.",
                    "Deg ufran n yifuyla, tzemreḍ ad tferneḍ tiliɣri neɣ Google Drive srid."
                ),
                fontSize = 11.sp,
                color = metaColor,
                lineHeight = 15.sp
            )
        }
    }
}

private fun formatLocalBackupBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
