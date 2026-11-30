package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalAppThemePreset
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class TimelineBucket<T>(
    val key: String,
    val label: String,
    val isRecentDayBucket: Boolean,
    val items: List<T>
)

/**
 * Groups items chronologically from newest to oldest into clear human-readable sections:
 * "Today", "Yesterday", "This Week", or formatted calendar dates for older entries.
 */
fun <T> groupChronologically(
    items: List<T>,
    isArabic: Boolean,
    todayLabel: String = if (isArabic) "اليوم" else "Today",
    yesterdayLabel: String = if (isArabic) "أمس" else "Yesterday",
    thisWeekLabel: String = if (isArabic) "هذا الأسبوع" else "This Week",
    nowMillis: Long = System.currentTimeMillis(),
    timestampOf: (T) -> Long
): List<TimelineBucket<T>> {
    if (items.isEmpty()) return emptyList()

    val sorted = items.sortedByDescending { timestampOf(it) }

    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val startOfToday = cal.timeInMillis

    cal.add(Calendar.DAY_OF_YEAR, -1)
    val startOfYesterday = cal.timeInMillis

    cal.add(Calendar.DAY_OF_YEAR, -5)
    val startOfThisWeek = cal.timeInMillis

    val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
    val dateHeaderFormatter = SimpleDateFormat("d MMM yyyy", locale)
    val dayKeyFormatter = SimpleDateFormat("yyyy_MM_dd", Locale.US)

    val orderedKeys = LinkedHashMap<String, MutableList<T>>()
    val labelsByKey = HashMap<String, String>()
    val recentFlagByKey = HashMap<String, Boolean>()

    for (item in sorted) {
        val ts = timestampOf(item)
        val (key, label, isRecent) = when {
            ts >= startOfToday -> Triple("today", todayLabel, true)
            ts >= startOfYesterday -> Triple("yesterday", yesterdayLabel, true)
            ts >= startOfThisWeek -> Triple("this_week", thisWeekLabel, false)
            else -> {
                val d = Date(ts)
                Triple(
                    "date_${dayKeyFormatter.format(d)}",
                    dateHeaderFormatter.format(d),
                    false
                )
            }
        }
        orderedKeys.getOrPut(key) { mutableListOf() }.add(item)
        labelsByKey[key] = label
        recentFlagByKey[key] = isRecent
    }

    return orderedKeys.entries.map { (key, bucketItems) ->
        TimelineBucket(
            key = key,
            label = labelsByKey.getValue(key),
            isRecentDayBucket = recentFlagByKey[key] == true,
            items = bucketItems
        )
    }
}

fun formatTimelineItemTime(
    timestamp: Long,
    isRecentDayBucket: Boolean,
    isArabic: Boolean
): String {
    val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
    val pattern = if (isRecentDayBucket) "HH:mm" else "EEE • HH:mm"
    return SimpleDateFormat(pattern, locale).format(Date(timestamp))
}

@Composable
fun TimelineSectionHeader(
    label: String,
    count: Int,
    accentColor: Color,
    isDark: Boolean,
    sectionKey: String,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    val pillBg = if (isDark) {
        preset.surfaceVariant.copy(alpha = 0.72f)
    } else {
        preset.surface.copy(alpha = 0.88f)
    }
    val borderColor = accentColor.copy(alpha = if (isDark) 0.42f else 0.30f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 6.dp)
            .testTag("timeline_section_$sectionKey"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Anchor dot aligned with the 28.dp left timeline rail
        Box(
            modifier = Modifier.width(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (isDark) 0.28f else 0.20f))
                    .border(1.5.dp, accentColor.copy(alpha = 0.85f), CircleShape)
            )
        }

        // Frosted glass section title pill
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(pillBg)
                .border(1.dp, borderColor, CircleShape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = preset.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (isDark) 0.24f else 0.14f))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = count.toString(),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
            }
        }

        // Fading horizontal glass hairline
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (isDark) 0.36f else 0.24f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
fun TimelineAxisTrack(
    accentColor: Color,
    isDark: Boolean,
    isPinned: Boolean,
    showTopConnector: Boolean,
    showBottomConnector: Boolean,
    modifier: Modifier = Modifier
) {
    val nodeTint = remember(accentColor, isPinned) {
        if (isPinned) Color(0xFFFBBF24) else accentColor
    }
    Box(
        modifier = modifier
            .width(28.dp)
            .fillMaxHeight(),
        contentAlignment = Alignment.TopCenter
    ) {
        Canvas(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight()
        ) {
            val centerX = size.width / 2f
            val nodeCenterY = 24.dp.toPx().coerceAtMost(size.height * 0.5f)
            val strokePx = 2.dp.toPx()
            val outerRadius = 9.dp.toPx()
            val innerRadius = 5.dp.toPx()
            val lineAlpha = if (isDark) 0.34f else 0.26f

            if (showTopConnector && nodeCenterY > 0f) {
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            nodeTint.copy(alpha = lineAlpha * 0.45f),
                            nodeTint.copy(alpha = lineAlpha)
                        ),
                        startY = 0f,
                        endY = nodeCenterY
                    ),
                    start = Offset(centerX, 0f),
                    end = Offset(centerX, (nodeCenterY - innerRadius).coerceAtLeast(0f)),
                    strokeWidth = strokePx
                )
            }

            if (showBottomConnector && size.height > nodeCenterY) {
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            nodeTint.copy(alpha = lineAlpha),
                            nodeTint.copy(alpha = lineAlpha * 0.35f)
                        ),
                        startY = nodeCenterY,
                        endY = size.height
                    ),
                    start = Offset(centerX, (nodeCenterY + innerRadius).coerceAtMost(size.height)),
                    end = Offset(centerX, size.height),
                    strokeWidth = strokePx
                )
            }

            // Subtle glowing liquid-glass halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        nodeTint.copy(alpha = if (isDark) 0.44f else 0.30f),
                        Color.Transparent
                    ),
                    center = Offset(centerX, nodeCenterY),
                    radius = outerRadius
                ),
                radius = outerRadius,
                center = Offset(centerX, nodeCenterY)
            )

            // Frosted glass orb core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.92f else 0.98f),
                        nodeTint
                    ),
                    center = Offset(centerX - innerRadius * 0.3f, nodeCenterY - innerRadius * 0.3f),
                    radius = innerRadius * 1.3f
                ),
                radius = innerRadius,
                center = Offset(centerX, nodeCenterY)
            )
        }
    }
}
