package com.charfeddine.fluffy.scanner.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.utils.AppLockSuppression
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.charfeddine.fluffy.scanner.data.model.CompressionQuality
import com.charfeddine.fluffy.scanner.ui.theme.ScannerDarkLiquidBackdrop
import com.charfeddine.fluffy.scanner.ui.theme.ScannerGlassPalette
import com.charfeddine.fluffy.scanner.ui.theme.iosLiquidGlass
import com.example.ui.glass.FluffyButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class PdfToolActionState(
    val label: String,
    val enabled: Boolean,
    val testTag: String
)

internal fun resolvePdfToolActionState(
    activeTool: Int,
    isArabic: Boolean,
    mergeCount: Int,
    totalMergePages: Int,
    hasSplitFile: Boolean,
    splitPages: Int,
    hasCompressFile: Boolean,
    compressQuality: CompressionQuality,
    hasProtectFile: Boolean,
    hasProtectPassword: Boolean,
    editCount: Int,
    totalEditPages: Int
): PdfToolActionState {
    return when (activeTool) {
        0 -> {
            val ready = mergeCount >= 2
            val label = if (isArabic) {
                if (ready) {
                    if (totalMergePages > 0) "دمج $mergeCount ملفات ($totalMergePages صفحة)"
                    else "دمج $mergeCount ملفات"
                } else {
                    "اختر ملفين على الأقل للدمج"
                }
            } else {
                if (ready) {
                    if (totalMergePages > 0) "Merge $mergeCount PDFs ($totalMergePages pages)"
                    else "Merge $mergeCount PDFs"
                } else {
                    "Select 2+ PDFs to Merge"
                }
            }
            PdfToolActionState(label = label, enabled = ready, testTag = "pdf_tool_merge_action")
        }

        1 -> {
            val label = if (isArabic) {
                if (!hasSplitFile) "اختر ملف PDF للتقسيم"
                else if (splitPages > 0) "تقسيم $splitPages صفحة إلى ملفات PDF"
                else "تقسيم إلى صفحات منفصلة"
            } else {
                if (!hasSplitFile) "Select PDF to Split"
                else if (splitPages > 0) "Split $splitPages Pages into PDFs"
                else "Split Into Separate PDFs"
            }
            PdfToolActionState(label = label, enabled = hasSplitFile, testTag = "pdf_tool_split_action")
        }

        2 -> {
            val label = if (isArabic) {
                if (!hasCompressFile) "اختر ملف PDF للضغط"
                else "ضغط وحفظ (${compressQuality.labelAr})"
            } else {
                if (!hasCompressFile) "Select PDF to Compress"
                else "Compress & Save (${compressQuality.labelEn})"
            }
            PdfToolActionState(label = label, enabled = hasCompressFile, testTag = "pdf_tool_compress_action")
        }

        3 -> {
            val ready = hasProtectFile && hasProtectPassword
            val label = if (isArabic) {
                when {
                    !hasProtectFile -> "اختر ملف PDF للحماية"
                    !hasProtectPassword -> "أدخل كلمة مرور للتشفير"
                    else -> "تشفير وحفظ الملف المحمي"
                }
            } else {
                when {
                    !hasProtectFile -> "Select PDF to Protect"
                    !hasProtectPassword -> "Enter Password to Protect"
                    else -> "Protect & Save PDF"
                }
            }
            PdfToolActionState(label = label, enabled = ready, testTag = "pdf_tool_protect_action")
        }

        else -> {
            val ready = editCount > 0
            val label = if (isArabic) {
                if (ready) {
                    if (totalEditPages > 0) "فتح في المحرر ($editCount ملف • $totalEditPages صفحة)"
                    else "فتح في المحرر ($editCount ملف)"
                } else {
                    "اختر ملف PDF للتعديل"
                }
            } else {
                if (ready) {
                    if (totalEditPages > 0) "Open in Editor ($editCount PDF • $totalEditPages pages)"
                    else "Open in Editor ($editCount PDF)"
                } else {
                    "Select PDF(s) to Edit"
                }
            }
            PdfToolActionState(label = label, enabled = ready, testTag = "pdf_tool_edit_action")
        }
    }
}

