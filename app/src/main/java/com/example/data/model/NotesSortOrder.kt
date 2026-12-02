package com.example.data.model

/**
 * Persistent smart sort options for Home notes, Vault items, Archive, and Trash.
 */
enum class NotesSortOrder(val id: String) {
    CUSTOM("custom"),
    UPDATED_DESC("updated_desc"),
    CREATED_DESC("created_desc"),
    OLDEST_FIRST("oldest_first"),
    TITLE_ASC("title_asc"),
    MOST_CHECKLISTS("most_checklists"),
    LARGEST_SIZE("largest_size");

    companion object {
        fun fromId(id: String?): NotesSortOrder {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CUSTOM
        }
    }
}

fun sortNotesList(
    notes: List<NoteEntity>,
    sortOrder: NotesSortOrder,
    respectPinnedFirst: Boolean = true
): List<NoteEntity> {
    if (notes.size <= 1 || sortOrder == NotesSortOrder.CUSTOM) return notes

    val comparator = when (sortOrder) {
        NotesSortOrder.CUSTOM -> compareBy<NoteEntity> { it.sortOrder }.thenByDescending { it.createdAt }
        NotesSortOrder.UPDATED_DESC -> compareByDescending<NoteEntity> { it.updatedAt }.thenByDescending { it.createdAt }
        NotesSortOrder.CREATED_DESC -> compareByDescending<NoteEntity> { it.createdAt }
        NotesSortOrder.OLDEST_FIRST -> compareBy<NoteEntity> { it.createdAt }
        NotesSortOrder.TITLE_ASC -> compareBy<NoteEntity> {
            it.title.trim().ifBlank { "\uFFFF" }.lowercase()
        }.thenByDescending { it.updatedAt }
        NotesSortOrder.MOST_CHECKLISTS -> compareByDescending<NoteEntity> {
            ChecklistItem.jsonToList(it.checklistJson).size
        }.thenByDescending { it.updatedAt }
        NotesSortOrder.LARGEST_SIZE -> compareByDescending<NoteEntity> {
            it.content.length + it.pagesJson.length + it.audioByteSize.toInt().coerceAtLeast(0)
        }.thenByDescending { it.updatedAt }
    }

    return if (respectPinnedFirst) {
        notes.sortedWith(compareByDescending<NoteEntity> { it.isPinned }.then(comparator))
    } else {
        notes.sortedWith(comparator)
    }
}

fun sortVaultItemsList(
    items: List<VaultItemEntity>,
    metaMap: Map<String, NoteEntity>,
    sortOrder: NotesSortOrder
): List<VaultItemEntity> {
    if (items.size <= 1 || sortOrder == NotesSortOrder.CUSTOM) return items

    val comparator = when (sortOrder) {
        NotesSortOrder.CUSTOM -> compareByDescending<VaultItemEntity> { it.createdAt }
        NotesSortOrder.UPDATED_DESC -> compareByDescending<VaultItemEntity> {
            metaMap[it.id]?.updatedAt ?: it.createdAt
        }
        NotesSortOrder.CREATED_DESC -> compareByDescending<VaultItemEntity> { it.createdAt }
        NotesSortOrder.OLDEST_FIRST -> compareBy<VaultItemEntity> { it.createdAt }
        NotesSortOrder.TITLE_ASC -> compareBy<VaultItemEntity> {
            it.title.ifBlank { it.fileName }.trim().ifBlank { "\uFFFF" }.lowercase()
        }.thenByDescending { it.createdAt }
        NotesSortOrder.MOST_CHECKLISTS -> compareByDescending<VaultItemEntity> {
            val json = metaMap[it.id]?.checklistJson.orEmpty()
            ChecklistItem.jsonToList(json).size
        }.thenByDescending { it.createdAt }
        NotesSortOrder.LARGEST_SIZE -> compareByDescending<VaultItemEntity> {
            it.byteSize + it.literalContent.length
        }.thenByDescending { it.createdAt }
    }

    return items.sortedWith(
        compareByDescending<VaultItemEntity> { metaMap[it.id]?.isPinned == true }.then(comparator)
    )
}
