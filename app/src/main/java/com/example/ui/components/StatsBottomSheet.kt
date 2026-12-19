package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChecklistItem
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NotePagesCodec
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.LocalAppearanceConfig
import com.example.ui.theme.tr
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsBottomSheet(
    notes: List<NoteEntity>,
    isDark: Boolean,
    isArabic: Boolean,
    vaultItemCount: Int = 0,
    onSelectCategoryFilter: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val preset = LocalAppThemePreset.current

    val totalNotes = notes.size
    val pinnedCount = notes.count { it.isPinned }
    val favCount = notes.count { it.isFavorite }
    val voiceCount = notes.count { it.audioDurationSec > 0 }

    var totalTasks = 0
    var doneTasks = 0
    var totalWords = 0
    var totalPages = 0
    notes.forEach { note ->
        val items = ChecklistItem.jsonToList(note.checklistJson)
        totalTasks += items.size
        doneTasks += items.count { it.isDone }
        val plain = NotePagesCodec.plainTextSnippet(note)
        if (plain.isNotBlank()) {
            totalWords += plain.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        }
        totalPages += NotePagesCodec.pageCount(note).coerceAtLeast(1)
    }

    val completionRatio = if (totalTasks > 0) doneTasks.toFloat() / totalTasks.toFloat() else 0f

    // 7-day weekly activity counts
    val weeklyData = remember(notes, isArabic) {
        val dayLabelFmt = SimpleDateFormat("EEE", if (isArabic) Locale("ar") else Locale.ENGLISH)
        val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val countsByDay = notes.groupBy { note ->
            dayKeyFmt.format(java.util.Date(maxOf(note.updatedAt, note.createdAt)))
        }.mapValues { it.value.size }

        (6 downTo 0).map { daysAgo ->
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val key = dayKeyFmt.format(cal.time)
            val label = dayLabelFmt.format(cal.time).take(3)
            label to (countsByDay[key] ?: 0)
        }
    }
    val maxWeeklyCount = (weeklyData.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

    // Category distribution sorted descending
    val categoryBreakdown = remember(notes) {
        notes.groupBy { it.category.trim().ifBlank { "General" } }
            .map { (cat, list) -> cat to list.size }
            .sortedByDescending { it.second }
            .take(6)
    }

    val textColor = preset.onSurface
    val metaColor = preset.onSurfaceVariant

    val currentLang = LocalAppLanguage.current
    val resolvedLang = if (!isArabic && currentLang == AppLanguage.ARABIC) AppLanguage.ENGLISH else currentLang

    val sheetBaseColor = if (isDark) Color(0xFF0A0F1D) else Color(0xFFFFFFFF)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = com.example.ui.glass.liquidGlassOverlayContainerColor(sheetBaseColor, fallbackAlpha = 1f),
        dragHandle = null
    ) {
        CompositionLocalProvider(LocalAppLanguage provides resolvedLang) {
            StatsInsightsContent(
                notes = notes,
                isDark = isDark,
                isArabic = isArabic,
                vaultItemCount = vaultItemCount,
                onSelectCategoryFilter = onSelectCategoryFilter,
                onDismiss = onDismiss,
                showHeader = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            )
        }
    }
}

