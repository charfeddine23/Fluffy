package com.example.ui.components

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FormatLineSpacing
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.FabMenuStyle
import com.example.data.model.GlassTint
import com.example.data.model.NotesViewMode
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.AppFontCatalog
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.AppearanceCatalog
import com.example.ui.theme.AppearanceConfig
import com.example.ui.theme.BackdropOrbMode
import com.example.ui.theme.CardCornerStyle
import com.example.ui.theme.CardPreviewDensity
import com.example.ui.theme.GlassIntensity
import com.example.ui.theme.LiquidGlassLabConfig
import com.example.ui.theme.ThemeModeOption
import com.example.ui.theme.tr
import java.io.File
import kotlin.math.roundToInt

data class AppearanceCallbacks(
    val onSelectThemeMode: (ThemeModeOption) -> Unit = {},
    val onAppFontScaleChange: (Float) -> Unit = {},
    val onLineHeightChange: (Float) -> Unit = {},
    val onSelectGlassIntensity: (GlassIntensity) -> Unit = {},
    val onSelectCardCornerStyle: (CardCornerStyle) -> Unit = {},
    val onSelectBackdropOrbMode: (BackdropOrbMode) -> Unit = {},
    val onPickWallpaperUri: (Uri) -> Unit = {},
    val onClearWallpaper: () -> Unit = {},
    val onWallpaperDimChange: (Float) -> Unit = {},
    val onToggleWallpaperBlur: (Boolean) -> Unit = {},
    val onSelectCardPreviewDensity: (CardPreviewDensity) -> Unit = {},
    val onToggleCardShowImages: (Boolean) -> Unit = {},
    val onToggleCardShowChecklists: (Boolean) -> Unit = {},
    val onToggleCardShowDate: (Boolean) -> Unit = {},
    val onToggleDynamicColor: (Boolean) -> Unit = {},
    val onSelectCustomAccent: (Long) -> Unit = {},
    val onToggleReduceMotion: (Boolean) -> Unit = {},
    val onResetAppearance: () -> Unit = {},
    val onUpdateLiquidGlassLab: ((LiquidGlassLabConfig) -> LiquidGlassLabConfig) -> Unit = {},
    val onResetLiquidGlassLab: () -> Unit = {}
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettingsSection(
    appearanceConfig: AppearanceConfig,
    callbacks: AppearanceCallbacks,
    activePreset: AppThemePreset,
    effectiveDark: Boolean,
    isArabic: Boolean,
    viewMode: NotesViewMode,
    fabMenuStyle: FabMenuStyle,
    selectedFontId: String,
    isColoredBordersEnabled: Boolean,
    isLiquidGlassButtonsEnabled: Boolean,
    isFloatingGlassDockEnabled: Boolean,
    cardTileColor: Color,
    dividerColor: Color,
    primaryAccent: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    textColor: Color,
    subTextColor: Color,
    onOpenThemes: () -> Unit,
    onSelectViewMode: (NotesViewMode) -> Unit,
    onToggleColoredBorders: (Boolean) -> Unit,
    onToggleLiquidGlassButtons: (Boolean) -> Unit,
    onToggleFloatingGlassDock: (Boolean) -> Unit,
    onOpenFabMenuDesign: () -> Unit,
    onOpenFontSelection: () -> Unit,
    onOpenLiquidGlassLab: () -> Unit = {}
) {
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            callbacks.onPickWallpaperUri(uri)
        }
    }

    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
        checkedTrackColor = primaryAccent,
        uncheckedThumbColor = subTextColor,
        uncheckedTrackColor = activePreset.surfaceVariant
    )

    // 1. Live Interactive Mini Preview Card
    AppearanceLivePreviewCard(
        appearanceConfig = appearanceConfig,
        activePreset = activePreset,
        effectiveDark = effectiveDark,
        isArabic = isArabic,
        primaryAccent = primaryAccent,
        secondaryAccent = secondaryAccent,
        textColor = textColor,
        subTextColor = subTextColor
    )

    Spacer(modifier = Modifier.height(12.dp))

    // 2. Theme, Modes, Material You & Custom Accent Card
    AppearanceSectionTitle(
        title = tr("الثيم والألوان", "Thème et couleurs", "Theme & Colors", "Asentel d yiniten"),
        accent = primaryAccent
    )
    Spacer(modifier = Modifier.height(6.dp))
    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Themes Gallery Entry
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .testTag("settings_themes_button")
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true)
                    ) { onOpenThemes() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    AppearanceIconBadge(icon = Icons.Rounded.Palette, tint = secondaryAccent)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = tr("معرض الثيمات", "Galerie des thèmes", "Themes", "Imahalen n usentel"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                        Text(
                            text = activePreset.name,
                            fontSize = 11.5.sp,
                            color = subTextColor
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(activePreset.primary, activePreset.secondary, activePreset.tertiary).forEach { dot ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dot.copy(alpha = 0.92f))
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = subTextColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            // 4-Way Theme Mode Selector (System, Dark, Light, AMOLED)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppearanceIconBadge(
                        icon = when (appearanceConfig.themeMode) {
                            ThemeModeOption.SYSTEM -> Icons.Rounded.BrightnessAuto
                            ThemeModeOption.LIGHT -> Icons.Rounded.LightMode
                            ThemeModeOption.AMOLED -> Icons.Rounded.Contrast
                            ThemeModeOption.DARK -> Icons.Rounded.DarkMode
                        },
                        tint = primaryAccent
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = tr("وضع المظهر", "Mode d'affichage", "Theme Mode", "Askar n tmeẓri"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                        Text(
                            text = when (appearanceConfig.themeMode) {
                                ThemeModeOption.SYSTEM -> tr("يتبع النظام تلقائياً", "Suit le système", "Follows system", "Yedda d unagraw")
                                ThemeModeOption.DARK -> tr("الوضع الليلي الكلاسيكي", "Mode sombre", "Dark Glass", "Askar abarkan")
                                ThemeModeOption.LIGHT -> tr("الوضع النهاري المشرق", "Mode clair", "Light Frost", "Askar aceɛlal")
                                ThemeModeOption.AMOLED -> tr("أسود حقيقي لشاشات OLED", "Noir pur AMOLED", "Pure Black AMOLED", "Aberkan AMOLED")
                            },
                            fontSize = 11.5.sp,
                            color = subTextColor
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeModeOption.entries.forEach { mode ->
                        val isSelected = appearanceConfig.themeMode == mode
                        val label = when (mode) {
                            ThemeModeOption.SYSTEM -> tr("تلقائي", "Auto", "System", "Awurman")
                            ThemeModeOption.DARK -> tr("داكن", "Sombre", "Dark", "Aberkan")
                            ThemeModeOption.LIGHT -> tr("فاتح", "Clair", "Light", "Aceɛlal")
                            ThemeModeOption.AMOLED -> "AMOLED"
                        }
                        AppearanceSegmentedChip(
                            label = label,
                            selected = isSelected,
                            accent = primaryAccent,
                            textColor = textColor,
                            subTextColor = subTextColor,
                            surfaceVariant = activePreset.surfaceVariant,
                            dividerColor = dividerColor,
                            effectiveDark = effectiveDark,
                            testTag = "theme_mode_${mode.id}",
                            modifier = Modifier.weight(1f),
                            onClick = { callbacks.onSelectThemeMode(mode) }
                        )
                    }
                }
            }

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            // Material You (Dynamic Color)
            val supportsDynamic = remember { AppearanceCatalog.supportsDynamicColor() }
            AppearanceSwitchRow(
                icon = Icons.Rounded.ColorLens,
                iconTint = tertiaryAccent,
                title = tr("ألوان النظام (Material You)", "Couleurs dynamiques", "Material You Colors", "Initen n unagraw"),
                subtitle = if (supportsDynamic) {
                    tr(
                        "استخراج الألوان تلقائياً من خلفية الهاتف",
                        "Couleurs extraites du fond d'écran",
                        "Match app colors to your phone wallpaper",
                        "Sseqdec initen n tugna n ugdil"
                    )
                } else {
                    tr(
                        "متاح على أندرويد 12 والأحدث",
                        "Disponible dès Android 12+",
                        "Requires Android 12 or newer",
                        "Yettusra Android 12+"
                    )
                },
                checked = appearanceConfig.useDynamicColor && supportsDynamic,
                enabled = supportsDynamic,
                onCheckedChange = callbacks.onToggleDynamicColor,
                textColor = textColor,
                subTextColor = subTextColor,
                switchColors = switchColors,
                testTag = "appearance_dynamic_color_switch"
            )

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            // Custom Accent Color Override
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("لون التمييز المخصص", "Couleur d'accentuation", "Custom Accent Color", "Ini n tmerniwt"),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                    if (appearanceConfig.customAccentArgb != 0L) {
                        Text(
                            text = tr("افتراضي الثيم", "Réinitialiser", "Reset", "Amezwar"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryAccent,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { callbacks.onSelectCustomAccent(0L) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("appearance_accent_reset")
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Default (theme accent) pill
                    val isDefaultSelected = appearanceConfig.customAccentArgb == 0L
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(activePreset.surfaceVariant)
                            .border(
                                width = if (isDefaultSelected) 2.2.dp else 1.dp,
                                color = if (isDefaultSelected) textColor else dividerColor,
                                shape = CircleShape
                            )
                            .clickable { callbacks.onSelectCustomAccent(0L) }
                            .testTag("appearance_accent_default"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = tr("افتراضي", "Défaut", "Default", "Amezwar"),
                            tint = textColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    AppearanceCatalog.accentSwatches.forEachIndexed { index, swatch ->
                        val color = Color(swatch.argb.toInt())
                        val isSelected = appearanceConfig.customAccentArgb == swatch.argb
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 2.4.dp else 1.dp,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                                .clickable { callbacks.onSelectCustomAccent(swatch.argb) }
                                .testTag("appearance_accent_swatch_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = if (isArabic) swatch.labelAr else swatch.labelEn,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 3. Glass, Borders, Orbs & Custom Wallpaper Card
    AppearanceSectionTitle(
        title = tr("الزجاج والخلفية", "Verre et arrière-plan", "Glass & Backdrop", "Zzujaj d ugilal"),
        accent = secondaryAccent
    )
    Spacer(modifier = Modifier.height(6.dp))
    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Glass Intensity
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppearanceIconBadge(icon = Icons.Rounded.BlurOn, tint = primaryAccent)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = tr("شدة الزجاج السائل", "Intensité du verre", "Glass Intensity", "Tazmert n zzujaj"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                        Text(
                            text = tr("التحكم في شفافية البطاقات وبريق الحواف", "Transparence et reflets des cartes", "Card frost opacity & rim highlights", "Tifrawent n tkerrayin"),
                            fontSize = 11.5.sp,
                            color = subTextColor
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlassIntensity.entries.forEach { intensity ->
                        val label = when (intensity) {
                            GlassIntensity.SUBTLE -> tr("خفيف", "Léger", "Subtle", "Fessus")
                            GlassIntensity.BALANCED -> tr("متوازن", "Équilibré", "Balanced", "Amnaway")
                            GlassIntensity.RICH -> tr("كثيف", "Dense", "Rich", "Aẓayan")
                            GlassIntensity.CLEAR -> tr("صافي", "Cristal", "Clear", "Afraw")
                        }
                        AppearanceSegmentedChip(
                            label = label,
                            selected = appearanceConfig.glassIntensity == intensity,
                            accent = primaryAccent,
                            textColor = textColor,
                            subTextColor = subTextColor,
                            surfaceVariant = activePreset.surfaceVariant,
                            dividerColor = dividerColor,
                            effectiveDark = effectiveDark,
                            testTag = "glass_intensity_${intensity.id}",
                            modifier = Modifier.weight(1f),
                            onClick = { callbacks.onSelectGlassIntensity(intensity) }
                        )
                    }
                }
            }

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            // Card Corner Radius Style
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppearanceIconBadge(icon = Icons.Rounded.RoundedCorner, tint = secondaryAccent)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = tr("استدارة زوايا البطاقات", "Arrondi des cartes", "Card Corner Style", "Tiɣemmar n tkerrayin"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardCornerStyle.entries.forEach { style ->
                        val label = when (style) {
                            CardCornerStyle.SHARP -> tr("حادة 12dp", "Net 12dp", "Sharp 12dp", "Umsid")
                            CardCornerStyle.BALANCED -> tr("متوازنة 22dp", "Équilibré", "Balanced", "Amnaway")
                            CardCornerStyle.SOFT -> tr("ناعم 30dp", "Doux 30dp", "Soft 30dp", "Aleqqaq")
                        }
                        AppearanceSegmentedChip(
                            label = label,
                            selected = appearanceConfig.cardCornerStyle == style,
                            accent = secondaryAccent,
                            textColor = textColor,
                            subTextColor = subTextColor,
                            surfaceVariant = activePreset.surfaceVariant,
                            dividerColor = dividerColor,
                            effectiveDark = effectiveDark,
                            testTag = "card_corner_${style.id}",
                            modifier = Modifier.weight(1f),
                            onClick = { callbacks.onSelectCardCornerStyle(style) }
                        )
                    }
                }
            }

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            // Ambient Backdrop Orbs Mode
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppearanceIconBadge(icon = Icons.Rounded.Waves, tint = tertiaryAccent)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = tr("الإضاءة المحيطة بالخلفية", "Orbes d'ambiance", "Ambient Backdrop Orbs", "Tafat n ugilal"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BackdropOrbMode.entries.forEach { orbMode ->
                        val label = when (orbMode) {
                            BackdropOrbMode.STATIC -> tr("ثابتة", "Statique", "Static", "Urkid")
                            BackdropOrbMode.BREATHING -> tr("متنفسة", "Animée", "Breathing", "Imussu")
                            BackdropOrbMode.HIDDEN -> tr("مخفية", "Masquée", "Hidden", "Iffer")
                        }
                        AppearanceSegmentedChip(
                            label = label,
                            selected = appearanceConfig.backdropOrbMode == orbMode,
                            accent = tertiaryAccent,
                            textColor = textColor,
                            subTextColor = subTextColor,
                            surfaceVariant = activePreset.surfaceVariant,
                            dividerColor = dividerColor,
                            effectiveDark = effectiveDark,
                            testTag = "orb_mode_${orbMode.id}",
                            modifier = Modifier.weight(1f),
                            onClick = { callbacks.onSelectBackdropOrbMode(orbMode) }
                        )
                    }
                }
            }

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            // Custom Wallpaper Backdrop (Zero-permission Photo Picker)
            val hasWallpaper = appearanceConfig.customWallpaperPath.isNotBlank() &&
                File(appearanceConfig.customWallpaperPath).exists()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        AppearanceIconBadge(icon = Icons.Rounded.Wallpaper, tint = primaryAccent)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = tr("خلفية التطبيق المخصصة", "Fond d'écran personnalisé", "Custom App Wallpaper", "Tugna n ugilal"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )
                            Text(
                                text = if (hasWallpaper) {
                                    tr("خلفية مفعّلة تحت الزجاج", "Fond d'écran actif", "Active under glass cards", "Tugna tettwarmed")
                                } else {
                                    tr("اختر صورة من المعرض بدون أذونات", "Choisir sans permission", "Pick photo from gallery", "Fren tugna seg Gallery")
                                },
                                fontSize = 11.5.sp,
                                color = subTextColor
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .adaptiveGlassButtonSurface(
                                    shape = CircleShape,
                                    isDark = effectiveDark,
                                    accentTint = primaryAccent,
                                    fallbackBackground = primaryAccent.copy(alpha = 0.16f),
                                    fallbackBorderColor = primaryAccent.copy(alpha = 0.45f)
                                )
                                .clickable {
                                    wallpaperPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("appearance_wallpaper_pick_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (hasWallpaper) tr("تغيير", "Changer", "Change", "Senfel") else tr("اختيار", "Choisir", "Choose", "Fren"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryAccent
                            )
                        }
                        if (hasWallpaper) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .adaptiveGlassButtonSurface(
                                        shape = CircleShape,
                                        isDark = effectiveDark,
                                        accentTint = Color(0xFFEF4444),
                                        fallbackBackground = Color(0xFFEF4444).copy(alpha = 0.16f),
                                        fallbackBorderColor = Color(0xFFEF4444).copy(alpha = 0.40f)
                                    )
                                    .clickable { callbacks.onClearWallpaper() }
                                    .testTag("appearance_wallpaper_clear_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = tr("إزالة الخلفية", "Supprimer le fond", "Remove wallpaper", "Kkes tugna"),
                                    tint = Color(0xFFF87171),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (hasWallpaper) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tr("تعتيم الخلفية للوضوح", "Opacité du voile", "Wallpaper Dim Scrim", "Tallest n ugilal"),
                                fontSize = 12.sp,
                                color = subTextColor
                            )
                            Text(
                                text = "${(appearanceConfig.wallpaperDimAlpha * 100f).roundToInt()}%",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryAccent
                            )
                        }
                        Slider(
                            value = appearanceConfig.wallpaperDimAlpha,
                            onValueChange = callbacks.onWallpaperDimChange,
                            valueRange = 0.10f..0.85f,
                            modifier = Modifier.testTag("appearance_wallpaper_dim_slider"),
                            colors = SliderDefaults.colors(
                                thumbColor = primaryAccent,
                                activeTrackColor = primaryAccent,
                                inactiveTrackColor = activePreset.surfaceVariant
                            )
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { callbacks.onToggleWallpaperBlur(!appearanceConfig.wallpaperBlurEnabled) }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("تغبيش ناعم للخلفية (Blur)", "Flou d'arrière-plan", "Soft Wallpaper Blur", "Asluɣu n ugilal"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = textColor
                            )
                            Switch(
                                checked = appearanceConfig.wallpaperBlurEnabled,
                                onCheckedChange = callbacks.onToggleWallpaperBlur,
                                modifier = Modifier.testTag("appearance_wallpaper_blur_switch"),
                                colors = switchColors
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            // Frame Border Colors Toggle
            AppearanceSwitchRow(
                icon = Icons.Rounded.AutoAwesome,
                iconTint = secondaryAccent,
                title = tr("ألوان حواف الإطارات", "Couleurs des bordures", "Frame Border Colors", "Initen n yirawen"),
                subtitle = tr(
                    "تشغيل أو إيقاف الألوان في حواف الإطارات والحاويات",
                    "Activer/désactiver les couleurs des cadres et conteneurs",
                    "Toggle colors on frame & container edges",
                    "Rmed neɣ sens initen ɣef yirawen n tkerrayin"
                ),
                checked = isColoredBordersEnabled,
                onCheckedChange = onToggleColoredBorders,
                textColor = textColor,
                subTextColor = subTextColor,
                switchColors = switchColors,
                testTag = "colored_borders_switch"
            )

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            // Liquid Glass Buttons Toggle
            AppearanceSwitchRow(
                icon = Icons.Rounded.BlurOn,
                iconTint = primaryAccent,
                title = tr("أزرار Liquid Glass", "Boutons Liquid Glass", "Liquid Glass Buttons", "Tiqeffalin n Liquid Glass"),
                subtitle = null,
                checked = isLiquidGlassButtonsEnabled,
                onCheckedChange = onToggleLiquidGlassButtons,
                textColor = textColor,
                subTextColor = subTextColor,
                switchColors = switchColors,
                testTag = "liquid_glass_buttons_switch"
            )

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            // Liquid Glass Lab (AGSL) Entry
            val lab = appearanceConfig.liquidGlassLab
            CalmNavigationRow(
                icon = Icons.Rounded.Science,
                iconTint = Color(0xFF38BDF8),
                title = "Liquid Glass Lab",
                subtitle = if (lab.enabled) {
                    tr(
                        "مفعّل • انكسار AGSL وتخصيص الأزرار",
                        "Actif • Réfraction AGSL & optique",
                        "Active • AGSL Optics & Dispersion",
                        "Yermed • AGSL"
                    )
                } else {
                    tr(
                        "تعديل وتفعيل الزجاج السائل (AGSL)",
                        "Configurer et activer Liquid Glass (AGSL)",
                        "Tune optics & enable across buttons & panels",
                        "Sefled AGSL"
                    )
                },
                badgeCount = 0,
                textColor = textColor,
                subTextColor = subTextColor,
                testTag = "settings_liquid_glass_lab_button",
                onClick = onOpenLiquidGlassLab
            )

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            // Floating Glass Dock Toggle
            AppearanceSwitchRow(
                icon = Icons.Rounded.ViewCarousel,
                iconTint = secondaryAccent,
                title = tr("شريط الزجاج العائم السفلي", "Dock flottant en verre", "Floating Glass Dock", "Dock n zzujaj"),
                subtitle = tr("تنقل سريع مع Spotlight و الخزنة", "Navigation rapide + Spotlight", "Quick capsule dock + Spotlight", "Anig arurad + Spotlight"),
                checked = isFloatingGlassDockEnabled,
                onCheckedChange = onToggleFloatingGlassDock,
                textColor = textColor,
                subTextColor = subTextColor,
                switchColors = switchColors,
                testTag = "floating_glass_dock_switch"
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 4. Typography & Reading Controls Card
    AppearanceSectionTitle(
        title = tr("الخطوط والقراءة", "Typographie", "Typography & Reading", "Tisefsa d tɣuri"),
        accent = primaryAccent
    )
    Spacer(modifier = Modifier.height(6.dp))
    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val currentFontOption = AppFontCatalog.resolve(selectedFontId)
            CalmNavigationRow(
                icon = Icons.Rounded.TextFields,
                iconTint = secondaryAccent,
                title = tr("الخطوط ونمط الكتابة", "Polices d'écriture", "Font Style & Typefaces", "Tisefsa n tira"),
                subtitle = currentFontOption.displayName,
                badgeCount = 0,
                textColor = textColor,
                subTextColor = subTextColor,
                testTag = "settings_font_style_button",
                onClick = onOpenFontSelection
            )

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            AppearanceTypographySlidersContent(
                appFontScale = appearanceConfig.appFontScale,
                lineHeightMultiplier = appearanceConfig.lineHeightMultiplier,
                onAppFontScaleChange = callbacks.onAppFontScaleChange,
                onLineHeightChange = callbacks.onLineHeightChange,
                primaryAccent = primaryAccent,
                secondaryAccent = secondaryAccent,
                surfaceVariant = activePreset.surfaceVariant,
                textColor = textColor,
                subTextColor = subTextColor
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 5. Notes Layout & Card Preview Density Card
    AppearanceSectionTitle(
        title = tr("عرض البطاقات والمحتوى", "Cartes et densité", "Layout & Card Density", "Timeẓri n tkerrayin"),
        accent = tertiaryAccent
    )
    Spacer(modifier = Modifier.height(6.dp))
    LiquidGlassCard(
        isDark = effectiveDark,
        tint = GlassTint.FROST,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.dp,
        customFill = cardTileColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val currentLayoutIcon = when (viewMode) {
                NotesViewMode.GRID -> Icons.Rounded.GridView
                NotesViewMode.LIST -> Icons.Rounded.ViewAgenda
                NotesViewMode.GALLERY -> Icons.Rounded.AutoAwesomeMosaic
                NotesViewMode.MAGAZINE -> Icons.Rounded.MenuBook
                NotesViewMode.COMPACT -> Icons.Rounded.ViewHeadline
                NotesViewMode.TIMELINE -> Icons.Rounded.Timeline
                NotesViewMode.KANBAN -> Icons.Rounded.ViewKanban
                NotesViewMode.CALENDAR -> Icons.Rounded.CalendarMonth
                NotesViewMode.FOCUS_DECK -> Icons.Rounded.ViewCarousel
                NotesViewMode.STACKS -> Icons.Rounded.Layers
            }
            CalmNavigationRow(
                icon = currentLayoutIcon,
                iconTint = tertiaryAccent,
                title = tr("تخطيط الملاحظات (10 أنماط)", "Disposition des notes", "Notes Layout", "Aseɣwen n tezmilin"),
                subtitle = viewMode.name,
                badgeCount = 0,
                textColor = textColor,
                subTextColor = subTextColor,
                testTag = "settings_notes_layout_row",
                onClick = { onSelectViewMode(viewMode.next()) }
            )

            // 10 View Mode Chips
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NotesViewMode.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { mode ->
                            val isSelected = mode == viewMode
                            val chipIcon = when (mode) {
                                NotesViewMode.GRID -> Icons.Rounded.GridView
                                NotesViewMode.LIST -> Icons.Rounded.ViewAgenda
                                NotesViewMode.GALLERY -> Icons.Rounded.AutoAwesomeMosaic
                                NotesViewMode.MAGAZINE -> Icons.Rounded.MenuBook
                                NotesViewMode.COMPACT -> Icons.Rounded.ViewHeadline
                                NotesViewMode.TIMELINE -> Icons.Rounded.Timeline
                                NotesViewMode.KANBAN -> Icons.Rounded.ViewKanban
                                NotesViewMode.CALENDAR -> Icons.Rounded.CalendarMonth
                                NotesViewMode.FOCUS_DECK -> Icons.Rounded.ViewCarousel
                                NotesViewMode.STACKS -> Icons.Rounded.Layers
                            }
                            val chipLabel = when (mode) {
                                NotesViewMode.GRID -> tr("شبكة", "Grille", "Grid View", "Taferkit")
                                NotesViewMode.LIST -> tr("قائمة", "Liste", "List View", "Tabdart")
                                NotesViewMode.GALLERY -> "Gallery View"
                                NotesViewMode.MAGAZINE -> "Magazine View"
                                NotesViewMode.COMPACT -> "Compact View"
                                NotesViewMode.TIMELINE -> "Timeline View"
                                NotesViewMode.KANBAN -> "Kanban"
                                NotesViewMode.CALENDAR -> "Calendar"
                                NotesViewMode.FOCUS_DECK -> "Focus Deck"
                                NotesViewMode.STACKS -> "Stacks"
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 42.dp)
                                    .adaptiveGlassButtonSurface(
                                        shape = RoundedCornerShape(14.dp),
                                        isDark = effectiveDark,
                                        isPressed = isSelected,
                                        accentTint = if (isSelected) tertiaryAccent else null,
                                        fallbackBackground = if (isSelected) tertiaryAccent.copy(alpha = if (effectiveDark) 0.24f else 0.14f)
                                        else activePreset.surfaceVariant.copy(alpha = 0.55f),
                                        fallbackBorderColor = if (isSelected) tertiaryAccent.copy(alpha = 0.72f) else dividerColor,
                                        fallbackBorderWidth = if (isSelected) 1.3.dp else 0.8.dp,
                                        isOutlined = !isSelected
                                    )
                                    .clickable { onSelectViewMode(mode) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = chipIcon,
                                    contentDescription = chipLabel,
                                    tint = if (isSelected) tertiaryAccent else subTextColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = chipLabel,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) textColor else subTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            // Card Content Density (Preview lines)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = tr("كثافة نص المعاينة في البطاقة", "Lignes d'aperçu sur la carte", "Card Preview Lines", "Izirigen n tmuɣli"),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardPreviewDensity.entries.forEach { density ->
                        val label = when (density) {
                            CardPreviewDensity.TITLE_ONLY -> tr("عنوان فقط", "Titre", "Title", "Azwel kan")
                            CardPreviewDensity.COMPACT -> tr("مقتضب (2)", "Court (2)", "2 lines", "2")
                            CardPreviewDensity.STANDARD -> tr("قياسي (5)", "Normal (5)", "5 lines", "5")
                            CardPreviewDensity.EXPANDED -> tr("موسّع (8)", "Long (8)", "8 lines", "8")
                        }
                        AppearanceSegmentedChip(
                            label = label,
                            selected = appearanceConfig.cardPreviewDensity == density,
                            accent = primaryAccent,
                            textColor = textColor,
                            subTextColor = subTextColor,
                            surfaceVariant = activePreset.surfaceVariant,
                            dividerColor = dividerColor,
                            effectiveDark = effectiveDark,
                            testTag = "card_density_${density.id}",
                            modifier = Modifier.weight(1f),
                            onClick = { callbacks.onSelectCardPreviewDensity(density) }
                        )
                    }
                }
            }

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            AppearanceSwitchRow(
                icon = Icons.Rounded.Image,
                iconTint = Color(0xFF38BDF8),
                title = tr("إظهار الصور في البطاقات", "Afficher les aperçus photo", "Show Card Image Previews", "Sken tugniwin deg tkerrayt"),
                subtitle = null,
                checked = appearanceConfig.cardShowImagePreview,
                onCheckedChange = callbacks.onToggleCardShowImages,
                textColor = textColor,
                subTextColor = subTextColor,
                switchColors = switchColors,
                testTag = "appearance_card_images_switch"
            )

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            AppearanceSwitchRow(
                icon = Icons.Rounded.CheckBox,
                iconTint = Color(0xFF34D399),
                title = tr("إظهار قوائم المهام في البطاقات", "Afficher les checklists", "Show Card Checklists", "Sken tabdart n leqdic"),
                subtitle = null,
                checked = appearanceConfig.cardShowChecklistPreview,
                onCheckedChange = callbacks.onToggleCardShowChecklists,
                textColor = textColor,
                subTextColor = subTextColor,
                switchColors = switchColors,
                testTag = "appearance_card_checklists_switch"
            )

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            AppearanceSwitchRow(
                icon = Icons.Rounded.Schedule,
                iconTint = Color(0xFFFBBF24),
                title = tr("إظهار تاريخ التعديل", "Afficher la date", "Show Date Footer", "Sken azemz"),
                subtitle = null,
                checked = appearanceConfig.cardShowDateFooter,
                onCheckedChange = callbacks.onToggleCardShowDate,
                textColor = textColor,
                subTextColor = subTextColor,
                switchColors = switchColors,
                testTag = "appearance_card_date_switch"
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 6. FAB Menu, Reduce Motion & Reset Defaults Card
    val activeFabStyleLabel = when (fabMenuStyle) {
        FabMenuStyle.ORIGINAL -> tr("الأصلي (معطّل)", "Original (Désactivé)", "Original (Disabled)", "Aneṣli (Yensa)")
        FabMenuStyle.VERTICAL_STACK -> tr("العمود العائم (افتراضي)", "Pile flottante (Défaut)", "Floating Stack (Default)", "Tigejdit (Amezwar)")
        FabMenuStyle.CONSTELLATION -> tr("الكوكبة المضيئة", "Constellation", "Constellation", "Itriyen")
        FabMenuStyle.ORBITAL_ARC -> tr("القرص الحلقي", "Cadran orbital", "Orbital Dial", "Adebzi")
        FabMenuStyle.DIAMOND_MOSAIC -> tr("فسيفساء الكريستال", "Mosaïque Bento", "Crystal Bento", "Takristalt")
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
                icon = Icons.Rounded.AddCircleOutline,
                iconTint = primaryAccent,
                title = tr("تصميم قائمة زر الإضافة (+)", "Design du menu d'ajout (+)", "Add (+) Menu Design", "Aɣanib n umuɣ n tmerniwt (+)"),
                subtitle = activeFabStyleLabel,
                badgeCount = 0,
                textColor = textColor,
                subTextColor = subTextColor,
                testTag = "settings_fab_menu_design_button",
                onClick = onOpenFabMenuDesign
            )

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            AppearanceSwitchRow(
                icon = Icons.Rounded.MotionPhotosOff,
                iconTint = Color(0xFFF59E0B),
                title = tr("تقليل الحركة والانيميشن", "Réduire les animations", "Reduce Motion", "Senɣes amussu"),
                subtitle = tr("انتقالات هادئة بدون اهتزاز أو تحريك مستمر", "Transitions calmes et instantanées", "Calm transitions without continuous motion", "Asiwel arurad war amussu"),
                checked = appearanceConfig.reduceMotionEnabled,
                onCheckedChange = callbacks.onToggleReduceMotion,
                textColor = textColor,
                subTextColor = subTextColor,
                switchColors = switchColors,
                testTag = "appearance_reduce_motion_switch"
            )

            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 54.dp)
                    .testTag("appearance_reset_defaults_btn")
                    .clickable { callbacks.onResetAppearance() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppearanceIconBadge(icon = Icons.Rounded.RestartAlt, tint = Color(0xFFF87171))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("استعادة مظهر التطبيق الافتراضي", "Réinitialiser l'apparence", "Reset Appearance to Defaults", "Err-d timeẓri tamezwarut"),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF87171)
                    )
                }
            }
        }
    }
}

@Composable
fun AppearanceTypographySlidersContent(
    appFontScale: Float,
    lineHeightMultiplier: Float,
    onAppFontScaleChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    primaryAccent: Color,
    secondaryAccent: Color,
    surfaceVariant: Color,
    textColor: Color,
    subTextColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Font Scale
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.FormatSize, contentDescription = null, tint = primaryAccent, modifier = Modifier.size(18.dp))
                Text(
                    text = tr("حجم الخط العام", "Taille du texte", "Global Font Size", "Tiddi n usekkil"),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor
                )
            }
            Text(
                text = "${(appFontScale * 100f).roundToInt()}%",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = primaryAccent
            )
        }
        Slider(
            value = appFontScale,
            onValueChange = onAppFontScaleChange,
            valueRange = 0.85f..1.35f,
            steps = 9,
            modifier = Modifier.testTag("appearance_font_scale_slider"),
            colors = SliderDefaults.colors(
                thumbColor = primaryAccent,
                activeTrackColor = primaryAccent,
                inactiveTrackColor = surfaceVariant
            )
        )

        // Line Height Multiplier
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.FormatLineSpacing, contentDescription = null, tint = secondaryAccent, modifier = Modifier.size(18.dp))
                Text(
                    text = tr("تباعد الأسطر", "Interligne", "Line Spacing", "Tallunt gar yizirigen"),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor
                )
            }
            Text(
                text = String.format(java.util.Locale.US, "%.2fx", lineHeightMultiplier),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = secondaryAccent
            )
        }
        Slider(
            value = lineHeightMultiplier,
            onValueChange = onLineHeightChange,
            valueRange = 0.95f..1.40f,
            steps = 8,
            modifier = Modifier.testTag("appearance_line_height_slider"),
            colors = SliderDefaults.colors(
                thumbColor = secondaryAccent,
                activeTrackColor = secondaryAccent,
                inactiveTrackColor = surfaceVariant
            )
        )
    }
}