private data class PdfToolChipDescriptor(
    val index: Int,
    val labelAr: String,
    val labelEn: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun PdfToolsSheet(
    visible: Boolean,
    isArabic: Boolean,
    onMergePdfs: (List<Uri>, String) -> Unit,
    onSplitPdf: (Uri, String) -> Unit,
    onCompressPdf: (Uri, CompressionQuality, String) -> Unit,
    onProtectPdf: (Uri, String, String) -> Unit,
    onEditPdf: (List<Uri>) -> Unit = {},
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(220)) +
            slideInVertically(animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f)) { it / 10 },
        exit = fadeOut(animationSpec = tween(180)) +
            slideOutVertically(animationSpec = tween(180)) { it / 12 }
    ) {
        BackHandler(enabled = visible) { onDismiss() }

        val context = LocalContext.current
        var activeTool by remember { mutableIntStateOf(0) } // 0=Merge, 1=Split, 2=Compress, 3=Protect, 4=Edit

        var mergeUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
        var mergeTitle by remember { mutableStateOf("") }

        var splitUri by remember { mutableStateOf<Uri?>(null) }
        var splitPrefix by remember { mutableStateOf("") }

        var compressUri by remember { mutableStateOf<Uri?>(null) }
        var selectedQuality by remember { mutableStateOf(CompressionQuality.MEDIUM) }
        var compressTitle by remember { mutableStateOf("") }

        var protectUri by remember { mutableStateOf<Uri?>(null) }
        var protectPassword by remember { mutableStateOf("") }
        var showPassword by remember { mutableStateOf(false) }
        var protectTitle by remember { mutableStateOf("") }

        var editUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

        val metadataCache = remember { mutableStateMapOf<String, PdfUriMetadata>() }

        val allActiveUris = remember(mergeUris, splitUri, compressUri, protectUri, editUris) {
            buildList {
                addAll(mergeUris)
                splitUri?.let { add(it) }
                compressUri?.let { add(it) }
                protectUri?.let { add(it) }
                addAll(editUris)
            }.distinctBy { it.toString() }
        }

        LaunchedEffect(allActiveUris) {
            allActiveUris.forEach { uri ->
                val key = uri.toString()
                if (!metadataCache.containsKey(key)) {
                    val loaded = withContext(Dispatchers.IO) {
                        readPdfUriMetadata(context, uri)
                    }
                    metadataCache[key] = loaded
                }
            }
        }

        val multiPdfPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            if (uris.isNotEmpty()) {
                if (activeTool == 4) {
                    editUris = (editUris + uris).distinctBy { it.toString() }
                } else {
                    mergeUris = (mergeUris + uris).distinctBy { it.toString() }
                }
            }
        }

        val singlePdfPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                when (activeTool) {
                    1 -> splitUri = uri
                    2 -> compressUri = uri
                    3 -> protectUri = uri
                }
            }
        }

        val cyanGlow = ScannerGlassPalette.CyanGlow
        val violetGlow = ScannerGlassPalette.VioletGlow
        val emeraldGlow = ScannerGlassPalette.EmeraldGlow
        val amberGlow = ScannerGlassPalette.AmberGlow
        val roseGlow = ScannerGlassPalette.RoseGlow

        val tools = remember(cyanGlow, violetGlow, emeraldGlow, amberGlow, roseGlow) {
            listOf(
                PdfToolChipDescriptor(0, "دمج", "Merge", Icons.Default.MergeType, cyanGlow),
                PdfToolChipDescriptor(1, "تقسيم", "Split", Icons.AutoMirrored.Filled.CallSplit, violetGlow),
                PdfToolChipDescriptor(2, "ضغط", "Compress", Icons.Default.Compress, emeraldGlow),
                PdfToolChipDescriptor(3, "حماية", "Protect", Icons.Default.Lock, amberGlow),
                PdfToolChipDescriptor(4, "تعديل", "Edit", Icons.Default.Edit, roseGlow)
            )
        }

        val activeDescriptor = tools[activeTool.coerceIn(0, 4)]
        val hasCurrentSelection = when (activeTool) {
            0 -> mergeUris.isNotEmpty() || mergeTitle.isNotBlank()
            1 -> splitUri != null || splitPrefix.isNotBlank()
            2 -> compressUri != null || compressTitle.isNotBlank()
            3 -> protectUri != null || protectPassword.isNotBlank() || protectTitle.isNotBlank()
            else -> editUris.isNotEmpty()
        }

        fun clearActiveWorkspace() {
            when (activeTool) {
                0 -> {
                    mergeUris = emptyList()
                    mergeTitle = ""
                }
                1 -> {
                    splitUri = null
                    splitPrefix = ""
                }
                2 -> {
                    compressUri = null
                    compressTitle = ""
                }
                3 -> {
                    protectUri = null
                    protectPassword = ""
                    protectTitle = ""
                }
                else -> editUris = emptyList()
            }
        }

        val textFieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = activeDescriptor.accent,
            unfocusedBorderColor = ScannerGlassPalette.SubtleStroke,
            focusedContainerColor = ScannerGlassPalette.InputContainer,
            unfocusedContainerColor = ScannerGlassPalette.InputContainer.copy(alpha = 0.78f),
            focusedTextColor = ScannerGlassPalette.TextPrimary,
            unfocusedTextColor = ScannerGlassPalette.TextPrimary,
            focusedLabelColor = activeDescriptor.accent,
            unfocusedLabelColor = ScannerGlassPalette.TextSecondary,
            cursorColor = activeDescriptor.accent
        )

        ScannerDarkLiquidBackdrop(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeDescriptor.accent.copy(alpha = 0.15f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.78f, size.height * 0.12f),
                        radius = size.width * 0.72f
                    )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .imePadding()
            ) {
                // 1. Floating Top Navigation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("pdf_tools_close_btn")
                                .iosLiquidGlass(shape = CircleShape, glowAccent = false, fillAlpha = 0.76f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true)
                                ) { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isArabic) "رجوع" else "Back",
                                tint = ScannerGlassPalette.TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isArabic) "استوديو أدوات PDF" else "PDF Utility Studio",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ScannerGlassPalette.TextPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(activeDescriptor.accent)
                                )
                                Text(
                                    text = if (isArabic) "معالجة محلية فائقة السرعة" else "100% On-Device PDF Engine",
                                    fontSize = 11.5.sp,
                                    color = ScannerGlassPalette.TextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = hasCurrentSelection) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pdf_tools_reset_btn")
                                .iosLiquidGlass(shape = CircleShape, glowAccent = false, fillAlpha = 0.72f)
                                .clickable { clearActiveWorkspace() }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isArabic) "مسح" else "Reset",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ScannerGlassPalette.TextSecondary
                            )
                        }
                    }
                }

                // 2. Compact Horizontal Pill Tool Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tools.forEach { tool ->
                        PdfToolSwitcherPill(
                            tool = tool,
                            selected = activeTool == tool.index,
                            isArabic = isArabic,
                            onClick = { activeTool = tool.index }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 3. Focused Active Tool Workspace
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AnimatedContent(
                        targetState = activeTool,
                        transitionSpec = {
                            (fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 20 }) togetherWith
                                (fadeOut(tween(130)) + slideOutVertically(tween(130)) { -it / 24 })
                        },
                        label = "pdf_tool_workspace"
                    ) { toolIndex ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            when (toolIndex) {
                                0 -> MergeWorkspaceSection(
                                    isArabic = isArabic,
                                    mergeUris = mergeUris,
                                    metadataCache = metadataCache,
                                    outputTitle = mergeTitle,
                                    textFieldColors = textFieldColors,
                                    onPickFiles = {
                                        AppLockSuppression.markExternalSystemFlow()
                                        multiPdfPicker.launch(arrayOf("application/pdf"))
                                    },
                                    onMoveUp = { idx ->
                                        if (idx > 0) {
                                            val copy = mergeUris.toMutableList()
                                            val item = copy.removeAt(idx)
                                            copy.add(idx - 1, item)
                                            mergeUris = copy
                                        }
                                    },
                                    onMoveDown = { idx ->
                                        if (idx < mergeUris.lastIndex) {
                                            val copy = mergeUris.toMutableList()
                                            val item = copy.removeAt(idx)
                                            copy.add(idx + 1, item)
                                            mergeUris = copy
                                        }
                                    },
                                    onRemove = { idx ->
                                        mergeUris = mergeUris.toMutableList().apply { removeAt(idx) }
                                    },
                                    onOutputTitleChange = { mergeTitle = it }
                                )

                                1 -> SplitWorkspaceSection(
                                    isArabic = isArabic,
                                    splitUri = splitUri,
                                    meta = splitUri?.let { metadataCache[it.toString()] },
                                    outputTitle = splitPrefix,
                                    textFieldColors = textFieldColors,
                                    onPickFile = {
                                        AppLockSuppression.markExternalSystemFlow()
                                        singlePdfPicker.launch(arrayOf("application/pdf"))
                                    },
                                    onOutputTitleChange = { splitPrefix = it }
                                )

                                2 -> CompressWorkspaceSection(
                                    isArabic = isArabic,
                                    compressUri = compressUri,
                                    meta = compressUri?.let { metadataCache[it.toString()] },
                                    selectedQuality = selectedQuality,
                                    outputTitle = compressTitle,
                                    textFieldColors = textFieldColors,
                                    onPickFile = {
                                        AppLockSuppression.markExternalSystemFlow()
                                        singlePdfPicker.launch(arrayOf("application/pdf"))
                                    },
                                    onSelectQuality = { selectedQuality = it },
                                    onOutputTitleChange = { compressTitle = it }
                                )

                                3 -> ProtectWorkspaceSection(
                                    isArabic = isArabic,
                                    protectUri = protectUri,
                                    meta = protectUri?.let { metadataCache[it.toString()] },
                                    password = protectPassword,
                                    showPassword = showPassword,
                                    outputTitle = protectTitle,
                                    textFieldColors = textFieldColors,
                                    onPickFile = {
                                        AppLockSuppression.markExternalSystemFlow()
                                        singlePdfPicker.launch(arrayOf("application/pdf"))
                                    },
                                    onPasswordChange = { protectPassword = it },
                                    onTogglePasswordVisibility = { showPassword = !showPassword },
                                    onOutputTitleChange = { protectTitle = it }
                                )

                                else -> EditPdfWorkspaceSection(
                                    isArabic = isArabic,
                                    editUris = editUris,
                                    metadataCache = metadataCache,
                                    onPickFiles = {
                                        AppLockSuppression.markExternalSystemFlow()
                                        multiPdfPicker.launch(arrayOf("application/pdf"))
                                    },
                                    onRemove = { idx ->
                                        editUris = editUris.toMutableList().apply { removeAt(idx) }
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // 4. Unified Bottom Liquid Glass Action Bar
                val totalMergePages = mergeUris.sumOf { metadataCache[it.toString()]?.pageCount ?: 0 }
                val splitPages = splitUri?.let { metadataCache[it.toString()]?.pageCount ?: 0 } ?: 0
                val totalEditPages = editUris.sumOf { metadataCache[it.toString()]?.pageCount ?: 0 }

                val actionState = resolvePdfToolActionState(
                    activeTool = activeTool,
                    isArabic = isArabic,
                    mergeCount = mergeUris.size,
                    totalMergePages = totalMergePages,
                    hasSplitFile = splitUri != null,
                    splitPages = splitPages,
                    hasCompressFile = compressUri != null,
                    compressQuality = selectedQuality,
                    hasProtectFile = protectUri != null,
                    hasProtectPassword = protectPassword.isNotBlank(),
                    editCount = editUris.size,
                    totalEditPages = totalEditPages
                )

                val buttonTextColor = ScannerGlassPalette.contrastOn(activeDescriptor.accent)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .iosLiquidGlass(
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                            glowAccent = actionState.enabled,
                            fillAlpha = 0.88f
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = activeDescriptor.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (activeTool == 4) {
                                if (isArabic) "يفتح الصفحات داخل محرر الماسح الضوئي" else "Opens pages in Doc Scanner Editor"
                            } else {
                                if (isArabic) "الحفظ التلقائي: Downloads/FluffyScans" else "Saves to Downloads/FluffyScans"
                            },
                            fontSize = 11.5.sp,
                            color = ScannerGlassPalette.TextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    FluffyButton(
                        onClick = {
                            when (activeTool) {
                                0 -> {
                                    onMergePdfs(mergeUris, mergeTitle)
                                    onDismiss()
                                }
                                1 -> splitUri?.let {
                                    onSplitPdf(it, splitPrefix)
                                    onDismiss()
                                }
                                2 -> compressUri?.let {
                                    onCompressPdf(it, selectedQuality, compressTitle)
                                    onDismiss()
                                }
                                3 -> protectUri?.let {
                                    onProtectPdf(it, protectPassword, protectTitle)
                                    onDismiss()
                                }
                                else -> if (editUris.isNotEmpty()) {
                                    onEditPdf(editUris)
                                    onDismiss()
                                }
                            }
                        },
                        enabled = actionState.enabled,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = activeDescriptor.accent,
                            disabledContainerColor = ScannerGlassPalette.SubtleChipBg,
                            contentColor = buttonTextColor,
                            disabledContentColor = ScannerGlassPalette.TextSecondary.copy(alpha = 0.65f)
                        ),
                        accentTint = activeDescriptor.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag(actionState.testTag)
                    ) {
                        val fg = buttonTextColor
                        Icon(
                            imageVector = activeDescriptor.icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = actionState.label,
                            color = fg,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfToolSwitcherPill(
    tool: PdfToolChipDescriptor,
    selected: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val label = if (isArabic) tool.labelAr else tool.labelEn
    Row(
        modifier = Modifier
            .height(42.dp)
            .minimumInteractiveComponentSize()
            .testTag("pdf_tool_tab_${tool.index}")
            .iosLiquidGlass(
                shape = CircleShape,
                glowAccent = selected,
                fillAlpha = if (selected) 0.88f else 0.48f
            )
            .then(
                if (selected) {
                    Modifier
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    tool.accent.copy(alpha = 0.24f),
                                    tool.accent.copy(alpha = 0.08f)
                                )
                            ),
                            shape = CircleShape
                        )
                        .border(1.dp, tool.accent.copy(alpha = 0.62f), CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true)
            ) { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = tool.icon,
            contentDescription = label,
            tint = if (selected) tool.accent else tool.accent.copy(alpha = 0.78f),
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) ScannerGlassPalette.TextPrimary else ScannerGlassPalette.TextSecondary,
            maxLines = 1
        )
    }
}
