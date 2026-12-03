package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.ui.glass.LiquidGlassButton
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.LiquidGlassPillButton
import com.example.ui.glass.liquidGlassOpticalShader
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.LiquidGlassLabConfig
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

data class LiquidGlassLabCallbacks(
    val onUpdateLab: ((LiquidGlassLabConfig) -> LiquidGlassLabConfig) -> Unit = {},
    val onResetDefaults: () -> Unit = {}
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiquidGlassLabContent(
    labConfig: LiquidGlassLabConfig,
    callbacks: LiquidGlassLabCallbacks,
    activePreset: AppThemePreset,
    effectiveDark: Boolean,
    isArabic: Boolean,
    cardTileColor: Color,
    dividerColor: Color,
    primaryAccent: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    textColor: Color,
    subTextColor: Color
) {
    val reduceMotion = LocalAppearanceConfig.current.reduceMotionEnabled
    var sampleTapCount by remember { mutableIntStateOf(0) }

    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = if (effectiveDark) activePreset.background else Color.White,
        checkedTrackColor = primaryAccent,
        uncheckedThumbColor = subTextColor,
        uncheckedTrackColor = activePreset.surfaceVariant
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("liquid_glass_lab_screen")
    ) {
        // 1. Pinned / Fixed Live Interactive AGSL Optical Refraction Preview Stage
        LiquidGlassPreviewStage(
            labConfig = labConfig,
            activePreset = activePreset,
            effectiveDark = effectiveDark,
            isArabic = isArabic,
            reduceMotion = reduceMotion,
            primaryAccent = primaryAccent,
            secondaryAccent = secondaryAccent,
            textColor = textColor,
            subTextColor = subTextColor,
            sampleTapCount = sampleTapCount,
            onSampleTap = { sampleTapCount++ }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 2. Independently Scrollable Controls (Master Switch, Presets & Sliders)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Master Enable Toggle Card
            LiquidGlassCard(
                isDark = effectiveDark,
                tint = if (labConfig.enabled) GlassTint.CYAN else GlassTint.FROST,
                shape = RoundedCornerShape(20.dp),
                borderWidth = 1.dp,
                customFill = cardTileColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true)
                        ) {
                            callbacks.onUpdateLab { it.copy(enabled = !it.enabled) }
                        }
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
                                .background(primaryAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Science,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = tr(
                                    "تفعيل الزجاج السائل في التطبيق",
                                    "Activer Liquid Glass global",
                                    "Enable Liquid Glass App-Wide",
                                    "Rmed Liquid Glass deg usnas"
                                ),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                text = if (labConfig.enabled) {
                                    tr(
                                        "مفعّل — كل الأزرار والنوافذ تتبع تعديلاتك الآن",
                                        "Actif — boutons et fenêtres adaptés en direct",
                                        "Active — All buttons & panels use your AGSL optics",
                                        "Yermed — tiqeffalin s tefses n AGSL"
                                    )
                                } else {
                                    tr(
                                        "جرّب الإعدادات في الأسفل ثم فعّل للتطبيق الكامل",
                                        "Ajustez ci-dessous puis activez pour tout l'app",
                                        "Tune optics below, then enable across buttons & windows",
                                        "Sefled ddaw-a sakin rmed"
                                    )
                                },
                                fontSize = 11.5.sp,
                                color = if (labConfig.enabled) Color(0xFF34D399) else subTextColor
                            )
                        }
                    }
                    Switch(
                        checked = labConfig.enabled,
                        onCheckedChange = { enabled ->
                            callbacks.onUpdateLab { it.copy(enabled = enabled) }
                        },
                        modifier = Modifier.testTag("liquid_glass_lab_master_switch"),
                        colors = switchColors
                    )
                }
            }

        // Quick 1-Tap Optical Presets for Practical Editing
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LabPresetChip(
                label = tr("بلوري نقي", "Cristal pur", "Pure Crystal", "Akristal"),
                accent = primaryAccent,
                textColor = textColor,
                dividerColor = dividerColor,
                surfaceVariant = activePreset.surfaceVariant
            ) {
                callbacks.onUpdateLab {
                    it.copy(
                        enabled = true,
                        cornerRadiusDp = 26f,
                        blurIntensity = 22f,
                        refractionStrength = 0.28f,
                        specularRim = 0.62f,
                        tintScrim = 0.14f,
                        accentGlow = 0.26f,
                        edgeFalloff = 0.32f,
                        lensZoom = 1.06f,
                        refractionCurve = 2.4f,
                        chromaticDispersion = 0.12f
                    )
                }
            }
            LabPresetChip(
                label = tr("عدسة سميكة", "Lentille", "Thick Lens", "Taɛwint"),
                accent = secondaryAccent,
                textColor = textColor,
                dividerColor = dividerColor,
                surfaceVariant = activePreset.surfaceVariant
            ) {
                callbacks.onUpdateLab {
                    it.copy(
                        enabled = true,
                        cornerRadiusDp = 30f,
                        blurIntensity = 18f,
                        refractionStrength = 0.44f,
                        specularRim = 0.72f,
                        tintScrim = 0.12f,
                        accentGlow = 0.30f,
                        edgeFalloff = 0.45f,
                        lensZoom = 1.12f,
                        refractionCurve = 2.8f,
                        chromaticDispersion = 0.20f
                    )
                }
            }
            LabPresetChip(
                label = tr("ضبابي هادئ", "Givre doux", "Soft Frosted", "Aleqqaq"),
                accent = tertiaryAccent,
                textColor = textColor,
                dividerColor = dividerColor,
                surfaceVariant = activePreset.surfaceVariant
            ) {
                callbacks.onUpdateLab {
                    it.copy(
                        enabled = true,
                        cornerRadiusDp = 20f,
                        blurIntensity = 28f,
                        refractionStrength = 0.16f,
                        specularRim = 0.34f,
                        tintScrim = 0.24f,
                        accentGlow = 0.18f,
                        edgeFalloff = 0.22f,
                        lensZoom = 1.02f,
                        refractionCurve = 1.8f,
                        chromaticDispersion = 0.04f
                    )
                }
            }
        }

        // 3. Optics & Shader Controls Panel + Reset Button
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.FROST,
            shape = RoundedCornerShape(20.dp),
            borderWidth = 1.dp,
            customFill = cardTileColor,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("optics_shader_controls_panel")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BlurOn,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Optics & Shader Controls",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textColor
                        )
                    }

                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF43F5E).copy(alpha = 0.15f))
                            .border(1.dp, Color(0xFFF43F5E).copy(alpha = 0.40f), CircleShape)
                            .clickable { callbacks.onResetDefaults() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("liquid_glass_lab_reset_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset Optics",
                            tint = Color(0xFFF43F5E),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = tr("إعادة ضبط", "Réinitialiser", "Reset", "Amezwar"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF43F5E)
                        )
                    }
                }

                HorizontalDivider(color = dividerColor)

                // Existing 6 optical & glass surface sliders
                LabSliderRow(
                    label = tr("استدارة الزوايا • Corner Radius", "Rayon • Corner Radius", "Corner Radius", "Corner Radius"),
                    valueText = "${labConfig.cornerRadiusDp.roundToInt()} dp",
                    value = labConfig.cornerRadiusDp,
                    valueRange = 8f..42f,
                    accent = primaryAccent,
                    surfaceVariant = activePreset.surfaceVariant,
                    textColor = textColor,
                    testTag = "lab_slider_corner_radius"
                ) { v -> callbacks.onUpdateLab { it.copy(cornerRadiusDp = v) } }

                LabSliderRow(
                    label = tr("شدة التغبيش • Blur Intensity", "Flou • Blur Intensity", "Blur Intensity", "Blur Intensity"),
                    valueText = "${labConfig.blurIntensity.roundToInt()} px",
                    value = labConfig.blurIntensity,
                    valueRange = 0f..36f,
                    accent = primaryAccent,
                    surfaceVariant = activePreset.surfaceVariant,
                    textColor = textColor,
                    testTag = "lab_slider_blur"
                ) { v -> callbacks.onUpdateLab { it.copy(blurIntensity = v) } }

                LabSliderRow(
                    label = tr("انكسار AGSL • AGSL Refraction", "Réfraction • AGSL Refraction", "AGSL Refraction", "AGSL Refraction"),
                    valueText = "${(labConfig.refractionStrength * 100f).roundToInt()}%",
                    value = labConfig.refractionStrength,
                    valueRange = 0f..0.60f,
                    accent = secondaryAccent,
                    surfaceVariant = activePreset.surfaceVariant,
                    textColor = textColor,
                    testTag = "lab_slider_refraction"
                ) { v -> callbacks.onUpdateLab { it.copy(refractionStrength = v) } }

                LabSliderRow(
                    label = tr("بريق الحواف • Specular Rim", "Reflet • Specular Rim", "Specular Rim", "Specular Rim"),
                    valueText = "${(labConfig.specularRim * 100f).roundToInt()}%",
                    value = labConfig.specularRim,
                    valueRange = 0f..1.0f,
                    accent = secondaryAccent,
                    surfaceVariant = activePreset.surfaceVariant,
                    textColor = textColor,
                    testTag = "lab_slider_specular_rim"
                ) { v -> callbacks.onUpdateLab { it.copy(specularRim = v) } }

                LabSliderRow(
                    label = tr("تعتيم الزجاج • Tint Scrim", "Voile • Tint Scrim", "Tint Scrim", "Tint Scrim"),
                    valueText = "${(labConfig.tintScrim * 100f).roundToInt()}%",
                    value = labConfig.tintScrim,
                    valueRange = 0.02f..0.55f,
                    accent = tertiaryAccent,
                    surfaceVariant = activePreset.surfaceVariant,
                    textColor = textColor,
                    testTag = "lab_slider_tint_scrim"
                ) { v -> callbacks.onUpdateLab { it.copy(tintScrim = v) } }

                LabSliderRow(
                    label = tr("توهج اللون • Accent Glow", "Lueur • Accent Glow", "Accent Glow", "Accent Glow"),
                    valueText = "${(labConfig.accentGlow * 100f).roundToInt()}%",
                    value = labConfig.accentGlow,
                    valueRange = 0f..0.75f,
                    accent = tertiaryAccent,
                    surfaceVariant = activePreset.surfaceVariant,
                    textColor = textColor,
                    testTag = "lab_slider_accent_glow"
                ) { v -> callbacks.onUpdateLab { it.copy(accentGlow = v) } }

                HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 2.dp))

                Text(
                    text = tr(
                        "تحكمات الانكسار البصري المتقدمة (AGSL)",
                        "Contrôles optiques AGSL avancés",
                        "Real-Time AGSL Optical Refraction",
                        "Aselkim AGSL usrid"
                    ),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = secondaryAccent
                )

                // New 4 real-time AGSL optical refraction controls
                LabSliderRow(
                    label = tr("تدرج الحافة • Edge Falloff", "Zone de bord • Edge Falloff", "Edge Falloff", "Edge Falloff"),
                    valueText = "${(labConfig.edgeFalloff * 100f).roundToInt()}%",
                    value = labConfig.edgeFalloff,
                    valueRange = 0.10f..0.60f,
                    accent = Color(0xFF38BDF8),
                    surfaceVariant = activePreset.surfaceVariant,
                    textColor = textColor,
                    testTag = "lab_slider_edge_falloff"
                ) { v -> callbacks.onUpdateLab { it.copy(edgeFalloff = v) } }

                LabSliderRow(
                    label = tr("تكبير العدسة • Lens Magnification", "Loupe • Lens Magnification", "Lens Magnification", "Lens Magnification"),
                    valueText = String.format(Locale.US, "%.2fx", labConfig.lensZoom),
                    value = labConfig.lensZoom,
                    valueRange = 0.90f..1.15f,
                    accent = Color(0xFFA855F7),
                    surfaceVariant = activePreset.surfaceVariant,
                    textColor = textColor,
                    testTag = "lab_slider_lens_zoom"
                ) { v -> callbacks.onUpdateLab { it.copy(lensZoom = v) } }

                LabSliderRow(
                    label = tr("منحنى الانكسار • Refraction Curve", "Courbe • Refraction Curve", "Refraction Curve", "Refraction Curve"),
                    valueText = String.format(Locale.US, "%.1f", labConfig.refractionCurve),
                    value = labConfig.refractionCurve,
                    valueRange = 1.0f..4.0f,
                    accent = Color(0xFF10B981),
                    surfaceVariant = activePreset.surfaceVariant,
                    textColor = textColor,
                    testTag = "lab_slider_refraction_curve"
                ) { v -> callbacks.onUpdateLab { it.copy(refractionCurve = v) } }

                LabSliderRow(
                    label = tr("تشتت الألوان • Chromatic Dispersion", "Dispersion • Chromatic Dispersion", "Chromatic Dispersion", "Chromatic Dispersion"),
                    valueText = "${(labConfig.chromaticDispersion * 100f).roundToInt()}%",
                    value = labConfig.chromaticDispersion,
                    valueRange = 0f..0.30f,
                    accent = Color(0xFFF472B6),
                    surfaceVariant = activePreset.surfaceVariant,
                    textColor = textColor,
                    testTag = "lab_slider_chromatic_dispersion"
                ) { v -> callbacks.onUpdateLab { it.copy(chromaticDispersion = v) } }
            }
        }
        }
    }
}

