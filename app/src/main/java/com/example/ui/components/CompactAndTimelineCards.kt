package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.LockedNoteMask
import com.example.data.model.NoteBackgroundCanvas
import com.example.data.model.NoteBackgroundCatalog
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppearanceConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Compact View row: sleek, single-line Obsidian Liquid Glass row displaying
 * the title, tag/category badge, timestamp, and pin/favorite indicators without
 * multi-line body previews for fast scanning of large lists.
 */
@Composable
fun CompactNoteCard(
    note: NoteEntity,
    isDark: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit,
    isDragging: Boolean = false,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val glassTint = GlassTint.fromId(note.colorPreset)
    val bgPreset = remember(note.backgroundId) { NoteBackgroundCatalog.findById(note.backgroundId) }
    val customFillColor = remember(note.customColorArgb, isDark) {
        if (note.customColorArgb != 0L) {
            Color(note.customColorArgb.toInt()).copy(alpha = if (isDark) 0.90f else 0.96f)
        } else {
            null
        }
    }
    val surfaceColors = remember(isDark, glassTint, note.customColorArgb, note.backgroundId) {
        NoteBackgroundCatalog.resolveSurfaceColors(
            themeIsDark = isDark,
            tint = glassTint,
            customColorArgb = note.customColorArgb,
            backgroundId = note.backgroundId
        )
    }
    val checklistItems = remember(note.checklistJson, note.isLocked) {
        if (note.isLocked) emptyList() else ChecklistItem.jsonToList(note.checklistJson)
    }
    val cleanSnippet = remember(note.content, note.isLocked) {
        if (note.isLocked) "" else NotePagesCodec.plainTextSnippet(note.content)
    }
    val displayTitle = note.title.ifBlank {
        when {
            note.isLocked -> LockedNoteMask.lockedShortLabel(isArabic)
            checklistItems.isNotEmpty() -> checklistItems.firstOrNull()?.text.orEmpty()
            else -> cleanSnippet.lineSequence().firstOrNull().orEmpty()
        }
    }.ifBlank { if (isArabic) "مسودة بدون عنوان" else "Untitled Draft" }

    val cardAccent = surfaceColors.accentColor
    val titleColor = surfaceColors.titleColor
    val metaColor = surfaceColors.metaColor
    val totalPages = remember(note.content, note.pagesJson) {
        NotePagesCodec.pageCount(note)
    }

    val appearance = LocalAppearanceConfig.current
    val compactRadius = appearance.cardCornerStyle.compactRadius
    val compactShape = remember(compactRadius) {
        RoundedCornerShape(compactRadius)
    }

    LiquidGlassCard(
        isDark = surfaceColors.effectiveDark,
        tint = glassTint,
        shape = compactShape,
        borderWidth = when {
            isDragging -> 2.6.dp
            isSelected -> 2.4.dp
            note.isPinned -> 1.9.dp
            else -> 1.2.dp
        },
        customFill = if (bgPreset != null) Color.Transparent else customFillColor,
        onClick = onClick,
        testTag = "compact_note_card_${note.id}",
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
    ) {
        if (bgPreset != null) {
            NoteBackgroundCanvas(
                preset = bgPreset,
                isCompactCard = true,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        if (bgPreset.isDarkSurface) Color(0xFF020617).copy(alpha = 0.28f)
                        else Color.White.copy(alpha = 0.24f)
                    )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Sleek left refractive accent indicator
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(if (note.isPinned) Color(0xFFFBBF24) else cardAccent)
            )

            // Single-line Title
            Text(
                text = displayTitle,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            // Micro media/page indicators
            if (totalPages > 1) {
                Icon(
                    imageVector = Icons.Default.AutoStories,
                    contentDescription = if (isArabic) "$totalPages صفحات" else "$totalPages pages",
                    tint = cardAccent,
                    modifier = Modifier.size(13.dp)
                )
            }
            if (note.audioDurationSec > 0 || note.audioFilePath.isNotBlank()) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = "Voice Memo",
                    tint = Color(0xFFEC4899),
                    modifier = Modifier.size(13.dp)
                )
            }

            if (note.isLocked) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = LockedNoteMask.lockedShortLabel(isArabic),
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(13.dp)
                )
            }
            // Pin & Favorite indicators
            if (note.isPinned) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = "Pinned",
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(13.dp)
                )
            }
            if (note.isFavorite) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "Favorite",
                    tint = Color(0xFFF43F5E),
                    modifier = Modifier.size(13.dp)
                )
            }

            // Tag / Category Badge
            Box(
                modifier = Modifier
                    .widthIn(max = 88.dp)
                    .clip(CircleShape)
                    .background(
                        if (surfaceColors.effectiveDark) cardAccent.copy(alpha = 0.24f)
                        else cardAccent.copy(alpha = 0.15f)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = note.category,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = cardAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Concise Timestamp
            Text(
                text = formatCompactDate(note.updatedAt, isArabic),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = metaColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Timeline View row: pairs a subtle glowing glass timeline axis/node on the left
 * with a clean Obsidian Liquid Glass card on the right.
 */
@Composable
fun TimelineNoteRow(
    note: NoteEntity,
    isDark: Boolean,
    isArabic: Boolean,
    isRecentDayBucket: Boolean,
    showTopConnector: Boolean,
    showBottomConnector: Boolean,
    onClick: () -> Unit,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val glassTint = GlassTint.fromId(note.colorPreset)
    val bgPreset = remember(note.backgroundId) { NoteBackgroundCatalog.findById(note.backgroundId) }
    val customFillColor = remember(note.customColorArgb, isDark) {
        if (note.customColorArgb != 0L) {
            Color(note.customColorArgb.toInt()).copy(alpha = if (isDark) 0.90f else 0.96f)
        } else {
            null
        }
    }
    val surfaceColors = remember(isDark, glassTint, note.customColorArgb, note.backgroundId) {
        NoteBackgroundCatalog.resolveSurfaceColors(
            themeIsDark = isDark,
            tint = glassTint,
            customColorArgb = note.customColorArgb,
            backgroundId = note.backgroundId
        )
    }
    val checklistItems = remember(note.checklistJson, note.isLocked) {
        if (note.isLocked) emptyList() else ChecklistItem.jsonToList(note.checklistJson)
    }
    val cleanSnippet = remember(note.content, note.isLocked) {
        if (note.isLocked) "" else NotePagesCodec.plainTextSnippet(note.content)
    }
    val displayTitle = note.title.ifBlank {
        when {
            note.isLocked -> LockedNoteMask.lockedShortLabel(isArabic)
            checklistItems.isNotEmpty() -> checklistItems.firstOrNull()?.text.orEmpty()
            else -> cleanSnippet.lineSequence().firstOrNull().orEmpty()
        }
    }.ifBlank { if (isArabic) "مسودة بدون عنوان" else "Untitled Draft" }

    val excerpt = remember(cleanSnippet, checklistItems, note.isLocked, isArabic) {
        when {
            note.isLocked -> LockedNoteMask.maskedCardSnippet(isArabic)
            cleanSnippet.isNotBlank() -> cleanSnippet.trim()
            checklistItems.isNotEmpty() -> checklistItems.joinToString(" • ") { it.text }
            else -> ""
        }
    }

    val cardAccent = surfaceColors.accentColor
    val titleColor = surfaceColors.titleColor
    val bodyColor = surfaceColors.bodyColor
    val metaColor = surfaceColors.metaColor
    val totalPages = remember(note.content, note.pagesJson) {
        NotePagesCodec.pageCount(note)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        TimelineAxisTrack(
            accentColor = cardAccent,
            isDark = isDark,
            isPinned = note.isPinned,
            showTopConnector = showTopConnector,
            showBottomConnector = showBottomConnector
        )

        Spacer(modifier = Modifier.width(8.dp))

        LiquidGlassCard(
            isDark = surfaceColors.effectiveDark,
            tint = glassTint,
            shape = RoundedCornerShape(20.dp),
            borderWidth = when {
                isSelected -> 2.5.dp
                note.isPinned -> 2.0.dp
                else -> 1.3.dp
            },
            customFill = if (bgPreset != null) Color.Transparent else customFillColor,
            onClick = onClick,
            testTag = "timeline_note_card_${note.id}",
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
        ) {
            if (bgPreset != null) {
                NoteBackgroundCanvas(
                    preset = bgPreset,
                    isCompactCard = true,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            if (bgPreset.isDarkSurface) Color(0xFF020617).copy(alpha = 0.24f)
                            else Color.White.copy(alpha = 0.22f)
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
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
                        Text(
                            text = formatTimelineItemTime(
                                timestamp = note.updatedAt,
                                isRecentDayBucket = isRecentDayBucket,
                                isArabic = isArabic
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = metaColor
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (surfaceColors.effectiveDark) cardAccent.copy(alpha = 0.24f)
                                    else cardAccent.copy(alpha = 0.15f)
                                )
                                .padding(horizontal = 8.dp, vertical = 2.5.dp)
                        ) {
                            Text(
                                text = note.category,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = cardAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (totalPages > 1) {
                            Text(
                                text = if (isArabic) "$totalPages ص" else "${totalPages}p",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = cardAccent
                            )
                        }
                        if (note.audioDurationSec > 0 || note.audioFilePath.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Voice Memo",
                                tint = Color(0xFFEC4899),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        if (note.isLocked) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = LockedNoteMask.lockedShortLabel(isArabic),
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (note.isPinned) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = "Pinned",
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (note.isFavorite) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Favorite",
                                tint = Color(0xFFF43F5E),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = displayTitle,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    lineHeight = 20.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (excerpt.isNotBlank() && excerpt != displayTitle) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = excerpt,
                        fontSize = 12.5.sp,
                        color = bodyColor,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (note.reminderAt > 0L) {
                    Spacer(modifier = Modifier.height(6.dp))
                    NoteReminderChipBadge(
                        reminderAt = note.reminderAt,
                        isDarkSurface = surfaceColors.effectiveDark,
                        isArabic = isArabic,
                        noteId = note.id
                    )
                }
            }
        }
    }
}

private fun formatCompactDate(timestamp: Long, isArabic: Boolean): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000L -> if (isArabic) "الآن" else "Now"
        diff < 3_600_000L -> {
            val mins = diff / 60_000L
            if (isArabic) "${mins}د" else "${mins}m"
        }
        diff < 86_400_000L -> {
            val hours = diff / 3_600_000L
            if (isArabic) "${hours}س" else "${hours}h"
        }
        else -> SimpleDateFormat("dd MMM", if (isArabic) Locale("ar") else Locale.ENGLISH)
            .format(Date(timestamp))
    }
}
