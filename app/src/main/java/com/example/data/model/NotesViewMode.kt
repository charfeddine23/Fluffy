package com.example.data.model

enum class NotesViewMode(val id: String) {
    GRID("grid"),
    LIST("list"),
    GALLERY("gallery"),
    MAGAZINE("magazine"),
    COMPACT("compact"),
    TIMELINE("timeline"),
    KANBAN("kanban"),
    CALENDAR("calendar"),
    FOCUS_DECK("focus_deck"),
    STACKS("stacks");

    val isGridLike: Boolean
        get() = this == GRID || this == GALLERY

    fun next(): NotesViewMode = when (this) {
        GRID -> LIST
        LIST -> GALLERY
        GALLERY -> MAGAZINE
        MAGAZINE -> COMPACT
        COMPACT -> TIMELINE
        TIMELINE -> KANBAN
        KANBAN -> CALENDAR
        CALENDAR -> FOCUS_DECK
        FOCUS_DECK -> STACKS
        STACKS -> GRID
    }

    companion object {
        fun fromId(id: String?, fallbackGrid: Boolean = true): NotesViewMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
                ?: if (fallbackGrid) GRID else LIST
        }
    }
}
