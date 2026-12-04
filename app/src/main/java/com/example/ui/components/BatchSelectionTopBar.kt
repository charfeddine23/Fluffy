package com.example.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GlassTint
import com.example.ui.glass.LocalLiquidGlassButtonsEnabled
import com.example.ui.glass.LocalSecondLiquidGlassEnabled
import com.example.ui.glass.SecondLiquidGlassPillShape
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.glass.liquidGlass
import com.example.ui.glass.liquidGlassButtonSurface
import com.example.ui.glass.secondLiquidGlass
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr

@Composable
fun BatchSelectionTopBar(
    selectedCount: Int,
    totalCount: Int,
    isDark: Boolean,
    isArabic: Boolean,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onPinSelected: (() -> Unit)? = null,
    onFavoriteSelected: (() -> Unit)? = null,
    onMoveCategorySelected: ((String) -> Unit)? = null,
    onMoveVaultSelected: (() -> Unit)? = null,
    moveVaultLabel: String = tr("للخزنة", "Coffre", "Vault", "Vault"),
    moveVaultToNotes: Boolean = false,
    onArchiveSelected: (() -> Unit)? = null,
    isUnarchiveAction: Boolean = false,
    onRestoreSelected: (() -> Unit)? = null,
    onDeleteSelected: (() -> Unit)? = null,
    isPermanentDelete: Boolean = false,
    accentColor: Color = LocalAppThemePreset.current.primary,
    availableCategories: List<String> = listOf("Ideas", "Work", "Personal"),
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    val textColor = preset.onBackground
    val deleteRed = Color(0xFFEF4444)
    val allSelected = totalCount > 0 && selectedCount >= totalCount
    var showCategoryDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("batch_selection_top_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                val useLiquidGlassButtons = LocalLiquidGlassButtonsEnabled.current || LocalAppearanceConfig.current.liquidGlassLab.enabled
                val useSecondGlass = LocalSecondLiquidGlassEnabled.current
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("batch_clear_selection")
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true),
                            onClick = onClearSelection
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .then(
                                when {
                                    useSecondGlass -> Modifier.secondLiquidGlass(shape = CircleShape)
                                    useLiquidGlassButtons -> Modifier.liquidGlassButtonSurface(
                                        shape = RoundedCornerShape(13.dp),
                                        isDark = isDark,
                                        elevation = 10.dp
                                    )
                                    else -> Modifier.liquidGlass(
                                        isDark = isDark,
                                        tint = GlassTint.FROST,
                                        shape = RoundedCornerShape(13.dp),
                                        borderWidth = 1.2.dp
                                    )
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = tr("إلغاء التحديد", "Annuler", "Cancel selection", "Sefsex"),
                            tint = textColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = tr(
                            "$selectedCount محدد",
                            "$selectedCount sélectionné(s)",
                            "$selectedCount selected",
                            "$selectedCount yettwafren"
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = textColor
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("batch_selected_count")
                    )
                    Text(
                        text = tr(
                            "اضغط على البطاقات للإضافة أو الإزالة",
                            "Appuyez pour sélectionner",
                            "Tap cards to toggle selection",
                            "Senned akken ad tferneḍ ugar"
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (totalCount > 0) {
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("batch_select_all")
                        .adaptiveGlassButtonSurface(
                            shape = CircleShape,
                            isDark = isDark,
                            accentTint = accentColor,
                            isOutlined = !allSelected,
                            fallbackBackground = if (allSelected) accentColor.copy(alpha = if (isDark) 0.28f else 0.16f)
                            else preset.surface.copy(alpha = if (isDark) 0.7f else 0.85f),
                            fallbackBorderColor = accentColor.copy(alpha = if (allSelected) 0.72f else 0.32f)
                        )
                        .clickable(onClick = onSelectAll)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DoneAll,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (allSelected) {
                            tr("إلغاء الكل", "Aucun", "Clear all", "Kkes akk")
                        } else {
                            tr("تحديد الكل", "Tout", "Select all", "Fren akk")
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val useSecondGlassStrip = LocalSecondLiquidGlassEnabled.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .then(
                    if (useSecondGlassStrip) {
                        Modifier.secondLiquidGlass(shape = SecondLiquidGlassPillShape)
                    } else {
                        Modifier.liquidGlass(
                            isDark = isDark,
                            tint = GlassTint.FROST,
                            shape = RoundedCornerShape(24.dp),
                            borderWidth = 1.2.dp,
                            isOverlaySurface = true
                        )
                    }
                )
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (onPinSelected != null) {
                BatchTopActionPill(
                    icon = Icons.Default.PushPin,
                    label = tr("تثبيت", "Épingler", "Pin", "Senteḍ"),
                    tint = Color(0xFFFBBF24),
                    labelColor = textColor,
                    fillColor = Color.Transparent,
                    testTag = "batch_pin_btn",
                    onClick = onPinSelected
                )
            }
            if (onFavoriteSelected != null) {
                BatchTopActionPill(
                    icon = Icons.Default.Favorite,
                    label = tr("مفضلة", "Favoris", "Favorite", "Anurif"),
                    tint = Color(0xFFF43F5E),
                    labelColor = textColor,
                    fillColor = Color.Transparent,
                    testTag = "batch_favorite_btn",
                    onClick = onFavoriteSelected
                )
            }
            if (onMoveCategorySelected != null) {
                BatchTopActionPill(
                    icon = Icons.Default.DriveFileMove,
                    label = tr("القسم", "Catégorie", "Category", "Taggayt"),
                    tint = Color(0xFF38BDF8),
                    labelColor = textColor,
                    fillColor = Color.Transparent,
                    testTag = "batch_category_btn",
                    onClick = { showCategoryDialog = true }
                )
            }
            if (onMoveVaultSelected != null) {
                BatchTopActionPill(
                    icon = if (moveVaultToNotes) Icons.Default.LockOpen else Icons.Default.Shield,
                    label = moveVaultLabel,
                    tint = if (moveVaultToNotes) Color(0xFF10B981) else Color(0xFFC084FC),
                    labelColor = textColor,
                    fillColor = Color.Transparent,
                    testTag = "batch_vault_btn",
                    onClick = onMoveVaultSelected
                )
            }
            if (onArchiveSelected != null) {
                BatchTopActionPill(
                    icon = if (isUnarchiveAction) Icons.Default.Unarchive else Icons.Default.Archive,
                    label = if (isUnarchiveAction) {
                        tr("إلغاء الأرشفة", "Désarchiver", "Unarchive", "Rred")
                    } else {
                        tr("أرشفة", "Archiver", "Archive", "Aɣbar")
                    },
                    tint = accentColor,
                    labelColor = textColor,
                    fillColor = Color.Transparent,
                    testTag = "batch_archive_btn",
                    onClick = onArchiveSelected
                )
            }
            if (onRestoreSelected != null) {
                BatchTopActionPill(
                    icon = Icons.Default.RestoreFromTrash,
                    label = tr("استعادة", "Restaurer", "Restore", "Rred"),
                    tint = Color(0xFF10B981),
                    labelColor = textColor,
                    fillColor = Color.Transparent,
                    testTag = "batch_restore_btn",
                    onClick = onRestoreSelected
                )
            }
            if (onDeleteSelected != null) {
                BatchTopActionPill(
                    icon = if (isPermanentDelete) Icons.Default.DeleteForever else Icons.Default.DeleteOutline,
                    label = if (isPermanentDelete) {
                        tr("حذف نهائي", "Supprimer", "Delete Forever", "Kkes i lebda")
                    } else {
                        tr("حذف", "Suppr.", "Delete", "Kkes")
                    },
                    tint = deleteRed,
                    labelColor = deleteRed,
                    fillColor = deleteRed.copy(alpha = if (isDark) 0.18f else 0.11f),
                    testTag = "batch_delete_btn",
                    onClick = onDeleteSelected
                )
            }
        }
    }

    if (showCategoryDialog && onMoveCategorySelected != null) {
        val categories = remember(availableCategories, isArabic) {
            val base = linkedSetOf("Ideas", "Work", "Personal", "Other")
            base.addAll(availableCategories.filter { it.isNotBlank() && !it.equals("All", true) && !it.equals("Favorites", true) && !it.equals("Pinned", true) && !it.equals("Checklists", true) })
            base.toList()
        }
        val lab = LocalAppearanceConfig.current.liquidGlassLab
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            shape = RoundedCornerShape(if (lab.enabled) lab.cornerRadiusDp.dp else 24.dp),
            containerColor = com.example.ui.glass.liquidGlassOverlayContainerColor(preset.surface, fallbackAlpha = 1f),
            title = {
                Text(
                    text = tr("نقل إلى قسم", "Déplacer vers", "Move to Category", "Smutti ɣer taggayt"),
                    fontWeight = FontWeight.Bold,
                    color = preset.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .adaptiveGlassButtonSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    isDark = isDark,
                                    accentTint = preset.primary,
                                    fallbackBackground = preset.primary.copy(alpha = 0.08f),
                                    fallbackBorderColor = preset.primary.copy(alpha = 0.22f)
                                )
                                .clickable {
                                    showCategoryDialog = false
                                    onMoveCategorySelected(cat)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("batch_category_option_$cat"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = cat,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = preset.onSurface
                            )
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = cat,
                                tint = preset.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategoryDialog = false }) {
                    Text(tr("إلغاء", "Annuler", "Cancel", "Sefsex"))
                }
            }
        )
    }
}

@Composable
private fun BatchTopActionPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    labelColor: Color,
    fillColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
            .height(44.dp)
            .adaptiveGlassButtonSurface(
                shape = RoundedCornerShape(18.dp),
                isDark = LocalAppThemePreset.current.isDark,
                accentTint = if (fillColor != Color.Transparent) tint else null,
                fallbackBackground = fillColor,
                isOutlined = fillColor == Color.Transparent
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = tint),
                onClickLabel = label,
                onClick = onClick
            )
            .padding(horizontal = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
