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
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NoteBackgroundCanvas
import com.example.data.model.NoteEntity
import com.example.data.model.VaultItemEntity
import com.example.ui.glass.LiquidGlassCard

@Composable
fun VaultCompactCard(
    item: VaultItemEntity,
    metaNote: NoteEntity?,
    isDark: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuals = rememberVaultVisuals(item, metaNote, isDark, isArabic)
    val surfaceColors = visuals.surfaceColors
    val cardAccent = surfaceColors.accentColor
    val titleColor = surfaceColors.titleColor
    val metaColor = surfaceColors.metaColor

    LiquidGlassCard(
        isDark = surfaceColors.effectiveDark,
        tint = visuals.glassTint,
        shape = RoundedCornerShape(16.dp),
        borderWidth = if (visuals.isPinned) 1.9.dp else 1.2.dp,
        customFill = if (visuals.bgPreset != null) Color.Transparent else visuals.customFillColor,
        onClick = onClick,
        testTag = "vault_compact_card_${item.id}",
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
    ) {
        if (visuals.bgPreset != null) {
            NoteBackgroundCanvas(
                preset = visuals.bgPreset,
                isCompactCard = true,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        if (visuals.bgPreset.isDarkSurface) Color(0xFF020617).copy(alpha = 0.28f)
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
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(if (visuals.isPinned) Color(0xFFFBBF24) else cardAccent)
            )
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = cardAccent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = visuals.displayTitle,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (visuals.isPinned) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = "Pinned",
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(13.dp)
                )
            }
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
                    text = visuals.categoryLabel,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = cardAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = formatVaultDate(item.createdAt, isArabic),
                fontSize = 11.sp,
                color = metaColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun VaultTimelineRow(
    item: VaultItemEntity,
    metaNote: NoteEntity?,
    isDark: Boolean,
    isArabic: Boolean,
    isRecentDayBucket: Boolean,
    showTopConnector: Boolean,
    showBottomConnector: Boolean,
    onClick: () -> Unit,
    onEditClick: (() -> Unit)? = null,
    onMoveToNotesClick: () -> Unit,
    onExportClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuals = rememberVaultVisuals(item, metaNote, isDark, isArabic)
    val surfaceColors = visuals.surfaceColors
    val cardAccent = surfaceColors.accentColor
    val titleColor = surfaceColors.titleColor
    val bodyColor = surfaceColors.bodyColor
    val metaColor = surfaceColors.metaColor
    val ts = metaNote?.updatedAt ?: item.createdAt

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        TimelineAxisTrack(
            accentColor = cardAccent,
            isDark = isDark,
            isPinned = visuals.isPinned,
            showTopConnector = showTopConnector,
            showBottomConnector = showBottomConnector
        )

        Spacer(modifier = Modifier.width(8.dp))

        LiquidGlassCard(
            isDark = surfaceColors.effectiveDark,
            tint = visuals.glassTint,
            shape = RoundedCornerShape(20.dp),
            borderWidth = if (visuals.isPinned) 2.0.dp else 1.3.dp,
            customFill = if (visuals.bgPreset != null) Color.Transparent else visuals.customFillColor,
            onClick = onClick,
            testTag = "vault_timeline_card_${item.id}",
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
        ) {
            if (visuals.bgPreset != null) {
                NoteBackgroundCanvas(
                    preset = visuals.bgPreset,
                    isCompactCard = true,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            if (visuals.bgPreset.isDarkSurface) Color(0xFF020617).copy(alpha = 0.24f)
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
                            text = formatTimelineItemTime(ts, isRecentDayBucket, isArabic),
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
                                text = visuals.categoryLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = cardAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (visuals.isPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = visuals.displayTitle,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (visuals.displayBody.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = visuals.displayBody,
                        fontSize = 12.5.sp,
                        color = bodyColor,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    VaultFooterActions(
                        itemId = item.id,
                        isAudio = visuals.isAudio,
                        onEditClick = onEditClick,
                        onMoveToNotesClick = onMoveToNotesClick,
                        onExportClick = onExportClick,
                        onDeleteClick = onDeleteClick
                    )
                }
            }
        }
    }
}
