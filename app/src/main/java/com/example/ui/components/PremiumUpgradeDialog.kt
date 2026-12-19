package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.GlassTint
import com.example.data.model.PremiumRequestItem
import com.example.data.model.PremiumRequestStatus
import com.example.ui.glass.FrostedBackdrop
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppThemePreset

/**
 * Refined Free / Premium badge positioned beside the username on AccountProfileScreen.
 * - Free: Sleek silver-slate frosted capsule framing.
 * - Premium: Luxurious multi-stop royal gold & champagne metallic gradient frame with animated sheen.
 */
@Composable
fun AccountTierBadge(
    isPremium: Boolean,
    isDark: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePreset = LocalAppThemePreset.current

    if (isPremium) {
        Box(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .testTag("account_tier_badge")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = false, radius = 18.dp),
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.WorkspacePremium,
                contentDescription = if (isArabic) "حساب Premium" else "Premium Account",
                tint = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
                modifier = Modifier.size(20.dp)
            )
        }
    } else {
        val freeBorderBrush = Brush.linearGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF94A3B8).copy(alpha = 0.65f),
                    Color(0xFF475569).copy(alpha = 0.45f),
                    activePreset.primary.copy(alpha = 0.50f)
                )
            } else {
                listOf(
                    Color(0xFF64748B).copy(alpha = 0.55f),
                    Color(0xFF94A3B8).copy(alpha = 0.45f),
                    activePreset.primary.copy(alpha = 0.45f)
                )
            }
        )
        val freeFill = if (isDark) {
            Color(0xFF1E293B).copy(alpha = 0.72f)
        } else {
            Color(0xFFF1F5F9).copy(alpha = 0.92f)
        }
        val freeTextColor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF334155)

        Row(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .testTag("account_tier_badge")
                .clip(CircleShape)
                .background(freeFill)
                .border(width = 1.2.dp, brush = freeBorderBrush, shape = CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true),
                    onClick = onClick
                )
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(activePreset.primary.copy(alpha = 0.85f))
            )
            Text(
                text = "Free",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                color = freeTextColor
            )
        }
    }
}

/**
 * Interactive Premium Upgrade Request Dialog.
 * Allows users to send an activation request that is reviewed and approved by Admin.
 */
@Composable
fun PremiumUpgradeDialog(
    visible: Boolean,
    isPremium: Boolean,
    isDark: Boolean,
    isArabic: Boolean,
    isCloudLinked: Boolean = true,
    ownRequest: PremiumRequestItem? = null,
    isSubmittingRequest: Boolean = false,
    onRequestAuth: () -> Unit = {},
    onSubmitActivationRequest: (String) -> Unit = {},
    onSubmitActivationRequestWithPlan: ((note: String, plan: com.example.data.model.PremiumPlanDuration) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    if (!visible) return

    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val titleColor = if (effectiveDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val bodyColor = if (effectiveDark) Color(0xFFCBD5E1) else Color(0xFF475569)

    var noteInput by remember(ownRequest?.note) { mutableStateOf(ownRequest?.note.orEmpty()) }
    var selectedPlan by remember(ownRequest?.planDuration) {
        mutableStateOf(ownRequest?.parsedPlanDuration ?: com.example.data.model.PremiumPlanDuration.LIFETIME)
    }
    val requestStatus = ownRequest?.parsedStatus ?: PremiumRequestStatus.NONE

    val goldAccent = Color(0xFFF59E0B)
    val goldBright = Color(0xFFFFD54F)
    val cardBorderBrush = Brush.linearGradient(
        colors = listOf(
            goldBright.copy(alpha = 0.85f),
            goldAccent.copy(alpha = 0.45f),
            activePreset.primary.copy(alpha = 0.55f),
            goldBright.copy(alpha = 0.85f)
        )
    )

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
            modifier = Modifier.fillMaxSize()
        ) {
            PremiumUpgradeContent(
                isPremium = isPremium,
                isDark = effectiveDark,
                isArabic = isArabic,
                isCloudLinked = isCloudLinked,
                ownRequest = ownRequest,
                isSubmittingRequest = isSubmittingRequest,
                onRequestAuth = onRequestAuth,
                onSubmitActivationRequest = onSubmitActivationRequest,
                onSubmitActivationRequestWithPlan = onSubmitActivationRequestWithPlan,
                onDismiss = onDismiss,
                showTopBar = true,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))
            )
        }
    }
}

