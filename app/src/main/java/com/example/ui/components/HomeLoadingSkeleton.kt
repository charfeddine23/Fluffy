package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NotesViewMode
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr
import com.example.viewmodel.SyncState

private data class SkeletonCardBlueprint(
    val index: Int,
    val isChecklist: Boolean,
    val hasPinChip: Boolean,
    val hasSecondTitleLine: Boolean,
    val categoryWidth: Dp,
    val previewLineFractions: List<Float>
)

private val HomeSkeletonBlueprints = listOf(
    SkeletonCardBlueprint(
        index = 0,
        isChecklist = false,
        hasPinChip = true,
        hasSecondTitleLine = false,
        categoryWidth = 64.dp,
        previewLineFractions = listOf(0.96f, 0.84f, 0.58f)
    ),
    SkeletonCardBlueprint(
        index = 1,
        isChecklist = true,
        hasPinChip = true,
        hasSecondTitleLine = false,
        categoryWidth = 58.dp,
        previewLineFractions = listOf(0.86f, 0.72f, 0.64f)
    ),
    SkeletonCardBlueprint(
        index = 2,
        isChecklist = false,
        hasPinChip = false,
        hasSecondTitleLine = true,
        categoryWidth = 70.dp,
        previewLineFractions = listOf(0.92f, 0.76f)
    ),
    SkeletonCardBlueprint(
        index = 3,
        isChecklist = true,
        hasPinChip = true,
        hasSecondTitleLine = false,
        categoryWidth = 62.dp,
        previewLineFractions = listOf(0.82f, 0.68f)
    ),
    SkeletonCardBlueprint(
        index = 4,
        isChecklist = false,
        hasPinChip = false,
        hasSecondTitleLine = false,
        categoryWidth = 56.dp,
        previewLineFractions = listOf(0.94f, 0.88f, 0.54f)
    ),
    SkeletonCardBlueprint(
        index = 5,
        isChecklist = true,
        hasPinChip = false,
        hasSecondTitleLine = false,
        categoryWidth = 66.dp,
        previewLineFractions = listOf(0.88f, 0.62f)
    )
)

@Composable
internal fun rememberLiquidGlassShimmerBrush(
    isDark: Boolean,
    forceDark: Boolean = false
): Brush {
    val activePreset = LocalAppThemePreset.current
    val appearance = LocalAppearanceConfig.current
    val effectiveDark = forceDark || activePreset.isDark || isDark

    val baseColor = if (effectiveDark) {
        Color(0xFF252830).copy(alpha = 0.88f)
    } else {
        activePreset.onSurface.copy(alpha = 0.10f)
    }
    val midHighlightColor = if (effectiveDark) {
        Color(0xFF94A3B8).copy(alpha = 0.30f)
    } else {
        activePreset.onSurface.copy(alpha = 0.20f)
    }
    val peakSheenColor = if (effectiveDark) {
        Color(0xFF38BDF8).copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.52f)
    }

    if (appearance.reduceMotionEnabled) {
        return Brush.linearGradient(
            colors = listOf(baseColor, midHighlightColor, baseColor),
            start = Offset.Zero,
            end = Offset(520f, 320f)
        )
    }

    val transition = rememberInfiniteTransition(label = "liquid_glass_shimmer")
    val progress by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )

    val startX = progress * 640f - 220f
    val endX = startX + 380f
    return Brush.linearGradient(
        colors = listOf(baseColor, midHighlightColor, peakSheenColor, baseColor),
        start = Offset(startX, startX * 0.45f),
        end = Offset(endX, endX * 0.45f + 160f)
    )
}

