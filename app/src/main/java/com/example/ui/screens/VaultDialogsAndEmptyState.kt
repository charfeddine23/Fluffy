package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.GlassTint
import com.example.data.model.NoteBackgroundCatalog
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.data.model.VaultItemEntity
import com.example.data.storage.AudioCloudPolicy
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.FluffyOutlinedButton
import com.example.ui.glass.FrostedBackdrop
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.liquidGlass
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun vaultItemToNoteEntity(
    item: VaultItemEntity,
    meta: NoteEntity?,
    isArabic: Boolean
): NoteEntity {
    val isAudio = AudioCloudPolicy.isAudioFile(item.mimeType, item.fileName) ||
        ((meta?.audioDurationSec ?: 0) > 0 && item.localFilePath.isNotBlank()) ||
        (!meta?.audioFilePath.isNullOrBlank())
    val resolvedAudioPath = meta?.audioFilePath?.ifBlank {
        if (isAudio) item.localFilePath else ""
    } ?: if (isAudio) item.localFilePath else ""
    val resolvedAudioSize = if (resolvedAudioPath.isNotBlank()) {
        maxOf(meta?.audioByteSize ?: 0L, item.byteSize)
    } else {
        0L
    }
    if (meta != null) {
        return meta.copy(
            title = meta.title.ifBlank { item.title },
            audioFilePath = resolvedAudioPath,
            audioByteSize = resolvedAudioSize,
            syncId = meta.syncId.ifBlank { item.id }
        )
    }
    return NoteEntity(
        id = 0L,
        title = item.title,
        content = item.literalContent,
        pagesJson = "",
        category = if (isArabic) "عام" else "General",
        colorPreset = if (isAudio) GlassTint.ROSE.id else GlassTint.AMETHYST.id,
        backgroundId = NoteBackgroundCatalog.NONE_ID,
        customColorArgb = 0L,
        isPinned = false,
        isFavorite = false,
        checklistJson = "",
        audioDurationSec = 0,
        audioFilePath = resolvedAudioPath,
        audioByteSize = resolvedAudioSize,
        createdAt = item.createdAt,
        updatedAt = item.createdAt,
        syncId = item.id
    )
}

internal fun isVaultItemEditable(
    candidate: VaultItemEntity,
    candidateMeta: NoteEntity?
): Boolean {
    val itemAudio = AudioCloudPolicy.isAudioFile(candidate.mimeType, candidate.fileName) ||
        ((candidateMeta?.audioDurationSec ?: 0) > 0 && candidate.localFilePath.isNotBlank())
    return itemAudio ||
        candidateMeta != null ||
        candidate.mimeType.startsWith("text/") ||
        candidate.literalContent.isNotEmpty() ||
        candidate.localFilePath.isBlank()
}

internal fun filterVaultItems(
    items: List<VaultItemEntity>,
    metaMap: Map<String, NoteEntity>,
    searchQuery: String,
    selectedCategory: String,
    isArabic: Boolean
): List<VaultItemEntity> {
    var list = items

    if (searchQuery.isNotBlank()) {
        val q = searchQuery.trim().lowercase()
        list = list.filter { item ->
            val meta = metaMap[item.id]
            val isAudio = AudioCloudPolicy.isAudioFile(item.mimeType, item.fileName) ||
                ((meta?.audioDurationSec ?: 0) > 0)
            val categoryLabel = meta?.category?.takeIf { it.isNotBlank() } ?: when {
                isAudio -> if (isArabic) "تسجيل صوتي" else "Audio"
                item.fileName.isNotEmpty() -> if (isArabic) "ملف محمي" else "File"
                else -> "Vault"
            }
            item.title.lowercase().contains(q) ||
                (meta?.title ?: "").lowercase().contains(q) ||
                (meta?.let { NotePagesCodec.searchableBody(it) } ?: "").lowercase().contains(q) ||
                item.literalContent.lowercase().contains(q) ||
                item.fileName.lowercase().contains(q) ||
                categoryLabel.lowercase().contains(q)
        }
    }

    return when (selectedCategory) {
        "ALL" -> list
        "PINNED" -> list.filter { metaMap[it.id]?.isPinned == true }
        "FAVORITES" -> list.filter { metaMap[it.id]?.isFavorite == true }
        "TODO" -> list.filter { metaMap[it.id]?.checklistJson?.isNotBlank() == true }
        "REMINDERS" -> list
            .filter { (metaMap[it.id]?.reminderAt ?: 0L) > 0L }
            .sortedBy { metaMap[it.id]?.reminderAt ?: Long.MAX_VALUE }
        else -> list.filter { item ->
            val meta = metaMap[item.id]
            val isAudio = AudioCloudPolicy.isAudioFile(item.mimeType, item.fileName) ||
                ((meta?.audioDurationSec ?: 0) > 0)
            val categoryLabel = meta?.category?.takeIf { it.isNotBlank() } ?: when {
                isAudio -> if (isArabic) "تسجيل صوتي" else "Audio"
                item.fileName.isNotEmpty() -> if (isArabic) "ملف محمي" else "File"
                else -> "Vault"
            }
            categoryLabel.equals(selectedCategory, ignoreCase = true)
        }
    }
}

