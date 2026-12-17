package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddModerator
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AdminAccountEntry
import com.example.data.model.AdminAccountPolicy
import com.example.data.model.DriveAccessRequestItem
import com.example.data.model.GlassTint
import com.example.data.model.PremiumPlanDuration
import com.example.data.model.PremiumRequestItem
import com.example.data.model.PremiumRequestStatus
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.FrostedBackdrop
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AdminRequestFilterTab(val id: String) {
    ALL("all"),
    PENDING("pending"),
    APPROVED("approved"),
    REJECTED("rejected")
}

@Composable
private fun planDurationLabel(plan: PremiumPlanDuration, isArabic: Boolean): String = when (plan) {
    PremiumPlanDuration.MONTHLY -> if (isArabic) "شهري • 30 يوم" else "Monthly • 30d"
    PremiumPlanDuration.YEARLY -> if (isArabic) "سنوي • 365 يوم" else "Yearly • 1y"
    PremiumPlanDuration.LIFETIME -> if (isArabic) "دائم • مدى الحياة" else "Lifetime • ∞"
}

@Composable
private fun shortPlanLabel(plan: PremiumPlanDuration, isArabic: Boolean): String = when (plan) {
    PremiumPlanDuration.MONTHLY -> if (isArabic) "شهري" else "30d"
    PremiumPlanDuration.YEARLY -> if (isArabic) "سنوي" else "1y"
    PremiumPlanDuration.LIFETIME -> if (isArabic) "دائم" else "∞"
}

private fun formatExpiryDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(epochMs))
}

/**
 * Royal Obsidian & Champagne Gold activation card embedded directly inside
 * Account & Cloud (SettingsDrawer and AccountProfileScreen).
 * Users submit a Premium activation request with optional plan duration that must be approved by Admin.
 */