@Composable
fun SyncStatusActionStrip(
    isDark: Boolean,
    isOnline: Boolean,
    isSynced: Boolean,
    isSyncing: Boolean,
    syncState: SyncState,
    onRetrySync: (() -> Unit)?,
    isCloudSignedIn: Boolean = false,
    forceDark: Boolean = false,
    badgeTestTag: String = "home_offline_unsynced_badge",
    retryTestTag: String = "home_sync_retry_button",
    modifier: Modifier = Modifier
) {
    val shouldShowBadge = !isOnline ||
        syncState == SyncState.NO_SYNC_OFFLINE ||
        syncState == SyncState.ERROR ||
        (isCloudSignedIn && !isSynced && !isSyncing)
    val shouldShowRetry = !isSyncing && onRetrySync != null && shouldShowBadge

    if (!shouldShowBadge && !shouldShowRetry) return

    val activePreset = LocalAppThemePreset.current
    val effectiveDark = forceDark || activePreset.isDark || isDark
    val statusTint = when {
        !isOnline || syncState == SyncState.NO_SYNC_OFFLINE ->
            if (effectiveDark) Color(0xFFF59E0B) else Color(0xFFD97706)
        syncState == SyncState.ERROR ->
            if (effectiveDark) Color(0xFFF87171) else Color(0xFFDC2626)
        else ->
            if (effectiveDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    }
    val textColor = if (effectiveDark) Color(0xFFE2E8F0) else activePreset.onBackground
    val retryTint = if (effectiveDark) Color(0xFF38BDF8) else activePreset.primary

    val statusText = when {
        !isOnline && isSynced -> tr(
            "غير متصل • محفوظ محلياً",
            "Hors ligne • Cache",
            "Offline • Cached",
            "War tuqqna • Yettwasekles"
        )
        !isOnline -> tr(
            "غير متصل • غير متزامن",
            "Hors ligne • Non synchro",
            "Offline • Unsynced",
            "War tuqqna • Ur yemtawi"
        )
        syncState == SyncState.NO_SYNC_OFFLINE || syncState == SyncState.ERROR -> tr(
            "غير متزامن",
            "Non synchronisé",
            "Unsynced",
            "Ur yemtawi ara"
        )
        else -> tr(
            "بانتظار المزامنة",
            "En attente",
            "Unsynced",
            "Yegguni amsawi"
        )
    }

    val retryLabel = tr("إعادة المحاولة", "Réessayer", "Retry", "Ɛreḍ daɣen")

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (shouldShowBadge) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (effectiveDark) Color(0xFF181A1F).copy(alpha = 0.86f)
                            else activePreset.surface.copy(alpha = 0.90f)
                        )
                        .border(1.dp, statusTint.copy(alpha = 0.45f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag(badgeTestTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (!isOnline || syncState == SyncState.NO_SYNC_OFFLINE) {
                            Icons.Default.CloudOff
                        } else {
                            Icons.Default.SyncProblem
                        },
                        contentDescription = statusText,
                        tint = statusTint,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = statusText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val retryHandler = onRetrySync
            if (!isSyncing && shouldShowBadge && retryHandler != null) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(
                            if (effectiveDark) Color(0xFF252830).copy(alpha = 0.92f)
                            else retryTint.copy(alpha = 0.14f)
                        )
                        .border(1.dp, retryTint.copy(alpha = 0.55f), CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true),
                            onClick = retryHandler
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag(retryTestTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = retryLabel,
                        tint = retryTint,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = retryLabel,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = retryTint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun HomeLoadingSkeleton(
    isDark: Boolean,
    isOnline: Boolean,
    isSynced: Boolean,
    isSyncing: Boolean,
    syncState: SyncState,
    onRetrySync: () -> Unit,
    isCloudSignedIn: Boolean = false,
    modifier: Modifier = Modifier
) {
    val activePreset = LocalAppThemePreset.current
    val appearance = LocalAppearanceConfig.current
    val effectiveDark = activePreset.isDark || isDark
    val shimmerBrush = rememberLiquidGlassShimmerBrush(effectiveDark)
    val cardShape = RoundedCornerShape(appearance.cardCornerStyle.cardRadius)

    val containerBg = if (effectiveDark) {
        Color(0xFF181A1F).copy(alpha = 0.78f)
    } else {
        activePreset.surface.copy(alpha = 0.86f)
    }
    val rimBrush = if (effectiveDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color(0xFF38BDF8).copy(alpha = 0.16f),
                Color(0xFF94A3B8).copy(alpha = 0.12f),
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

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .testTag("home_loading_skeleton")
        ) {
            // 1. Top Bar + Search Pill + Cloud Sync Indicator Shimmer Frame
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("home_skeleton_top_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ShimmerBox(
                            brush = shimmerBrush,
                            containerBg = containerBg,
                            rimBrush = rimBrush,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(84.dp)
                                    .height(19.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(shimmerBrush)
                            )
                            Box(
                                modifier = Modifier
                                    .width(114.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(shimmerBrush)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ShimmerBox(
                            brush = shimmerBrush,
                            containerBg = containerBg,
                            rimBrush = rimBrush,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.size(40.dp)
                        )
                        ShimmerBox(
                            brush = shimmerBrush,
                            containerBg = containerBg,
                            rimBrush = rimBrush,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier.size(40.dp)
                        )
                        ShimmerBox(
                            brush = shimmerBrush,
                            containerBg = containerBg,
                            rimBrush = rimBrush,
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Search Pill + Cloud Sync Indicator Shimmer Frame
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(containerBg)
                        .border(1.2.dp, rimBrush, RoundedCornerShape(24.dp))
                        .padding(horizontal = 14.dp)
                        .testTag("home_skeleton_search_pill"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(shimmerBrush)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 24.dp)
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(shimmerBrush)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(shimmerBrush)
                        )
                        Spacer(modifier = Modifier.width(6.dp))

                        // Cloud Sync Indicator Frame
                        val syncPillTint = when {
                            isSyncing -> Color(0xFF38BDF8)
                            !isOnline || syncState == SyncState.NO_SYNC_OFFLINE -> Color(0xFFF59E0B)
                            else -> Color(0xFF94A3B8)
                        }
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .width(46.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(syncPillTint.copy(alpha = if (effectiveDark) 0.16f else 0.12f))
                                .border(0.9.dp, syncPillTint.copy(alpha = 0.36f), RoundedCornerShape(16.dp))
                                .testTag("home_skeleton_cloud_sync_indicator"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        isSyncing -> Icons.Default.Sync
                                        !isOnline || syncState == SyncState.NO_SYNC_OFFLINE -> Icons.Default.CloudOff
                                        else -> Icons.Default.SyncProblem
                                    },
                                    contentDescription = if (isSyncing) {
                                        tr("جارٍ المزامنة", "Synchronisation", "Syncing", "Amsawi")
                                    } else {
                                        tr("حالة المزامنة", "État de synchronisation", "Sync status", "Addad n umsawi")
                                    },
                                    tint = syncPillTint,
                                    modifier = Modifier.size(15.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(12.dp)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(shimmerBrush)
                                )
                            }
                        }
                    }
                }

                // Compact Offline/Unsynced Badge + Retry Action near Sync Control
                SyncStatusActionStrip(
                    isDark = effectiveDark,
                    isOnline = isOnline,
                    isSynced = isSynced,
                    isSyncing = isSyncing,
                    syncState = syncState,
                    onRetrySync = onRetrySync,
                    isCloudSignedIn = isCloudSignedIn,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            // 2. 2-Column Note / Checklist Card Shimmer Grid
            HomeCardsSkeletonGrid(
                isDark = effectiveDark,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }
}

/**
 * Delays showing a shimmer skeleton briefly (default 150ms) so fast local Room reads
 * reveal content immediately with zero flicker or skeleton/content mixing.
 */
@Composable
fun rememberDebouncedLoading(
    isLoading: Boolean,
    delayMs: Long = 150L
): Boolean {
    var showSkeleton by remember { mutableStateOf(false) }
    LaunchedEffect(isLoading, delayMs) {
        if (!isLoading) {
            showSkeleton = false
        } else {
            delay(delayMs)
            showSkeleton = true
        }
    }
    return isLoading && showSkeleton
}

/**
 * Feed-only 2-column fixed-LTR shimmer grid used beneath the persistent real top bar.
 */
@Composable
fun HomeCardsSkeletonGrid(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    viewMode: NotesViewMode = NotesViewMode.GRID,
    itemCount: Int = HomeSkeletonBlueprints.size,
    topPadding: Dp = 8.dp,
    bottomPadding: Dp = 100.dp
) {
    if (itemCount <= 0) {
        return
    }
    val activePreset = LocalAppThemePreset.current
    val appearance = LocalAppearanceConfig.current
    val effectiveDark = activePreset.isDark || isDark
    val shimmerBrush = rememberLiquidGlassShimmerBrush(effectiveDark)
    val cardShape = RoundedCornerShape(appearance.cardCornerStyle.cardRadius)

    val containerBg = if (effectiveDark) {
        Color(0xFF181A1F).copy(alpha = 0.78f)
    } else {
        activePreset.surface.copy(alpha = 0.86f)
    }
    val rimBrush = if (effectiveDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color(0xFF38BDF8).copy(alpha = 0.16f),
                Color(0xFF94A3B8).copy(alpha = 0.12f),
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

    if (viewMode != NotesViewMode.GRID) {
        NotesViewModeSkeletonBody(
            viewMode = viewMode,
            itemCount = itemCount,
            shimmerBrush = shimmerBrush,
            containerBg = containerBg,
            rimBrush = rimBrush,
            cardShape = cardShape,
            mutedIconTint = mutedIconTint,
            screenPrefix = "home",
            cardPrefix = "home_skeleton_card_",
            topPadding = topPadding,
            bottomPadding = bottomPadding,
            modifier = modifier
        )
        return
    }

    val safeCount = itemCount.coerceIn(1, 8)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag("home_skeleton_mode_${viewMode.id}")
        ) {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_skeleton_grid"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = topPadding,
                    bottom = bottomPadding
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalItemSpacing = 12.dp,
                userScrollEnabled = false
            ) {
                items(
                    count = safeCount,
                    key = { idx -> "home_skeleton_card_$idx" }
                ) { idx ->
                    val blueprint = HomeSkeletonBlueprints[idx % HomeSkeletonBlueprints.size].copy(index = idx)
                    SkeletonNoteCardFrame(
                        blueprint = blueprint,
                        shimmerBrush = shimmerBrush,
                        containerBg = containerBg,
                        rimBrush = rimBrush,
                        cardShape = cardShape,
                        effectiveDark = effectiveDark
                    )
                }
            }
        }
    }
}

@Composable
internal fun ShimmerBox(
    brush: Brush,
    containerBg: Color,
    rimBrush: Brush,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerBg)
            .background(brush)
            .border(1.1.dp, rimBrush, shape)
    )
}

@Composable
private fun SkeletonNoteCardFrame(
    blueprint: SkeletonCardBlueprint,
    shimmerBrush: Brush,
    containerBg: Color,
    rimBrush: Brush,
    cardShape: Shape,
    effectiveDark: Boolean
) {
    val iconMuteTint = if (effectiveDark) {
        Color(0xFF94A3B8).copy(alpha = 0.42f)
    } else {
        Color(0xFF64748B).copy(alpha = 0.36f)
    }
    val pinBadgeTint = if (effectiveDark) {
        Color(0xFFFBBF24).copy(alpha = 0.14f)
    } else {
        Color(0xFFF59E0B).copy(alpha = 0.14f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(containerBg)
            .border(1.3.dp, rimBrush, cardShape)
            .testTag("home_skeleton_card_${blueprint.index}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header Row: Category Chip + Pin Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(blueprint.categoryWidth)
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(shimmerBrush)
                        .testTag("skeleton_card_category_chip_${blueprint.index}")
                )

                if (blueprint.hasPinChip) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(pinBadgeTint)
                            .background(shimmerBrush)
                            .testTag("skeleton_card_pin_chip_${blueprint.index}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = iconMuteTint,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Title Shimmer Lines
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("skeleton_card_title_${blueprint.index}"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .height(17.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(shimmerBrush)
                )
                if (blueprint.hasSecondTitleLine) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.56f)
                            .height(15.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerBrush)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Preview Lines (Note lines vs Checklist rows)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("skeleton_card_preview_${blueprint.index}"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (blueprint.isChecklist) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(shimmerBrush)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    blueprint.previewLineFractions.forEach { frac ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(shimmerBrush)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(shimmerBrush)
                            )
                        }
                    }
                } else {
                    blueprint.previewLineFractions.forEach { frac ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(11.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(shimmerBrush)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Card Footer: Date Frame + Heart Icon Silhouette
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerBrush)
                        .testTag("skeleton_card_date_${blueprint.index}")
                )

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(shimmerBrush)
                        .testTag("skeleton_card_heart_${blueprint.index}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = iconMuteTint,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}
