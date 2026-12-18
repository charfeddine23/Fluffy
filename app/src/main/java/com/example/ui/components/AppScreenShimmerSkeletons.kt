package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoDelete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Shield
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
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.viewmodel.SyncState

private data class LiquidGlassSkeletonPalette(
    val effectiveDark: Boolean,
    val shimmerBrush: Brush,
    val containerBg: Color,
    val rimBrush: Brush,
    val cardShape: Shape,
    val mutedIconTint: Color
)

@Composable
private fun rememberLiquidGlassSkeletonPalette(
    isDark: Boolean,
    forceDark: Boolean = false
): LiquidGlassSkeletonPalette {
    val activePreset = LocalAppThemePreset.current
    val appearance = LocalAppearanceConfig.current
    val effectiveDark = forceDark || activePreset.isDark || isDark
    val shimmerBrush = rememberLiquidGlassShimmerBrush(isDark = effectiveDark, forceDark = forceDark)
    val cardShape = RoundedCornerShape(appearance.cardCornerStyle.cardRadius)

    val containerBg = if (effectiveDark) {
        if (forceDark) Color(0xFF141824).copy(alpha = 0.84f) else Color(0xFF181A1F).copy(alpha = 0.78f)
    } else {
        activePreset.surface.copy(alpha = 0.86f)
    }
    val rimBrush = if (effectiveDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color(0xFF38BDF8).copy(alpha = 0.18f),
                Color(0xFFA855F7).copy(alpha = if (forceDark) 0.16f else 0.08f),
                Color.White.copy(alpha = 0.10f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                activePreset.primary.copy(alpha = 0.26f),
                activePreset.secondary.copy(alpha = 0.20f)
            )
        )
    }
    val mutedIconTint = if (effectiveDark) {
        Color(0xFF94A3B8).copy(alpha = 0.44f)
    } else {
        Color(0xFF64748B).copy(alpha = 0.36f)
    }
    return LiquidGlassSkeletonPalette(
        effectiveDark = effectiveDark,
        shimmerBrush = shimmerBrush,
        containerBg = containerBg,
        rimBrush = rimBrush,
        cardShape = cardShape,
        mutedIconTint = mutedIconTint
    )
}

