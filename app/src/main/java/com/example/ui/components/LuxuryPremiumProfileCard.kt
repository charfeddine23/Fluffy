package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr

/**
 * Royal Obsidian & Champagne Gold activation card embedded directly inside
 * Settings -> Profile and AccountProfileScreen so users can unlock Premium inline
 * with a luxurious VIP key ceremony or compare all perks.
 */
@Composable
fun LuxuryPremiumProfileCard(
    isPremium: Boolean,
    isDark: Boolean,
    isArabic: Boolean,
    onRedeemCode: (String) -> Boolean,
    onOpenFullDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark

    var isKeyDrawerOpen by remember { mutableStateOf(false) }
    var codeInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var justUnlockedBurst by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "luxury_vip_card")
    val shimmerShift by infiniteTransition.animateFloat(
        initialValue = -120f,
        targetValue = 420f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gold_shimmer"
    )
    val crownHaloRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "crown_halo_rot"
    )
    val burstScale by animateFloatAsState(
        targetValue = if (justUnlockedBurst) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "unlock_burst_scale"
    )

    LaunchedEffect(justUnlockedBurst) {
        if (justUnlockedBurst) {
            kotlinx.coroutines.delay(900)
            justUnlockedBurst = false
        }
    }

    val goldBright = Color(0xFFFFE082)
    val goldRich = Color(0xFFF59E0B)
    val goldDeep = Color(0xFFB45309)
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

    val missingCodeErr = tr(
        "أدخل مفتاح الترقية الذهبي أولاً",
        "Entrez votre clé VIP d'abord",
        "Enter your VIP activation key first",
        "Sekcem tasarut n Premium"
    )
    val invalidCodeErr = tr(
        "مفتاح الترقية غير صحيح — تحقق وحاول مجدداً",
        "Clé VIP invalide — veuillez réessayer",
        "Invalid activation key — please check and try again",
        "Tasarut ur telli ara d tameɣtut"
    )

    fun submitActivation() {
        val clean = codeInput.trim()
        if (clean.isEmpty()) {
            errorMessage = missingCodeErr
            return
        }
        val accepted = onRedeemCode(clean)
        if (accepted) {
            errorMessage = null
            codeInput = ""
            isKeyDrawerOpen = false
            justUnlockedBurst = true
        } else {
            errorMessage = invalidCodeErr
        }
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
                // Subtle diagonal golden holographic sheen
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isPremium) {
                                        tr("عضوية Fluffy Crown VIP", "Fluffy Crown VIP", "Fluffy Crown VIP", "Fluffy Crown VIP")
                                    } else {
                                        tr("ترقية إلى Fluffy Premium", "Passer à Fluffy Premium", "Unlock Fluffy Premium", "Rmed Fluffy Premium")
                                    },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = titleColor
                                )
                            }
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
                                        "افتح الذكاء بلا حدود، المجلدات المتداخلة، خريطة المعرفة و20 خلفية",
                                        "IA illimitée, dossiers imbriqués, graphe et 20 fonds",
                                        "Unlimited AI, Nested Folders, Knowledge Graph & 20 Themes",
                                        "Ldi AI war tilisa, ikaramen d yisental"
                                    )
                                },
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = bodyColor
                            )
                        }

                        // VIP Seal Pill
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
                                text = if (isPremium) "VIP ✓" else "PRO",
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
                    } else {
                        // Luxury Inline VIP Key Activation Trigger + Expandable Ceremony
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluffyButton(
                                onClick = { isKeyDrawerOpen = !isKeyDrawerOpen },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 46.dp)
                                    .testTag("profile_premium_toggle_key_btn"),
                                shape = RoundedCornerShape(15.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = goldRich,
                                    contentColor = Color(0xFF1F1200)
                                ),
                                accentTint = goldRich
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = tr("تفعيل بمفتاح VIP", "Clé d'activation VIP", "Activate with VIP Key", "Sermed s VIP"),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isKeyDrawerOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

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

                        AnimatedVisibility(
                            visible = isKeyDrawerOpen,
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
                                OutlinedTextField(
                                    value = codeInput,
                                    onValueChange = {
                                        codeInput = it
                                        if (errorMessage != null) errorMessage = null
                                    },
                                    singleLine = true,
                                    label = {
                                        Text(
                                            text = tr("مفتاح الترقية الذهبي (VIP Key)", "Clé VIP Premium", "Gold VIP Redeem Key", "Tasarut VIP"),
                                            fontSize = 12.sp
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            text = tr("أدخل الكود لفتح الوضع الفاخر...", "Entrez le code ici...", "Enter code to unlock Premium...", "Aru tangalt..."),
                                            fontSize = 12.5.sp,
                                            color = bodyColor.copy(alpha = 0.65f)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Key, null, tint = goldRich, modifier = Modifier.size(18.dp))
                                    },
                                    isError = errorMessage != null,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submitActivation() }),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = goldRich,
                                        unfocusedBorderColor = goldRich.copy(alpha = 0.40f),
                                        errorBorderColor = Color(0xFFEF4444),
                                        focusedLabelColor = goldBright,
                                        unfocusedLabelColor = bodyColor,
                                        cursorColor = goldRich,
                                        focusedTextColor = titleColor,
                                        unfocusedTextColor = titleColor
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_premium_code_input")
                                )

                                AnimatedVisibility(visible = errorMessage != null) {
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFF87171)
                                    )
                                }

                                FluffyButton(
                                    onClick = { submitActivation() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("profile_premium_redeem_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = goldBright,
                                        contentColor = Color(0xFF1F1200)
                                    ),
                                    accentTint = goldRich
                                ) {
                                    Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = tr("فتح وضع Premium الذهبي 👑", "Activer Fluffy Premium 👑", "Unlock Luxury Premium 👑", "Ldi Premium 👑"),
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
