package com.example.ui.components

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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DriveAccessRequestItem
import com.example.data.model.GlassTint
import com.example.data.model.PremiumRequestStatus
import com.example.data.repository.GoogleDriveBackupUiState
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GoogleDriveSettingsContent(
    state: GoogleDriveBackupUiState,
    isDark: Boolean,
    isArabic: Boolean,
    onToggleAutoBackup: (Boolean) -> Unit,
    onBackupNow: () -> Unit,
    onRestoreNow: () -> Unit,
    onChangeAccount: () -> Unit,
    modifier: Modifier = Modifier,
    ownDriveRequest: DriveAccessRequestItem? = null,
    isSubmittingDriveRequest: Boolean = false,
    onRequestDriveAccess: (String) -> Unit = {},
    cardShape: Shape = RoundedCornerShape(22.dp),
    buttonShape: Shape = RoundedCornerShape(16.dp),
    customFill: Color? = null,
    pageTestTag: String = "drive_settings_detail_page",
    switchTestTag: String = "drive_auto_backup_switch",
    backupButtonTestTag: String = "drive_backup_now_button",
    restoreButtonTestTag: String = "drive_backup_restore_button",
    changeAccountButtonTestTag: String = "drive_change_account_button",
    lastBackupTimeTestTag: String = "drive_last_backup_time_line",
    lastBackupSizeTestTag: String = "drive_last_backup_size_line"
) {
    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val textColor = activePreset.onBackground
    val metaColor = activePreset.onSurfaceVariant
    val dividerColor = metaColor.copy(alpha = 0.14f)
    val surfaceFill = customFill ?: activePreset.surface.copy(alpha = if (effectiveDark) 0.80f else 0.92f)

    val emeraldBase = if (effectiveDark) Color(0xFF10B981) else Color(0xFF059669)
    val emeraldTint = if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857)
    val amberTint = if (effectiveDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val roseTint = if (effectiveDark) Color(0xFFF43F5E) else Color(0xFFBE123C)
    val blueTint = if (effectiveDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val appLanguage = LocalAppLanguage.current

    var requestNote by rememberSaveable { mutableStateOf("") }

    val formattedTime = remember(state.lastBackupAt, appLanguage) {
        if (state.lastBackupAt > 0L) {
            SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(state.lastBackupAt))
        } else {
            ""
        }
    }
    val formattedSize = remember(state.lastBackupSizeBytes) {
        formatGoogleDriveSize(state.lastBackupSizeBytes)
    }

    val heroAccent = when {
        state.needsConsent || !state.lastError.isNullOrBlank() -> amberTint
        state.isAuthorized && state.autoBackupEnabled -> emeraldBase
        else -> activePreset.primary
    }

    val statusPillText = when {
        state.isRestoring -> tr("استعادة...", "Restauration...", "Restoring...", "Tririt...")
        state.isBusy -> tr("نسخ...", "Sauvegarde...", "Backing up...", "Asekles...")
        state.needsConsent -> tr("يحتاج إذن", "Autorisation", "Needs access", "Yesra tasiregt")
        !state.lastError.isNullOrBlank() -> tr("تنبيه", "Alerte", "Attention", "Alɣu")
        state.isAuthorized && state.autoBackupEnabled -> tr("مفعّل", "Actif", "Connected", "Yermed")
        state.autoBackupEnabled -> tr("تلقائي", "Auto", "Auto on", "Awurman")
        else -> tr("متوقف", "Désactivé", "Paused", "Yensa")
    }

    val linkedEmail = state.linkedAccountEmail?.trim().orEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(pageTestTag),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Status & Two-Line Last Backup Card
        LiquidGlassCard(
            isDark = isDark,
            tint = if (state.isAuthorized) GlassTint.EMERALD else GlassTint.FROST,
            shape = cardShape,
            borderWidth = 1.2.dp,
            customFill = surfaceFill,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                heroAccent.copy(alpha = if (effectiveDark) 0.22f else 0.13f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.18f),
                            radius = size.width * 0.55f
                        ),
                        radius = size.width * 0.55f,
                        center = Offset(size.width * 0.85f, size.height * 0.18f)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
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
                                .background(heroAccent.copy(alpha = if (effectiveDark) 0.18f else 0.13f))
                                .border(
                                    1.dp,
                                    heroAccent.copy(alpha = 0.34f),
                                    RoundedCornerShape(15.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddToDrive,
                                contentDescription = null,
                                tint = if (state.needsConsent || !state.lastError.isNullOrBlank()) {
                                    amberTint
                                } else {
                                    emeraldTint
                                },
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Google Drive",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (linkedEmail.isNotEmpty()) {
                                    linkedEmail
                                } else {
                                    tr(
                                        "مجلد التطبيق الخاص • مساحة 15 GB مجانية",
                                        "Dossier privé de l'app • 15 Go gratuits",
                                        "Private app folder • Free 15 GB quota",
                                        "Akaram uslig • 15 GB baṭel"
                                    )
                                },
                                fontSize = 11.5.sp,
                                color = metaColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(heroAccent.copy(alpha = 0.16f))
                                .border(1.dp, heroAccent.copy(alpha = 0.38f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (state.needsConsent || !state.lastError.isNullOrBlank()) {
                                    Icons.Rounded.WarningAmber
                                } else {
                                    Icons.Rounded.CheckCircle
                                },
                                contentDescription = null,
                                tint = if (state.needsConsent || !state.lastError.isNullOrBlank()) {
                                    amberTint
                                } else {
                                    emeraldTint
                                },
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = statusPillText,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (state.needsConsent || !state.lastError.isNullOrBlank()) {
                                    amberTint
                                } else {
                                    emeraldTint
                                }
                            )
                        }
                    }

                    // Dedicated Two-Line Last Backup Summary Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                activePreset.surfaceVariant.copy(alpha = if (effectiveDark) 0.48f else 0.56f)
                            )
                            .border(1.dp, dividerColor, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        when {
                            state.isRestoring -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = blueTint
                                    )
                                    Text(
                                        text = tr(
                                            "جاري استعادة النسخة من Google Drive...",
                                            "Restauration depuis Google Drive...",
                                            "Restoring backup from Google Drive...",
                                            "Tririt seg Google Drive..."
                                        ),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = blueTint
                                    )
                                }
                            }

                            state.isBusy -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = emeraldTint
                                    )
                                    Text(
                                        text = tr(
                                            "جاري رفع النسخة الاحتياطية إلى Google Drive...",
                                            "Sauvegarde vers Google Drive...",
                                            "Backing up to Google Drive...",
                                            "Asekles ɣer Google Drive..."
                                        ),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = emeraldTint
                                    )
                                }
                            }

                            !state.lastError.isNullOrBlank() -> {
                                Text(
                                    text = state.lastError,
                                    fontSize = 12.sp,
                                    color = amberTint,
                                    lineHeight = 17.sp
                                )
                            }

                            state.needsConsent -> {
                                Text(
                                    text = tr(
                                        "اضغط «نسخ احتياطي الآن» لمنح صلاحية مجلد التطبيقات في Google Drive",
                                        "Appuyez sur « Sauvegarder » pour autoriser Google Drive",
                                        "Tap Back up Now to grant private Google Drive access",
                                        "Senned ɣef « Sekles » i wakken ad tefkeḍ tasiregt i Google Drive"
                                    ),
                                    fontSize = 12.sp,
                                    color = amberTint,
                                    lineHeight = 17.sp
                                )
                            }

                            state.lastBackupAt > 0L -> {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = tr(
                                            "آخر نسخة: $formattedTime",
                                            "Dernière sauvegarde : $formattedTime",
                                            "Last backup: $formattedTime",
                                            "Asekles aneggaru: $formattedTime"
                                        ),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag(lastBackupTimeTestTag)
                                    )
                                    if (formattedSize.isNotBlank()) {
                                        Text(
                                            text = formattedSize,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = emeraldTint,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag(lastBackupSizeTestTag)
                                        )
                                    }
                                }
                            }

                            else -> {
                                Text(
                                    text = if (state.autoBackupEnabled && state.isAuthorized) {
                                        tr(
                                            "مساحة 15 GB مجانية جاهزة للنسخ الاحتياطي",
                                            "Quota gratuit de 15 Go prêt",
                                            "Free 15 GB quota ready for backup",
                                            "15 GB baṭel heggant i usekles"
                                        )
                                    } else {
                                        tr(
                                            "لم يتم إنشاء نسخة احتياطية على Drive بعد",
                                            "Aucune sauvegarde Drive pour le moment",
                                            "No Google Drive backup saved yet",
                                            "Ulac asekles deg Drive ar tura"
                                        )
                                    },
                                    fontSize = 12.sp,
                                    color = metaColor
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1B. Invite Only Notice & Request Access to Administrator Card
        val requestStatus = ownDriveRequest?.parsedStatus ?: PremiumRequestStatus.NONE
        LiquidGlassCard(
            isDark = isDark,
            tint = when (requestStatus) {
                PremiumRequestStatus.APPROVED -> GlassTint.EMERALD
                else -> GlassTint.FROST
            },
            shape = cardShape,
            borderWidth = 1.1.dp,
            customFill = surfaceFill,
            testTag = "drive_invite_only_card",
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(amberTint.copy(alpha = if (effectiveDark) 0.18f else 0.13f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = amberTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = tr(
                                "ملاحظة الوصول",
                                "Accès Google Drive",
                                "Access Notice",
                                "Alɣu n unekcum"
                            ),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(amberTint.copy(alpha = 0.16f))
                            .border(1.dp, amberTint.copy(alpha = 0.48f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("drive_invite_only_badge")
                    ) {
                        Text(
                            text = "Invite only",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = amberTint
                        )
                    }
                }

                Text(
                    text = tr(
                        "خدمة Google Drive متاحة حالياً بدعوة فقط (Invite only). يمكنك إرسال طلب إلى المشرف لإضافة بريدك وتفعيل الوصول.",
                        "Google Drive est actuellement sur invitation uniquement (Invite only). Envoyez une demande à l'administrateur pour activer votre accès.",
                        "Google Drive backup is currently Invite only. Send a request to the administrator to invite your Google account.",
                        "Google Drive yella s usnebgi kan (Invite only). Azen asuter i unebdad iwakken ad yessermed amiḍan-ik."
                    ),
                    fontSize = 12.sp,
                    color = metaColor,
                    lineHeight = 17.sp
                )

                if (ownDriveRequest != null && requestStatus != PremiumRequestStatus.NONE) {
                    val (statusLabel, statusTint) = when (requestStatus) {
                        PremiumRequestStatus.PENDING -> tr(
                            "حالة الطلب: قيد مراجعة المشرف",
                            "Statut : en attente de l'administrateur",
                            "Status: Pending administrator review",
                            "Addad: Yettṛaǧu anebdad"
                        ) to amberTint
                        PremiumRequestStatus.APPROVED -> tr(
                            "حالة الطلب: تمت الموافقة والدعوة ✓",
                            "Statut : invitation approuvée ✓",
                            "Status: Approved by administrator ✓",
                            "Addad: Yettwaqbel ✓"
                        ) to emeraldTint
                        PremiumRequestStatus.REJECTED,
                        PremiumRequestStatus.NONE -> tr(
                            "حالة الطلب: تم الرفض",
                            "Statut : refusé",
                            "Status: Declined",
                            "Addad: Yettwagi"
                        ) to roseTint
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(statusTint.copy(alpha = if (effectiveDark) 0.14f else 0.10f))
                            .border(1.dp, statusTint.copy(alpha = 0.34f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = statusLabel,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusTint
                        )
                        if (requestStatus == PremiumRequestStatus.REJECTED &&
                            ownDriveRequest.rejectionReason.isNotBlank()
                        ) {
                            Text(
                                text = ownDriveRequest.rejectionReason,
                                fontSize = 11.sp,
                                color = roseTint
                            )
                        } else if (ownDriveRequest.note.isNotBlank()) {
                            Text(
                                text = ownDriveRequest.note,
                                fontSize = 11.sp,
                                color = metaColor
                            )
                        }
                    }
                }

                if (requestStatus != PremiumRequestStatus.APPROVED) {
                    OutlinedTextField(
                        value = requestNote,
                        onValueChange = { if (it.length <= 500) requestNote = it },
                        singleLine = true,
                        enabled = !isSubmittingDriveRequest,
                        placeholder = {
                            Text(
                                text = tr(
                                    "ملاحظة اختيارية أو بريد Google للدعوة...",
                                    "Note ou e-mail Google (optionnel)...",
                                    "Optional note or Gmail for the administrator...",
                                    "Tazmilt neɣ imayl Google..."
                                ),
                                fontSize = 12.sp,
                                color = metaColor.copy(alpha = 0.7f)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = amberTint,
                            unfocusedBorderColor = dividerColor,
                            focusedTextColor = textColor,
                            unfocusedTextColor = textColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drive_request_note_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("drive_request_admin_button")
                            .clip(buttonShape)
                            .background(amberTint.copy(alpha = if (effectiveDark) 0.18f else 0.13f))
                            .border(1.dp, amberTint.copy(alpha = 0.44f), buttonShape)
                            .clickable(
                                enabled = !isSubmittingDriveRequest,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true)
                            ) {
                                onRequestDriveAccess(requestNote.trim())
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isSubmittingDriveRequest) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = amberTint
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                tint = amberTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (requestStatus == PremiumRequestStatus.PENDING) {
                                tr(
                                    "تحديث الطلب للمشرف",
                                    "Mettre à jour la demande",
                                    "Update Request to Administrator",
                                    "Smuynet asuter i unebdad"
                                )
                            } else {
                                tr(
                                    "إرسال طلب إلى المشرف",
                                    "Envoyer une demande à l'administrateur",
                                    "Send Request to Administrator",
                                    "Azen asuter i unebdad"
                                )
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = amberTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. Auto Backup Toggle Card
        LiquidGlassCard(
            isDark = isDark,
            tint = GlassTint.FROST,
            shape = cardShape,
            borderWidth = 1.dp,
            customFill = surfaceFill,
            modifier = Modifier.fillMaxWidth()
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
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(emeraldBase.copy(alpha = if (effectiveDark) 0.16f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = emeraldTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr(
                            "النسخ التلقائي إلى Drive",
                            "Sauvegarde auto sur Drive",
                            "Auto-Backup to Drive",
                            "Asekles awurman ɣer Drive"
                        ),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Text(
                        text = tr(
                            "يرفع ملفات Doc Scanner والملاحظات (>900 ك.ب) تلقائياً",
                            "Envoie automatiquement Doc Scanner et notes (>900 Ko)",
                            "Auto-uploads Doc Scanner PDFs & heavy notes (>900 KB)",
                            "Yessalay s wudem awurman Doc Scanner d tizmilin (>900 KB)"
                        ),
                        fontSize = 11.5.sp,
                        color = metaColor,
                        lineHeight = 15.5.sp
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
        }

        // 3. Actions Card (Back up Now + Restore Drive + Switch account)
        LiquidGlassCard(
            isDark = isDark,
            tint = GlassTint.FROST,
            shape = cardShape,
            borderWidth = 1.dp,
            customFill = surfaceFill,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag(backupButtonTestTag)
                            .clip(buttonShape)
                            .background(emeraldBase.copy(alpha = if (effectiveDark) 0.18f else 0.12f))
                            .border(1.dp, emeraldBase.copy(alpha = 0.40f), buttonShape)
                            .clickable(
                                enabled = !state.isBusy && !state.isRestoring,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true)
                            ) { onBackupNow() }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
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
                                modifier = Modifier.size(17.dp)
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
                            fontSize = 12.5.sp,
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
                            .background(blueTint.copy(alpha = if (effectiveDark) 0.18f else 0.12f))
                            .border(1.dp, blueTint.copy(alpha = 0.40f), buttonShape)
                            .clickable(
                                enabled = !state.isBusy && !state.isRestoring,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true)
                            ) { onRestoreNow() }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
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
                                modifier = Modifier.size(17.dp)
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
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = blueTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Switch account button — clean label without email suffix
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(changeAccountButtonTestTag)
                        .clip(buttonShape)
                        .background(metaColor.copy(alpha = if (effectiveDark) 0.12f else 0.08f))
                        .border(1.dp, metaColor.copy(alpha = 0.24f), buttonShape)
                        .clickable(
                            enabled = !state.isBusy && !state.isRestoring,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true)
                        ) { onChangeAccount() }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = tr(
                            "تغيير الحساب",
                            "Changer de compte",
                            "Switch account",
                            "Beddel amiḍan"
                        ),
                        fontSize = 13.sp,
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
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true)
                            ) { runCatching { uriHandler.openUri(disabledUrl) } }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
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

        // 4. Synced Data Scope Summary Card
        LiquidGlassCard(
            isDark = isDark,
            tint = GlassTint.FROST,
            shape = cardShape,
            borderWidth = 1.dp,
            customFill = surfaceFill,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr(
                        "ما الذي يُحفظ في Google Drive؟",
                        "Contenu sauvegardé sur Drive",
                        "What stays backed up in Drive",
                        "Ayen yettwaḥrazen deg Drive"
                    ),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )

                DriveScopeItemRow(
                    icon = Icons.Rounded.Description,
                    iconTint = emeraldTint,
                    title = tr(
                        "الملاحظات الكبيرة (> 900 كيلوبايت)",
                        "Notes volumineuses (> 900 Ko)",
                        "Large Notes (> 900 KB)",
                        "Tira timeqqranin (> 900 KB)"
                    ),
                    subtitle = tr(
                        "تحفظ تلقائياً مع صورها وملفاتها الصوتية وتُحذف من Drive عند حذفها",
                        "Sauvegardées avec médias et supprimées automatiquement",
                        "Auto-synced with media and removed from Drive when deleted",
                        "Ttwaḥrazent s tignatin d yimesla s wudem awurman"
                    ),
                    textColor = textColor,
                    metaColor = metaColor
                )

                HorizontalDivider(color = dividerColor)

                DriveScopeItemRow(
                    icon = Icons.Rounded.DocumentScanner,
                    iconTint = blueTint,
                    title = tr(
                        "مستندات Doc Scanner",
                        "Documents Doc Scanner",
                        "Doc Scanner PDFs",
                        "Ifuyla n Doc Scanner"
                    ),
                    subtitle = tr(
                        "ترفع وتُحذف تلقائياً من Drive عند إزالتها من الماسح",
                        "Synchronisés et supprimés automatiquement",
                        "Auto-uploaded and removed from Drive when deleted",
                        "Ttwaḥrazen u ttwakkasen s wudem awurman"
                    ),
                    textColor = textColor,
                    metaColor = metaColor
                )

                HorizontalDivider(color = dividerColor)

                DriveScopeItemRow(
                    icon = Icons.Rounded.Lock,
                    iconTint = activePreset.primary,
                    title = tr(
                        "الخزنة والمجلدات والإعدادات",
                        "Coffre, dossiers et paramètres",
                        "Vault, Folders & Settings",
                        "Taḥanut, Ikaramen d Iɣewwaṛen"
                    ),
                    subtitle = tr(
                        "تُخزن في مساحة التطبيق الخاصة المحمية بحسابك",
                        "Stockés dans le dossier privé de l'application",
                        "Stored privately in your Google Drive app folder",
                        "Ttwaklasen deg ukaram uslig n usnas"
                    ),
                    textColor = textColor,
                    metaColor = metaColor
                )
            }
        }
    }
}

@Composable
private fun DriveScopeItemRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    textColor: Color,
    metaColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = metaColor,
                lineHeight = 15.sp
            )
        }
    }
}

internal fun formatGoogleDriveSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