@Composable
fun LuxuryPremiumProfileCard(
    isPremium: Boolean,
    isDark: Boolean,
    isArabic: Boolean,
    isCloudLinked: Boolean = true,
    ownRequest: PremiumRequestItem? = null,
    isSubmittingRequest: Boolean = false,
    onRequestAuth: () -> Unit = {},
    onSubmitActivationRequest: (String) -> Unit = {},
    onSubmitActivationRequestWithPlan: ((note: String, plan: PremiumPlanDuration) -> Unit)? = null,
    onOpenFullDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark

    var isRequestDrawerOpen by remember { mutableStateOf(false) }
    var noteInput by remember(ownRequest?.note) { mutableStateOf(ownRequest?.note.orEmpty()) }
    var selectedPlan by remember(ownRequest?.planDuration) {
        mutableStateOf(ownRequest?.parsedPlanDuration ?: PremiumPlanDuration.LIFETIME)
    }
    var justUnlockedBurst by remember { mutableStateOf(false) }

    val requestStatus = ownRequest?.parsedStatus ?: PremiumRequestStatus.NONE
    val isExpired = ownRequest?.isExpired() == true

    LaunchedEffect(isPremium) {
        if (isPremium) {
            isRequestDrawerOpen = false
            justUnlockedBurst = true
        }
    }

    LaunchedEffect(justUnlockedBurst) {
        if (justUnlockedBurst) {
            kotlinx.coroutines.delay(900)
            justUnlockedBurst = false
        }
    }

    val reduceMotion = LocalAppearanceConfig.current.reduceMotionEnabled
    val shimmerShift: Float
    val crownHaloRotation: Float
    if (reduceMotion) {
        shimmerShift = 160f
        crownHaloRotation = 0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "luxury_vip_card")
        shimmerShift = infiniteTransition.animateFloat(
            initialValue = -120f,
            targetValue = 420f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "gold_shimmer"
        ).value
        crownHaloRotation = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "crown_halo_rot"
        ).value
    }
    val burstScale by animateFloatAsState(
        targetValue = if (justUnlockedBurst) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "unlock_burst_scale"
    )

    val goldBright = Color(0xFFFFE082)
    val goldRich = Color(0xFFF59E0B)
    val goldDeep = Color(0xFFB45309)
    val roseTint = if (effectiveDark) Color(0xFFFDA4AF) else Color(0xFFBE123C)
    val titleColor = if (effectiveDark) Color(0xFFFFFBEB) else Color(0xFF451A03)
    val bodyColor = if (effectiveDark) Color(0xFFE7D3A3) else Color(0xFF78350F)

    val animatedBorderBrush = Brush.linearGradient(
        colors = listOf(
            goldBright.copy(alpha = 0.88f),
            goldRich.copy(alpha = 0.35f),
            Color(0xFFFFF8E1),
            goldDeep.copy(alpha = 0.72f),
            goldBright.copy(alpha = 0.88f)
        ),
        start = Offset(shimmerShift - 180f, 0f),
        end = Offset(shimmerShift + 180f, 220f)
    )

    val cardFill = if (effectiveDark) {
        Color(0xFF1A1306).copy(alpha = 0.90f)
    } else {
        Color(0xFFFFFBEB).copy(alpha = 0.95f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(burstScale)
            .shadow(
                elevation = if (isPremium) 14.dp else 8.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = goldRich.copy(alpha = if (isPremium) 0.38f else 0.22f),
                spotColor = goldBright.copy(alpha = if (isPremium) 0.42f else 0.25f)
            )
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = if (isPremium) 1.7.dp else 1.3.dp,
                brush = animatedBorderBrush,
                shape = RoundedCornerShape(24.dp)
            )
            .testTag("luxury_premium_profile_card")
    ) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.AMBER,
            shape = RoundedCornerShape(24.dp),
            borderWidth = 0.dp,
            customFill = cardFill,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                goldBright.copy(alpha = if (isPremium) 0.11f else 0.05f),
                                Color.Transparent
                            ),
                            start = Offset(shimmerShift - 140f, 0f),
                            end = Offset(shimmerShift + 140f, size.height)
                        )
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header: Rotating Crown Halo + VIP Membership Title + Status Seal
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(52.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .size(52.dp)
                                    .graphicsLayer { rotationZ = crownHaloRotation }
                            ) {
                                drawCircle(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(
                                            goldBright,
                                            goldRich.copy(alpha = 0.25f),
                                            Color.White.copy(alpha = 0.85f),
                                            goldRich.copy(alpha = 0.25f),
                                            goldBright
                                        )
                                    ),
                                    style = Stroke(width = 2.4.dp.toPx())
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                goldRich.copy(alpha = 0.35f),
                                                goldDeep.copy(alpha = 0.18f)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPremium) Icons.Default.WorkspacePremium else Icons.Default.Diamond,
                                    contentDescription = null,
                                    tint = if (effectiveDark) goldBright else goldDeep,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = tr("عضوية Fluffy Crown VIP", "Fluffy Crown VIP", "Fluffy Crown VIP", "Fluffy Crown VIP"),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = titleColor
                            )
                            Text(
                                text = if (isPremium) {
                                    tr(
                                        "جميع قدرات الذكاء، المجلدات، الخريطة والخلفيات مفتوحة ✨",
                                        "IA illimitée, dossiers, graphe et fonds débloqués ✨",
                                        "Unlimited AI, Folders, Graph & Luxury Themes Active ✨",
                                        "Yal taɣawsa teldi ✨"
                                    )
                                } else {
                                    tr(
                                        "اطلب التفعيل ليتم قبول انضمامك من قبل المشرف",
                                        "Demandez l'activation pour validation par l'admin",
                                        "Request activation — unlocked once approved by Admin",
                                        "Suter asermed sɣur unebdad"
                                    )
                                },
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = bodyColor
                            )
                        }

                        // Status Pill
                        val sealLabel = when {
                            isPremium -> "VIP ✓"
                            requestStatus == PremiumRequestStatus.PENDING -> tr("قيد المراجعة", "En attente", "PENDING", "Yettṛaǧu")
                            isExpired -> tr("منتهي", "Expiré", "EXPIRED", "Yekfa")
                            else -> "PRO"
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isPremium) Color(0xFF10B981).copy(alpha = 0.22f)
                                    else goldRich.copy(alpha = 0.20f)
                                )
                                .border(
                                    1.dp,
                                    if (isPremium) Color(0xFF34D399).copy(alpha = 0.65f) else goldRich.copy(alpha = 0.55f),
                                    CircleShape
                                )
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = sealLabel,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isPremium) {
                                    if (effectiveDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                                } else {
                                    if (effectiveDark) goldBright else goldDeep
                                }
                            )
                        }
                    }

                    // Horizontal Perks Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        LuxuryPerkMiniChip(Icons.Default.AutoAwesome, tr("AI بلا حدود", "IA illimitée", "Unlimited AI", "AI"), isDark = effectiveDark)
                        LuxuryPerkMiniChip(Icons.Default.FolderCopy, tr("مجلدات ∞", "Dossiers ∞", "∞ Folders", "Ikaramen"), isDark = effectiveDark)
                        LuxuryPerkMiniChip(Icons.Default.History, tr("20 نسخة", "20 versions", "20 Versions", "20"), isDark = effectiveDark)
                        LuxuryPerkMiniChip(Icons.Default.Hub, tr("خريطة المعرفة", "Graphe", "Graph", "Takarḍa"), isDark = effectiveDark)
                        LuxuryPerkMiniChip(Icons.Default.Wallpaper, tr("20 خلفية + ثيمات", "20+ Thèmes", "20+ Themes", "Isental"), isDark = effectiveDark)
                    }

                    if (isPremium) {
                        HorizontalDivider(color = goldRich.copy(alpha = 0.24f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = null,
                                        tint = if (effectiveDark) Color(0xFF34D399) else Color(0xFF059669),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = tr("الوضع الذهبي الفاخر مفعّل", "Mode Premium actif", "Luxury Premium Active", "Premium yermed"),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (effectiveDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                                    )
                                }
                                if (ownRequest != null && ownRequest.parsedStatus == PremiumRequestStatus.APPROVED) {
                                    val expiryText = if (ownRequest.expiresAt > 0L) {
                                        if (isArabic) {
                                            "${planDurationLabel(ownRequest.parsedPlanDuration, true)} • ينتهي في ${formatExpiryDate(ownRequest.expiresAt)}"
                                        } else {
                                            "${planDurationLabel(ownRequest.parsedPlanDuration, false)} • Until ${formatExpiryDate(ownRequest.expiresAt)}"
                                        }
                                    } else {
                                        planDurationLabel(ownRequest.parsedPlanDuration, isArabic)
                                    }
                                    Text(
                                        text = expiryText,
                                        fontSize = 11.sp,
                                        color = bodyColor
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onOpenFullDetails,
                                shape = CircleShape,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("profile_premium_details_btn")
                            ) {
                                Text(
                                    text = tr("عرض البطاقة", "Détails", "View Pass", "Sken"),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (effectiveDark) goldBright else goldDeep
                                )
                            }
                        }
                    } else if (!isCloudLinked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluffyButton(
                                onClick = onRequestAuth,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 46.dp)
                                    .testTag("profile_premium_link_google_btn"),
                                shape = RoundedCornerShape(15.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = goldRich,
                                    contentColor = Color(0xFF1F1200)
                                ),
                                accentTint = goldRich
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = tr("ربط Google لطلب التفعيل", "Lier Google", "Link Google to Request", "Qqen Google"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            PerksComparePill(
                                effectiveDark = effectiveDark,
                                goldRich = goldRich,
                                goldBright = goldBright,
                                goldDeep = goldDeep,
                                onOpenFullDetails = onOpenFullDetails
                            )
                        }
                    } else if (requestStatus == PremiumRequestStatus.PENDING) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(goldRich.copy(alpha = if (effectiveDark) 0.16f else 0.12f))
                                .border(1.dp, goldRich.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .padding(12.dp)
                                .testTag("profile_premium_pending_badge"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HourglassTop,
                                    contentDescription = null,
                                    tint = if (effectiveDark) goldBright else goldDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = tr(
                                        "تم إرسال طلب التفعيل — بانتظار موافقة المشرف",
                                        "Demande envoyée — en attente de validation admin",
                                        "Activation Request Sent — Pending Admin Approval",
                                        "Asuter yettwazen — yettṛaǧu unebdad"
                                    ),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = titleColor
                                )
                            }
                            if (ownRequest != null) {
                                Text(
                                    text = planDurationLabel(ownRequest.parsedPlanDuration, isArabic),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (effectiveDark) goldBright else goldDeep
                                )
                            }
                            if (!ownRequest?.note.isNullOrBlank()) {
                                Text(
                                    text = "\"${ownRequest?.note}\"",
                                    fontSize = 11.5.sp,
                                    color = bodyColor
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                PerksComparePill(
                                    effectiveDark = effectiveDark,
                                    goldRich = goldRich,
                                    goldBright = goldBright,
                                    goldDeep = goldDeep,
                                    onOpenFullDetails = onOpenFullDetails
                                )
                            }
                        }
                    } else {
                        if (isExpired) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(goldRich.copy(alpha = 0.16f))
                                    .border(1.dp, goldRich.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                                    .testTag("profile_premium_expired_badge"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Schedule, null, tint = goldBright, modifier = Modifier.size(16.dp))
                                Text(
                                    text = tr(
                                        "انتهت مدة اشتراكك السابق — يمكنك إرسال طلب تجديد الآن",
                                        "Votre abonnement précédent a expiré — renouvelez",
                                        "Previous Premium period expired — send a renewal request",
                                        "Yekfa usuter aqbur"
                                    ),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = titleColor
                                )
                            }
                        } else if (requestStatus == PremiumRequestStatus.REJECTED) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFFEF4444).copy(alpha = 0.14f))
                                    .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.40f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                                    .testTag("profile_premium_rejected_badge"),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = null,
                                        tint = roseTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = tr(
                                            "لم يتم قبول الطلب السابق — يمكنك إرسال طلب جديد",
                                            "Demande précédente refusée — réessayez",
                                            "Previous request was declined — you can submit again",
                                            "Asuter aqbur yettwagi"
                                        ),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = roseTint
                                    )
                                }
                                if (!ownRequest?.rejectionReason.isNullOrBlank()) {
                                    Text(
                                        text = if (isArabic) {
                                            "سبب المشرف: ${ownRequest?.rejectionReason}"
                                        } else {
                                            "Admin note: ${ownRequest?.rejectionReason}"
                                        },
                                        fontSize = 11.5.sp,
                                        color = titleColor.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluffyButton(
                                onClick = { isRequestDrawerOpen = !isRequestDrawerOpen },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 46.dp)
                                    .testTag("profile_premium_toggle_request_btn"),
                                shape = RoundedCornerShape(15.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = goldRich,
                                    contentColor = Color(0xFF1F1200)
                                ),
                                accentTint = goldRich
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = tr(
                                        "إرسال طلب التفعيل",
                                        "Demander Premium",
                                        "Send Activation Request",
                                        "Azen asuter n Premium"
                                    ),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isRequestDrawerOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            PerksComparePill(
                                effectiveDark = effectiveDark,
                                goldRich = goldRich,
                                goldBright = goldBright,
                                goldDeep = goldDeep,
                                onOpenFullDetails = onOpenFullDetails
                            )
                        }

                        AnimatedVisibility(
                            visible = isRequestDrawerOpen,
                            enter = fadeIn(tween(220)) + expandVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)),
                            exit = fadeOut(tween(160)) + shrinkVertically()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (effectiveDark) Color.Black.copy(alpha = 0.28f)
                                        else Color.White.copy(alpha = 0.78f)
                                    )
                                    .border(1.dp, goldRich.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = tr("المدة المطلوبة:", "Durée souhaitée :", "Requested Plan:", "Tanzagt:"),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = bodyColor
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PremiumPlanDuration.entries.forEach { plan ->
                                        val isSelected = selectedPlan == plan
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 36.dp)
                                                .testTag("profile_plan_${plan.id}")
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(
                                                    if (isSelected) goldRich.copy(alpha = 0.25f)
                                                    else goldRich.copy(alpha = 0.06f)
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isSelected) goldBright else goldRich.copy(alpha = 0.28f),
                                                    RoundedCornerShape(11.dp)
                                                )
                                                .clickable { selectedPlan = plan }
                                                .padding(horizontal = 6.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = shortPlanLabel(plan, isArabic),
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                                color = if (isSelected) (if (effectiveDark) goldBright else goldDeep) else bodyColor
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = noteInput,
                                    onValueChange = { if (it.length <= 500) noteInput = it },
                                    maxLines = 3,
                                    label = {
                                        Text(
                                            text = tr("ملاحظة للمشرف (اختياري)", "Message pour l'admin (optionnel)", "Note for Admin (Optional)", "Izen i unebdad"),
                                            fontSize = 12.sp
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            text = tr("اكتب سبباً أو تعريفاً مختصراً...", "Expliquez votre demande...", "Optional note for approval...", "Aru izen..."),
                                            fontSize = 12.5.sp,
                                            color = bodyColor.copy(alpha = 0.65f)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.EditNote, null, tint = goldRich, modifier = Modifier.size(18.dp))
                                    },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (!isSubmittingRequest) {
                                                if (onSubmitActivationRequestWithPlan != null) {
                                                    onSubmitActivationRequestWithPlan(noteInput, selectedPlan)
                                                } else {
                                                    onSubmitActivationRequest(noteInput)
                                                }
                                                isRequestDrawerOpen = false
                                            }
                                        }
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = goldRich,
                                        unfocusedBorderColor = goldRich.copy(alpha = 0.40f),
                                        focusedLabelColor = goldBright,
                                        unfocusedLabelColor = bodyColor,
                                        cursorColor = goldRich,
                                        focusedTextColor = titleColor,
                                        unfocusedTextColor = titleColor
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_premium_note_input")
                                )

                                FluffyButton(
                                    onClick = {
                                        if (onSubmitActivationRequestWithPlan != null) {
                                            onSubmitActivationRequestWithPlan(noteInput, selectedPlan)
                                        } else {
                                            onSubmitActivationRequest(noteInput)
                                        }
                                        isRequestDrawerOpen = false
                                    },
                                    enabled = !isSubmittingRequest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("profile_premium_submit_request_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = goldBright,
                                        contentColor = Color(0xFF1F1200)
                                    ),
                                    accentTint = goldRich
                                ) {
                                    if (isSubmittingRequest) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFF1F1200)
                                        )
                                    } else {
                                        Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(17.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = tr("تأكيد إرسال طلب التفعيل 👑", "Envoyer la demande 👑", "Submit Activation Request 👑", "Azen asuter 👑"),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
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

/**
 * Compact action button inside Account & Cloud that opens the Admin Console page.
 */
@Composable
fun AdminConsoleActionButton(
    pendingCount: Int,
    totalCount: Int,
    isDark: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val textColor = activePreset.onBackground
    val metaColor = activePreset.onSurfaceVariant
    val emerald = if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857)
    val emeraldBase = if (effectiveDark) Color(0xFF10B981) else Color(0xFF059669)
    val gold = Color(0xFFF59E0B)
    val goldBright = Color(0xFFFFD54F)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        emerald.copy(alpha = 0.65f),
                        goldBright.copy(alpha = 0.45f),
                        emeraldBase.copy(alpha = 0.55f)
                    )
                ),
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.EMERALD,
            shape = RoundedCornerShape(20.dp),
            borderWidth = 0.dp,
            customFill = activePreset.surface.copy(alpha = if (effectiveDark) 0.80f else 0.92f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_console_open_btn")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true),
                    onClick = onClick
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(emeraldBase.copy(alpha = 0.16f))
                        .border(1.dp, emerald.copy(alpha = 0.42f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = tr("لوحة المشرف", "Console Admin", "Admin Console", "Tanakaṭṭut n unebdad"),
                        tint = emerald,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tr("لوحة المشرف", "Console Admin", "Admin Console", "Tanakaṭṭut n unebdad"),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (pendingCount > 0) {
                            if (isArabic) "$pendingCount طلبات معلّقة • $totalCount إجمالي"
                            else "$pendingCount pending • $totalCount total requests"
                        } else {
                            tr(
                                "استقبال ومراجعة طلبات Premium",
                                "Gérer les demandes Premium",
                                "Review Premium requests & team admins",
                                "Sefrek isutaren n Premium"
                            )
                        },
                        fontSize = 11.5.sp,
                        color = metaColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (pendingCount > 0) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                            .clip(CircleShape)
                            .background(gold.copy(alpha = 0.22f))
                            .border(1.dp, gold.copy(alpha = 0.60f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("admin_console_btn_pending_badge"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (pendingCount > 99) "99+" else pendingCount.toString(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (effectiveDark) goldBright else Color(0xFF92400E)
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

/**
 * Full-screen edge-to-edge Admin Console page opened from Account & Cloud.
 */
@Composable
fun AdminConsoleDialog(
    visible: Boolean,
    requests: List<PremiumRequestItem>,
    reviewingUserId: String?,
    isDark: Boolean,
    isArabic: Boolean,
    onReviewRequest: (targetUserId: String, approve: Boolean) -> Unit = { _, _ -> },
    onReviewRequestDetailed: ((targetUserId: String, approve: Boolean, rejectionReason: String, planDuration: PremiumPlanDuration) -> Unit)? = null,
    onDeleteRequest: ((targetUserId: String) -> Unit)? = null,
    driveRequests: List<DriveAccessRequestItem> = emptyList(),
    reviewingDriveUserId: String? = null,
    onReviewDriveRequest: ((targetUserId: String, approve: Boolean, rejectionReason: String) -> Unit)? = null,
    onDeleteDriveRequest: ((targetUserId: String) -> Unit)? = null,
    isPrimaryAdmin: Boolean = false,
    secondaryAdmins: List<AdminAccountEntry> = emptyList(),
    isManagingAdmins: Boolean = false,
    onAddSecondaryAdmin: (String) -> Unit = {},
    onRemoveSecondaryAdmin: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    if (!visible) return

    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val textColor = activePreset.onBackground
    val metaColor = activePreset.onSurfaceVariant
    val emerald = if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857)
    val amber = if (effectiveDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    var selectedSection by remember { mutableStateOf(0) } // 0 = Premium, 1 = Google Drive
    val pendingPremiumCount = requests.count { it.parsedStatus == PremiumRequestStatus.PENDING }
    val pendingDriveCount = driveRequests.count { it.parsedStatus == PremiumRequestStatus.PENDING }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)

        FrostedBackdrop(
            isDark = effectiveDark,
            modifier = Modifier
                .fillMaxSize()
                .testTag("admin_console_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("admin_console_close_btn")
                            .adaptiveGlassButtonSurface(
                                shape = CircleShape,
                                isDark = effectiveDark,
                                fallbackBackground = activePreset.surfaceVariant.copy(alpha = 0.72f),
                                fallbackBorderColor = metaColor.copy(alpha = 0.25f)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                onClick = onDismiss
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr("رجوع", "Retour", "Back", "Uɣal"),
                            tint = textColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("لوحة المشرف", "Console Admin", "Admin Console", "Tanakaṭṭut n unebdad"),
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
                                "إدارة طلبات Premium ودعوات Google Drive",
                                "Gérer les demandes Premium et Google Drive",
                                "Manage Premium & Google Drive invite requests",
                                "Sefrek isutaren n Premium d Google Drive"
                            ),
                            fontSize = 12.sp,
                            color = metaColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Section Switcher: Premium | Google Drive
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .widthIn(max = 560.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val sections = listOf(
                        Triple(
                            0,
                            tr("طلبات Premium ($pendingPremiumCount)", "Premium ($pendingPremiumCount)", "Premium ($pendingPremiumCount)", "Premium ($pendingPremiumCount)"),
                            emerald
                        ),
                        Triple(
                            1,
                            tr(
                                "Access Notice ($pendingDriveCount)",
                                "Access Notice ($pendingDriveCount)",
                                "Access Notice ($pendingDriveCount)",
                                "Access Notice ($pendingDriveCount)"
                            ),
                            amber
                        )
                    )
                    sections.forEach { (idx, label, tint) ->
                        val active = selectedSection == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 42.dp)
                                .testTag(if (idx == 0) "admin_section_premium" else "admin_section_drive")
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (active) tint.copy(alpha = if (effectiveDark) 0.22f else 0.14f)
                                    else activePreset.surface.copy(alpha = 0.6f)
                                )
                                .border(
                                    1.dp,
                                    if (active) tint.copy(alpha = 0.58f) else metaColor.copy(alpha = 0.20f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedSection = idx }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (active) tint else metaColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                    if (selectedSection == 0) {
                        AdminPremiumRequestsCard(
                            requests = requests,
                            reviewingUserId = reviewingUserId,
                            isDark = effectiveDark,
                            isArabic = isArabic,
                            onReviewRequest = onReviewRequest,
                            onReviewRequestDetailed = onReviewRequestDetailed,
                            onDeleteRequest = onDeleteRequest,
                            isPrimaryAdmin = isPrimaryAdmin,
                            secondaryAdmins = secondaryAdmins,
                            isManagingAdmins = isManagingAdmins,
                            onAddSecondaryAdmin = onAddSecondaryAdmin,
                            onRemoveSecondaryAdmin = onRemoveSecondaryAdmin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                        )
                    } else {
                        AdminDriveRequestsCard(
                            requests = driveRequests,
                            reviewingUserId = reviewingDriveUserId,
                            isDark = effectiveDark,
                            isArabic = isArabic,
                            onReviewRequest = { uid, approve, reason ->
                                onReviewDriveRequest?.invoke(uid, approve, reason)
                            },
                            onDeleteRequest = onDeleteDriveRequest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

/**
 * Admin Console Card displayed in Account & Cloud for primary and listed admins:
 * - Status filter tabs (All / Pending / Approved / Rejected)
 * - Search by email / name / note
 * - Plan duration grant selector (Monthly / Yearly / Lifetime)
 * - Optional rejection reason composer
 * - Delete request cleanup
 * - Secondary admin manager (for primary admin charfeddine23aa@gmail.com)
 */
@Composable
fun AdminPremiumRequestsCard(
    requests: List<PremiumRequestItem>,
    reviewingUserId: String?,
    isDark: Boolean,
    isArabic: Boolean,
    onReviewRequest: (targetUserId: String, approve: Boolean) -> Unit = { _, _ -> },
    onReviewRequestDetailed: ((targetUserId: String, approve: Boolean, rejectionReason: String, planDuration: PremiumPlanDuration) -> Unit)? = null,
    onDeleteRequest: ((targetUserId: String) -> Unit)? = null,
    isPrimaryAdmin: Boolean = false,
    secondaryAdmins: List<AdminAccountEntry> = emptyList(),
    isManagingAdmins: Boolean = false,
    onAddSecondaryAdmin: (String) -> Unit = {},
    onRemoveSecondaryAdmin: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val textColor = activePreset.onBackground
    val metaColor = activePreset.onSurfaceVariant
    val emerald = if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857)
    val emeraldBase = if (effectiveDark) Color(0xFF10B981) else Color(0xFF059669)
    val gold = Color(0xFFF59E0B)
    val goldBright = Color(0xFFFFD54F)
    val rose = if (effectiveDark) Color(0xFFF43F5E) else Color(0xFFBE123C)

    var selectedTab by remember { mutableStateOf(AdminRequestFilterTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showTeamAdmins by remember { mutableStateOf(false) }
    var newAdminEmailInput by remember { mutableStateOf("") }
    val selectedPlansByUser = remember { mutableStateMapOf<String, PremiumPlanDuration>() }
    val expandedRejectUserIds = remember { mutableStateMapOf<String, Boolean>() }
    val rejectReasonsByUser = remember { mutableStateMapOf<String, String>() }

    val pendingCount = requests.count { it.parsedStatus == PremiumRequestStatus.PENDING }
    val approvedCount = requests.count { it.parsedStatus == PremiumRequestStatus.APPROVED }
    val rejectedCount = requests.count { it.parsedStatus == PremiumRequestStatus.REJECTED }

    val filteredRequests = remember(requests, selectedTab, searchQuery) {
        val tabFiltered = when (selectedTab) {
            AdminRequestFilterTab.ALL -> requests
            AdminRequestFilterTab.PENDING -> requests.filter { it.parsedStatus == PremiumRequestStatus.PENDING }
            AdminRequestFilterTab.APPROVED -> requests.filter { it.parsedStatus == PremiumRequestStatus.APPROVED }
            AdminRequestFilterTab.REJECTED -> requests.filter { it.parsedStatus == PremiumRequestStatus.REJECTED }
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) tabFiltered
        else tabFiltered.filter {
            it.userEmail.lowercase().contains(q) ||
                it.displayName.lowercase().contains(q) ||
                it.note.lowercase().contains(q)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = 1.4.dp,
                brush = Brush.linearGradient(
                    listOf(
                        emerald.copy(alpha = 0.70f),
                        goldBright.copy(alpha = 0.50f),
                        emeraldBase.copy(alpha = 0.65f)
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .testTag("admin_premium_requests_card")
    ) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.EMERALD,
            shape = RoundedCornerShape(24.dp),
            borderWidth = 0.dp,
            customFill = activePreset.surface.copy(alpha = if (effectiveDark) 0.84f else 0.94f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(emeraldBase.copy(alpha = 0.18f))
                            .border(1.dp, emerald.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = emerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr(
                                "لوحة المشرف • طلبات Premium",
                                "Console Admin • Demandes Premium",
                                "Admin Console • Premium Requests",
                                "Tanakaṭṭut n unebdad • Premium"
                            ),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textColor
                        )
                        Text(
                            text = tr(
                                "استقبال وقبول طلبات الانضمام إلى الوضع الذهبي",
                                "Accepter ou refuser les demandes Premium",
                                "Review, grant duration, or decline Premium requests",
                                "Qbel neɣ agi isutaren n Premium"
                            ),
                            fontSize = 11.5.sp,
                            color = metaColor
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (pendingCount > 0) gold.copy(alpha = 0.20f)
                                else emeraldBase.copy(alpha = 0.16f)
                            )
                            .border(
                                1.dp,
                                if (pendingCount > 0) gold.copy(alpha = 0.55f)
                                else emerald.copy(alpha = 0.45f),
                                CircleShape
                            )
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                            .testTag("admin_pending_count_badge")
                    ) {
                        Text(
                            text = if (pendingCount > 0) {
                                if (isArabic) "$pendingCount معلق" else "$pendingCount Pending"
                            } else {
                                "${requests.size}"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (pendingCount > 0) (if (effectiveDark) goldBright else Color(0xFF92400E)) else emerald
                        )
                    }
                }

                // Filter Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tabItems = listOf(
                        Triple(AdminRequestFilterTab.ALL, if (isArabic) "الكل (${requests.size})" else "All (${requests.size})", emerald),
                        Triple(AdminRequestFilterTab.PENDING, if (isArabic) "معلّق ($pendingCount)" else "Pending ($pendingCount)", gold),
                        Triple(AdminRequestFilterTab.APPROVED, if (isArabic) "مقبول ($approvedCount)" else "Approved ($approvedCount)", emerald),
                        Triple(AdminRequestFilterTab.REJECTED, if (isArabic) "مرفوض ($rejectedCount)" else "Rejected ($rejectedCount)", rose)
                    )
                    tabItems.forEach { (tab, label, tint) ->
                        val active = selectedTab == tab
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 34.dp)
                                .testTag("admin_filter_${tab.id}")
                                .clip(CircleShape)
                                .background(
                                    if (active) tint.copy(alpha = 0.22f)
                                    else metaColor.copy(alpha = 0.08f)
                                )
                                .border(
                                    1.dp,
                                    if (active) tint.copy(alpha = 0.65f) else metaColor.copy(alpha = 0.18f),
                                    CircleShape
                                )
                                .clickable { selectedTab = tab }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (active) tint else metaColor
                            )
                        }
                    }
                }

                // Search input
                if (requests.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = metaColor, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = null, tint = metaColor, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        placeholder = {
                            Text(
                                text = tr("بحث بالبريد أو الاسم...", "Rechercher par e-mail...", "Search by email or name...", "Nadi s imayl..."),
                                fontSize = 12.sp,
                                color = metaColor.copy(alpha = 0.7f)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = emerald,
                            unfocusedBorderColor = metaColor.copy(alpha = 0.25f),
                            focusedTextColor = textColor,
                            unfocusedTextColor = textColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_requests_search_input")
                    )
                }

                HorizontalDivider(color = metaColor.copy(alpha = 0.16f))

                if (filteredRequests.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(metaColor.copy(alpha = 0.08f))
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("admin_requests_empty_state"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MarkEmailUnread,
                            contentDescription = null,
                            tint = metaColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (requests.isEmpty()) {
                                tr(
                                    "لا توجد طلبات انضمام إلى Premium حالياً",
                                    "Aucune demande Premium pour le moment",
                                    "No Premium activation requests yet",
                                    "Ulac isutaren n Premium tura"
                                )
                            } else {
                                tr(
                                    "لا توجد نتائج مطابقة للفلتر أو البحث",
                                    "Aucun résultat correspondant",
                                    "No requests match this filter",
                                    "Ulac igemmaḍ"
                                )
                            },
                            fontSize = 12.sp,
                            color = metaColor
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        filteredRequests.forEach { req ->
                            val status = req.parsedStatus
                            val isBusy = reviewingUserId == req.userId
                            val chosenPlan = selectedPlansByUser[req.userId] ?: req.parsedPlanDuration
                            val rejectExpanded = expandedRejectUserIds[req.userId] == true
                            val rejectReasonDraft = rejectReasonsByUser[req.userId].orEmpty()

                            val timeLabel = remember(req.updatedAt) {
                                if (req.updatedAt > 0L) {
                                    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(req.updatedAt))
                                } else ""
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (effectiveDark) Color.Black.copy(alpha = 0.24f)
                                        else Color.White.copy(alpha = 0.72f)
                                    )
                                    .border(
                                        1.dp,
                                        when (status) {
                                            PremiumRequestStatus.PENDING -> gold.copy(alpha = 0.42f)
                                            PremiumRequestStatus.APPROVED -> emeraldBase.copy(alpha = 0.35f)
                                            PremiumRequestStatus.REJECTED,
                                            PremiumRequestStatus.NONE -> rose.copy(alpha = 0.30f)
                                        },
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(12.dp)
                                    .testTag("admin_request_item_${req.userId}"),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = req.displayName.ifBlank { req.userEmail.substringBefore('@') },
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                req.userEmail.takeIf { it.isNotBlank() },
                                                timeLabel.takeIf { it.isNotBlank() }
                                            ).joinToString(" • "),
                                            fontSize = 11.sp,
                                            color = metaColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(Modifier.width(6.dp))

                                    val (badgeText, badgeColor) = when {
                                        req.isExpired() -> tr("منتهي", "Expiré", "Expired", "Yekfa") to gold
                                        status == PremiumRequestStatus.PENDING -> tr("معلّق", "En attente", "Pending", "Yettṛaǧu") to gold
                                        status == PremiumRequestStatus.APPROVED -> tr("مقبول ✓", "Approuvé ✓", "Approved ✓", "Yettwaqbel ✓") to emerald
                                        else -> tr("مرفوض", "Refusé", "Rejected", "Yettwagi") to rose
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(badgeColor.copy(alpha = 0.16f))
                                            .border(1.dp, badgeColor.copy(alpha = 0.45f), CircleShape)
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = badgeText,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor
                                        )
                                    }

                                    if (onDeleteRequest != null) {
                                        IconButton(
                                            onClick = { onDeleteRequest(req.userId) },
                                            enabled = reviewingUserId == null,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(34.dp)
                                                .testTag("admin_delete_request_${req.userId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = tr("حذف الطلب", "Supprimer", "Delete request", "Kkes"),
                                                tint = metaColor,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }

                                if (req.note.isNotBlank()) {
                                    Text(
                                        text = req.note,
                                        fontSize = 12.sp,
                                        color = textColor.copy(alpha = 0.88f),
                                        lineHeight = 16.sp
                                    )
                                }

                                if (status == PremiumRequestStatus.APPROVED && req.expiresAt > 0L) {
                                    Text(
                                        text = if (isArabic) {
                                            "المدة: ${planDurationLabel(req.parsedPlanDuration, true)} • حتى ${formatExpiryDate(req.expiresAt)}"
                                        } else {
                                            "Plan: ${planDurationLabel(req.parsedPlanDuration, false)} • Expires ${formatExpiryDate(req.expiresAt)}"
                                        },
                                        fontSize = 11.sp,
                                        color = emerald
                                    )
                                } else if (status == PremiumRequestStatus.REJECTED && req.rejectionReason.isNotBlank()) {
                                    Text(
                                        text = if (isArabic) "سبب الرفض: ${req.rejectionReason}" else "Reason: ${req.rejectionReason}",
                                        fontSize = 11.sp,
                                        color = rose
                                    )
                                }

                                // Plan Duration Picker row when request can be approved/renewed
                                if (status != PremiumRequestStatus.APPROVED || req.isExpired()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = tr("المدة:", "Durée :", "Plan:", "Tanzagt:"),
                                            fontSize = 11.sp,
                                            color = metaColor
                                        )
                                        PremiumPlanDuration.entries.forEach { plan ->
                                            val isSelected = chosenPlan == plan
                                            Box(
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 30.dp)
                                                    .testTag("admin_plan_${req.userId}_${plan.id}")
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .background(
                                                        if (isSelected) emeraldBase.copy(alpha = 0.22f)
                                                        else metaColor.copy(alpha = 0.08f)
                                                    )
                                                    .border(
                                                        1.dp,
                                                        if (isSelected) emerald else metaColor.copy(alpha = 0.20f),
                                                        RoundedCornerShape(9.dp)
                                                    )
                                                    .clickable { selectedPlansByUser[req.userId] = plan }
                                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = shortPlanLabel(plan, isArabic),
                                                    fontSize = 10.5.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) emerald else metaColor
                                                )
                                            }
                                        }
                                    }
                                }

                                // Optional Rejection Reason Composer toggle & input
                                if (status != PremiumRequestStatus.REJECTED) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Start
                                    ) {
                                        Text(
                                            text = if (rejectExpanded) {
                                                tr("إخفاء سبب الرفض ▲", "Masquer le motif ▲", "Hide rejection reason ▲", "Ffer ▲")
                                            } else {
                                                tr("+ إضافة سبب للرفض (اختياري)", "+ Motif du refus (optionnel)", "+ Add rejection reason (optional)", "+ Rnu sebba")
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = metaColor,
                                            modifier = Modifier
                                                .testTag("admin_reject_reason_toggle_${req.userId}")
                                                .clickable {
                                                    expandedRejectUserIds[req.userId] = !rejectExpanded
                                                }
                                                .padding(vertical = 2.dp)
                                        )
                                    }

                                    AnimatedVisibility(visible = rejectExpanded) {
                                        OutlinedTextField(
                                            value = rejectReasonDraft,
                                            onValueChange = { if (it.length <= 300) rejectReasonsByUser[req.userId] = it },
                                            singleLine = true,
                                            label = {
                                                Text(
                                                    text = tr("سبب الرفض للمستخدم", "Motif du refus", "Rejection reason", "Sebba n tugin"),
                                                    fontSize = 11.5.sp
                                                )
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = rose,
                                                unfocusedBorderColor = rose.copy(alpha = 0.35f),
                                                focusedTextColor = textColor,
                                                unfocusedTextColor = textColor
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("admin_reject_reason_input_${req.userId}")
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (status != PremiumRequestStatus.APPROVED || req.isExpired()) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 42.dp)
                                                .testTag("admin_approve_request_${req.userId}")
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(emeraldBase.copy(alpha = if (effectiveDark) 0.22f else 0.15f))
                                                .border(1.dp, emerald.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                                                .clickable(enabled = reviewingUserId == null) {
                                                    if (onReviewRequestDetailed != null) {
                                                        onReviewRequestDetailed(req.userId, true, "", chosenPlan)
                                                    } else {
                                                        onReviewRequest(req.userId, true)
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            if (isBusy) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(15.dp),
                                                    strokeWidth = 2.dp,
                                                    color = emerald
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = emerald,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = tr("قبول الطلب", "Accepter", "Approve", "Qbel"),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = emerald
                                            )
                                        }
                                    }

                                    if (status != PremiumRequestStatus.REJECTED) {
                                        Row(
                                            modifier = Modifier
                                                .weight(if (status == PremiumRequestStatus.APPROVED && !req.isExpired()) 1f else 0.72f)
                                                .defaultMinSize(minHeight = 42.dp)
                                                .testTag("admin_reject_request_${req.userId}")
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(rose.copy(alpha = if (effectiveDark) 0.16f else 0.10f))
                                                .border(1.dp, rose.copy(alpha = 0.38f), RoundedCornerShape(12.dp))
                                                .clickable(enabled = reviewingUserId == null) {
                                                    if (onReviewRequestDetailed != null) {
                                                        onReviewRequestDetailed(req.userId, false, rejectReasonDraft, chosenPlan)
                                                    } else {
                                                        onReviewRequest(req.userId, false)
                                                    }
                                                    expandedRejectUserIds[req.userId] = false
                                                }
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = null,
                                                tint = rose,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (status == PremiumRequestStatus.APPROVED) {
                                                    tr("إيقاف", "Révoquer", "Revoke", "Sḥbes")
                                                } else {
                                                    tr("رفض", "Refuser", "Reject", "Agi")
                                                },
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = rose
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Dynamic Secondary Admins Manager (Primary Admin Only)
                if (isPrimaryAdmin) {
                    HorizontalDivider(color = metaColor.copy(alpha = 0.16f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("admin_team_toggle")
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showTeamAdmins = !showTeamAdmins }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.AddModerator, contentDescription = null, tint = emerald, modifier = Modifier.size(18.dp))
                            Text(
                                text = tr(
                                    "إدارة المشرفين الإضافيين (${secondaryAdmins.size})",
                                    "Gérer les admins (${secondaryAdmins.size})",
                                    "Manage Team Admins (${secondaryAdmins.size})",
                                    "Inebdaden (${secondaryAdmins.size})"
                                ),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                        Icon(
                            imageVector = if (showTeamAdmins) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = metaColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = showTeamAdmins) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(metaColor.copy(alpha = 0.08f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isArabic) {
                                    "المشرف الرئيسي: ${AdminAccountPolicy.ADMIN_EMAIL}"
                                } else {
                                    "Primary Admin: ${AdminAccountPolicy.ADMIN_EMAIL}"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = emerald
                            )
                            secondaryAdmins.forEach { adminEntry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(activePreset.surface.copy(alpha = 0.55f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = adminEntry.email,
                                        fontSize = 11.5.sp,
                                        color = textColor,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(
                                        onClick = { onRemoveSecondaryAdmin(adminEntry.email) },
                                        enabled = !isManagingAdmins,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(32.dp)
                                            .testTag("admin_remove_admin_${adminEntry.email}")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = rose, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newAdminEmailInput,
                                    onValueChange = { newAdminEmailInput = it },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Done
                                    ),
                                    placeholder = {
                                        Text(
                                            text = tr("إيميل المشرف الجديد...", "E-mail du nouvel admin...", "New admin email...", "Imayl..."),
                                            fontSize = 11.5.sp
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_add_admin_input")
                                )
                                FluffyButton(
                                    onClick = {
                                        if (newAdminEmailInput.isNotBlank()) {
                                            onAddSecondaryAdmin(newAdminEmailInput)
                                            newAdminEmailInput = ""
                                        }
                                    },
                                    enabled = !isManagingAdmins && newAdminEmailInput.contains("@"),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("admin_add_admin_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = emeraldBase,
                                        contentColor = Color.White
                                    ),
                                    accentTint = emeraldBase
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDriveRequestsCard(
    requests: List<DriveAccessRequestItem>,
    reviewingUserId: String?,
    isDark: Boolean,
    isArabic: Boolean,
    onReviewRequest: (targetUserId: String, approve: Boolean, rejectionReason: String) -> Unit,
    onDeleteRequest: ((targetUserId: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val textColor = activePreset.onBackground
    val metaColor = activePreset.onSurfaceVariant
    val emerald = if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857)
    val emeraldBase = if (effectiveDark) Color(0xFF10B981) else Color(0xFF059669)
    val gold = Color(0xFFF59E0B)
    val goldBright = Color(0xFFFFD54F)
    val rose = if (effectiveDark) Color(0xFFF43F5E) else Color(0xFFBE123C)

    val expandedRejectUserIds = remember { mutableStateMapOf<String, Boolean>() }
    val rejectReasonsByUser = remember { mutableStateMapOf<String, String>() }
    var selectedTab by remember { mutableStateOf(AdminRequestFilterTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val pendingCount = requests.count { it.parsedStatus == PremiumRequestStatus.PENDING }
    val approvedCount = requests.count { it.parsedStatus == PremiumRequestStatus.APPROVED }
    val rejectedCount = requests.count { it.parsedStatus == PremiumRequestStatus.REJECTED || it.parsedStatus == PremiumRequestStatus.NONE }

    val filteredRequests = remember(requests, selectedTab, searchQuery) {
        val q = searchQuery.trim().lowercase()
        requests.filter { req ->
            val st = req.parsedStatus
            val matchesTab = when (selectedTab) {
                AdminRequestFilterTab.ALL -> true
                AdminRequestFilterTab.PENDING -> st == PremiumRequestStatus.PENDING
                AdminRequestFilterTab.APPROVED -> st == PremiumRequestStatus.APPROVED
                AdminRequestFilterTab.REJECTED -> st == PremiumRequestStatus.REJECTED || st == PremiumRequestStatus.NONE
            }
            val matchesQuery = q.isBlank() ||
                req.userEmail.lowercase().contains(q) ||
                req.displayName.lowercase().contains(q) ||
                req.note.lowercase().contains(q)
            matchesTab && matchesQuery
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = 1.4.dp,
                brush = Brush.linearGradient(
                    listOf(
                        goldBright.copy(alpha = 0.68f),
                        emerald.copy(alpha = 0.45f),
                        gold.copy(alpha = 0.62f)
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .testTag("admin_drive_requests_card")
    ) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.FROST,
            shape = RoundedCornerShape(24.dp),
            borderWidth = 0.dp,
            customFill = activePreset.surface.copy(alpha = if (effectiveDark) 0.84f else 0.94f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(gold.copy(alpha = 0.18f))
                            .border(1.dp, gold.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = if (effectiveDark) goldBright else Color(0xFFB45309),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr(
                                "Access Notice • طلبات Google Drive",
                                "Access Notice • Google Drive",
                                "Access Notice • Google Drive",
                                "Access Notice • Google Drive"
                            ),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textColor
                        )
                        Text(
                            text = tr(
                                "موافقة أو سحب ترخيص Google Drive وحذف الطلبات (Invite only)",
                                "Approuver, révoquer l'accès ou supprimer les demandes",
                                "Approve, revoke access, or delete Invite only Drive requests",
                                "Qbel, kkes tasiregt neɣ kkes isutaren n Google Drive"
                            ),
                            fontSize = 11.5.sp,
                            color = metaColor
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(gold.copy(alpha = 0.18f))
                            .border(1.dp, gold.copy(alpha = 0.52f), CircleShape)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                            .testTag("admin_drive_invite_only_badge")
                    ) {
                        Text(
                            text = "Invite only",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (effectiveDark) goldBright else Color(0xFF92400E)
                        )
                    }
                }

                // Filter Tabs: All / Pending / Approved / Rejected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tabItems = listOf(
                        Triple(AdminRequestFilterTab.ALL, if (isArabic) "الكل (${requests.size})" else "All (${requests.size})", emerald),
                        Triple(AdminRequestFilterTab.PENDING, if (isArabic) "معلّق ($pendingCount)" else "Pending ($pendingCount)", gold),
                        Triple(AdminRequestFilterTab.APPROVED, if (isArabic) "مرخّص ($approvedCount)" else "Approved ($approvedCount)", emerald),
                        Triple(AdminRequestFilterTab.REJECTED, if (isArabic) "مسحوب/مرفوض ($rejectedCount)" else "Revoked ($rejectedCount)", rose)
                    )
                    tabItems.forEach { (tab, label, tint) ->
                        val active = selectedTab == tab
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 34.dp)
                                .testTag("admin_drive_filter_${tab.id}")
                                .clip(CircleShape)
                                .background(
                                    if (active) tint.copy(alpha = 0.22f)
                                    else metaColor.copy(alpha = 0.08f)
                                )
                                .border(
                                    1.dp,
                                    if (active) tint.copy(alpha = 0.65f) else metaColor.copy(alpha = 0.18f),
                                    CircleShape
                                )
                                .clickable { selectedTab = tab }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (active) tint else metaColor
                            )
                        }
                    }
                }

                if (requests.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = metaColor, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = null, tint = metaColor, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        placeholder = {
                            Text(
                                text = tr("بحث بالبريد أو الاسم...", "Rechercher par e-mail...", "Search by email or name...", "Nadi s imayl..."),
                                fontSize = 12.sp,
                                color = metaColor.copy(alpha = 0.7f)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = gold,
                            unfocusedBorderColor = metaColor.copy(alpha = 0.25f),
                            focusedTextColor = textColor,
                            unfocusedTextColor = textColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_drive_requests_search_input")
                    )
                }

                HorizontalDivider(color = metaColor.copy(alpha = 0.16f))

                if (filteredRequests.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(metaColor.copy(alpha = 0.08f))
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MarkEmailUnread,
                            contentDescription = null,
                            tint = metaColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tr(
                                "لا توجد طلبات دعوة Google Drive مطابقة حالياً",
                                "Aucune demande Google Drive correspondante",
                                "No matching Google Drive invite requests",
                                "Ulac isutaren n Google Drive tura"
                            ),
                            fontSize = 12.sp,
                            color = metaColor
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        filteredRequests.forEach { req ->
                            val status = req.parsedStatus
                            val isBusy = reviewingUserId == req.userId
                            val rejectExpanded = expandedRejectUserIds[req.userId] == true
                            val rejectReasonDraft = rejectReasonsByUser[req.userId].orEmpty()
                            val timeLabel = remember(req.updatedAt) {
                                if (req.updatedAt > 0L) {
                                    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(req.updatedAt))
                                } else ""
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (effectiveDark) Color.Black.copy(alpha = 0.24f)
                                        else Color.White.copy(alpha = 0.72f)
                                    )
                                    .border(
                                        1.dp,
                                        when (status) {
                                            PremiumRequestStatus.PENDING -> gold.copy(alpha = 0.42f)
                                            PremiumRequestStatus.APPROVED -> emeraldBase.copy(alpha = 0.35f)
                                            PremiumRequestStatus.REJECTED,
                                            PremiumRequestStatus.NONE -> rose.copy(alpha = 0.30f)
                                        },
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(12.dp)
                                    .testTag("admin_drive_request_item_${req.userId}"),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = req.displayName.ifBlank { req.userEmail.substringBefore('@') },
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                req.userEmail.takeIf { it.isNotBlank() },
                                                timeLabel.takeIf { it.isNotBlank() }
                                            ).joinToString(" • "),
                                            fontSize = 11.sp,
                                            color = metaColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(Modifier.width(6.dp))

                                    val (badgeText, badgeColor) = when (status) {
                                        PremiumRequestStatus.PENDING -> tr("معلّق", "En attente", "Pending", "Yettṛaǧu") to gold
                                        PremiumRequestStatus.APPROVED -> tr("مقبول ✓", "Approuvé ✓", "Approved ✓", "Yettwaqbel ✓") to emerald
                                        PremiumRequestStatus.REJECTED,
                                        PremiumRequestStatus.NONE -> tr("مرفوض", "Refusé", "Rejected", "Yettwagi") to rose
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(badgeColor.copy(alpha = 0.16f))
                                            .border(1.dp, badgeColor.copy(alpha = 0.45f), CircleShape)
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = badgeText,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor
                                        )
                                    }

                                    if (onDeleteRequest != null) {
                                        IconButton(
                                            onClick = { onDeleteRequest(req.userId) },
                                            enabled = reviewingUserId == null,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(34.dp)
                                                .testTag("admin_delete_drive_request_${req.userId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = tr("حذف الطلب", "Supprimer", "Delete request", "Kkes"),
                                                tint = metaColor,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }

                                if (req.note.isNotBlank()) {
                                    Text(
                                        text = req.note,
                                        fontSize = 12.sp,
                                        color = textColor.copy(alpha = 0.88f),
                                        lineHeight = 16.sp
                                    )
                                }

                                if (status == PremiumRequestStatus.REJECTED && req.rejectionReason.isNotBlank()) {
                                    Text(
                                        text = if (isArabic) "سبب الرفض: ${req.rejectionReason}" else "Reason: ${req.rejectionReason}",
                                        fontSize = 11.sp,
                                        color = rose
                                    )
                                }

                                if (status != PremiumRequestStatus.REJECTED) {
                                    Text(
                                        text = if (rejectExpanded) {
                                            tr("إخفاء سبب الرفض ▲", "Masquer le motif ▲", "Hide rejection reason ▲", "Ffer ▲")
                                        } else {
                                            tr("+ إضافة سبب للرفض (اختياري)", "+ Motif du refus (optionnel)", "+ Add rejection reason (optional)", "+ Rnu sebba")
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = metaColor,
                                        modifier = Modifier
                                            .clickable { expandedRejectUserIds[req.userId] = !rejectExpanded }
                                            .padding(vertical = 2.dp)
                                    )

                                    AnimatedVisibility(visible = rejectExpanded) {
                                        OutlinedTextField(
                                            value = rejectReasonDraft,
                                            onValueChange = { if (it.length <= 300) rejectReasonsByUser[req.userId] = it },
                                            singleLine = true,
                                            label = {
                                                Text(
                                                    text = tr("سبب الرفض", "Motif du refus", "Rejection reason", "Sebba n tugin"),
                                                    fontSize = 11.5.sp
                                                )
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (status != PremiumRequestStatus.APPROVED) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 42.dp)
                                                .testTag("admin_approve_drive_request_${req.userId}")
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(emeraldBase.copy(alpha = if (effectiveDark) 0.22f else 0.15f))
                                                .border(1.dp, emerald.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                                                .clickable(enabled = reviewingUserId == null) {
                                                    onReviewRequest(req.userId, true, "")
                                                }
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            if (isBusy) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(15.dp),
                                                    strokeWidth = 2.dp,
                                                    color = emerald
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = emerald,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = tr("قبول", "Accepter", "Approve", "Qbel"),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = emerald
                                            )
                                        }
                                    }

                                    if (status != PremiumRequestStatus.REJECTED) {
                                        Row(
                                            modifier = Modifier
                                                .weight(if (status == PremiumRequestStatus.APPROVED) 1f else 0.72f)
                                                .defaultMinSize(minHeight = 42.dp)
                                                .testTag("admin_reject_drive_request_${req.userId}")
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(rose.copy(alpha = if (effectiveDark) 0.16f else 0.10f))
                                                .border(1.dp, rose.copy(alpha = 0.38f), RoundedCornerShape(12.dp))
                                                .clickable(enabled = reviewingUserId == null) {
                                                    onReviewRequest(req.userId, false, rejectReasonDraft)
                                                    expandedRejectUserIds[req.userId] = false
                                                }
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = null,
                                                tint = rose,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (status == PremiumRequestStatus.APPROVED) {
                                                    tr("سحب الترخيص", "Révoquer l'accès", "Revoke Access", "Kkes tasiregt")
                                                } else {
                                                    tr("رفض", "Refuser", "Reject", "Agi")
                                                },
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = rose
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

@Composable
private fun PerksComparePill(
    effectiveDark: Boolean,
    goldRich: Color,
    goldBright: Color,
    goldDeep: Color,
    onOpenFullDetails: () -> Unit
) {
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 46.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(goldRich.copy(alpha = 0.14f))
            .border(1.dp, goldRich.copy(alpha = 0.40f), RoundedCornerShape(15.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onOpenFullDetails
            )
            .padding(horizontal = 12.dp)
            .testTag("profile_premium_compare_btn"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = tr("المزايا", "Avantages", "Perks", "Imennayen"),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (effectiveDark) goldBright else goldDeep
        )
    }
}

@Composable
private fun LuxuryPerkMiniChip(
    icon: ImageVector,
    label: String,
    isDark: Boolean
) {
    val goldTint = if (isDark) Color(0xFFFFE082) else Color(0xFF92400E)
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xFFF59E0B).copy(alpha = if (isDark) 0.16f else 0.12f))
            .border(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = goldTint, modifier = Modifier.size(13.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = goldTint
        )
    }
}
