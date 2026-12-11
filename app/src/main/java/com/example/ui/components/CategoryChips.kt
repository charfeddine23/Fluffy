package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FolderTreeHelper
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
import com.example.ui.glass.LiquidGlassPill
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.translateText

data class CategoryOption(
    val id: String,
    val labelAr: String,
    val labelFr: String,
    val labelEn: String,
    val labelTzm: String,
    val icon: ImageVector,
    val tint: GlassTint
)

val defaultCategories = listOf(
    CategoryOption("ALL", "الكل", "Tout", "All", "Akk", Icons.Default.WorkspacePremium, GlassTint.FROST),
    CategoryOption("PINNED", "المثبتة", "Épinglées", "Pinned", "Yettwabḍen", Icons.Default.PushPin, GlassTint.AMBER),
    CategoryOption("FAVORITES", "المفضلة", "Favoris", "Favorites", "Imenyafen", Icons.Default.Favorite, GlassTint.ROSE),
    CategoryOption("TODO", "المهام", "Tâches", "Checklists", "Timahalin", Icons.Default.CheckCircle, GlassTint.CYAN),
    CategoryOption("REMINDERS", "التذكيرات", "Rappels", "Reminders", "Ismektiyen", Icons.Default.NotificationsActive, GlassTint.AMBER),
    CategoryOption("أفكار", "أفكار", "Idées", "Ideas", "Tiktiwin", Icons.Default.Lightbulb, GlassTint.AMETHYST),
    CategoryOption("عمل", "عمل", "Travail", "Work", "Amahil", Icons.Default.Work, GlassTint.CYAN),
    CategoryOption("شخصي", "شخصي", "Personnel", "Personal", "Udmawan", Icons.Default.Person, GlassTint.EMERALD),
    CategoryOption("SMART_OPEN_TASKS", "مهام مفتوحة", "Tâches ouvertes", "Open Tasks", "Timahalin yeldin", Icons.Default.PendingActions, GlassTint.AMBER),
    CategoryOption("SMART_AUDIO", "صوتيات", "Vocaux", "Voice Notes", "Imesliyen", Icons.Default.GraphicEq, GlassTint.ROSE),
    CategoryOption("SMART_IMAGES", "صور", "Photos", "With Photos", "Tugniwin", Icons.Default.Image, GlassTint.CYAN),
    CategoryOption("SMART_LOCAL_HEAVY", "محلي >900 ك.ب", "Local >900 Ko", "Local >900 KB", "Tilifun >900 KB", Icons.Default.CloudOff, GlassTint.AMBER)
)

@Composable
fun CategoryChips(
    isDark: Boolean,
    isArabic: Boolean,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    discoveredTags: List<Pair<String, Int>> = emptyList(),
    folders: List<NoteFolderEntity> = emptyList(),
    folderNotes: List<NoteEntity> = emptyList(),
    selectedFolderId: Long? = null,
    onSelectFolder: ((Long?) -> Unit)? = null,
    onOpenFolderManager: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    // Very small, completely static fog zone at both left and right edges (never moves or resizes)
    val edgeFogDp = 18.dp

    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        // Static micro edge fade mask so scrolling items vanish gently at the 18.dp left & right edges
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val width = size.width
                    if (width > 0f && size.height > 0f) {
                        val edgeFrac = (edgeFogDp.toPx() / width).coerceIn(0.01f, 0.15f)
                        val rightStart = 1f - edgeFrac

                        drawRect(
                            brush = Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    (edgeFrac * 0.35f) to Color.Black.copy(alpha = 0.25f),
                                    (edgeFrac * 0.72f) to Color.Black.copy(alpha = 0.72f),
                                    edgeFrac to Color.Black,
                                    rightStart to Color.Black,
                                    (rightStart + edgeFrac * 0.28f) to Color.Black.copy(alpha = 0.72f),
                                    (rightStart + edgeFrac * 0.65f) to Color.Black.copy(alpha = 0.25f),
                                    1.0f to Color.Transparent
                                )
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
        ) {
            CategoryChipsRow(
                isDark = isDark,
                isArabic = isArabic,
                selectedCategory = selectedCategory,
                onSelectCategory = onSelectCategory,
                discoveredTags = discoveredTags,
                folders = folders,
                folderNotes = folderNotes,
                selectedFolderId = selectedFolderId,
                onSelectFolder = onSelectFolder,
                onOpenFolderManager = onOpenFolderManager,
                includeTestTags = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            )
        }

        // Tiny, static frosted edge mist anchored at the far left and right edges
        Canvas(
            modifier = Modifier.matchParentSize()
        ) {
            val radius = edgeFogDp.toPx()
            val mistCoreColor = if (isDark) Color(0x1E94A3B8) else Color(0x2EFFFFFF)
            val mistMidColor = if (isDark) Color(0x0E38BDF8) else Color(0x18E0F2FE)

            if (radius > 1f) {
                // Static left edge mist
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(mistCoreColor, mistMidColor, Color.Transparent),
                        center = Offset(0f, size.height / 2f),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(0f, size.height / 2f)
                )

                // Static right edge mist
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(mistCoreColor, mistMidColor, Color.Transparent),
                        center = Offset(size.width, size.height / 2f),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(size.width, size.height / 2f)
                )
            }
        }
    }
}

