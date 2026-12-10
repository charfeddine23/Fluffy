package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.FolderTreeHelper
import com.example.data.model.GlassTint
import com.example.data.model.NoteEntity
import com.example.data.model.NoteFolderEntity
import com.example.data.model.PremiumPolicy
import com.example.ui.glass.LiquidGlassCard
import com.example.ui.glass.adaptiveGlassButtonSurface
import com.example.ui.theme.LocalAppThemePreset
import com.example.ui.theme.tr

private val FOLDER_COLOR_SWATCHES: List<Long> = listOf(
    0xFF38BDF8L,
    0xFF8B5CF6L,
    0xFF10B981L,
    0xFFF59E0BL,
    0xFFEC4899L,
    0xFF6366F1L
)

@Composable
fun FolderBreadcrumbStrip(
    folders: List<NoteFolderEntity>,
    notes: List<NoteEntity>,
    selectedFolderId: Long?,
    isDark: Boolean,
    onSelectFolder: (Long?) -> Unit,
    onOpenFolderManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalAppThemePreset.current
    val breadcrumbs = remember(selectedFolderId, folders) {
        if (selectedFolderId != null && selectedFolderId > 0L) {
            FolderTreeHelper.buildBreadcrumbs(selectedFolderId, folders)
        } else {
            emptyList()
        }
    }
    val visibleChildFolders = remember(selectedFolderId, folders) {
        val parentKey = selectedFolderId?.takeIf { it > 0L }
        folders.filter { it.parentFolderId == parentKey }
    }
    val countsByFolder = remember(notes, folders) {
        val map = HashMap<Long, Int>()
        folders.forEach { folder ->
            val allowed = FolderTreeHelper.collectDescendantIds(folder.id, folders)
            map[folder.id] = notes.count { it.folderId in allowed }
        }
        map
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("folder_breadcrumb_strip"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (breadcrumbs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = tr("كل المجلدات", "Tous", "All Folders", "Kullec"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = preset.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSelectFolder(null) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                breadcrumbs.forEach { crumb ->
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = preset.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    val isCurrent = crumb.id == selectedFolderId
                    Text(
                        text = crumb.name,
                        fontSize = 11.5.sp,
                        fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isCurrent) preset.onBackground else preset.primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onSelectFolder(crumb.id) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FolderChip(
                label = tr("الكل", "Tous", "All", "Kullec"),
                count = notes.size,
                accentColor = preset.primary,
                selected = selectedFolderId == null,
                isDark = isDark,
                icon = Icons.Default.FolderOpen,
                testTag = "folder_chip_all",
                onClick = { onSelectFolder(null) }
            )

            if (folders.isNotEmpty()) {
                val unfiledCount = notes.count { it.folderId == null }
                FolderChip(
                    label = tr("بدون مجلد", "Sans dossier", "Unfiled", "War akaram"),
                    count = unfiledCount,
                    accentColor = preset.onSurfaceVariant,
                    selected = selectedFolderId == -1L,
                    isDark = isDark,
                    icon = Icons.Default.Folder,
                    testTag = "folder_chip_unfiled",
                    onClick = { onSelectFolder(if (selectedFolderId == -1L) null else -1L) }
                )
            }

            visibleChildFolders.forEach { folder ->
                val chipColor = if (folder.colorArgb != 0L) Color(folder.colorArgb.toInt()) else preset.primary
                FolderChip(
                    label = folder.name,
                    count = countsByFolder[folder.id] ?: 0,
                    accentColor = chipColor,
                    selected = selectedFolderId == folder.id,
                    isDark = isDark,
                    icon = Icons.Default.Folder,
                    testTag = "folder_chip_${folder.id}",
                    onClick = {
                        onSelectFolder(if (selectedFolderId == folder.id) folder.parentFolderId else folder.id)
                    }
                )
            }

            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 34.dp)
                    .adaptiveGlassButtonSurface(
                        shape = CircleShape,
                        isDark = isDark,
                        accentTint = preset.primary,
                        fallbackBackground = preset.primary.copy(alpha = 0.14f)
                    )
                    .clickable(onClick = onOpenFolderManager)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("folder_manage_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CreateNewFolder,
                    contentDescription = tr("إدارة المجلدات", "Gérer les dossiers", "Manage Folders", "Sefrek ikaramen"),
                    tint = preset.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (folders.isEmpty()) tr("مجلد جديد", "Dossier", "Folders", "Ikaramen") else tr("المجلدات", "Dossiers", "Manage", "Ikaramen"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = preset.primary
                )
            }
        }
    }
}

@Composable
private fun FolderChip(
    label: String,
    count: Int,
    accentColor: Color,
    selected: Boolean,
    isDark: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val preset = LocalAppThemePreset.current
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 34.dp)
            .clip(CircleShape)
            .background(
                if (selected) accentColor.copy(alpha = if (isDark) 0.28f else 0.18f)
                else preset.surface.copy(alpha = if (isDark) 0.45f else 0.72f)
            )
            .border(
                width = if (selected) 1.4.dp else 0.9.dp,
                color = if (selected) accentColor else preset.onSurfaceVariant.copy(alpha = 0.35f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accentColor else preset.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = "$label ($count)",
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) preset.onSurface else preset.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FolderManagerAndPickerDialog(
    visible: Boolean,
    folders: List<NoteFolderEntity>,
    currentFolderId: Long?,
    isPickerMode: Boolean,
    isDark: Boolean,
    isPremium: Boolean = false,
    onRequestPremiumUpgrade: () -> Unit = {},
    onDismiss: () -> Unit,
    onCreateFolder: (name: String, parentFolderId: Long?, colorArgb: Long) -> Unit,
    onRenameFolder: (NoteFolderEntity, String, Long) -> Unit,
    onDeleteFolder: (NoteFolderEntity) -> Unit,
    onSelectTargetFolder: ((Long?) -> Unit)? = null
) {
    if (!visible) return
    val preset = LocalAppThemePreset.current

    var newFolderName by remember { mutableStateOf("") }
    var newParentId by remember { mutableStateOf<Long?>(null) }
    var newColorArgb by remember { mutableLongStateOf(FOLDER_COLOR_SWATCHES.first()) }
    var folderToEdit by remember { mutableStateOf<NoteFolderEntity?>(null) }
    var editName by remember { mutableStateOf("") }
    var folderToDelete by remember { mutableStateOf<NoteFolderEntity?>(null) }

    // Flatten folder tree with depth for clean nested indentation
    val flattenedTree = remember(folders) {
        val childrenByParent = folders.groupBy { it.parentFolderId }
        val ordered = mutableListOf<Pair<NoteFolderEntity, Int>>()
        val visited = HashSet<Long>()
        fun walk(parentId: Long?, depth: Int) {
            childrenByParent[parentId].orEmpty().forEach { folder ->
                if (visited.add(folder.id)) {
                    ordered.add(folder to depth.coerceAtMost(4))
                    walk(folder.id, depth + 1)
                }
            }
        }
        walk(null, 0)
        // Append any disconnected leftovers safely
        folders.forEach { if (it.id !in visited) ordered.add(it to 0) }
        ordered
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
        ) {
            LiquidGlassCard(
                isDark = isDark,
                tint = GlassTint.FROST,
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.5.dp,
                isOverlaySurface = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("folder_manager_dialog")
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isPickerMode) Icons.Default.DriveFileMove else Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = preset.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = if (isPickerMode) {
                                    tr("اختر المجلد", "Choisir un dossier", "Move to Folder", "Fren akaram")
                                } else {
                                    tr("المجلدات المتداخلة", "Dossiers imbriqués", "Nested Folders", "Ikaramen")
                                },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = preset.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isPremium) Color(0xFFF59E0B).copy(alpha = 0.22f)
                                        else preset.primary.copy(alpha = 0.14f)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (isPremium) "∞ 👑" else "${folders.size}/${PremiumPolicy.FREE_MAX_FOLDERS}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPremium) Color(0xFFF59E0B) else preset.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Close, tr("إغلاق", "Fermer", "Close", "Mdel"), tint = preset.onSurface)
                        }
                    }

                    // Quick Create Folder Box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(preset.surfaceVariant.copy(alpha = if (isDark) 0.45f else 0.55f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newFolderName,
                                onValueChange = { newFolderName = it },
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        text = if (newParentId == null) {
                                            tr("اسم المجلد الجديد...", "Nouveau dossier...", "New folder name...", "Isem n ukaram...")
                                        } else {
                                            val pName = folders.firstOrNull { it.id == newParentId }?.name.orEmpty()
                                            tr("مجلد فرعي داخل $pName...", "Sous-dossier dans $pName...", "Subfolder in $pName...", "Daxel n $pName...")
                                        },
                                        fontSize = 12.5.sp
                                    )
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = preset.primary,
                                    unfocusedBorderColor = preset.onSurfaceVariant.copy(alpha = 0.4f),
                                    focusedTextColor = preset.onSurface,
                                    unfocusedTextColor = preset.onSurface
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("folder_new_name_input")
                            )
                            Button(
                                onClick = {
                                    if (!PremiumPolicy.canCreateFolder(isPremium, folders.size, newParentId)) {
                                        onRequestPremiumUpgrade()
                                    } else if (newFolderName.isNotBlank()) {
                                        onCreateFolder(newFolderName, newParentId, newColorArgb)
                                        newFolderName = ""
                                    }
                                },
                                enabled = newFolderName.isNotBlank() || (!isPremium && folders.size >= PremiumPolicy.FREE_MAX_FOLDERS),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (!PremiumPolicy.canCreateFolder(isPremium, folders.size, newParentId)) {
                                        Color(0xFFF59E0B)
                                    } else {
                                        preset.primary
                                    }
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("folder_create_confirm_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FOLDER_COLOR_SWATCHES.forEach { argb ->
                                    val c = Color(argb.toInt())
                                    val selected = newColorArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (selected) 2.5.dp else 0.dp,
                                                color = if (selected) preset.onSurface else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable { newColorArgb = argb }
                                    )
                                }
                            }
                            if (newParentId != null) {
                                TextButton(onClick = { newParentId = null }) {
                                    Text(
                                        text = tr("إلغاء الفرعي", "Racine", "Root level", "Aẓar"),
                                        fontSize = 11.sp,
                                        color = preset.primary
                                    )
                                }
                            }
                        }

                        if (!isPremium && folders.size >= PremiumPolicy.FREE_MAX_FOLDERS) {
                            Text(
                                text = tr(
                                    "وصلت للحد المجاني (${PremiumPolicy.FREE_MAX_FOLDERS} مجلدات) — اضغط للترقية إلى مجلدات متداخلة بلا حدود 👑",
                                    "Limite gratuite atteinte (${PremiumPolicy.FREE_MAX_FOLDERS}) — Passer à Premium 👑",
                                    "Free limit reached (${PremiumPolicy.FREE_MAX_FOLDERS} folders) — Upgrade for unlimited nested folders 👑",
                                    "Tewweḍeḍ ɣer tilist (${PremiumPolicy.FREE_MAX_FOLDERS}) — Sermed Premium 👑"
                                ),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFF59E0B),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onRequestPremiumUpgrade() }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }

                    // Folder List
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isPickerMode && onSelectTargetFolder != null) {
                            item(key = "root_none") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (currentFolderId == null) preset.primary.copy(alpha = 0.16f)
                                            else Color.Transparent
                                        )
                                        .clickable {
                                            onSelectTargetFolder(null)
                                            onDismiss()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("folder_pick_none"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.FolderOpen, null, tint = preset.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = tr("بدون مجلد (الرئيسية)", "Aucun dossier (Racine)", "No Folder (Home Root)", "War akaram"),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = preset.onSurface
                                        )
                                    }
                                    if (currentFolderId == null) {
                                        Icon(Icons.Default.Check, null, tint = preset.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        items(flattenedTree, key = { it.first.id }) { (folder, depth) ->
                            val tintColor = if (folder.colorArgb != 0L) Color(folder.colorArgb.toInt()) else preset.primary
                            val isSelected = isPickerMode && currentFolderId == folder.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .padding(start = (depth * 16).dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) tintColor.copy(alpha = 0.20f)
                                        else preset.surface.copy(alpha = if (isDark) 0.35f else 0.55f)
                                    )
                                    .border(
                                        width = if (isSelected) 1.3.dp else 0.7.dp,
                                        color = if (isSelected) tintColor else preset.onSurfaceVariant.copy(alpha = 0.24f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        if (isPickerMode && onSelectTargetFolder != null) {
                                            onSelectTargetFolder(folder.id)
                                            onDismiss()
                                        } else {
                                            onSelectTargetFolder?.invoke(folder.id)
                                            onDismiss()
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("folder_row_${folder.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (depth > 0) {
                                    Icon(
                                        imageVector = Icons.Default.SubdirectoryArrowRight,
                                        contentDescription = null,
                                        tint = preset.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = tintColor,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = folder.name,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = preset.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        if (PremiumPolicy.canCreateSubfolder(isPremium)) {
                                            newParentId = folder.id
                                        } else {
                                            onRequestPremiumUpgrade()
                                        }
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CreateNewFolder,
                                        contentDescription = tr("مجلد فرعي", "Sous-dossier", "Add subfolder", "Rnu daw-akaram"),
                                        tint = if (PremiumPolicy.canCreateSubfolder(isPremium)) preset.primary else Color(0xFFF59E0B),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        folderToEdit = folder
                                        editName = folder.name
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = tr("تعديل الاسم", "Renommer", "Rename", "Beddel isem"),
                                        tint = preset.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { folderToDelete = folder },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = tr("حذف", "Supprimer", "Delete", "Kkes"),
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }

                        if (flattenedTree.isEmpty()) {
                            item(key = "folders_empty") {
                                Text(
                                    text = tr(
                                        "أنشئ أول مجلد لتنظيم ملاحظاتك في مساحات عمل مرتبة",
                                        "Créez votre premier dossier pour organiser vos notes",
                                        "Create your first folder to organize notes cleanly",
                                        "Xdem akaram-ik amenzu i usuddes n tira"
                                    ),
                                    fontSize = 12.5.sp,
                                    color = preset.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    folderToEdit?.let { target ->
        AlertDialog(
            onDismissRequest = { folderToEdit = null },
            title = { Text(tr("تغيير اسم المجلد", "Renommer le dossier", "Rename Folder", "Beddel isem")) },
            text = {
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editName.isNotBlank()) {
                            onRenameFolder(target, editName, target.colorArgb)
                        }
                        folderToEdit = null
                    }
                ) {
                    Text(tr("حفظ", "Enregistrer", "Save", "Ḥfeḍ"))
                }
            },
            dismissButton = {
                TextButton(onClick = { folderToEdit = null }) {
                    Text(tr("إلغاء", "Annuler", "Cancel", "Sefsex"))
                }
            }
        )
    }

    folderToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { folderToDelete = null },
            title = { Text(tr("حذف المجلد؟", "Supprimer le dossier ?", "Delete Folder?", "Kkes akaram?")) },
            text = {
                Text(
                    tr(
                        "سيتم حذف المجلد \"${target.name}\" ونقل ملاحظاته إلى المستوى الأعلى دون فقدان أي ملاحظة.",
                        "Le dossier « ${target.name} » sera supprimé et ses notes seront déplacées au niveau supérieur.",
                        "Folder \"${target.name}\" will be removed and its notes moved up safely.",
                        "Akaram \"${target.name}\" ad yettwakkes, tira-s ad rnunent s ufella."
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFolder(target)
                        folderToDelete = null
                    }
                ) {
                    Text(tr("حذف", "Supprimer", "Delete", "Kkes"), color = Color(0xFFEF4444))
                }
            },
            dismissButton = {
                TextButton(onClick = { folderToDelete = null }) {
                    Text(tr("إلغاء", "Annuler", "Cancel", "Sefsex"))
                }
            }
        )
    }
}