@Composable
private fun AppearanceLivePreviewCard(
    appearanceConfig: AppearanceConfig,
    activePreset: AppThemePreset,
    effectiveDark: Boolean,
    isArabic: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    textColor: Color,
    subTextColor: Color
) {
    val wallpaperFile = remember(appearanceConfig.customWallpaperPath) {
        appearanceConfig.customWallpaperPath
            .takeIf { it.isNotBlank() }
            ?.let(::File)
            ?.takeIf { it.exists() && it.isFile }
    }
    val previewCardShape = RoundedCornerShape(appearanceConfig.cardCornerStyle.cardRadius)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(activePreset.background)
            .border(1.dp, primaryAccent.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
            .testTag("appearance_live_preview_card")
    ) {
        if (wallpaperFile != null) {
            AsyncImage(
                model = wallpaperFile,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(activePreset.background.copy(alpha = appearanceConfig.wallpaperDimAlpha))
            )
        }
        if (appearanceConfig.backdropOrbMode != BackdropOrbMode.HIDDEN) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(activePreset.orb1, Color.Transparent),
                                center = Offset(size.width * 0.2f, size.height * 0.25f),
                                radius = size.width * 0.55f
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(activePreset.orb2, Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.80f),
                                radius = size.width * 0.50f
                            )
                        )
                    }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("معاينة فورية للمظهر", "Aperçu en direct", "Live Theme Preview", "Taskant srid"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryAccent
                )
                Text(
                    text = activePreset.name,
                    fontSize = 10.5.sp,
                    color = subTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LiquidGlassCard(
                isDark = effectiveDark,
                tint = GlassTint.FROST,
                shape = previewCardShape,
                borderWidth = 1.4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(primaryAccent.copy(alpha = 0.22f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = tr("أفكار", "Idées", "Ideas", "Tiktiwin"),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryAccent
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(secondaryAccent)
                        )
                    }

                    Text(
                        text = tr("ملاحظة زجاجية أنيقة", "Note Liquid Glass", "Refractive Note Card", "Tazmilt n zzujaj"),
                        fontSize = (15f * appearanceConfig.appFontScale).sp,
                        lineHeight = (20f * appearanceConfig.appFontScale * appearanceConfig.lineHeightMultiplier).sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (appearanceConfig.cardPreviewDensity.maxBodyLines > 0) {
                        Text(
                            text = if (isArabic) {
                                "هكذا يظهر حجم الخط وتباعد السطور وشدة الزجاج وحواف البطاقات."
                            } else {
                                "Preview of your active glass frost, font scale, corner radius, and card density."
                            },
                            fontSize = (12.5f * appearanceConfig.appFontScale).sp,
                            lineHeight = (17f * appearanceConfig.appFontScale * appearanceConfig.lineHeightMultiplier).sp,
                            color = subTextColor,
                            maxLines = minOf(3, appearanceConfig.cardPreviewDensity.maxBodyLines),
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (appearanceConfig.cardShowDateFooter) {
                        Text(
                            text = tr("الآن • محدث", "Maintenant", "Just now", "Tura"),
                            fontSize = 10.sp,
                            color = subTextColor.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceSectionTitle(title: String, accent: Color) {
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = accent,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun AppearanceIconBadge(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun AppearanceSegmentedChip(
    label: String,
    selected: Boolean,
    accent: Color,
    textColor: Color,
    subTextColor: Color,
    surfaceVariant: Color,
    dividerColor: Color,
    effectiveDark: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 38.dp)
            .adaptiveGlassButtonSurface(
                shape = RoundedCornerShape(12.dp),
                isDark = effectiveDark,
                isPressed = selected,
                accentTint = if (selected) accent else null,
                fallbackBackground = if (selected) accent.copy(alpha = if (effectiveDark) 0.24f else 0.14f)
                else surfaceVariant.copy(alpha = 0.52f),
                fallbackBorderColor = if (selected) accent.copy(alpha = 0.78f) else dividerColor,
                fallbackBorderWidth = if (selected) 1.3.dp else 0.8.dp,
                isOutlined = !selected
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) textColor else subTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AppearanceSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    textColor: Color,
    subTextColor: Color,
    switchColors: androidx.compose.material3.SwitchColors,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true)
            ) { onCheckedChange(!checked) }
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
            AppearanceIconBadge(icon = icon, tint = iconTint)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) textColor else textColor.copy(alpha = 0.5f)
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = subTextColor
                    )
                }
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            enabled = enabled,
            modifier = Modifier.testTag(testTag),
            colors = switchColors
        )
    }
}
