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
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FabMenuStyle
import com.example.data.model.GlassTint
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.AppFontCatalog
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.AppearanceConfig
import com.example.ui.theme.FontCategory
import com.example.ui.theme.tr

@Composable
internal fun SettingsFabMenuDesignPage(
    effectiveDark: Boolean,
    fabMenuStyle: FabMenuStyle,
    activePreset: AppThemePreset,
    cardTileColor: Color,
    dividerColor: Color,
    primaryAccent: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    textColor: Color,
    subTextColor: Color,
    onToggleCustomFabMenu: (Boolean) -> Unit,
    onSelectFabMenuStyle: (FabMenuStyle) -> Unit
) {
    // 1. Master Enable/Disable Switch (Disable reverts to Original)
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
                .defaultMinSize(minHeight = 60.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true)
                ) {
                    onToggleCustomFabMenu(!fabMenuStyle.isCustomEnabled)
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(primaryAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddCircleOutline,
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = tr(
                            "تفعيل التصاميم المخصصة",
                            "Activer les styles personnalisés",
                            "Enable Custom Designs",
                            "Rmed iɣaniben udmawanen"
                        ),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                    Text(
                        text = if (fabMenuStyle.isCustomEnabled) {
                            tr(
                                "أوقف التفعيل للعودة إلى التصميم الأصلي",
                                "Désactivez pour revenir au style original",
                                "Turn off to revert to Original dock",
                                "Sens akken ad tuɣaleḍ ɣer uneṣli"
                            )
                        } else {
                            tr(
                                "معطّل حالياً — التصميم الأصلي نشط",
                                "Désactivé — design original actif",
                                "Disabled — Original capsule active",
                                "Yensa — aɣanib aneṣli yermed"
                            )
                        },
                        fontSize = 11.5.sp,
                        color = subTextColor
                    )
                }
            }

            Switch(
                checked = fabMenuStyle.isCustomEnabled,
                onCheckedChange = onToggleCustomFabMenu,
                modifier = Modifier.testTag("custom_fab_design_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
                    checkedTrackColor = primaryAccent,
                    uncheckedThumbColor = subTextColor,
                    uncheckedTrackColor = activePreset.surfaceVariant
                )
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 2. Full Menu List of All 5 Styles
    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val orderedStyles = listOf(
                FabMenuStyle.VERTICAL_STACK,
                FabMenuStyle.CONSTELLATION,
                FabMenuStyle.ORBITAL_ARC,
                FabMenuStyle.DIAMOND_MOSAIC,
                FabMenuStyle.ORIGINAL
            )
            orderedStyles.forEachIndexed { idx, style ->
                val isSelected = fabMenuStyle == style
                val styleIcon = when (style) {
                    FabMenuStyle.VERTICAL_STACK -> Icons.Rounded.ViewStream
                    FabMenuStyle.CONSTELLATION -> Icons.Rounded.AutoAwesome
                    FabMenuStyle.ORBITAL_ARC -> Icons.Rounded.DonutLarge
                    FabMenuStyle.DIAMOND_MOSAIC -> Icons.Rounded.Widgets
                    FabMenuStyle.ORIGINAL -> Icons.Rounded.Tune
                }
                val styleAccent = when (style) {
                    FabMenuStyle.VERTICAL_STACK -> primaryAccent
                    FabMenuStyle.CONSTELLATION -> secondaryAccent
                    FabMenuStyle.ORBITAL_ARC -> tertiaryAccent
                    FabMenuStyle.DIAMOND_MOSAIC -> Color(0xFF10B981)
                    FabMenuStyle.ORIGINAL -> subTextColor
                }
                val styleTitle = when (style) {
                    FabMenuStyle.VERTICAL_STACK -> tr(
                        "العمود العائم (افتراضي)",
                        "Pile flottante (Défaut)",
                        "Floating Stack (Default)",
                        "Tigejdit (Amezwar)"
                    )
                    FabMenuStyle.CONSTELLATION -> tr(
                        "الكوكبة المضيئة",
                        "Constellation lumineuse",
                        "Crystal Constellation",
                        "Itriyen imerɣanen"
                    )
                    FabMenuStyle.ORBITAL_ARC -> tr(
                        "القرص الحلقي",
                        "Cadran orbital",
                        "Orbital Radial Dial",
                        "Adebzi amesɣan"
                    )
                    FabMenuStyle.DIAMOND_MOSAIC -> tr(
                        "فسيفساء الكريستال",
                        "Mosaïque Bento",
                        "Crystal Bento Grid",
                        "Takristalt 2×2"
                    )
                    FabMenuStyle.ORIGINAL -> tr(
                        "التصميم الأصلي (تعطيل المخصص)",
                        "Design original (Désactiver)",
                        "Original Capsule (Disable Custom)",
                        "Aneṣli (Sens udmawan)"
                    )
                }
                val styleSubtitle = when (style) {
                    FabMenuStyle.VERTICAL_STACK -> tr(
                        "بطاقات زجاجية عائمة مرتفعة عمودياً بعناوين واضحة",
                        "Piles de cartes en verre au-dessus du bouton",
                        "Vertical rising glass pill cards with crisp labels",
                        "Tikarḍiwin n zzaj s tefses s ufella n tqeffalt"
                    )
                    FabMenuStyle.CONSTELLATION -> tr(
                        "كوكبة ربع دائرية شفافة وخيوط ضوئية منحنية",
                        "Constellation transparente à filaments courbés",
                        "Frameless quarter-circle with curved light filaments",
                        "Tamnaḍt tafrawant s yizirigen n tafat"
                    )
                    FabMenuStyle.ORBITAL_ARC -> tr(
                        "قرص زاوية زجاجي مقسم شعاعياً بحلقة دوّارة",
                        "Cadran d'angle givré avec anneau rotatif",
                        "Frosted corner dial with radial sectors & glow ring",
                        "Adebzi n teɣmert s temlellayt yettazzalen"
                    )
                    FabMenuStyle.DIAMOND_MOSAIC -> tr(
                        "شبكة كريستال 2×2 عائمة بإضاءة حواف متدرجة",
                        "Grille Bento 2×2 translucide flottante",
                        "Floating 2×2 translucent prism bento tiles",
                        "Taferkit 2×2 n tkristalin yettwaɛlaqen"
                    )
                    FabMenuStyle.ORIGINAL -> tr(
                        "الشريط الكبسولي المركزي الكلاسيكي في الأسفل",
                        "Barre capsule centrée classique en bas",
                        "Classic centered horizontal glass capsule dock",
                        "Afeggag aneṣli deg tlemmast n wadda"
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .background(
                            if (isSelected) primaryAccent.copy(alpha = if (effectiveDark) 0.14f else 0.08f)
                            else Color.Transparent
                        )
                        .testTag("fab_style_${style.id}")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true)
                        ) { onSelectFabMenuStyle(style) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    styleAccent.copy(alpha = if (isSelected) 0.22f else 0.12f)
                                )
                                .border(
                                    width = if (isSelected) 1.3.dp else 0.dp,
                                    color = if (isSelected) styleAccent.copy(alpha = 0.7f) else Color.Transparent,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = styleIcon,
                                contentDescription = styleTitle,
                                tint = styleAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = styleTitle,
                                fontSize = 13.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = styleSubtitle,
                                fontSize = 11.5.sp,
                                color = subTextColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(primaryAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (effectiveDark) activePreset.background else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (idx < orderedStyles.lastIndex) {
                    HorizontalDivider(
                        color = dividerColor,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsFontSelectionPage(
    selectedFontId: String,
    effectiveDark: Boolean,
    isArabic: Boolean,
    appearanceConfig: AppearanceConfig,
    appearanceCallbacks: AppearanceCallbacks,
    activePreset: AppThemePreset,
    cardTileColor: Color,
    dividerColor: Color,
    primaryAccent: Color,
    secondaryAccent: Color,
    textColor: Color,
    subTextColor: Color,
    onSelectFont: (AppFontOption) -> Unit
) {
    val activeFontOption = AppFontCatalog.resolve(selectedFontId)

    // 1. Live Font + Italic Specimen Card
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
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = tr(
                    "معاينة مباشرة للخط والمائل",
                    "Aperçu en direct",
                    "Live Font & Italic Preview",
                    "Taskant srid n tsefsit"
                ),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = primaryAccent
            )
            RichContentView(
                rawText = if (isArabic) {
                    "**${activeFontOption.displayName}**\nنص عادي • *نص مائل بوضوح* • *Italic Sample*"
                } else {
                    "**${activeFontOption.displayName}**\nNormal text • *Crisp Slanted Italic* • *نص مائل*"
                },
                fontSizeSp = 14.5f,
                isDark = effectiveDark,
                isArabic = isArabic,
                accentColor = primaryAccent,
                textColor = textColor,
                bodyColor = textColor,
                metaColor = subTextColor
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        AppearanceTypographySlidersContent(
            appFontScale = appearanceConfig.appFontScale,
            lineHeightMultiplier = appearanceConfig.lineHeightMultiplier,
            onAppFontScaleChange = appearanceCallbacks.onAppFontScaleChange,
            onLineHeightChange = appearanceCallbacks.onLineHeightChange,
            primaryAccent = primaryAccent,
            secondaryAccent = secondaryAccent,
            surfaceVariant = activePreset.surfaceVariant,
            textColor = textColor,
            subTextColor = subTextColor
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    val systemFonts = AppFontCatalog.allFonts.filter { it.category == FontCategory.SYSTEM }
    val customFonts = AppFontCatalog.allFonts.filter { it.category != FontCategory.SYSTEM }

    FontSectionHeader(
        title = tr(
            "الخطوط الأساسية (النظام)",
            "Polices système",
            "System Font Families",
            "Tisefsa n unagraw"
        ),
        accentColor = primaryAccent
    )
    Spacer(modifier = Modifier.height(6.dp))
    FontOptionsListCard(
        fonts = systemFonts,
        selectedFontId = activeFontOption.id,
        effectiveDark = effectiveDark,
        isArabic = isArabic,
        cardTileColor = cardTileColor,
        dividerColor = dividerColor,
        primaryAccent = primaryAccent,
        textColor = textColor,
        subTextColor = subTextColor,
        checkTint = if (effectiveDark) activePreset.background else Color.White,
        onSelectFont = onSelectFont
    )

    Spacer(modifier = Modifier.height(14.dp))

    FontSectionHeader(
        title = tr(
            "خطوط عربية وعالمية مخصصة",
            "Polices artistiques & modernes",
            "Curated Arabic & Studio Fonts",
            "Tisefsa n tsekla d tmazirt"
        ),
        accentColor = secondaryAccent
    )
    Spacer(modifier = Modifier.height(6.dp))
    FontOptionsListCard(
        fonts = customFonts,
        selectedFontId = activeFontOption.id,
        effectiveDark = effectiveDark,
        isArabic = isArabic,
        cardTileColor = cardTileColor,
        dividerColor = dividerColor,
        primaryAccent = secondaryAccent,
        textColor = textColor,
        subTextColor = subTextColor,
        checkTint = if (effectiveDark) activePreset.background else Color.White,
        onSelectFont = onSelectFont
    )
}

@Composable
private fun FontSectionHeader(
    title: String,
    accentColor: Color
) {
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = accentColor,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun FontOptionsListCard(
    fonts: List<AppFontOption>,
    selectedFontId: String,
    effectiveDark: Boolean,
    isArabic: Boolean,
    cardTileColor: Color,
    dividerColor: Color,
    primaryAccent: Color,
    textColor: Color,
    subTextColor: Color,
    checkTint: Color,
    onSelectFont: (AppFontOption) -> Unit
) {
    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            fonts.forEachIndexed { idx, font ->
                val isSelected = font.id == selectedFontId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .background(
                            if (isSelected) primaryAccent.copy(alpha = if (effectiveDark) 0.14f else 0.08f)
                            else Color.Transparent
                        )
                        .testTag("font_option_${font.id}")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true)
                        ) { onSelectFont(font) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    if (isSelected) primaryAccent.copy(alpha = 0.22f)
                                    else subTextColor.copy(alpha = 0.10f)
                                )
                                .border(
                                    width = if (isSelected) 1.3.dp else 0.7.dp,
                                    color = if (isSelected) primaryAccent.copy(alpha = 0.72f) else dividerColor,
                                    shape = RoundedCornerShape(13.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "أب" else "Aa",
                                fontFamily = font.fontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) primaryAccent else textColor
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = font.displayName,
                                fontFamily = font.fontFamily,
                                fontSize = 14.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isArabic) font.subtitleAr else font.subtitleEn,
                                fontFamily = font.fontFamily,
                                fontSize = 11.5.sp,
                                color = subTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(primaryAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = checkTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (idx < fonts.lastIndex) {
                    HorizontalDivider(
                        color = dividerColor,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}