@Composable
fun PremiumUpgradeContent(
    isPremium: Boolean,
    isDark: Boolean,
    isArabic: Boolean,
    isCloudLinked: Boolean = true,
    ownRequest: PremiumRequestItem? = null,
    isSubmittingRequest: Boolean = false,
    onRequestAuth: () -> Unit = {},
    onSubmitActivationRequest: (String) -> Unit = {},
    onSubmitActivationRequestWithPlan: ((note: String, plan: com.example.data.model.PremiumPlanDuration) -> Unit)? = null,
    onDismiss: () -> Unit = {},
    showTopBar: Boolean = false,
    modifier: Modifier = Modifier
) {
    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val titleColor = if (effectiveDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val bodyColor = if (effectiveDark) Color(0xFFCBD5E1) else Color(0xFF475569)

    var noteInput by remember(ownRequest?.note) { mutableStateOf(ownRequest?.note.orEmpty()) }
    var selectedPlan by remember(ownRequest?.planDuration) {
        mutableStateOf(ownRequest?.parsedPlanDuration ?: com.example.data.model.PremiumPlanDuration.LIFETIME)
    }
    val requestStatus = ownRequest?.parsedStatus ?: PremiumRequestStatus.NONE

    val goldAccent = Color(0xFFF59E0B)
    val goldBright = Color(0xFFFFD54F)
    val cardBorderBrush = Brush.linearGradient(
        colors = listOf(
            goldBright.copy(alpha = 0.85f),
            goldAccent.copy(alpha = 0.45f),
            activePreset.primary.copy(alpha = 0.55f),
            goldBright.copy(alpha = 0.85f)
        )
    )
    val contentHorizontalPad = if (showTopBar) 20.dp else 0.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("fluffy_crown_vip_screen")
    ) {
        if (showTopBar) {
                // Full-screen Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(activePreset.surfaceVariant.copy(alpha = if (effectiveDark) 0.70f else 0.90f))
                            .border(1.dp, goldAccent.copy(alpha = 0.35f), CircleShape)
                            .testTag("premium_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isArabic) "إغلاق" else "Close",
                            tint = titleColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text = if (isArabic) "عضوية VIP الملكية" else "VIP Membership",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleColor,
                        modifier = Modifier.weight(1f)
                    )
                }
        }

                Column(
                    modifier = (if (showTopBar) {
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                    })
                        .fillMaxWidth()
                        .padding(horizontal = contentHorizontalPad, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .clip(RoundedCornerShape(30.dp))
                            .border(width = 1.6.dp, brush = cardBorderBrush, shape = RoundedCornerShape(30.dp))
                    ) {
                    LiquidGlassCard(
                        isDark = effectiveDark,
                        tint = GlassTint.AMBER,
                        shape = RoundedCornerShape(30.dp),
                        borderWidth = 0.dp,
                        customFill = activePreset.surface.copy(alpha = if (effectiveDark) 0.92f else 0.97f),
                        isOverlaySurface = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                goldAccent.copy(alpha = 0.32f),
                                                goldBright.copy(alpha = 0.10f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                    .border(
                                        width = 1.6.dp,
                                        brush = Brush.linearGradient(listOf(goldBright, goldAccent)),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WorkspacePremium,
                                    contentDescription = null,
                                    tint = goldBright,
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                    if (isPremium) {
                        Text(
                            text = if (isArabic) "وضع Premium مفعّل بالكامل" else "Premium Mode Active",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = titleColor,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (isArabic) {
                                "حسابك في الوضع المدفوع الفاخر. جميع الخلفيات الحصرية الـ 20 متاحة ومفتوحة لك الآن."
                            } else {
                                "Your account has Premium access. All 20 exclusive luxury backgrounds are unlocked."
                            },
                            fontSize = 13.5.sp,
                            color = bodyColor,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF10B981).copy(alpha = 0.14f))
                                .border(1.dp, Color(0xFF10B981).copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = Color(0xFF34D399),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = if (ownRequest != null && ownRequest.expiresAt > 0L) {
                                    val dateStr = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
                                        .format(java.util.Date(ownRequest.expiresAt))
                                    if (isArabic) "مفعّل حتى $dateStr" else "Active until $dateStr"
                                } else {
                                    if (isArabic) "تم فتح 20 خلفية فاخرة وإطار Premium الذهبي" else "20 Luxury Backgrounds & Gold Frame Unlocked"
                                },
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (effectiveDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                            )
                        }
                        FluffyButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = goldAccent,
                                contentColor = Color(0xFF1F1200)
                            ),
                            accentTint = goldAccent
                        ) {
                            Text(
                                text = if (isArabic) "متابعة" else "Continue",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        Text(
                            text = if (isArabic) "عضوية Fluffy Crown VIP" else "Fluffy Crown VIP",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = titleColor,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = if (isArabic) {
                                "هذه الميزة مخصصة لأعضاء Fluffy Crown VIP. أرسل طلب التفعيل ليتم قبولك وفتح جميع المزايا."
                            } else {
                                "Unlock Fluffy Crown VIP to access this feature. Send an activation request for Admin approval."
                            },
                            fontSize = 13.sp,
                            color = bodyColor,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp
                        )

                        // Perks Summary Box
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(goldAccent.copy(alpha = if (effectiveDark) 0.10f else 0.08f))
                                .border(1.dp, goldAccent.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val perkRows = if (isArabic) {
                                listOf(
                                    Icons.Default.AutoAwesome to "المساعد الذكي AI + OCR + بطاقات المراجعة بدون حد يومي",
                                    Icons.Default.CheckCircle to "100 صفحة للمسودة + مجلدات متداخلة غير محدودة",
                                    Icons.Default.CheckCircle to "سجل 20 نسخة احتياطية + نقاط استعادة يدوية",
                                    Icons.Default.CheckCircle to "خريطة المعرفة التفاعلية الكاملة والماسح الاحترافي (PDF/توقيع)",
                                    Icons.Default.Wallpaper to "فتح 20 خلفية فاخرة + ثيمات حصرية + الشارة الذهبية"
                                )
                            } else {
                                listOf(
                                    Icons.Default.AutoAwesome to "Unlimited Free AI Assistant, OCR AI & Smart Flashcards",
                                    Icons.Default.CheckCircle to "Up to 100 pages per note + unlimited nested folders",
                                    Icons.Default.CheckCircle to "Full 20-version history & manual checkpoints",
                                    Icons.Default.CheckCircle to "Interactive Knowledge Graph & Scanner Pro (E-Sign / OCR PDF)",
                                    Icons.Default.Wallpaper to "20 Luxury Backgrounds, Signature Themes & Gold VIP Badge"
                                )
                            }
                            perkRows.forEach { (icon, labelText) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = goldBright,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = labelText,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = titleColor
                                    )
                                }
                            }
                        }

                        if (!isCloudLinked) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .weight(0.38f)
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) "إلغاء" else "Cancel",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = bodyColor
                                    )
                                }
                                FluffyButton(
                                    onClick = {
                                        onDismiss()
                                        onRequestAuth()
                                    },
                                    modifier = Modifier
                                        .weight(0.62f)
                                        .height(48.dp)
                                        .testTag("premium_dialog_link_google_btn"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = goldAccent,
                                        contentColor = Color(0xFF1F1200)
                                    ),
                                    accentTint = goldAccent
                                ) {
                                    Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isArabic) "ربط حساب Google" else "Link Google",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        } else if (requestStatus == PremiumRequestStatus.PENDING) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(goldAccent.copy(alpha = 0.14f))
                                    .border(1.dp, goldAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("premium_dialog_pending_badge"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HourglassTop,
                                    contentDescription = null,
                                    tint = goldBright,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (isArabic) {
                                        "تم إرسال طلبك بنجاح — سيتم التفعيل تلقائياً فور موافقة الـ Admin ✨"
                                    } else {
                                        "Request sent — Premium activates automatically upon Admin approval ✨"
                                    },
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = titleColor
                                )
                            }

                            FluffyButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = goldAccent,
                                    contentColor = Color(0xFF1F1200)
                                ),
                                accentTint = goldAccent
                            ) {
                                Text(
                                    text = if (isArabic) "حسناً" else "Got It",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        } else {
                            if (requestStatus == PremiumRequestStatus.REJECTED) {
                                val reasonMsg = ownRequest?.rejectionReason?.takeIf { it.isNotBlank() }
                                Text(
                                    text = if (reasonMsg != null) {
                                        if (isArabic) "تم رفض الطلب السابق: $reasonMsg" else "Declined: $reasonMsg"
                                    } else {
                                        if (isArabic) {
                                            "لم يتم قبول الطلب السابق — يمكنك إرسال طلب جديد"
                                        } else {
                                            "Previous request declined — you can send a new request"
                                        }
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFF87171),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            // Plan Selector Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                com.example.data.model.PremiumPlanDuration.entries.forEach { plan ->
                                    val isSelected = selectedPlan == plan
                                    val label = when (plan) {
                                        com.example.data.model.PremiumPlanDuration.MONTHLY -> if (isArabic) "شهري" else "30d"
                                        com.example.data.model.PremiumPlanDuration.YEARLY -> if (isArabic) "سنوي" else "1y"
                                        com.example.data.model.PremiumPlanDuration.LIFETIME -> if (isArabic) "دائم ∞" else "Lifetime"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .testTag("dialog_plan_${plan.id}")
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isSelected) goldAccent.copy(alpha = 0.26f)
                                                else goldAccent.copy(alpha = 0.06f)
                                            )
                                            .border(
                                                1.dp,
                                                if (isSelected) goldBright else bodyColor.copy(alpha = 0.28f),
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable { selectedPlan = plan },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                            color = if (isSelected) goldBright else bodyColor
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = noteInput,
                                onValueChange = { if (it.length <= 500) noteInput = it },
                                maxLines = 2,
                                label = {
                                    Text(
                                        text = if (isArabic) "رسالة للمشرف (اختياري)" else "Note for Admin (Optional)",
                                        fontSize = 12.5.sp
                                    )
                                },
                                placeholder = {
                                    Text(
                                        text = if (isArabic) "أضف ملاحظة قصيرة مع طلبك..." else "Optional message for approval...",
                                        fontSize = 13.sp,
                                        color = bodyColor.copy(alpha = 0.6f)
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.EditNote,
                                        contentDescription = null,
                                        tint = goldAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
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
                                        }
                                    }
                                ),
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = goldAccent,
                                    unfocusedBorderColor = bodyColor.copy(alpha = 0.35f),
                                    focusedLabelColor = goldAccent,
                                    unfocusedLabelColor = bodyColor,
                                    cursorColor = goldAccent,
                                    focusedTextColor = titleColor,
                                    unfocusedTextColor = titleColor
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("premium_request_note_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .weight(0.36f)
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) "إلغاء" else "Cancel",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = bodyColor
                                    )
                                }

                                FluffyButton(
                                    onClick = {
                                        if (onSubmitActivationRequestWithPlan != null) {
                                            onSubmitActivationRequestWithPlan(noteInput, selectedPlan)
                                        } else {
                                            onSubmitActivationRequest(noteInput)
                                        }
                                    },
                                    enabled = !isSubmittingRequest,
                                    modifier = Modifier
                                        .weight(0.64f)
                                        .height(48.dp)
                                        .testTag("premium_request_submit_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = goldAccent,
                                        contentColor = Color(0xFF1F1200)
                                    ),
                                    accentTint = goldAccent
                                ) {
                                    if (isSubmittingRequest) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(17.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFF1F1200)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isArabic) "طلب تفعيل Premium" else "Request Premium",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
