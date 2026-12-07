package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.ui.glass.LabOpticalGlassBox
import com.example.ui.glass.labOpticalShape
import com.example.ui.glass.liquidGlass
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr

@Composable
fun FloatingGlassDock(
    isDark: Boolean,
    isArabic: Boolean,
    onNotes: () -> Unit,
    onScanner: () -> Unit,
    onSpotlight: () -> Unit,
    onVault: () -> Unit,
    onAddNote: () -> Unit,
    onAddChecklist: () -> Unit,
    onAddVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    val lab = LocalAppearanceConfig.current.liquidGlassLab
    var showCreateTray by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = showCreateTray,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            if (lab.enabled) {
                LabOpticalGlassBox(
                    config = lab,
                    tintColor = preset.surface,
                    accentColor = preset.primary,
                    isDark = preset.isDark,
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DockMiniCreateButton(
                            icon = Icons.Default.EditNote,
                            label = tr("ملاحظة", "Note", "Note", "Tira"),
                            tint = preset.primary,
                            testTag = "dock_add_note",
                            onClick = { showCreateTray = false; onAddNote() }
                        )
                        DockMiniCreateButton(
                            icon = Icons.Default.CheckBox,
                            label = tr("مهام", "Liste", "Checklist", "Tabdart"),
                            tint = Color(0xFF10B981),
                            testTag = "dock_add_checklist",
                            onClick = { showCreateTray = false; onAddChecklist() }
                        )
                        DockMiniCreateButton(
                            icon = Icons.Default.Mic,
                            label = tr("صوت", "Audio", "Voice", "Imesli"),
                            tint = Color(0xFFEC4899),
                            testTag = "dock_add_voice",
                            onClick = { showCreateTray = false; onAddVoice() }
                        )
                        DockMiniCreateButton(
                            icon = Icons.Default.DocumentScanner,
                            label = tr("مسح", "Scan", "Scan", "Scan"),
                            tint = Color(0xFF38BDF8),
                            testTag = "dock_add_scan",
                            onClick = { showCreateTray = false; onScanner() }
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .liquidGlass(
                            isDark = isDark,
                            tint = GlassTint.FROST,
                            shape = RoundedCornerShape(28.dp),
                            borderWidth = 1.2.dp
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockMiniCreateButton(
                        icon = Icons.Default.EditNote,
                        label = tr("ملاحظة", "Note", "Note", "Tira"),
                        tint = preset.primary,
                        testTag = "dock_add_note",
                        onClick = { showCreateTray = false; onAddNote() }
                    )
                    DockMiniCreateButton(
                        icon = Icons.Default.CheckBox,
                        label = tr("مهام", "Liste", "Checklist", "Tabdart"),
                        tint = Color(0xFF10B981),
                        testTag = "dock_add_checklist",
                        onClick = { showCreateTray = false; onAddChecklist() }
                    )
                    DockMiniCreateButton(
                        icon = Icons.Default.Mic,
                        label = tr("صوت", "Audio", "Voice", "Imesli"),
                        tint = Color(0xFFEC4899),
                        testTag = "dock_add_voice",
                        onClick = { showCreateTray = false; onAddVoice() }
                    )
                    DockMiniCreateButton(
                        icon = Icons.Default.DocumentScanner,
                        label = tr("مسح", "Scan", "Scan", "Scan"),
                        tint = Color(0xFF38BDF8),
                        testTag = "dock_add_scan",
                        onClick = { showCreateTray = false; onScanner() }
                    )
                }
            }
        }

        val dockRowContent: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                DockDestinationItem(
                    icon = Icons.Default.EditNote,
                    label = tr("الملاحظات", "Notes", "Notes", "Tira"),
                    selected = true,
                    tint = preset.primary,
                    testTag = "dock_notes_btn",
                    onClick = onNotes,
                    modifier = Modifier.weight(1f)
                )
                DockDestinationItem(
                    icon = Icons.Default.DocumentScanner,
                    label = tr("الماسح", "Scanner", "Scan", "Scan"),
                    selected = false,
                    tint = Color(0xFF38BDF8),
                    testTag = "dock_scanner_btn",
                    onClick = onScanner,
                    modifier = Modifier.weight(1f)
                )
                DockDestinationItem(
                    icon = Icons.Default.Search,
                    label = tr("بحث", "Spotlight", "Search", "Nadi"),
                    selected = false,
                    tint = Color(0xFFF59E0B),
                    testTag = "dock_spotlight_btn",
                    onClick = onSpotlight,
                    modifier = Modifier.weight(1f)
                )
                DockDestinationItem(
                    icon = Icons.Default.Shield,
                    label = tr("الخزنة", "Coffre", "Vault", "Vault"),
                    selected = false,
                    tint = Color(0xFFC084FC),
                    testTag = "dock_vault_btn",
                    onClick = onVault,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.padding(horizontal = 2.dp))

                val addInteraction = remember { MutableInteractionSource() }
                val addPressed by addInteraction.collectIsPressedAsState()
                if (lab.enabled) {
                    val addCornerDp = (lab.cornerRadiusDp * 0.85f).coerceIn(8f, 24f)
                    LabOpticalGlassBox(
                        config = lab,
                        tintColor = preset.surface,
                        accentColor = preset.primary,
                        isDark = preset.isDark,
                        cornerRadiusDpOverride = addCornerDp,
                        isPressed = addPressed,
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .clickable(
                                interactionSource = addInteraction,
                                indication = ripple(bounded = true, color = preset.primary),
                                onClick = { showCreateTray = !showCreateTray }
                            )
                            .testTag("dock_add_btn")
                    ) {
                        Icon(
                            imageVector = if (showCreateTray) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = tr("إنشاء سريع", "Création rapide", "Quick Create", "Rnu"),
                            tint = if (preset.isDark) Color.White else preset.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(preset.primary, preset.secondary)
                                )
                            )
                            .clickable { showCreateTray = !showCreateTray }
                            .testTag("dock_add_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (showCreateTray) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = tr("إنشاء سريع", "Création rapide", "Quick Create", "Rnu"),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        if (lab.enabled) {
            LabOpticalGlassBox(
                config = lab,
                tintColor = preset.surface,
                accentColor = preset.primary,
                isDark = preset.isDark,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .testTag("floating_glass_dock")
            ) {
                dockRowContent()
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .liquidGlass(
                        isDark = isDark,
                        tint = GlassTint.FROST,
                        shape = RoundedCornerShape(32.dp),
                        borderWidth = 1.3.dp
                    )
                    .testTag("floating_glass_dock")
            ) {
                dockRowContent()
            }
        }
    }
}

@Composable
private fun DockDestinationItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    tint: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    val lab = LocalAppearanceConfig.current.liquidGlassLab
    val pillShape = if (lab.enabled) {
        labOpticalShape(lab, (lab.cornerRadiusDp * 0.85f).coerceIn(8f, 24f))
    } else {
        RoundedCornerShape(24.dp)
    }
    val pillBg = if (selected) {
        tint.copy(alpha = if (lab.enabled) (if (preset.isDark) 0.24f else 0.18f) else 0.16f)
    } else {
        Color.Transparent
    }
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(pillShape)
            .background(pillBg)
            .then(
                if (selected && lab.enabled) {
                    Modifier.border(1.dp, tint.copy(alpha = 0.45f), pillShape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) tint else preset.onSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) preset.onSurface else preset.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun DockMiniCreateButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val preset = LocalAppThemePreset.current
    val lab = LocalAppearanceConfig.current.liquidGlassLab
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val buttonContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(16.dp))
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = preset.onSurface)
        }
    }
    if (lab.enabled) {
        LabOpticalGlassBox(
            config = lab,
            tintColor = preset.surface,
            accentColor = preset.primary,
            isDark = preset.isDark,
            cornerRadiusDpOverride = (lab.cornerRadiusDp * 0.85f).coerceIn(8f, 24f),
            isPressed = pressed,
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(bounded = true, color = preset.primary),
                    onClick = onClick
                )
                .testTag(testTag)
        ) {
            buttonContent()
        }
    } else {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.16f))
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(bounded = true, color = tint),
                    onClick = onClick
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(16.dp))
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = preset.onSurface)
        }
    }
}