@Composable
private fun LabSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    surfaceVariant: Color,
    textColor: Color,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = surfaceVariant
            )
        )
    }
}

@Composable
private fun LabPresetChip(
    label: String,
    accent: Color,
    textColor: Color,
    dividerColor: Color,
    surfaceVariant: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.14f).takeIf { accent != Color.Transparent } ?: surfaceVariant)
            .border(1.dp, accent.copy(alpha = 0.45f).takeIf { accent != Color.Transparent } ?: dividerColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LiquidGlassPreviewStage(
    labConfig: LiquidGlassLabConfig,
    activePreset: AppThemePreset,
    effectiveDark: Boolean,
    isArabic: Boolean,
    reduceMotion: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    textColor: Color,
    subTextColor: Color,
    sampleTapCount: Int,
    onSampleTap: () -> Unit
) {
    val dragShiftState = remember { mutableFloatStateOf(0f) }
    val autoPhaseState = if (reduceMotion) {
        null
    } else {
        rememberInfiniteTransition(label = "agsl_preview_cards").animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "agsl_auto_phase"
        )
    }

    val stageBg = if (effectiveDark) Color(0xFF060914) else Color(0xFFE8F0FE)
    val previewCorner = RoundedCornerShape(labConfig.cornerRadiusDp.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(178.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(stageBg)
            .border(1.dp, primaryAccent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dragAmount ->
                    dragShiftState.floatValue = (dragShiftState.floatValue + dragAmount).coerceIn(-90f, 90f)
                }
            }
            .testTag("liquid_glass_lab_preview_stage")
    ) {
        // Under-glass colorful cards translated purely in RenderNode graphicsLayer (0 recompositions)
        PreviewColorStrip(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val phase = autoPhaseState?.value ?: 0f
                    translationX = (if (reduceMotion) 0f else sin(phase.toDouble()).toFloat() * 44f) +
                        dragShiftState.floatValue
                }
                .padding(horizontal = 12.dp, vertical = 14.dp)
        )

        // Central Glass Specimen Card driven directly by AGSL RuntimeShader uniforms
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.88f)
                .height(132.dp)
                .clip(previewCorner)
        ) {
            // Optical refraction / blur shader backdrop layer (renders colorful cards directly through uContent)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(stageBg)
                    .liquidGlassOpticalShader(
                        config = labConfig,
                        tintColor = activePreset.surface,
                        accentColor = primaryAccent
                    ),
                contentAlignment = Alignment.Center
            ) {
                PreviewColorStrip(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val phase = autoPhaseState?.value ?: 0f
                            translationX = (if (reduceMotion) 0f else sin(phase.toDouble()).toFloat() * 44f) +
                                dragShiftState.floatValue
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                )
            }

            // Crisp chromatic perimeter & glass overlay
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(
                        width = (1.1f + labConfig.specularRim * 1.1f).dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = (0.30f + labConfig.specularRim * 0.65f).coerceIn(0.18f, 0.98f)),
                                Color(0xFF38BDF8).copy(alpha = (0.28f + labConfig.chromaticDispersion * 2.2f).coerceIn(0.20f, 0.95f)),
                                Color(0xFFF472B6).copy(alpha = (0.28f + labConfig.chromaticDispersion * 2.2f).coerceIn(0.20f, 0.95f)),
                                Color.White.copy(alpha = (0.20f + labConfig.specularRim * 0.45f).coerceIn(0.12f, 0.80f))
                            )
                        ),
                        shape = previewCorner
                    )
                    .padding(14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    "AGSL Shader Live"
                                } else {
                                    "Optical Glass Live"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textColor
                            )
                        }
                        Text(
                            text = tr("اسحب للمعاينة", "Glisser", "Drag cards", "Zuɣer"),
                            fontSize = 10.sp,
                            color = subTextColor
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassButton(
                            text = if (isArabic) "زر زجاجي ($sampleTapCount)" else "Glass Button ($sampleTapCount)",
                            onClick = onSampleTap,
                            modifier = Modifier.weight(1f),
                            accentTint = primaryAccent,
                            isDarkOverride = effectiveDark,
                            testTag = "liquid_glass_lab_preview_button"
                        )
                        LiquidGlassPillButton(
                            icon = Icons.Rounded.TouchApp,
                            contentDescription = "Test pill",
                            onClick = onSampleTap,
                            accentTint = secondaryAccent,
                            isDarkOverride = effectiveDark,
                            testTag = "liquid_glass_lab_preview_pill"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewColorStrip(modifier: Modifier = Modifier) {
    val stripCards = remember {
        listOf(
            Triple(Color(0xFFEC4899), Color(0xFF8B5CF6), "Design"),
            Triple(Color(0xFF06B6D4), Color(0xFF3B82F6), "Optics"),
            Triple(Color(0xFFF59E0B), Color(0xFFEF4444), "Prism"),
            Triple(Color(0xFF10B981), Color(0xFF14B8A6), "Notes")
        )
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        stripCards.forEach { (c1, c2, label) ->
            Box(
                modifier = Modifier
                    .width(86.dp)
                    .height(172.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(c1, c2)))
                    .padding(10.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.34f))
                    )
                    Text(
                        text = label,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