@Composable
fun VaultLoadingSkeleton(
    isDark: Boolean,
    isOnline: Boolean,
    isSynced: Boolean,
    isSyncing: Boolean,
    syncState: SyncState,
    onRetrySync: (() -> Unit)?,
    isCloudSignedIn: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = rememberLiquidGlassSkeletonPalette(isDark = isDark)
    val lineFractions = listOf(
        listOf(0.92f, 0.78f, 0.56f),
        listOf(0.86f, 0.64f),
        listOf(0.94f, 0.82f, 0.60f),
        listOf(0.80f, 0.66f),
        listOf(0.90f, 0.70f),
        listOf(0.84f, 0.58f, 0.46f)
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .testTag("vault_loading_skeleton")
        ) {
            // Top bar frame (Back + Shield Title + Spotlight / View / Stats)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ShimmerBox(
                            brush = palette.shimmerBrush,
                            containerBg = palette.containerBg,
                            rimBrush = palette.rimBrush,
                            shape = CircleShape,
                            modifier = Modifier.size(44.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.containerBg)
                                .border(1.1.dp, palette.rimBrush, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = palette.mutedIconTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            ShimmerPillBar(width = 76.dp, height = 18.dp, brush = palette.shimmerBrush)
                            ShimmerPillBar(width = 96.dp, height = 10.dp, brush = palette.shimmerBrush)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) {
                            ShimmerBox(
                                brush = palette.shimmerBrush,
                                containerBg = palette.containerBg,
                                rimBrush = palette.rimBrush,
                                shape = CircleShape,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Search & Sort pill frame
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShimmerBox(
                        brush = palette.shimmerBrush,
                        containerBg = palette.containerBg,
                        rimBrush = palette.rimBrush,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    )
                    ShimmerBox(
                        brush = palette.shimmerBrush,
                        containerBg = palette.containerBg,
                        rimBrush = palette.rimBrush,
                        shape = CircleShape,
                        modifier = Modifier.size(46.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Category chips row shimmer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(54.dp, 72.dp, 82.dp, 68.dp).forEach { chipW ->
                        ShimmerBox(
                            brush = palette.shimmerBrush,
                            containerBg = palette.containerBg,
                            rimBrush = palette.rimBrush,
                            shape = CircleShape,
                            modifier = Modifier
                                .width(chipW)
                                .height(32.dp)
                        )
                    }
                }

                SyncStatusActionStrip(
                    isDark = palette.effectiveDark,
                    isOnline = isOnline,
                    isSynced = isSynced,
                    isSyncing = isSyncing,
                    syncState = syncState,
                    onRetrySync = onRetrySync,
                    isCloudSignedIn = isCloudSignedIn,
                    badgeTestTag = "vault_offline_unsynced_badge",
                    retryTestTag = "vault_sync_retry_button",
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("vault_skeleton_grid"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalItemSpacing = 12.dp,
                userScrollEnabled = false
            ) {
                items(count = lineFractions.size, key = { idx -> "vault_skeleton_card_$idx" }) { idx ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(palette.cardShape)
                            .background(palette.containerBg)
                            .border(1.3.dp, palette.rimBrush, palette.cardShape)
                            .padding(16.dp)
                            .testTag("vault_skeleton_card_$idx")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ShimmerPillBar(width = 62.dp, height = 22.dp, brush = palette.shimmerBrush)
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(palette.shimmerBrush),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = palette.mutedIconTint,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            ShimmerPillBar(fraction = 0.84f, height = 16.dp, brush = palette.shimmerBrush)
                            lineFractions[idx].forEach { frac ->
                                ShimmerPillBar(fraction = frac, height = 11.dp, brush = palette.shimmerBrush)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ShimmerPillBar(width = 58.dp, height = 10.dp, brush = palette.shimmerBrush)
                                ShimmerPillBar(width = 24.dp, height = 24.dp, brush = palette.shimmerBrush, shape = CircleShape)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CollectionNotesLoadingSkeleton(
    isDark: Boolean,
    isTrashMode: Boolean,
    isOnline: Boolean,
    isSynced: Boolean,
    isSyncing: Boolean,
    syncState: SyncState,
    onRetrySync: (() -> Unit)?,
    isCloudSignedIn: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = rememberLiquidGlassSkeletonPalette(isDark = isDark)
    val rootTag = if (isTrashMode) "trash_loading_skeleton" else "archive_loading_skeleton"
    val listTag = if (isTrashMode) "trash_skeleton_list" else "archive_skeleton_list"
    val cardPrefix = if (isTrashMode) "trash_skeleton_card_" else "archive_skeleton_card_"
    val badgeTag = if (isTrashMode) "trash_offline_unsynced_badge" else "archive_offline_unsynced_badge"
    val retryTag = if (isTrashMode) "trash_sync_retry_button" else "archive_sync_retry_button"

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .testTag(rootTag)
        ) {
            // Top bar frame (Back + Title + Subtitle shimmer replacing "0 items" / "0 archived notes" + View & Sort circles)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShimmerBox(
                    brush = palette.shimmerBrush,
                    containerBg = palette.containerBg,
                    rimBrush = palette.rimBrush,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ShimmerPillBar(width = 96.dp, height = 20.dp, brush = palette.shimmerBrush)
                    ShimmerPillBar(width = 112.dp, height = 11.dp, brush = palette.shimmerBrush)
                }
                ShimmerBox(
                    brush = palette.shimmerBrush,
                    containerBg = palette.containerBg,
                    rimBrush = palette.rimBrush,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                )
                ShimmerBox(
                    brush = palette.shimmerBrush,
                    containerBg = palette.containerBg,
                    rimBrush = palette.rimBrush,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                )
            }

            if (isTrashMode) {
                // 30-day policy banner shimmer frame
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.containerBg)
                        .border(1.dp, palette.rimBrush, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoDelete,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B).copy(alpha = 0.65f),
                        modifier = Modifier.size(20.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        ShimmerPillBar(fraction = 0.92f, height = 11.dp, brush = palette.shimmerBrush)
                        ShimmerPillBar(fraction = 0.64f, height = 10.dp, brush = palette.shimmerBrush)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Search pill frame
            ShimmerBox(
                brush = palette.shimmerBrush,
                containerBg = palette.containerBg,
                rimBrush = palette.rimBrush,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .height(44.dp)
            )

            SyncStatusActionStrip(
                isDark = palette.effectiveDark,
                isOnline = isOnline,
                isSynced = isSynced,
                isSyncing = isSyncing,
                syncState = syncState,
                onRetrySync = onRetrySync,
                isCloudSignedIn = isCloudSignedIn,
                badgeTestTag = badgeTag,
                retryTestTag = retryTag,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag(listTag),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                userScrollEnabled = false
            ) {
                items(count = 5, key = { idx -> "$cardPrefix$idx" }) { idx ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(palette.cardShape)
                            .background(palette.containerBg)
                            .border(1.2.dp, palette.rimBrush, palette.cardShape)
                            .padding(16.dp)
                            .testTag("$cardPrefix$idx")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ShimmerPillBar(width = 66.dp, height = 20.dp, brush = palette.shimmerBrush)
                                if (isTrashMode) {
                                    ShimmerPillBar(width = 68.dp, height = 20.dp, brush = palette.shimmerBrush)
                                } else {
                                    ShimmerPillBar(width = 48.dp, height = 14.dp, brush = palette.shimmerBrush)
                                }
                            }
                            ShimmerPillBar(
                                fraction = if (idx % 2 == 0) 0.72f else 0.58f,
                                height = 16.dp,
                                brush = palette.shimmerBrush
                            )
                            ShimmerPillBar(fraction = 0.90f, height = 11.dp, brush = palette.shimmerBrush)
                            ShimmerPillBar(fraction = 0.62f, height = 11.dp, brush = palette.shimmerBrush)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScannerHubLoadingSkeleton(
    isOnline: Boolean,
    isSynced: Boolean,
    isSyncing: Boolean,
    syncState: SyncState,
    onRetrySync: (() -> Unit)?,
    isCloudSignedIn: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = rememberLiquidGlassSkeletonPalette(isDark = true, forceDark = true)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .testTag("scanner_loading_skeleton")
        ) {
            SyncStatusActionStrip(
                isDark = true,
                forceDark = true,
                isOnline = isOnline,
                isSynced = isSynced,
                isSyncing = isSyncing,
                syncState = syncState,
                onRetrySync = onRetrySync,
                isCloudSignedIn = isCloudSignedIn,
                badgeTestTag = "scanner_offline_unsynced_badge",
                retryTestTag = "scanner_sync_retry_button",
                modifier = Modifier.padding(bottom = 10.dp)
            )

            // Quick Actions 3-tile Bento row shimmer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(82.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.containerBg)
                            .border(1.2.dp, palette.rimBrush, RoundedCornerShape(20.dp))
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShimmerPillBar(width = 28.dp, height = 28.dp, brush = palette.shimmerBrush, shape = CircleShape)
                            ShimmerPillBar(width = 56.dp, height = 10.dp, brush = palette.shimmerBrush)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Filter Pills shimmer row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(52.dp, 76.dp, 68.dp).forEach { w ->
                    ShimmerBox(
                        brush = palette.shimmerBrush,
                        containerBg = palette.containerBg,
                        rimBrush = palette.rimBrush,
                        shape = CircleShape,
                        modifier = Modifier
                            .width(w)
                            .height(34.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Documents section header shimmer (replacing "Documents (0)")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShimmerPillBar(width = 116.dp, height = 16.dp, brush = palette.shimmerBrush)
                ShimmerPillBar(width = 76.dp, height = 28.dp, brush = palette.shimmerBrush, shape = CircleShape)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2-Column Document Cards Shimmer Grid
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("scanner_skeleton_grid"),
                contentPadding = PaddingValues(bottom = 112.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalItemSpacing = 12.dp,
                userScrollEnabled = false
            ) {
                items(count = 4, key = { idx -> "scanner_skeleton_card_$idx" }) { idx ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.containerBg)
                            .border(1.2.dp, palette.rimBrush, RoundedCornerShape(20.dp))
                            .padding(12.dp)
                            .testTag("scanner_skeleton_card_$idx")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (idx % 2 == 0) 118.dp else 98.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.shimmerBrush)
                            )
                            ShimmerPillBar(fraction = 0.82f, height = 14.dp, brush = palette.shimmerBrush)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ShimmerPillBar(width = 58.dp, height = 10.dp, brush = palette.shimmerBrush)
                                ShimmerPillBar(width = 34.dp, height = 16.dp, brush = palette.shimmerBrush, shape = CircleShape)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PdfLibraryLoadingSkeleton(
    isOnline: Boolean,
    isSynced: Boolean,
    isSyncing: Boolean,
    syncState: SyncState,
    onRetrySync: (() -> Unit)?,
    isCloudSignedIn: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = rememberLiquidGlassSkeletonPalette(isDark = true, forceDark = true)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .testTag("pdf_library_loading_skeleton")
        ) {
            SyncStatusActionStrip(
                isDark = true,
                forceDark = true,
                isOnline = isOnline,
                isSynced = isSynced,
                isSyncing = isSyncing,
                syncState = syncState,
                onRetrySync = onRetrySync,
                isCloudSignedIn = isCloudSignedIn,
                badgeTestTag = "pdf_library_offline_unsynced_badge",
                retryTestTag = "pdf_library_sync_retry_button",
                modifier = Modifier.padding(bottom = 10.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                userScrollEnabled = false
            ) {
                // Resume Hero Card shimmer frame
                item(key = "pdf_skeleton_resume_hero") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(palette.containerBg)
                            .border(1.3.dp, palette.rimBrush, RoundedCornerShape(22.dp))
                            .padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp, 72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.shimmerBrush),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = palette.mutedIconTint,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                ShimmerPillBar(width = 88.dp, height = 12.dp, brush = palette.shimmerBrush)
                                ShimmerPillBar(fraction = 0.85f, height = 16.dp, brush = palette.shimmerBrush)
                                ShimmerPillBar(fraction = 0.60f, height = 6.dp, brush = palette.shimmerBrush)
                            }
                            ShimmerPillBar(width = 36.dp, height = 36.dp, brush = palette.shimmerBrush, shape = CircleShape)
                        }
                    }
                }

                // 5 PDF entry row shimmer frames
                items(count = 5, key = { idx -> "pdf_skeleton_row_$idx" }) { idx ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.containerBg)
                            .border(1.1.dp, palette.rimBrush, RoundedCornerShape(20.dp))
                            .padding(12.dp)
                            .testTag("pdf_skeleton_row_$idx")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp, 62.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.shimmerBrush)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ShimmerPillBar(
                                    fraction = if (idx % 2 == 0) 0.82f else 0.68f,
                                    height = 15.dp,
                                    brush = palette.shimmerBrush
                                )
                                ShimmerPillBar(fraction = 0.56f, height = 11.dp, brush = palette.shimmerBrush)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ShimmerPillBar(width = 52.dp, height = 16.dp, brush = palette.shimmerBrush)
                                    ShimmerPillBar(width = 44.dp, height = 16.dp, brush = palette.shimmerBrush)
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
fun CloudSyncStatusShimmerBar(
    isDark: Boolean,
    testTag: String = "cloud_sync_shimmer_placeholder",
    modifier: Modifier = Modifier
) {
    val shimmerBrush = rememberLiquidGlassShimmerBrush(isDark = isDark)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShimmerPillBar(width = 96.dp, height = 12.dp, brush = shimmerBrush)
        ShimmerPillBar(width = 52.dp, height = 12.dp, brush = shimmerBrush)
    }
}

@Composable
internal fun ShimmerPillBar(
    brush: Brush,
    height: Dp,
    width: Dp? = null,
    fraction: Float? = null,
    shape: Shape = RoundedCornerShape(6.dp),
    modifier: Modifier = Modifier
) {
    val sizedModifier = when {
        width != null -> modifier.width(width).height(height)
        fraction != null -> modifier.fillMaxWidth(fraction).height(height)
        else -> modifier.fillMaxWidth().height(height)
    }
    Box(
        modifier = sizedModifier
            .clip(shape)
            .background(brush)
    )
}
