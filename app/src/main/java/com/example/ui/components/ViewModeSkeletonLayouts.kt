package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.NotesViewMode

/**
 * Resolves how many skeleton placeholders to render from the persisted last-known count:
 * - `0` explicitly suppresses the shimmer skeleton (no items expected).
 * - `< 0` means no cached count yet, so fall back to [defaultCount].
 * - `> 0` caps at [maxCount] so placeholders fill the viewport without wasting work.
 */
fun resolveSkeletonItemCount(
    lastKnownCount: Int,
    defaultCount: Int = 6,
    maxCount: Int = 8
): Int = when {
    lastKnownCount == 0 -> 0
    lastKnownCount < 0 -> defaultCount
    else -> lastKnownCount.coerceAtMost(maxCount)
}

@Composable
internal fun NotesViewModeSkeletonBody(
    viewMode: NotesViewMode,
    itemCount: Int,
    shimmerBrush: Brush,
    containerBg: Color,
    rimBrush: Brush,
    cardShape: Shape,
    mutedIconTint: Color,
    screenPrefix: String,
    cardPrefix: String,
    showLockIcon: Boolean = false,
    isTrashMode: Boolean = false,
    topPadding: Dp = 8.dp,
    bottomPadding: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    if (itemCount <= 0) {
        return
    }
    val safeCount = itemCount.coerceIn(1, 8)
    val contentPad = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = topPadding,
        bottom = bottomPadding
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag("${screenPrefix}_skeleton_mode_${viewMode.id}")
        ) {
            when (viewMode) {
                NotesViewMode.GRID -> {
                    val lineFractions = listOf(
                        listOf(0.92f, 0.78f, 0.56f),
                        listOf(0.86f, 0.64f),
                        listOf(0.94f, 0.82f, 0.60f),
                        listOf(0.80f, 0.66f),
                        listOf(0.90f, 0.70f),
                        listOf(0.84f, 0.58f, 0.46f),
                        listOf(0.88f, 0.62f),
                        listOf(0.92f, 0.74f, 0.50f)
                    )
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("${screenPrefix}_skeleton_grid"),
                        contentPadding = contentPad,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalItemSpacing = 12.dp,
                        userScrollEnabled = false
                    ) {
                        items(count = safeCount, key = { idx -> "$cardPrefix$idx" }) { idx ->
                            SkeletonGenericCard(
                                shimmerBrush = shimmerBrush,
                                containerBg = containerBg,
                                rimBrush = rimBrush,
                                cardShape = cardShape,
                                mutedIconTint = mutedIconTint,
                                showLockIcon = showLockIcon,
                                isTrashMode = isTrashMode,
                                previewLines = lineFractions[idx % lineFractions.size],
                                modifier = Modifier.testTag("$cardPrefix$idx")
                            )
                        }
                    }
                }

                NotesViewMode.GALLERY -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("${screenPrefix}_skeleton_gallery"),
                        contentPadding = contentPad,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        userScrollEnabled = false
                    ) {
                        items(count = safeCount, key = { idx -> "$cardPrefix$idx" }) { idx ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(containerBg)
                                    .border(1.2.dp, rimBrush, cardShape)
                                    .testTag("$cardPrefix$idx")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (idx % 2 == 0) 118.dp else 104.dp)
                                        .background(shimmerBrush)
                                )
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    ShimmerPillBar(fraction = 0.78f, height = 14.dp, brush = shimmerBrush)
                                    ShimmerPillBar(fraction = 0.52f, height = 10.dp, brush = shimmerBrush)
                                }
                            }
                        }
                    }
                }

                NotesViewMode.LIST -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("${screenPrefix}_skeleton_list"),
                        contentPadding = contentPad,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        userScrollEnabled = false
                    ) {
                        items(count = safeCount, key = { idx -> "$cardPrefix$idx" }) { idx ->
                            SkeletonGenericCard(
                                shimmerBrush = shimmerBrush,
                                containerBg = containerBg,
                                rimBrush = rimBrush,
                                cardShape = cardShape,
                                mutedIconTint = mutedIconTint,
                                showLockIcon = showLockIcon,
                                isTrashMode = isTrashMode,
                                previewLines = if (idx % 2 == 0) listOf(0.92f, 0.62f) else listOf(0.84f, 0.54f),
                                modifier = Modifier.testTag("$cardPrefix$idx")
                            )
                        }
                    }
                }

                NotesViewMode.COMPACT -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("${screenPrefix}_skeleton_compact"),
                        contentPadding = contentPad,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        userScrollEnabled = false
                    ) {
                        items(count = safeCount, key = { idx -> "$cardPrefix$idx" }) { idx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(containerBg)
                                    .border(1.dp, rimBrush, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("$cardPrefix$idx"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ShimmerPillBar(width = 10.dp, height = 10.dp, brush = shimmerBrush, shape = CircleShape)
                                ShimmerPillBar(
                                    fraction = if (idx % 2 == 0) 0.54f else 0.42f,
                                    height = 13.dp,
                                    brush = shimmerBrush,
                                    modifier = Modifier.weight(1f)
                                )
                                ShimmerPillBar(width = 48.dp, height = 10.dp, brush = shimmerBrush)
                            }
                        }
                    }
                }

                NotesViewMode.MAGAZINE -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("${screenPrefix}_skeleton_magazine"),
                        contentPadding = contentPad,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        userScrollEnabled = false
                    ) {
                        item(key = "${cardPrefix}hero") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(containerBg)
                                    .border(1.3.dp, rimBrush, cardShape)
                                    .testTag("${cardPrefix}0")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                        .background(shimmerBrush)
                                )
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ShimmerPillBar(width = 72.dp, height = 18.dp, brush = shimmerBrush)
                                    ShimmerPillBar(fraction = 0.88f, height = 18.dp, brush = shimmerBrush)
                                    ShimmerPillBar(fraction = 0.94f, height = 11.dp, brush = shimmerBrush)
                                    ShimmerPillBar(fraction = 0.66f, height = 11.dp, brush = shimmerBrush)
                                }
                            }
                        }
                        val remaining = (safeCount - 1).coerceAtLeast(0)
                        val rows = (remaining + 1) / 2
                        items(count = rows, key = { rowIdx -> "${cardPrefix}row_$rowIdx" }) { rowIdx ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val firstIdx = 1 + rowIdx * 2
                                SkeletonGenericCard(
                                    shimmerBrush = shimmerBrush,
                                    containerBg = containerBg,
                                    rimBrush = rimBrush,
                                    cardShape = cardShape,
                                    mutedIconTint = mutedIconTint,
                                    showLockIcon = showLockIcon,
                                    isTrashMode = isTrashMode,
                                    previewLines = listOf(0.88f, 0.62f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("$cardPrefix$firstIdx")
                                )
                                if (firstIdx + 1 < safeCount) {
                                    SkeletonGenericCard(
                                        shimmerBrush = shimmerBrush,
                                        containerBg = containerBg,
                                        rimBrush = rimBrush,
                                        cardShape = cardShape,
                                        mutedIconTint = mutedIconTint,
                                        showLockIcon = showLockIcon,
                                        isTrashMode = isTrashMode,
                                        previewLines = listOf(0.80f, 0.56f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("$cardPrefix${firstIdx + 1}")
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                NotesViewMode.TIMELINE -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("${screenPrefix}_skeleton_timeline"),
                        contentPadding = contentPad,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        userScrollEnabled = false
                    ) {
                        item(key = "${cardPrefix}header_0") {
                            ShimmerPillBar(width = 92.dp, height = 22.dp, brush = shimmerBrush)
                        }
                        items(count = safeCount, key = { idx -> "$cardPrefix$idx" }) { idx ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    ShimmerPillBar(width = 12.dp, height = 12.dp, brush = shimmerBrush, shape = CircleShape)
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .width(2.dp)
                                            .height(64.dp)
                                            .background(shimmerBrush)
                                    )
                                }
                                SkeletonGenericCard(
                                    shimmerBrush = shimmerBrush,
                                    containerBg = containerBg,
                                    rimBrush = rimBrush,
                                    cardShape = cardShape,
                                    mutedIconTint = mutedIconTint,
                                    showLockIcon = showLockIcon,
                                    isTrashMode = isTrashMode,
                                    previewLines = listOf(0.88f, 0.58f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("$cardPrefix$idx")
                                )
                            }
                        }
                    }
                }

                NotesViewMode.KANBAN -> {
                    val leftCount = (safeCount + 1) / 2
                    val rightCount = (safeCount - leftCount).coerceAtLeast(0)
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPad)
                            .testTag("${screenPrefix}_skeleton_kanban"),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        listOf(leftCount, rightCount).forEachIndexed { colIdx, colItems ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(containerBg.copy(alpha = 0.55f))
                                    .border(1.dp, rimBrush, RoundedCornerShape(20.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ShimmerPillBar(width = if (colIdx == 0) 76.dp else 68.dp, height = 20.dp, brush = shimmerBrush)
                                repeat(colItems.coerceAtMost(4)) { idx ->
                                    SkeletonGenericCard(
                                        shimmerBrush = shimmerBrush,
                                        containerBg = containerBg,
                                        rimBrush = rimBrush,
                                        cardShape = RoundedCornerShape(14.dp),
                                        mutedIconTint = mutedIconTint,
                                        showLockIcon = showLockIcon,
                                        isTrashMode = isTrashMode,
                                        previewLines = listOf(0.84f, 0.54f),
                                        modifier = Modifier.testTag("$cardPrefix${colIdx * 4 + idx}")
                                    )
                                }
                            }
                        }
                    }
                }

                NotesViewMode.CALENDAR -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("${screenPrefix}_skeleton_calendar"),
                        contentPadding = contentPad,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        userScrollEnabled = false
                    ) {
                        item(key = "${cardPrefix}calendar_card") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(containerBg)
                                    .border(1.2.dp, rimBrush, cardShape)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    ShimmerPillBar(width = 110.dp, height = 18.dp, brush = shimmerBrush)
                                    ShimmerPillBar(width = 56.dp, height = 18.dp, brush = shimmerBrush)
                                }
                                repeat(4) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        repeat(7) {
                                            ShimmerPillBar(
                                                width = 24.dp,
                                                height = 24.dp,
                                                brush = shimmerBrush,
                                                shape = CircleShape
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        items(count = safeCount.coerceAtMost(4), key = { idx -> "$cardPrefix$idx" }) { idx ->
                            SkeletonGenericCard(
                                shimmerBrush = shimmerBrush,
                                containerBg = containerBg,
                                rimBrush = rimBrush,
                                cardShape = cardShape,
                                mutedIconTint = mutedIconTint,
                                showLockIcon = showLockIcon,
                                isTrashMode = isTrashMode,
                                previewLines = listOf(0.82f),
                                modifier = Modifier.testTag("$cardPrefix$idx")
                            )
                        }
                    }
                }

                NotesViewMode.FOCUS_DECK -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPad)
                            .testTag("${screenPrefix}_skeleton_focus_deck"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (safeCount >= 2) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.88f)
                                    .height(310.dp)
                                    .offset(y = 14.dp)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(containerBg.copy(alpha = 0.55f))
                                    .border(1.dp, rimBrush, RoundedCornerShape(26.dp))
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.94f)
                                .height(320.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(containerBg)
                                .border(1.4.dp, rimBrush, RoundedCornerShape(28.dp))
                                .padding(22.dp)
                                .testTag("${cardPrefix}0"),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    ShimmerPillBar(width = 76.dp, height = 22.dp, brush = shimmerBrush)
                                    ShimmerPillBar(width = 28.dp, height = 28.dp, brush = shimmerBrush, shape = CircleShape)
                                }
                                ShimmerPillBar(fraction = 0.80f, height = 22.dp, brush = shimmerBrush)
                                ShimmerPillBar(fraction = 0.94f, height = 13.dp, brush = shimmerBrush)
                                ShimmerPillBar(fraction = 0.88f, height = 13.dp, brush = shimmerBrush)
                                ShimmerPillBar(fraction = 0.72f, height = 13.dp, brush = shimmerBrush)
                                ShimmerPillBar(fraction = 0.54f, height = 13.dp, brush = shimmerBrush)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(safeCount.coerceAtMost(5)) { dotIdx ->
                                    ShimmerPillBar(
                                        width = if (dotIdx == 0) 20.dp else 8.dp,
                                        height = 8.dp,
                                        brush = shimmerBrush,
                                        shape = CircleShape
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                            }
                        }
                    }
                }

                NotesViewMode.STACKS -> {
                    val stackCount = safeCount.coerceAtMost(3)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("${screenPrefix}_skeleton_stacks"),
                        contentPadding = contentPad,
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        userScrollEnabled = false
                    ) {
                        items(count = stackCount, key = { idx -> "$cardPrefix$idx" }) { idx ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ShimmerPillBar(width = 110.dp, height = 18.dp, brush = shimmerBrush)
                                    ShimmerPillBar(width = 36.dp, height = 18.dp, brush = shimmerBrush)
                                }
                                Box(modifier = Modifier.fillMaxWidth().height(116.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.95f)
                                            .height(104.dp)
                                            .align(Alignment.BottomCenter)
                                            .offset(y = (-4).dp)
                                            .clip(cardShape)
                                            .background(containerBg.copy(alpha = 0.55f))
                                            .border(1.dp, rimBrush, cardShape)
                                    )
                                    SkeletonGenericCard(
                                        shimmerBrush = shimmerBrush,
                                        containerBg = containerBg,
                                        rimBrush = rimBrush,
                                        cardShape = cardShape,
                                        mutedIconTint = mutedIconTint,
                                        showLockIcon = showLockIcon,
                                        isTrashMode = isTrashMode,
                                        previewLines = listOf(0.86f, 0.58f),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .testTag("$cardPrefix$idx")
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
private fun SkeletonGenericCard(
    shimmerBrush: Brush,
    containerBg: Color,
    rimBrush: Brush,
    cardShape: Shape,
    mutedIconTint: Color,
    showLockIcon: Boolean,
    isTrashMode: Boolean,
    previewLines: List<Float>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(containerBg)
            .border(1.2.dp, rimBrush, cardShape)
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShimmerPillBar(width = 62.dp, height = 20.dp, brush = shimmerBrush)
                if (showLockIcon) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(shimmerBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = mutedIconTint,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                } else if (isTrashMode) {
                    ShimmerPillBar(width = 64.dp, height = 18.dp, brush = shimmerBrush)
                } else {
                    ShimmerPillBar(width = 44.dp, height = 14.dp, brush = shimmerBrush)
                }
            }
            ShimmerPillBar(fraction = 0.78f, height = 15.dp, brush = shimmerBrush)
            previewLines.forEach { frac ->
                ShimmerPillBar(fraction = frac, height = 11.dp, brush = shimmerBrush)
            }
        }
    }
}