@Composable
private fun CategoryChipsRow(
    isDark: Boolean,
    isArabic: Boolean,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    discoveredTags: List<Pair<String, Int>> = emptyList(),
    folders: List<NoteFolderEntity> = emptyList(),
    folderNotes: List<NoteEntity> = emptyList(),
    selectedFolderId: Long? = null,
    onSelectFolder: ((Long?) -> Unit)? = null,
    onOpenFolderManager: (() -> Unit)? = null,
    includeTestTags: Boolean,
    modifier: Modifier = Modifier
) {
    val showFoldersInline = onSelectFolder != null || onOpenFolderManager != null
    val breadcrumbs = remember(selectedFolderId, folders, showFoldersInline) {
        if (showFoldersInline && selectedFolderId != null && selectedFolderId > 0L) {
            FolderTreeHelper.buildBreadcrumbs(selectedFolderId, folders)
        } else {
            emptyList()
        }
    }
    val visibleChildFolders = remember(selectedFolderId, folders, showFoldersInline) {
        if (!showFoldersInline) emptyList()
        else {
            val parentKey = selectedFolderId?.takeIf { it > 0L }
            folders.filter { it.parentFolderId == parentKey }
        }
    }
    val countsByFolder = remember(folderNotes, folders, showFoldersInline) {
        if (!showFoldersInline) emptyMap()
        else {
            val map = HashMap<Long, Int>()
            folders.forEach { folder ->
                val allowed = FolderTreeHelper.collectDescendantIds(folder.id, folders)
                map[folder.id] = folderNotes.count { it.folderId in allowed }
            }
            map
        }
    }

    Row(
        modifier = modifier.padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val lang = LocalAppLanguage.current
        val baseTextColor = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
        val selectedTextColor = if (isDark) Color.White else Color(0xFF0F172A)

        defaultCategories.forEach { option ->
            val isSelected = selectedCategory.equals(option.id, ignoreCase = true)
            val label = translateText(
                lang,
                ar = option.labelAr,
                fr = option.labelFr,
                en = option.labelEn,
                tzm = option.labelTzm
            )
            val textColor = if (isSelected) selectedTextColor else baseTextColor

            LiquidGlassPill(
                isDark = isDark,
                isSelected = isSelected,
                tint = option.tint,
                onClick = { onSelectCategory(option.id) },
                testTag = if (includeTestTags) "category_chip_${option.id}" else "category_chip_blur_${option.id}",
                modifier = Modifier.padding(vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = option.icon,
                        contentDescription = if (includeTestTags) label else null,
                        tint = if (isSelected) option.tint.accentColor else textColor,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor
                    )
                }
            }

            // Merged Folders strip placed right between Favorites (المفضلة) and Checklists (TODO / المهام)
            if (showFoldersInline && option.id == "FAVORITES") {
                if (breadcrumbs.isNotEmpty() && onSelectFolder != null) {
                    LiquidGlassPill(
                        isDark = isDark,
                        isSelected = false,
                        tint = GlassTint.FROST,
                        onClick = { onSelectFolder(null) },
                        testTag = if (includeTestTags) "folder_chip_all" else "folder_chip_blur_all",
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = GlassTint.CYAN.accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = translateText(lang, ar = "كل المجلدات", fr = "Tous dossiers", en = "All Folders", tzm = "Ikaramen"),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = baseTextColor,
                                maxLines = 1
                            )
                        }
                    }

                    breadcrumbs.forEach { crumb ->
                        val isCurrent = crumb.id == selectedFolderId
                        val crumbColor = if (crumb.colorArgb != 0L) Color(crumb.colorArgb.toInt()) else GlassTint.CYAN.accentColor
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = baseTextColor.copy(alpha = 0.6f),
                            modifier = Modifier.size(14.dp)
                        )
                        LiquidGlassPill(
                            isDark = isDark,
                            isSelected = isCurrent,
                            tint = GlassTint.CYAN,
                            onClick = {
                                onSelectFolder(if (isCurrent) crumb.parentFolderId else crumb.id)
                            },
                            testTag = if (includeTestTags) "folder_chip_${crumb.id}" else "folder_chip_blur_${crumb.id}",
                            modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    tint = if (isCurrent) crumbColor else baseTextColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${crumb.name} (${countsByFolder[crumb.id] ?: 0})",
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrent) selectedTextColor else baseTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (onSelectFolder != null) {
                    visibleChildFolders.forEach { folder ->
                        val isFolderSelected = selectedFolderId == folder.id
                        val folderColor = if (folder.colorArgb != 0L) Color(folder.colorArgb.toInt()) else GlassTint.CYAN.accentColor
                        LiquidGlassPill(
                            isDark = isDark,
                            isSelected = isFolderSelected,
                            tint = GlassTint.CYAN,
                            onClick = {
                                onSelectFolder(if (isFolderSelected) folder.parentFolderId else folder.id)
                            },
                            testTag = if (includeTestTags) "folder_chip_${folder.id}" else "folder_chip_blur_${folder.id}",
                            modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = if (includeTestTags) folder.name else null,
                                    tint = folderColor,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = "${folder.name} (${countsByFolder[folder.id] ?: 0})",
                                    fontSize = 13.sp,
                                    fontWeight = if (isFolderSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isFolderSelected) selectedTextColor else baseTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (folders.isNotEmpty() && (selectedFolderId == null || selectedFolderId == -1L)) {
                        val unfiledSelected = selectedFolderId == -1L
                        val unfiledCount = folderNotes.count { it.folderId == null }
                        LiquidGlassPill(
                            isDark = isDark,
                            isSelected = unfiledSelected,
                            tint = GlassTint.FROST,
                            onClick = { onSelectFolder(if (unfiledSelected) null else -1L) },
                            testTag = if (includeTestTags) "folder_chip_unfiled" else "folder_chip_blur_unfiled",
                            modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = if (unfiledSelected) GlassTint.FROST.accentColor else baseTextColor,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = "${translateText(lang, ar = "بدون مجلد", fr = "Sans dossier", en = "Unfiled", tzm = "War akaram")} ($unfiledCount)",
                                    fontSize = 13.sp,
                                    fontWeight = if (unfiledSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (unfiledSelected) selectedTextColor else baseTextColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (onOpenFolderManager != null) {
                    val foldersLabel = if (folders.isEmpty()) {
                        translateText(lang, ar = "المجلدات", fr = "Dossiers", en = "Folders", tzm = "Ikaramen")
                    } else {
                        translateText(lang, ar = "إدارة المجلدات", fr = "Gérer", en = "Folders", tzm = "Ikaramen")
                    }
                    LiquidGlassPill(
                        isDark = isDark,
                        isSelected = false,
                        tint = GlassTint.AMBER,
                        onClick = onOpenFolderManager,
                        testTag = if (includeTestTags) "folder_manage_button" else "folder_manage_blur_button",
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = if (includeTestTags) foldersLabel else null,
                                tint = GlassTint.AMBER.accentColor,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = foldersLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = baseTextColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        discoveredTags.take(15).forEach { (tagName, count) ->
            val tagFilterId = "TAG:$tagName"
            val isSelected = selectedCategory.equals(tagFilterId, ignoreCase = true)
            val textColor = if (isSelected) {
                if (isDark) Color.White else Color(0xFF0F172A)
            } else {
                if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
            }

            LiquidGlassPill(
                isDark = isDark,
                isSelected = isSelected,
                tint = GlassTint.AMETHYST,
                onClick = {
                    if (isSelected) onSelectCategory("ALL") else onSelectCategory(tagFilterId)
                },
                testTag = if (includeTestTags) "category_chip_tag_$tagName" else "category_chip_blur_tag_$tagName",
                modifier = Modifier.padding(vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tag,
                        contentDescription = if (includeTestTags) "#$tagName" else null,
                        tint = if (isSelected) GlassTint.AMETHYST.accentColor else textColor,
                        modifier = Modifier.padding(end = 1.dp)
                    )
                    Text(
                        text = "$tagName ($count)",
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor
                    )
                }
            }
        }
    }
}
