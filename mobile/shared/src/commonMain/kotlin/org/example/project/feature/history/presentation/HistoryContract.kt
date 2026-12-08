package org.example.project.feature.history.presentation

import org.example.project.common.presentation.ui.helpers.UiText
import org.example.project.feature.history.domain.model.RecognitionHistoryItem

data class HistoryContract(
    val isLoading: Boolean = false,
    val items: List<RecognitionHistoryItem> = emptyList(),
    val requiresSignIn: Boolean = false,
    val error: UiText? = null,
    /** What is in the search field, as typed. */
    val query: String = "",
    /** The last search that came back. It stays while the next one runs, so the list doesn't flicker. */
    val search: HistorySearch? = null,
    val searchError: UiText? = null,
) {
    /** The results that match the search, or null when the whole history is shown. */
    val found: List<RecognitionHistoryItem>?
        get() = search?.items?.takeIf { query.isNotBlank() }
}

/** The results the backend found for [term], the trimmed query that was sent. */
data class HistorySearch(val term: String, val items: List<RecognitionHistoryItem>)

sealed interface HistoryEvent {
    data object LoadRequested : HistoryEvent
    data object RetryRequested : HistoryEvent
    data object DismissErrorRequested : HistoryEvent
    data class QueryChanged(val query: String) : HistoryEvent
    data object SearchCleared : HistoryEvent
    data object SearchRetryRequested : HistoryEvent
}
