package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.translateText

@Entity(tableName = "note_folders")
data class NoteFolderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val parentFolderId: Long? = null,
    val colorArgb: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "note_versions",
    indices = [Index(value = ["noteSyncId"])]
)
data class NoteVersionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val noteSyncId: String,
    val noteId: Long = 0L,
    val title: String = "",
    val content: String = "",
    val pagesJson: String = "",
    val checklistJson: String = "",
    val category: String = "",
    val isManualCheckpoint: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

object FolderTreeHelper {
    fun collectDescendantIds(rootFolderId: Long, folders: List<NoteFolderEntity>): Set<Long> {
        val result = linkedSetOf(rootFolderId)
        val childrenByParent = folders.groupBy { it.parentFolderId }
        val queue = ArrayDeque<Long>()
        queue.add(rootFolderId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val children = childrenByParent[current].orEmpty()
            for (child in children) {
                if (result.add(child.id)) {
                    queue.add(child.id)
                }
            }
        }
        return result
    }

    fun buildBreadcrumbs(folderId: Long?, folders: List<NoteFolderEntity>): List<NoteFolderEntity> {
        if (folderId == null) return emptyList()
        val byId = folders.associateBy { it.id }
        val chain = mutableListOf<NoteFolderEntity>()
        val visited = HashSet<Long>()
        var cursor: Long? = folderId
        while (cursor != null && visited.add(cursor)) {
            val folder = byId[cursor] ?: break
            chain.add(folder)
            cursor = folder.parentFolderId
        }
        return chain.reversed()
    }
}

object LockedNoteMask {
    fun lockedBodyNotice(language: AppLanguage): String = translateText(
        language,
        ar = "ملاحظة مقفلة — افتحها بالبصمة أو رمز القبو لعرض المحتوى",
        fr = "Note verrouillée — déverrouillez pour afficher le contenu",
        en = "Locked note — unlock with biometrics or passkey to view content",
        tzm = "Tazmilt tameddelt — ldi-tt iwakken ad twaliḍ agbur"
    )

    fun lockedShortLabel(isArabic: Boolean): String =
        if (isArabic) "🔒 ملاحظة مقفلة" else "🔒 Locked Note"

    fun maskedCardSnippet(isArabic: Boolean): String =
        if (isArabic) "المحتوى محمي بقفل الخصوصية" else "Content protected by privacy lock"
}
