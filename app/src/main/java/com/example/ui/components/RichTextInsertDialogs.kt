package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.GlassTint
import com.example.data.model.InsertFeatureType
import com.example.data.model.MarkdownTableData
import com.example.data.model.RichTextCodec
import com.example.ui.glass.FluffyButton
import com.example.ui.glass.FluffyOutlinedButton
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.LocalAppFontOption
import com.example.ui.theme.tr
import kotlin.math.roundToInt

private data class InsertMenuDescriptor(
    val type: InsertFeatureType,
    val categoryIdx: Int,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val icon: ImageVector,
    val tint: Color
)

private val insertFeatureDescriptors: List<InsertMenuDescriptor> = listOf(
    InsertMenuDescriptor(
        type = InsertFeatureType.IMAGE,
        categoryIdx = 0,
        titleAr = "إضافة صورة",
        titleEn = "Add Image",
        subtitleAr = "إرفاق صورة من المعرض داخل الصفحة",
        subtitleEn = "Attach a gallery photo into page",
        icon = Icons.Default.AddPhotoAlternate,
        tint = Color(0xFF38BDF8)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.TABLE,
        categoryIdx = 0,
        titleAr = "جدول تفاعلي",
        titleEn = "Interactive Table",
        subtitleAr = "إنشاء جدول بصفوف وأعمدة مخصصة",
        subtitleEn = "Custom rows & columns grid",
        icon = Icons.Default.TableChart,
        tint = Color(0xFF0EA5E9)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.TODO_CHECKBOX,
        categoryIdx = 0,
        titleAr = "مهمة داخل النص",
        titleEn = "Inline Todo Box",
        subtitleAr = "مربع اختيار تفاعلي - [ ]",
        subtitleEn = "Checkable task inside page",
        icon = Icons.Default.CheckBox,
        tint = Color(0xFF10B981)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.CHECKLIST_CARD,
        categoryIdx = 0,
        titleAr = "بطاقة مهام سفلية",
        titleEn = "Checklist Item",
        subtitleAr = "إضافة بند في قائمة المهام",
        subtitleEn = "Add item to note checklist",
        icon = Icons.Default.Checklist,
        tint = Color(0xFF34D399)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.VOICE_MEMO,
        categoryIdx = 0,
        titleAr = "تسجيل صوتي",
        titleEn = "Voice Memo",
        subtitleAr = "تسجيل مقطع صوتي وإرفاقه",
        subtitleEn = "Record & attach voice note",
        icon = Icons.Default.Mic,
        tint = Color(0xFFF43F5E)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.NEW_PAGE,
        categoryIdx = 0,
        titleAr = "صفحة جديدة",
        titleEn = "New Draft Page",
        subtitleAr = "إضافة صفحة جديدة للمسودة",
        subtitleEn = "Append a new page now",
        icon = Icons.AutoMirrored.Filled.NoteAdd,
        tint = Color(0xFF818CF8)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.BULLET_LIST,
        categoryIdx = 1,
        titleAr = "قائمة نقطية",
        titleEn = "Bullet List",
        subtitleAr = "تعداد نقطي مرتب للأسطر",
        subtitleEn = "Clean bullet points",
        icon = Icons.AutoMirrored.Filled.FormatListBulleted,
        tint = Color(0xFF60A5FA)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.NUMBERED_LIST,
        categoryIdx = 1,
        titleAr = "قائمة مرقمة",
        titleEn = "Numbered List",
        subtitleAr = "ترقيم تلقائي للخطوات 1، 2",
        subtitleEn = "Auto-incrementing 1. 2. 3.",
        icon = Icons.Default.FormatListNumbered,
        tint = Color(0xFF6366F1)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.QUOTE,
        categoryIdx = 1,
        titleAr = "اقتباس مميز",
        titleEn = "Quote Block",
        subtitleAr = "إبراز مقولة أو عبارة جانبية",
        subtitleEn = "Styled vertical quote bar",
        icon = Icons.Default.FormatQuote,
        tint = Color(0xFFA855F7)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.CALLOUT,
        categoryIdx = 1,
        titleAr = "صندوق تنبيه",
        titleEn = "Callout Note",
        subtitleAr = "بطاقة ملاحظة بأيقونة 💡",
        subtitleEn = "Highlighted tip card 💡",
        icon = Icons.Default.Lightbulb,
        tint = Color(0xFFF59E0B)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.CODE_BLOCK,
        categoryIdx = 1,
        titleAr = "صندوق كود",
        titleEn = "Code Block",
        subtitleAr = "كتلة برمجية متعددة الأسطر",
        subtitleEn = "Monospace fenced code",
        icon = Icons.Default.DataObject,
        tint = Color(0xFF06B6D4)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.INLINE_CODE,
        categoryIdx = 1,
        titleAr = "كود سطري",
        titleEn = "Inline Code",
        subtitleAr = "تنسيق كلمة أو أمر تقني",
        subtitleEn = "Wrap selected code tag",
        icon = Icons.Default.Code,
        tint = Color(0xFF0EA5E9)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.DIVIDER,
        categoryIdx = 1,
        titleAr = "خط فاصل",
        titleEn = "Divider Line",
        subtitleAr = "فاصل أفقي أنيق بين الفقرات",
        subtitleEn = "Horizontal section divider",
        icon = Icons.Default.HorizontalRule,
        tint = Color(0xFF94A3B8)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.DATE_STAMP,
        categoryIdx = 2,
        titleAr = "تاريخ اليوم",
        titleEn = "Today's Date",
        subtitleAr = "إدراج التاريخ الحالي تلقائياً",
        subtitleEn = "Insert current date stamp",
        icon = Icons.Default.CalendarToday,
        tint = Color(0xFF22C55E)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.TIME_STAMP,
        categoryIdx = 2,
        titleAr = "الوقت الحالي",
        titleEn = "Current Time",
        subtitleAr = "إدراج الساعة والدقيقة الآن",
        subtitleEn = "Insert current time stamp",
        icon = Icons.Default.Schedule,
        tint = Color(0xFF14B8A6)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.DAILY_HEADER,
        categoryIdx = 2,
        titleAr = "ترويسة يومية",
        titleEn = "Daily Entry Header",
        subtitleAr = "عنوان مع التاريخ والوقت جاهز",
        subtitleEn = "Heading with date & time",
        icon = Icons.Default.EventNote,
        tint = Color(0xFF06B6D4)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.STAR_RATING,
        categoryIdx = 2,
        titleAr = "تقييم بالنجوم",
        titleEn = "Star Rating",
        subtitleAr = "شريط نجوم جاهز ★★★★☆",
        subtitleEn = "Visual 5-star rating row",
        icon = Icons.Default.Star,
        tint = Color(0xFFEAB308)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.PROGRESS_BAR,
        categoryIdx = 2,
        titleAr = "شريط التقدم",
        titleEn = "Progress Bar",
        subtitleAr = "مؤشر نسبة الإنجاز البصري",
        subtitleEn = "Visual progress meter 60%",
        icon = Icons.Default.TrendingUp,
        tint = Color(0xFF10B981)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.STATUS_BADGE,
        categoryIdx = 2,
        titleAr = "شارة الحالة",
        titleEn = "Status Badge",
        subtitleAr = "وسم حالة جاهز قيد التنفيذ",
        subtitleEn = "Status tag pill marker",
        icon = Icons.Default.Label,
        tint = Color(0xFFEC4899)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.MEETING_TEMPLATE,
        categoryIdx = 3,
        titleAr = "قالب محضر اجتماع",
        titleEn = "Meeting Template",
        subtitleAr = "هيكل موضوع، حضور، ونقاط عمل",
        subtitleEn = "Topic, attendees & action list",
        icon = Icons.Default.Groups,
        tint = Color(0xFF6366F1)
    ),
    InsertMenuDescriptor(
        type = InsertFeatureType.TOGGLE_BLOCK,
        categoryIdx = 1,
        titleAr = "قسم قابل للطي",
        titleEn = "Toggle Section",
        subtitleAr = "تجميع التفاصيل في كتلة مطوية",
        subtitleEn = "Collapsible detail block",
        icon = Icons.Default.ExpandMore,
        tint = Color(0xFFA855F7)
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsertFeaturesBottomSheet(
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    onSelectFeature: (InsertFeatureType) -> Unit,
    onDismiss: () -> Unit,
    onQuickImageScan: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(searchQuery, isArabic) {
        val q = searchQuery.trim()
        if (q.isEmpty()) insertFeatureDescriptors
        else insertFeatureDescriptors.filter {
            it.titleAr.contains(q, ignoreCase = true) ||
                it.titleEn.contains(q, ignoreCase = true) ||
                it.subtitleAr.contains(q, ignoreCase = true) ||
                it.subtitleEn.contains(q, ignoreCase = true)
        }
    }

    val categoryTitles = remember(isArabic) {
        if (isArabic) {
            listOf(
                "العناصر التفاعلية والوسائط",
                "القوائم والهيكلة",
                "الوقت والشارات والمؤشرات",
                "القوالب الجاهزة"
            )
        } else {
            listOf(
                "Interactive & Media",
                "Lists & Blocks",
                "Time, Badges & Metrics",
                "Ready Templates"
            )
        }
    }

    val sheetBase = if (isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val sheetCorner = 28.dp

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = com.example.ui.glass.liquidGlassOverlayContainerColor(sheetBase, fallbackAlpha = 1f),
        contentColor = textColor,
        shape = RoundedCornerShape(topStart = sheetCorner, topEnd = sheetCorner)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "إدراج في الصفحة" else "Insert Into Page",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor
                    )
                    Text(
                        text = if (isArabic) {
                            "اختر من بين ${insertFeatureDescriptors.size} ميزة وأداة كتابة ذكية"
                        } else {
                            "Choose from ${insertFeatureDescriptors.size} rich writing tools"
                        },
                        fontSize = 12.sp,
                        color = metaColor
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .adaptiveGlassButtonSurface(
                            shape = CircleShape,
                            isDark = isDark,
                            fallbackBackground = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
                        )
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (isArabic) "إغلاق" else "Close",
                        tint = metaColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = if (isArabic) "ابحث عن ميزة (جدول، تاريخ، قالب...)" else "Search tools (table, date, template...)",
                        fontSize = 13.sp,
                        color = metaColor.copy(alpha = 0.7f)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { searchQuery = "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                tint = metaColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textColor,
                    unfocusedTextColor = textColor,
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = metaColor.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (searchQuery.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF38BDF8).copy(alpha = if (isDark) 0.16f else 0.11f))
                        .border(
                            width = 1.dp,
                            color = Color(0xFF38BDF8).copy(alpha = if (isDark) 0.42f else 0.30f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true)
                        ) { onSelectFeature(InsertFeatureType.IMAGE) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("quick_insert_add_image"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = tr("إضافة صورة", "Ajouter image", "Add Image", "Rnu tawlaft"),
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(21.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("إضافة صورة إلى الملاحظة", "Ajouter une image", "Add Image to Note", "Rnu tawlaft ɣer tira"),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Text(
                            text = tr(
                                "إذا تخطى الحجم 900 ك.ب تُحفظ محلياً في الهاتف",
                                "Si > 900 Ko, sauvegardée localement",
                                "Notes over 900 KB are saved locally on phone",
                                "Ma tezri 900 KB, ad tettwasekles da kan"
                            ),
                            fontSize = 11.sp,
                            color = metaColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onQuickImageScan != null) {
                        QuickInsertPillCard(
                            label = if (isArabic) "صورة / مسح" else "Image / Scan",
                            icon = Icons.Default.DocumentScanner,
                            tint = Color(0xFF38BDF8),
                            isDark = isDark,
                            textColor = textColor,
                            onClick = { onQuickImageScan() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_insert_image_scan")
                        )
                    } else {
                        QuickInsertPillCard(
                            label = if (isArabic) "جدول" else "Table",
                            icon = Icons.Default.TableChart,
                            tint = Color(0xFF38BDF8),
                            isDark = isDark,
                            textColor = textColor,
                            onClick = { onSelectFeature(InsertFeatureType.TABLE) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    QuickInsertPillCard(
                        label = if (isArabic) "مهام" else "Checklist",
                        icon = Icons.Default.Checklist,
                        tint = Color(0xFF10B981),
                        isDark = isDark,
                        textColor = textColor,
                        onClick = { onSelectFeature(InsertFeatureType.CHECKLIST_CARD) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_insert_checklist")
                    )
                    QuickInsertPillCard(
                        label = if (isArabic) "صوتية" else "Voice",
                        icon = Icons.Default.Mic,
                        tint = Color(0xFFF43F5E),
                        isDark = isDark,
                        textColor = textColor,
                        onClick = { onSelectFeature(InsertFeatureType.VOICE_MEMO) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_insert_voice")
                    )
                    QuickInsertPillCard(
                        label = if (isArabic) "فاصل" else "Divider",
                        icon = Icons.Default.HorizontalRule,
                        tint = Color(0xFF94A3B8),
                        isDark = isDark,
                        textColor = textColor,
                        onClick = { onSelectFeature(InsertFeatureType.DIVIDER) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_insert_divider")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                val grouped = filtered.groupBy { it.categoryIdx }
                grouped.toSortedMap().forEach { (catIdx, itemsInCat) ->
                    item(key = "cat_header_$catIdx") {
                        Text(
                            text = categoryTitles.getOrElse(catIdx) { "" },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    val pairs = itemsInCat.chunked(2)
                    items(
                        count = pairs.size,
                        key = { rowIdx -> "cat_${catIdx}_row_$rowIdx" }
                    ) { rowIdx ->
                        val pair = pairs[rowIdx]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { item ->
                                InsertFeatureCard(
                                    item = item,
                                    isDark = isDark,
                                    isArabic = isArabic,
                                    textColor = textColor,
                                    metaColor = metaColor,
                                    onClick = { onSelectFeature(item.type) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickInsertPillCard(
    label: String,
    icon: ImageVector,
    tint: Color,
    isDark: Boolean,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 68.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(tint.copy(alpha = if (isDark) 0.14f else 0.10f))
            .border(
                width = 1.dp,
                color = tint.copy(alpha = if (isDark) 0.34f else 0.24f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true)
            ) { onClick() }
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InsertFeatureCard(
    item: InsertMenuDescriptor,
    isDark: Boolean,
    isArabic: Boolean,
    textColor: Color,
    metaColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 64.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.05f) else Color.White)
            .border(
                width = 1.dp,
                color = item.tint.copy(alpha = if (isDark) 0.28f else 0.22f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true)
            ) { onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("insert_feature_${item.type.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(item.tint.copy(alpha = if (isDark) 0.20f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = item.tint,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isArabic) item.titleAr else item.titleEn,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isArabic) item.subtitleAr else item.subtitleEn,
                fontSize = 10.5.sp,
                color = metaColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 13.sp
            )
        }
    }
}

@Composable
fun TableEditorDialog(
    initialTable: MarkdownTableData?,
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    onDismiss: () -> Unit,
    onConfirmTable: (List<List<String>>) -> Unit,
    onDeleteTable: (() -> Unit)? = null
) {
    val gridRows = remember(initialTable) {
        mutableStateListOf<MutableList<String>>().apply {
            if (initialTable != null && initialTable.rows.isNotEmpty()) {
                val cols = initialTable.colCount.coerceAtLeast(1)
                initialTable.rows.forEach { row ->
                    add(MutableList(cols) { c -> row.getOrElse(c) { "" } })
                }
            } else {
                add(
                    mutableListOf(
                        if (isArabic) "العنوان 1" else "Column 1",
                        if (isArabic) "العنوان 2" else "Column 2",
                        if (isArabic) "العنوان 3" else "Column 3"
                    )
                )
                add(mutableListOf("", "", ""))
                add(mutableListOf("", "", ""))
            }
        }
    }

    val colCount = gridRows.firstOrNull()?.size ?: 2
    val rowCount = gridRows.size

    fun resizeGrid(targetRows: Int, targetCols: Int) {
        val safeRows = targetRows.coerceIn(2, 12)
        val safeCols = targetCols.coerceIn(1, 7)
        while (gridRows.size < safeRows) {
            gridRows.add(MutableList(safeCols) { "" })
        }
        while (gridRows.size > safeRows) {
            gridRows.removeAt(gridRows.lastIndex)
        }
        for (r in gridRows.indices) {
            val row = gridRows[r].toMutableList()
            while (row.size < safeCols) {
                row.add(if (r == 0) (if (isArabic) "عمود ${row.size + 1}" else "Col ${row.size + 1}") else "")
            }
            while (row.size > safeCols) {
                row.removeAt(row.lastIndex)
            }
            gridRows[r] = row
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val backdropInteraction = remember { MutableInteractionSource() }
        val cardInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = backdropInteraction,
                    indication = null,
                    onClick = onDismiss
                )
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.4.dp,
                isOverlaySurface = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null,
                        onClick = {}
                    )
                    .testTag("table_editor_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.TableChart,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (initialTable != null) {
                                    if (isArabic) "تعديل الجدول ($rowCount × $colCount)" else "Edit Table ($rowCount × $colCount)"
                                } else {
                                    if (isArabic) "إنشاء جدول ($rowCount × $colCount)" else "Insert Table ($rowCount × $colCount)"
                                },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isArabic) "إغلاق" else "Close",
                                tint = metaColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DimensionStepperPill(
                            label = if (isArabic) "الصفوف: $rowCount" else "Rows: $rowCount",
                            onMinus = { resizeGrid(rowCount - 1, colCount) },
                            onPlus = { resizeGrid(rowCount + 1, colCount) },
                            canMinus = rowCount > 2,
                            canPlus = rowCount < 12,
                            accentColor = accentColor,
                            textColor = textColor,
                            isDark = isDark
                        )
                        DimensionStepperPill(
                            label = if (isArabic) "الأعمدة: $colCount" else "Cols: $colCount",
                            onMinus = { resizeGrid(rowCount, colCount - 1) },
                            onPlus = { resizeGrid(rowCount, colCount + 1) },
                            canMinus = colCount > 1,
                            canPlus = colCount < 7,
                            accentColor = accentColor,
                            textColor = textColor,
                            isDark = isDark
                        )
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 88.dp, max = 300.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, metaColor.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    ) {
                        val gridMinWidth = maxWidth
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Box(
                                modifier = Modifier.widthIn(min = gridMinWidth),
                                contentAlignment = Alignment.Center
                            ) {
                                Column {
                                    gridRows.forEachIndexed { rIdx, rowCells ->
                                        val isHeader = rIdx == 0
                                        Row(
                                            modifier = Modifier
                                                .height(IntrinsicSize.Max)
                                                .background(
                                                    when {
                                                        isHeader -> accentColor.copy(alpha = if (isDark) 0.24f else 0.14f)
                                                        rIdx % 2 == 1 -> Color.Transparent
                                                        else -> if (isDark) Color.White.copy(alpha = 0.03f) else Color.Black.copy(alpha = 0.025f)
                                                    }
                                                )
                                        ) {
                                            rowCells.forEachIndexed { cIdx, cellValue ->
                                                Box(
                                                    modifier = Modifier
                                                        .width(124.dp)
                                                        .fillMaxHeight()
                                                        .defaultMinSize(minHeight = 44.dp)
                                                        .border(0.6.dp, metaColor.copy(alpha = 0.22f))
                                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    BasicTextField(
                                                        value = cellValue,
                                                        onValueChange = { updated ->
                                                            val updatedRow = gridRows[rIdx].toMutableList()
                                                            updatedRow[cIdx] = updated.replace('\n', ' ')
                                                            gridRows[rIdx] = updatedRow
                                                        },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("table_cell_${rIdx}_$cIdx"),
                                                        textStyle = TextStyle(
                                                            fontFamily = LocalAppFontOption.current.fontFamily,
                                                            fontSynthesis = FontSynthesis.All,
                                                            fontSize = if (isHeader) 13.sp else 12.5.sp,
                                                            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                                            color = if (isHeader) accentColor else textColor
                                                        ),
                                                        cursorBrush = SolidColor(accentColor),
                                                        decorationBox = { inner ->
                                                            Box(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                contentAlignment = Alignment.CenterStart
                                                            ) {
                                                                if (cellValue.isEmpty()) {
                                                                    Text(
                                                                        text = if (isHeader) {
                                                                            if (isArabic) "رأس ${cIdx + 1}" else "Header ${cIdx + 1}"
                                                                        } else {
                                                                            if (isArabic) "بيانات..." else "Value..."
                                                                        },
                                                                        fontSize = 12.sp,
                                                                        color = metaColor.copy(alpha = 0.45f),
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                                inner()
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (initialTable != null && onDeleteTable != null) {
                            FluffyOutlinedButton(
                                onClick = onDeleteTable,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = if (isArabic) "حذف الجدول" else "Delete Table",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isArabic) "حذف" else "Delete",
                                    color = Color(0xFFEF4444),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        FluffyOutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Text(
                                text = if (isArabic) "إلغاء" else "Cancel",
                                color = metaColor,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        FluffyButton(
                            onClick = { onConfirmTable(gridRows.map { it.toList() }) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            accentTint = accentColor,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("table_confirm_button")
                        ) {
                            Text(
                                text = if (initialTable != null) {
                                    if (isArabic) "تحديث الجدول" else "Update Table"
                                } else {
                                    if (isArabic) "إدراج الجدول" else "Insert Table"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DimensionStepperPill(
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    canMinus: Boolean,
    canPlus: Boolean,
    accentColor: Color,
    textColor: Color,
    isDark: Boolean
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (canMinus) accentColor.copy(alpha = 0.16f) else Color.Transparent)
                .clickable(enabled = canMinus, onClick = onMinus),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = "-",
                tint = if (canMinus) accentColor else textColor.copy(alpha = 0.3f),
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (canPlus) accentColor.copy(alpha = 0.16f) else Color.Transparent)
                .clickable(enabled = canPlus, onClick = onPlus),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "+",
                tint = if (canPlus) accentColor else textColor.copy(alpha = 0.3f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
fun StarRatingPickerDialog(
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    initialStars: Int = 4,
    onDismiss: () -> Unit,
    onConfirmStars: (Int) -> Unit
) {
    var selectedStars by remember { mutableIntStateOf(initialStars.coerceIn(1, 5)) }
    val starGold = Color(0xFFF59E0B)
    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = backdropInteraction,
                    indication = null,
                    onClick = onDismiss
                )
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.4.dp,
                isOverlaySurface = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null,
                        onClick = {}
                    )
                    .testTag("star_rating_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = if (isArabic) "تقييم بالنجوم" else "Star Rating",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor
                    )
                    Text(
                        text = if (isArabic) "اختر عدد النجوم قبل الإضافة" else "Select how many stars to insert",
                        fontSize = 12.5.sp,
                        color = metaColor
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (star in 1..5) {
                            val active = star <= selectedStars
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(
                                        if (active) starGold.copy(alpha = if (isDark) 0.18f else 0.14f)
                                        else Color.Transparent
                                    )
                                    .clickable { selectedStars = star }
                                    .testTag("star_rating_option_$star"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (active) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = if (isArabic) "$star نجوم" else "$star stars",
                                    tint = if (active) starGold else metaColor.copy(alpha = 0.55f),
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = RichTextCodec.buildStarRatingSnippet(selectedStars).trim(),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = starGold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FluffyOutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 46.dp)
                        ) {
                            Text(
                                text = if (isArabic) "إلغاء" else "Cancel",
                                color = metaColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        FluffyButton(
                            onClick = { onConfirmStars(selectedStars) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            accentTint = accentColor,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 46.dp)
                                .testTag("star_rating_confirm_btn")
                        ) {
                            Text(
                                text = if (isArabic) "إدراج" else "Insert",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProgressBarPickerDialog(
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    initialPercent: Int = 60,
    onDismiss: () -> Unit,
    onConfirmProgress: (percent: Int, label: String) -> Unit
) {
    var selectedPercent by remember { mutableIntStateOf(initialPercent.coerceIn(0, 100)) }
    var customLabel by remember { mutableStateOf("") }
    val presets = remember { listOf(0, 25, 50, 75, 100) }
    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = backdropInteraction,
                    indication = null,
                    onClick = onDismiss
                )
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.4.dp,
                isOverlaySurface = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null,
                        onClick = {}
                    )
                    .testTag("progress_bar_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isArabic) "شريط التقدم" else "Progress Bar",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor
                    )
                    Text(
                        text = if (isArabic) "حدد نسبة الإنجاز قبل الإضافة" else "Choose progress percentage to insert",
                        fontSize = 12.5.sp,
                        color = metaColor
                    )

                    Text(
                        text = "$selectedPercent%",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        color = accentColor
                    )

                    Slider(
                        value = selectedPercent.toFloat(),
                        onValueChange = { selectedPercent = (it.roundToInt() / 5) * 5 },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = accentColor.copy(alpha = 0.24f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("progress_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { pct ->
                            val isSelected = selectedPercent == pct
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) accentColor
                                        else accentColor.copy(alpha = if (isDark) 0.14f else 0.10f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) accentColor else accentColor.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedPercent = pct }
                                    .testTag("progress_preset_$pct"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$pct%",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else textColor
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customLabel,
                        onValueChange = { if (it.length <= 28) customLabel = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = if (isArabic) "عنوان اختياري (افتراضي: التقدم)" else "Optional label (default: Progress)",
                                fontSize = 12.5.sp,
                                color = metaColor.copy(alpha = 0.7f)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = textColor,
                            unfocusedTextColor = textColor,
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = metaColor.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("progress_label_input")
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = RichTextCodec.buildProgressBarSnippet(selectedPercent, isArabic, customLabel).trim(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FluffyOutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 46.dp)
                        ) {
                            Text(
                                text = if (isArabic) "إلغاء" else "Cancel",
                                color = metaColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        FluffyButton(
                            onClick = { onConfirmProgress(selectedPercent, customLabel) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            accentTint = accentColor,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 46.dp)
                                .testTag("progress_confirm_btn")
                        ) {
                            Text(
                                text = if (isArabic) "إدراج" else "Insert",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusBadgePickerDialog(
    isDark: Boolean,
    isArabic: Boolean,
    accentColor: Color,
    textColor: Color,
    metaColor: Color,
    onDismiss: () -> Unit,
    onConfirmBadge: (emoji: String, label: String) -> Unit
) {
    val presets = RichTextCodec.statusBadgePresets
    var selectedPreset by remember { mutableStateOf(presets.first()) }
    var customStatusLabel by remember { mutableStateOf("") }
    val activeLabel = customStatusLabel.trim().ifBlank {
        if (isArabic) selectedPreset.labelAr else selectedPreset.labelEn
    }
    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = backdropInteraction,
                    indication = null,
                    onClick = onDismiss
                )
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.4.dp,
                isOverlaySurface = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null,
                        onClick = {}
                    )
                    .testTag("status_badge_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isArabic) "شارة الحالة" else "Status Badge",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor
                    )
                    Text(
                        text = if (isArabic) "اختر شارة الحالة قبل الإضافة" else "Choose a status badge to insert",
                        fontSize = 12.5.sp,
                        color = metaColor
                    )

                    presets.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { preset ->
                                val isSelected = selectedPreset.id == preset.id
                                val presetLabel = if (isArabic) preset.labelAr else preset.labelEn
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isSelected) accentColor.copy(alpha = if (isDark) 0.24f else 0.16f)
                                            else if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f)
                                        )
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) accentColor else metaColor.copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { selectedPreset = preset }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("status_badge_option_${preset.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(text = preset.emoji, fontSize = 15.sp)
                                    Text(
                                        text = presetLabel,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = textColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customStatusLabel,
                        onValueChange = { if (it.length <= 28) customStatusLabel = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = if (isArabic) "أو اكتب نص حالة مخصص..." else "Or type custom status...",
                                fontSize = 12.5.sp,
                                color = metaColor.copy(alpha = 0.7f)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = textColor,
                            unfocusedTextColor = textColor,
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = metaColor.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("status_badge_custom_input")
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = RichTextCodec.buildStatusBadgeSnippet(selectedPreset.emoji, activeLabel).trim(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FluffyOutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 46.dp)
                        ) {
                            Text(
                                text = if (isArabic) "إلغاء" else "Cancel",
                                color = metaColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        FluffyButton(
                            onClick = { onConfirmBadge(selectedPreset.emoji, activeLabel) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            accentTint = accentColor,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 46.dp)
                                .testTag("status_badge_confirm_btn")
                        ) {
                            Text(
                                text = if (isArabic) "إدراج" else "Insert",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
