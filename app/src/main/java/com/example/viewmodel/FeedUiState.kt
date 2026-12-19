package com.example.viewmodel

/**
 * Single atomic UI state for local-first feed screens.
 *
 * - [Loading]: shown ONLY before the local database emits its first snapshot.
 * - [Content]: shown once local items exist — stays visible across offline/sync transitions.
 * - [Empty]: shown once the local database confirms there are no items to display.
 */
sealed interface FeedUiState<out T> {
    data object Loading : FeedUiState<Nothing>
    data class Content<T>(val items: List<T>) : FeedUiState<T>
    data class Empty(val isFiltered: Boolean = false) : FeedUiState<Nothing>
}

/**
 * Visual render slot for debounced Crossfade transitions so fast local reads
 * never flash a shimmer skeleton or an empty-state placeholder.
 */
enum class FeedRenderPhase {
    WAITING,
    LOADING,
    CONTENT,
    EMPTY
}
