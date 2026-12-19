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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CrashReportItem
import com.example.data.model.GlassTint
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CrashFilterTab(val id: String) {
    ALL("all"),
    OPEN("open"),
    FATAL("fatal"),
    RESOLVED("resolved")
}

@Composable
fun AdminCrashlyticsCard(
    reports: List<CrashReportItem>,
    updatingReportId: String?,
    isDark: Boolean,
    isArabic: Boolean,
    onToggleResolved: (reportId: String, resolved: Boolean) -> Unit,
    onDeleteReport: (reportId: String) -> Unit,
    onCopiedMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activePreset = LocalAppThemePreset.current
    val effectiveDark = activePreset.isDark || isDark
    val clipboardManager = LocalClipboardManager.current

    val textColor = activePreset.onBackground
    val metaColor = activePreset.onSurfaceVariant
    val crimson = if (effectiveDark) Color(0xFFFB7185) else Color(0xFFBE123C)
    val amber = if (effectiveDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val emerald = if (effectiveDark) Color(0xFF34D399) else Color(0xFF047857)
    val surfaceFill = activePreset.surface.copy(alpha = if (effectiveDark) 0.86f else 0.94f)

    var selectedTab by remember { mutableStateOf(CrashFilterTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var lastCopiedBanner by remember { mutableStateOf<String?>(null) }
    val expandedTraceIds = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(lastCopiedBanner) {
        if (lastCopiedBanner != null) {
            delay(2800L)
            lastCopiedBanner = null
        }
    }

    val openCount = remember(reports) { reports.count { !it.isResolved } }
    val fatalCount = remember(reports) { reports.count { it.fatal } }
    val resolvedCount = remember(reports) { reports.count { it.isResolved } }

    val filteredReports = remember(reports, selectedTab, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        reports
            .sortedByDescending { it.createdAt }
            .filter { item ->
                val matchesTab = when (selectedTab) {
                    CrashFilterTab.ALL -> true
                    CrashFilterTab.OPEN -> !item.isResolved
                    CrashFilterTab.FATAL -> item.fatal
                    CrashFilterTab.RESOLVED -> item.isResolved
                }
                val matchesQuery = q.isEmpty() ||
                    item.errorType.lowercase(Locale.US).contains(q) ||
                    item.message.lowercase(Locale.US).contains(q) ||
                    item.userEmail.lowercase(Locale.US).contains(q) ||
                    item.displayName.lowercase(Locale.US).contains(q) ||
                    item.screenTag.lowercase(Locale.US).contains(q) ||
                    item.stackTrace.lowercase(Locale.US).contains(q)
                matchesTab && matchesQuery
            }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = 1.3.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        crimson.copy(alpha = 0.58f),
                        amber.copy(alpha = 0.28f),
                        activePreset.primary.copy(alpha = 0.36f)
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        LiquidGlassCard(
            isDark = effectiveDark,
            tint = GlassTint.ROSE,
            shape = RoundedCornerShape(24.dp),
            borderWidth = 0.dp,
            customFill = surfaceFill,
            testTag = "admin_crash_reports_card",
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(crimson.copy(alpha = if (effectiveDark) 0.20f else 0.14f))
                            .border(1.dp, crimson.copy(alpha = 0.44f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "Crashlytics / Crash Reporting",
                            tint = crimson,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Crashlytics / Crash Reporting",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isArabic) {
                                "$openCount مفتوحة • ${reports.size} إجمالي الأخطاء الفورية"
                            } else {
                                "$openCount open • ${reports.size} total real-time reports"
                            },
                            fontSize = 11.5.sp,
                            color = metaColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (filteredReports.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minHeight = 36.dp)
                                .testTag("admin_crash_copy_all_btn")
                                .clip(CircleShape)
                                .background(crimson.copy(alpha = 0.16f))
                                .border(1.dp, crimson.copy(alpha = 0.45f), CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true),
                                    onClick = {
                                        val combined = filteredReports.joinToString("\n\n${"=".repeat(36)}\n\n") {
                                            it.toFormattedCopyText()
                                        }
                                        clipboardManager.setText(AnnotatedString(combined))
                                        val msg = if (isArabic) {
                                            "تم نسخ ${filteredReports.size} تقارير أخطاء كاملة"
                                        } else {
                                            "Copied ${filteredReports.size} crash reports"
                                        }
                                        lastCopiedBanner = msg
                                        onCopiedMessage(msg)
                                    }
                                )
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = tr("نسخ الكل", "Tout copier", "Copy All", "Nɣel akk"),
                                tint = crimson,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = tr("نسخ الكل", "Copier tout", "Copy All", "Nɣel akk"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = crimson
                            )
                        }
                    }
                }

                if (lastCopiedBanner != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(emerald.copy(alpha = 0.16f))
                            .border(1.dp, emerald.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("admin_crash_copied_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = emerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = lastCopiedBanner.orEmpty(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = emerald
                        )
                    }
                }

                // Filter Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tabs = listOf(
                        CrashFilterTab.ALL to (if (isArabic) "الكل (${reports.size})" else "All (${reports.size})"),
                        CrashFilterTab.OPEN to (if (isArabic) "مفتوحة ($openCount)" else "Open ($openCount)"),
                        CrashFilterTab.FATAL to (if (isArabic) "انهيار قاتل ($fatalCount)" else "Fatal ($fatalCount)"),
                        CrashFilterTab.RESOLVED to (if (isArabic) "تمت معالجتها ($resolvedCount)" else "Resolved ($resolvedCount)")
                    )
                    tabs.forEach { (tab, label) ->
                        val active = selectedTab == tab
                        val pillColor = when (tab) {
                            CrashFilterTab.OPEN -> amber
                            CrashFilterTab.FATAL -> crimson
                            CrashFilterTab.RESOLVED -> emerald
                            CrashFilterTab.ALL -> activePreset.primary
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .defaultMinSize(minHeight = 36.dp)
                                .testTag("admin_crash_filter_${tab.id}")
                                .clip(CircleShape)
                                .background(
                                    if (active) pillColor.copy(alpha = if (effectiveDark) 0.22f else 0.14f)
                                    else Color.Transparent
                                )
                                .border(
                                    1.dp,
                                    if (active) pillColor.copy(alpha = 0.65f) else metaColor.copy(alpha = 0.24f),
                                    CircleShape
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true),
                                    onClick = { selectedTab = tab }
                                )
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (active) pillColor else metaColor
                            )
                        }
                    }
                }

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = tr(
                                "ابحث بنوع الخطأ، الرسالة، الإيميل أو المكدس...",
                                "Rechercher erreur, email ou stacktrace...",
                                "Search error, message, email or stack...",
                                "Nadi s tucḍa neɣ imayl..."
                            ),
                            fontSize = 12.sp,
                            color = metaColor
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = crimson,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = tr("مسح البحث", "Effacer", "Clear search", "Sfeḍ"),
                                    tint = metaColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = crimson.copy(alpha = 0.72f),
                        unfocusedBorderColor = metaColor.copy(alpha = 0.28f),
                        cursorColor = crimson,
                        focusedTextColor = textColor,
                        unfocusedTextColor = textColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_crash_search_input")
                )

                if (filteredReports.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(activePreset.surfaceVariant.copy(alpha = if (effectiveDark) 0.35f else 0.65f))
                            .border(1.dp, metaColor.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                            .padding(vertical = 26.dp, horizontal = 16.dp)
                            .testTag("admin_crash_empty_state"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = emerald,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = if (reports.isEmpty()) {
                                    tr(
                                        "لا توجد أخطاء مسجلة حالياً — التطبيق مستقر ✨",
                                        "Aucune erreur enregistrée",
                                        "No crash reports yet — app is healthy",
                                        "Ulac tucḍiwin akka tura"
                                    )
                                } else {
                                    tr(
                                        "لا توجد نتائج مطابقة للبحث أو الفلتر",
                                        "Aucun résultat correspondant",
                                        "No reports match your filter or search",
                                        "Ulac igemmaḍ"
                                    )
                                },
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = metaColor
                            )
                        }
                    }
                } else {
                    filteredReports.forEach { report ->
                        CrashReportItemCard(
                            report = report,
                            isExpanded = expandedTraceIds[report.reportId] == true,
                            isUpdating = updatingReportId == report.reportId,
                            effectiveDark = effectiveDark,
                            isArabic = isArabic,
                            textColor = textColor,
                            metaColor = metaColor,
                            crimson = crimson,
                            amber = amber,
                            emerald = emerald,
                            primaryColor = activePreset.primary,
                            onToggleExpand = {
                                val current = expandedTraceIds[report.reportId] == true
                                expandedTraceIds[report.reportId] = !current
                            },
                            onCopy = {
                                clipboardManager.setText(AnnotatedString(report.toFormattedCopyText()))
                                val msg = if (isArabic) {
                                    "تم نسخ تفاصيل الخطأ ${report.errorType}"
                                } else {
                                    "Copied ${report.errorType} report"
                                }
                                lastCopiedBanner = msg
                                onCopiedMessage(msg)
                            },
                            onToggleResolved = {
                                onToggleResolved(report.reportId, !report.isResolved)
                            },
                            onDelete = {
                                onDeleteReport(report.reportId)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CrashReportItemCard(
    report: CrashReportItem,
    isExpanded: Boolean,
    isUpdating: Boolean,
    effectiveDark: Boolean,
    isArabic: Boolean,
    textColor: Color,
    metaColor: Color,
    crimson: Color,
    amber: Color,
    emerald: Color,
    primaryColor: Color,
    onToggleExpand: () -> Unit,
    onCopy: () -> Unit,
    onToggleResolved: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = when {
        report.isResolved -> emerald
        report.fatal -> crimson
        else -> amber
    }
    val timeLabel = remember(report.createdAt) {
        if (report.createdAt > 0L) {
            SimpleDateFormat("dd MMM, HH:mm:ss", Locale.US).format(Date(report.createdAt))
        } else {
            "unknown"
        }
    }
    val userLabel = remember(report.displayName, report.userEmail, report.userId) {
        when {
            report.userEmail.isNotBlank() && report.displayName.isNotBlank() ->
                "${report.displayName} (${report.userEmail})"
            report.userEmail.isNotBlank() -> report.userEmail
            report.displayName.isNotBlank() -> report.displayName
            report.userId.isNotBlank() -> "uid:${report.userId.take(10)}"
            else -> "anonymous"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_crash_item_${report.reportId}")
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (effectiveDark) Color(0xFF141821).copy(alpha = 0.88f)
                else Color.White.copy(alpha = 0.90f)
            )
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (effectiveDark) 0.22f else 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.48f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = when {
                        report.isResolved -> if (isArabic) "تم الحل" else "RESOLVED"
                        report.fatal -> if (isArabic) "انهيار قاتل" else "FATAL"
                        else -> if (isArabic) "خطأ" else "ERROR"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
            }
            if (report.screenTag.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(primaryColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = report.screenTag,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = timeLabel,
                fontSize = 10.sp,
                color = metaColor,
                maxLines = 1
            )
        }

        Text(
            text = report.errorType.ifBlank { "Exception" },
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (report.message.isNotBlank()) {
            Text(
                text = report.message,
                fontSize = 12.sp,
                color = if (effectiveDark) Color(0xFFE2E8F0) else textColor.copy(alpha = 0.85f),
                maxLines = if (isExpanded) 12 else 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = "$userLabel • ${report.deviceModel.ifBlank { "Android" }} • ${report.androidVersion.ifBlank { "?" }} • v${report.appVersion.ifBlank { "?" }}",
            fontSize = 10.5.sp,
            color = metaColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (isExpanded) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (effectiveDark) Color(0xFF0A0D12) else Color(0xFFF1F5F9))
                        .border(1.dp, metaColor.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = report.stackTrace.ifBlank { "(no stack trace captured)" },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        color = if (effectiveDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Expand / Collapse Stack Trace
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minHeight = 36.dp)
                    .testTag("admin_crash_toggle_trace_${report.reportId}")
                    .clip(RoundedCornerShape(11.dp))
                    .background(metaColor.copy(alpha = 0.12f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true),
                        onClick = onToggleExpand
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Hide trace" else "Show trace",
                    tint = textColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (isExpanded) {
                        tr("إخفاء", "Masquer", "Hide", "Ffer")
                    } else {
                        tr("التفاصيل", "Détails", "Trace", "Tafatit")
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }

            // Copy Report
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minHeight = 36.dp)
                    .testTag("admin_crash_copy_${report.reportId}")
                    .clip(RoundedCornerShape(11.dp))
                    .background(primaryColor.copy(alpha = 0.16f))
                    .border(1.dp, primaryColor.copy(alpha = 0.40f), RoundedCornerShape(11.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true),
                        onClick = onCopy
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = tr("نسخ الخطأ", "Copier", "Copy report", "Nɣel"),
                    tint = primaryColor,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = tr("نسخ", "Copier", "Copy", "Nɣel"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryColor
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (isUpdating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = emerald
                )
            } else {
                IconButton(
                    onClick = onToggleResolved,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("admin_crash_toggle_status_${report.reportId}")
                ) {
                    Icon(
                        imageVector = if (report.isResolved) Icons.Default.Refresh else Icons.Default.Check,
                        contentDescription = if (report.isResolved) {
                            tr("إعادة فتح", "Rouvrir", "Reopen report", "Ales ldi")
                        } else {
                            tr("تحديد كتم الحل", "Résoudre", "Mark resolved", "Yefra")
                        },
                        tint = if (report.isResolved) amber else emerald,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_crash_delete_${report.reportId}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = tr("حذف التقرير", "Supprimer", "Delete report", "Sfeḍ"),
                    tint = crimson,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