@Composable
fun StatsInsightsContent(
    notes: List<NoteEntity>,
    isDark: Boolean,
    isArabic: Boolean,
    vaultItemCount: Int = 0,
    onSelectCategoryFilter: ((String) -> Unit)? = null,
    onDismiss: () -> Unit = {},
    showHeader: Boolean = false,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current

    val totalNotes = notes.size
    val pinnedCount = notes.count { it.isPinned }
    val favCount = notes.count { it.isFavorite }
    val voiceCount = notes.count { it.audioDurationSec > 0 }

    var totalTasks = 0
    var doneTasks = 0
    var totalWords = 0
    var totalPages = 0
    notes.forEach { note ->
        val items = ChecklistItem.jsonToList(note.checklistJson)
        totalTasks += items.size
        doneTasks += items.count { it.isDone }
        val plain = NotePagesCodec.plainTextSnippet(note)
        if (plain.isNotBlank()) {
            totalWords += plain.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        }
        totalPages += NotePagesCodec.pageCount(note).coerceAtLeast(1)
    }

    val completionRatio = if (totalTasks > 0) doneTasks.toFloat() / totalTasks.toFloat() else 0f

    // 7-day weekly activity counts
    val weeklyData = remember(notes, isArabic) {
        val dayLabelFmt = SimpleDateFormat("EEE", if (isArabic) Locale("ar") else Locale.ENGLISH)
        val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val countsByDay = notes.groupBy { note ->
            dayKeyFmt.format(java.util.Date(maxOf(note.updatedAt, note.createdAt)))
        }.mapValues { it.value.size }

        (6 downTo 0).map { daysAgo ->
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val key = dayKeyFmt.format(cal.time)
            val label = dayLabelFmt.format(cal.time).take(3)
            label to (countsByDay[key] ?: 0)
        }
    }
    val maxWeeklyCount = (weeklyData.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

    // Category distribution sorted descending
    val categoryBreakdown = remember(notes) {
        notes.groupBy { it.category.trim().ifBlank { "General" } }
            .map { (cat, list) -> cat to list.size }
            .sortedByDescending { it.second }
            .take(6)
    }

    val textColor = preset.onSurface
    val metaColor = preset.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stats_insights_content")
    ) {
        if (showHeader) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("إحصائيات Fluffy 📊", "Statistiques Fluffy 📊", "Fluffy Insights 📊", "Tidaddanin Fluffy 📊"),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    )
                    Text(
                        text = tr(
                            "نظرة سريعة على ملاحظاتك وإنتاجيتك",
                            "Aperçu de vos notes et productivité",
                            "Overview of your notes and productivity",
                            "Askan af tira-inek d umahil"
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(color = metaColor)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .adaptiveGlassButtonSurface(
                            shape = CircleShape,
                            isDark = isDark,
                            isOutlined = true
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true),
                            onClick = onDismiss
                        )
                        .testTag("stats_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = tr("إغلاق", "Fermer", "Close", "Mdel"),
                        tint = metaColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

            // 2x2 Stats Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = tr("إجمالي الملاحظات", "Total notes", "Total Notes", "Aɣrud"),
                    value = "$totalNotes",
                    icon = Icons.Default.Notes,
                    tint = GlassTint.FROST,
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = tr("الملاحظات المثبتة", "Épinglées", "Pinned", "Yentḍen"),
                    value = "$pinnedCount",
                    icon = Icons.Default.PushPin,
                    tint = GlassTint.AMBER,
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = tr("المفضلة", "Favoris", "Favorites", "Inurifen"),
                    value = "$favCount",
                    icon = Icons.Default.Favorite,
                    tint = GlassTint.ROSE,
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )

                // Done Tasks card with Canvas Completion Donut Ring
                LiquidGlassCard(
                    isDark = isDark,
                    tint = GlassTint.CYAN,
                    shape = RoundedCornerShape(20.dp),
                    borderWidth = 1.2.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(GlassTint.CYAN.accentColor.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = GlassTint.CYAN.accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "$doneTasks / $totalTasks",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textColor,
                                maxLines = 1
                            )
                            Text(
                                text = tr("المهام المنجزة", "Tâches faites", "Done Tasks", "Timahalin"),
                                fontSize = 11.5.sp,
                                color = metaColor,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(44.dp)) {
                                val strokePx = 5.dp.toPx()
                                drawArc(
                                    color = GlassTint.CYAN.accentColor.copy(alpha = 0.18f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = GlassTint.CYAN.accentColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * completionRatio.coerceIn(0f, 1f),
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "${(completionRatio * 100).toInt()}%",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = GlassTint.CYAN.accentColor
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 7-Day Activity Canvas Bar Chart
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(20.dp),
                borderWidth = 1.2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stats_weekly_chart")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            tint = preset.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tr("النشاط خلال آخر 7 أيام", "Activité (7 derniers jours)", "7-Day Activity", "Amahil n 7 wussan"),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                    ) {
                        val slotCount = weeklyData.size.coerceAtLeast(1)
                        val slotWidth = size.width / slotCount
                        val barWidth = (slotWidth * 0.44f).coerceIn(10f, 34f)
                        val bottomMargin = 6f
                        val usableHeight = (size.height - bottomMargin).coerceAtLeast(12f)

                        weeklyData.forEachIndexed { idx, (_, count) ->
                            val ratio = count.toFloat() / maxWeeklyCount.toFloat()
                            val barHeight = (usableHeight * ratio).coerceAtLeast(if (count > 0) 10f else 4f)
                            val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                            val top = usableHeight - barHeight
                            val barColor = if (count == maxWeeklyCount && count > 0) {
                                preset.primary
                            } else if (count > 0) {
                                preset.primary.copy(alpha = 0.58f)
                            } else {
                                metaColor.copy(alpha = 0.22f)
                            }
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(left, top),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weeklyData.forEach { (label, count) ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = metaColor,
                                    maxLines = 1
                                )
                                if (count > 0) {
                                    Text(
                                        text = "$count",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = preset.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Words, Pages & Vault Summary Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassCard(
                    isDark = isDark,
                    tint = GlassTint.FROST,
                    shape = RoundedCornerShape(18.dp),
                    borderWidth = 1.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoStories,
                            contentDescription = null,
                            tint = preset.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "$totalWords ${tr("كلمة", "mots", "words", "awal")}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                text = "$totalPages ${tr("صفحة", "pages", "pages", "isebtar")}",
                                fontSize = 11.sp,
                                color = metaColor
                            )
                        }
                    }
                }

                LiquidGlassCard(
                    isDark = isDark,
                    tint = GlassTint.AMETHYST,
                    shape = RoundedCornerShape(18.dp),
                    borderWidth = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stats_vault_count_chip")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = Color(0xFFC084FC),
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "$vaultItemCount ${tr("في الخزنة", "dans Vault", "in Vault", "deg Vault")}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                text = tr("محمي", "Protégés", "Protected", "Yettwammesten"),
                                fontSize = 11.sp,
                                color = metaColor
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Voice Notes Banner
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.EMERALD,
                shape = RoundedCornerShape(20.dp),
                borderWidth = 1.2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(GlassTint.EMERALD.accentColor.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = GlassTint.EMERALD.accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = tr("تسجيلات صوتية مدمجة", "Mémos vocaux", "Voice Memos", "Imesli"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                text = tr(
                                    "$voiceCount تسجيل صوتي محفوظ",
                                    "$voiceCount mémos enregistrés",
                                    "$voiceCount recorded memos",
                                    "$voiceCount n yimesliyen"
                                ),
                                fontSize = 12.sp,
                                color = metaColor
                            )
                        }
                    }

                    Text(
                        text = "$voiceCount",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = GlassTint.EMERALD.accentColor
                    )
                }
            }

            // Clickable Category Breakdown
            if (categoryBreakdown.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                LiquidGlassCard(
                    isDark = isDark,
                    tint = GlassTint.FROST,
                    shape = RoundedCornerShape(20.dp),
                    borderWidth = 1.2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = tr("توزيع التصنيفات (اضغط للتصفية)", "Catégories (Appuyer pour filtrer)", "Categories (Tap to filter)", "Taggayin"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        categoryBreakdown.forEach { (category, count) ->
                            val fraction = if (totalNotes > 0) (count.toFloat() / totalNotes.toFloat()).coerceIn(0.06f, 1f) else 0f
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = onSelectCategoryFilter != null) {
                                        onSelectCategoryFilter?.invoke(category)
                                    }
                                    .padding(vertical = 4.dp, horizontal = 4.dp)
                                    .testTag("stats_category_row_$category"),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = category,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textColor
                                    )
                                    Text(
                                        text = "$count",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = preset.primary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(metaColor.copy(alpha = 0.16f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(preset.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    tint: GlassTint,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val textColor = LocalAppThemePreset.current.onSurface
    val metaColor = LocalAppThemePreset.current.onSurfaceVariant

    LiquidGlassCard(
        isDark = isDark,
        tint = tint,
        shape = RoundedCornerShape(20.dp),
        borderWidth = 1.2.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.accentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint.accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textColor
            )
            Text(
                text = title,
                fontSize = 11.5.sp,
                color = metaColor,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