@Composable
internal fun VaultLockGate(
    effectiveDark: Boolean,
    primaryAccent: Color,
    textColor: Color,
    metaColor: Color,
    hasVaultPasskey: Boolean,
    passkeyAttempt: String,
    passkeyError: Boolean,
    lockoutUntilMs: Long = 0L,
    onPasskeyChange: (String) -> Unit,
    onSubmitPasskey: () -> Unit,
    onTriggerBiometricUnlock: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePreset = LocalAppThemePreset.current
    var nowMs by remember(lockoutUntilMs) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lockoutUntilMs) {
        if (lockoutUntilMs > System.currentTimeMillis()) {
            while (lockoutUntilMs > System.currentTimeMillis()) {
                nowMs = System.currentTimeMillis()
                delay(500L)
            }
            nowMs = System.currentTimeMillis()
        }
    }
    val remainingSec = ((lockoutUntilMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
    val isLockedOut = remainingSec > 0L

    FrostedBackdrop(isDark = effectiveDark) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .testTag("vault_lock_gate"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("vault_gate_back_button")
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true),
                            onClick = onBack
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .liquidGlass(
                                isDark = effectiveDark,
                                tint = GlassTint.FROST,
                                shape = CircleShape,
                                borderWidth = 1.2.dp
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
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassCard(
                    isDark = effectiveDark,
                    tint = GlassTint.AMETHYST,
                    shape = RoundedCornerShape(28.dp),
                    borderWidth = 1.4.dp,
                    customFill = activePreset.surface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(primaryAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Vault Lock",
                                tint = primaryAccent,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        Text(
                            text = tr(
                                "الـ Vault محمي",
                                "Coffre Vault verrouillé",
                                "Vault Protected",
                                "Vault yettwasekkeṛ"
                            ),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = tr(
                                "قم بفتح الـ Vault باستخدام البصمة أو رمز الـ Passkey",
                                "Déverrouillez le Vault avec votre empreinte ou votre Passkey",
                                "Unlock Vault using your Biometrics or Passkey",
                                "Ldi Vault s uḍad neɣ s Passkey"
                            ),
                            fontSize = 12.5.sp,
                            color = metaColor,
                            textAlign = TextAlign.Center
                        )

                        FluffyOutlinedButton(
                            onClick = onTriggerBiometricUnlock,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("vault_biometric_unlock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = tr(
                                    "فتح بالبصمة",
                                    "Déverrouiller par empreinte",
                                    "Unlock with Biometrics",
                                    "Ldi s uḍad"
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = primaryAccent
                            )
                        }

                        if (hasVaultPasskey) {
                            OutlinedTextField(
                                value = passkeyAttempt,
                                onValueChange = onPasskeyChange,
                                enabled = !isLockedOut,
                                label = {
                                    Text(
                                        tr(
                                            "رمز Passkey للـ Vault",
                                            "Passkey du Vault",
                                            "Vault Passkey",
                                            "Passkey n Vault"
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Key,
                                        contentDescription = null,
                                        tint = primaryAccent
                                    )
                                },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                isError = passkeyError || isLockedOut,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = textColor,
                                    unfocusedTextColor = textColor,
                                    focusedBorderColor = primaryAccent,
                                    unfocusedBorderColor = metaColor.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vault_gate_passkey_input")
                            )

                            if (isLockedOut) {
                                Text(
                                    text = tr(
                                        "تم تجاوز الحد المسموح — أعد المحاولة بعد ${remainingSec}ث",
                                        "Trop de tentatives — réessayez dans ${remainingSec}s",
                                        "Too many attempts — retry in ${remainingSec}s",
                                        "Aṭas n tirmitin — ɛreḍ deg ${remainingSec}s"
                                    ),
                                    fontSize = 12.sp,
                                    color = Color(0xFFF43F5E),
                                    textAlign = TextAlign.Center
                                )
                            } else if (passkeyError) {
                                Text(
                                    text = tr(
                                        "رمز Passkey غير صحيح",
                                        "Passkey incorrect",
                                        "Incorrect Passkey",
                                        "Passkey mačči d ameɣtu"
                                    ),
                                    fontSize = 12.sp,
                                    color = Color(0xFFF43F5E)
                                )
                            }

                            FluffyButton(
                                onClick = onSubmitPasskey,
                                enabled = !isLockedOut && passkeyAttempt.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = primaryAccent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(16.dp),
                                accentTint = primaryAccent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("vault_gate_passkey_submit")
                            ) {
                                Text(
                                    text = tr(
                                        "فتح بـ Passkey",
                                        "Déverrouiller avec Passkey",
                                        "Unlock with Passkey",
                                        "Ldi s Passkey"
                                    ),
                                    fontWeight = FontWeight.Bold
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
internal fun VaultEmptyPlaceholder(
    isDark: Boolean,
    isArabic: Boolean,
    textColor: Color,
    metaColor: Color,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalAppearanceConfig.current.reduceMotionEnabled
    val pulseScale: Float
    val floatOffset: Float
    if (reduceMotion) {
        pulseScale = 1f
        floatOffset = 0f
    } else {
        val emptyTransition = rememberInfiniteTransition(label = "vault_pulse")
        pulseScale = emptyTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "vault_halo_scale"
        ).value
        floatOffset = emptyTransition.animateFloat(
            initialValue = -3f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "vault_float"
        ).value
    }
    val ringSweepBrush = remember {
        Brush.sweepGradient(
            colors = listOf(
                Color(0xFF38BDF8).copy(alpha = 0.75f),
                Color(0xFFC084FC).copy(alpha = 0.85f),
                Color(0xFFF472B6).copy(alpha = 0.75f),
                Color(0xFF38BDF8).copy(alpha = 0.75f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassCard(
            isDark = isDark,
            tint = GlassTint.AMETHYST,
            shape = RoundedCornerShape(30.dp),
            borderWidth = 1.6.dp,
            customFill = if (isDark) {
                Color(0xFF0F172A).copy(alpha = 0.78f)
            } else {
                Color(0xFFFFFFFF).copy(alpha = 0.82f)
            },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp, vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(104.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                            }
                    ) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerRadius = size.minDimension / 2f

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0x55C084FC),
                                    Color(0x3338BDF8),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = outerRadius
                            ),
                            radius = outerRadius,
                            center = center
                        )

                        drawCircle(
                            brush = ringSweepBrush,
                            radius = outerRadius * 0.80f,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .graphicsLayer {
                                translationY = floatOffset.dp.toPx()
                            }
                            .liquidGlass(
                                isDark = isDark,
                                tint = GlassTint.AMETHYST,
                                shape = CircleShape,
                                borderWidth = 1.4.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Vault",
                            tint = if (isDark) Color(0xFFE9D5FF) else Color(0xFF7C3AED),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Vault",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    letterSpacing = 1.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .testTag("vault_status_badge")
                        .liquidGlass(
                            isDark = isDark,
                            tint = GlassTint.CYAN,
                            shape = CircleShape,
                            borderWidth = 1.2.dp,
                            customFill = if (isDark) Color(0x2E8B5CF6) else Color(0x228B5CF6)
                        )
                        .padding(horizontal = 20.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = if (isArabic) "خزنة محمية • Vault" else "Immutable Vault",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) Color(0xFFE9D5FF) else Color(0xFF6D28D9)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (isArabic)
                        "انقل أي مسودة أو تسجيل صوتي إلى الخزنة لحمايته والوصول إليه أو إرجاعه لاحقاً."
                    else
                        "Move any draft or voice recording to the Vault to protect it and restore it anytime.",
                    fontSize = 12.sp,
                    color = metaColor,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
internal fun VaultBinaryPreviewDialog(
    item: VaultItemEntity,
    effectiveDark: Boolean,
    primaryAccent: Color,
    textColor: Color,
    metaColor: Color,
    onMoveToNotes: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val activePreset = LocalAppThemePreset.current
    val titleText = item.title.ifBlank {
        item.fileName.ifBlank { tr("ملف Vault", "Fichier Vault", "Vault File", "Afaylu n Vault") }
    }
    val sizeKb = item.byteSize / 1024f
    val sizeLabel = if (sizeKb >= 1024f) {
        String.format(Locale.US, "%.2f MB", sizeKb / 1024f)
    } else {
        String.format(Locale.US, "%.1f KB", sizeKb.coerceAtLeast(0.1f))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.AMETHYST,
            shape = RoundedCornerShape(26.dp),
            borderWidth = 1.4.dp,
            customFill = activePreset.surface.copy(alpha = 0.95f),
            isOverlaySurface = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 440.dp)
                .testTag("vault_binary_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = titleText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (effectiveDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = tr("إغلاق", "Fermer", "Close", "Mdel"),
                            tint = metaColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(item.createdAt)),
                    fontSize = 11.5.sp,
                    color = metaColor
                )

                if (item.fileName.isNotEmpty()) {
                    Text(
                        text = "${item.fileName} • $sizeLabel",
                        fontSize = 12.5.sp,
                        color = Color(0xFF38BDF8),
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluffyButton(
                        onClick = onMoveToNotes,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        accentTint = Color(0xFF10B981),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(imageVector = Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("للمسودات", "Vers Notes", "To Notes", "Ɣer tazmilt"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    FluffyOutlinedButton(
                        onClick = onExport,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(imageVector = Icons.Default.Download, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = tr("تصدير", "Exporter", "Export", "Sifeḍ"), color = textColor, fontSize = 12.sp)
                    }

                    FluffyOutlinedButton(
                        onClick = onDelete,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = tr("حذف", "Supprimer", "Delete", "Kkes"),
                            tint = Color(0xFFF43F5E),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun VaultDeleteConfirmDialog(
    item: VaultItemEntity,
    effectiveDark: Boolean,
    textColor: Color,
    metaColor: Color,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val activePreset = LocalAppThemePreset.current
    val displayTitle = item.title.ifBlank {
        item.fileName.ifBlank { tr("عنصر Vault", "Élément Vault", "Vault Item", "Aferdis n Vault") }
    }
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.ROSE,
            shape = RoundedCornerShape(28.dp),
            borderWidth = 1.4.dp,
            customFill = activePreset.surface.copy(alpha = 0.95f),
            isOverlaySurface = true,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .testTag("vault_delete_confirm_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF43F5E).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = Color(0xFFF43F5E),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = tr(
                            "حذف من الـ Vault",
                            "Supprimer du Vault",
                            "Delete from Vault",
                            "Kkes seg Vault"
                        ),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                Text(
                    text = tr(
                        "هل تريد حذف \"$displayTitle\" نهائياً من الـ Vault ومن ذاكرة الجهاز؟ لا يمكن التراجع عن هذا الإجراء.",
                        "Supprimer définitivement \"$displayTitle\" du Vault et de l'appareil ? Cette action est irréversible.",
                        "Permanently delete \"$displayTitle\" from Vault and device storage? This cannot be undone.",
                        "Ad tekkseḍ \"$displayTitle\" i lebda seg Vault akked tkatut n yibenk?"
                    ),
                    fontSize = 13.sp,
                    color = metaColor,
                    lineHeight = 19.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vault_delete_cancel_button")
                    ) {
                        Text(
                            text = tr("إلغاء", "Annuler", "Cancel", "Sefsex"),
                            color = metaColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FluffyButton(
                        onClick = onConfirmDelete,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE11D48),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        accentTint = Color(0xFFE11D48),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vault_delete_confirm_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("حذف", "Supprimer", "Delete", "Kkes"),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
