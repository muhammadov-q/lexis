package org.example.project.feature.vocabulary.presentation.list

import org.example.project.common.presentation.ui.helpers.UiText
import org.example.project.feature.vocabulary.domain.model.VocabularyWord

data class VocabularyContract(
    val isLoading: Boolean = false,
    val words: List<VocabularyWord>? = null,
    val requiresSignIn: Boolean = false,
    val error: UiText? = null,
    /** What is in the search field, as typed. */
    val query: String = "",
    /** The last search that came back. It stays while the next one runs, so the list doesn't flicker. */
    val search: VocabularySearch? = null,
    val searchError: UiText? = null,
) {
    /** The words that match the search, or null when the whole vocabulary is shown. */
    val found: List<VocabularyWord>?
        get() = search?.words?.takeIf { query.isNotBlank() }
}

/** The words the backend found for [term], the trimmed query that was sent. */
data class VocabularySearch(val term: String, val words: List<VocabularyWord>)

sealed interface VocabularyEvent {
    data object LoadRequested : VocabularyEvent
    data object RetryRequested : VocabularyEvent
    data class QueryChanged(val query: String) : VocabularyEvent
    data object SearchCleared : VocabularyEvent
    data object SearchRetryRequested : VocabularyEvent
}
