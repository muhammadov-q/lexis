package org.example.project.feature.vocabulary.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.vocabulary_error_load
import lexis.shared.generated.resources.vocabulary_error_search
import org.example.project.core.mvi.setState
import org.example.project.feature.auth.domain.session.AuthSessionStore
import org.example.project.feature.auth.presentation.resetOnSignOut
import org.example.project.feature.vocabulary.domain.repository.VocabularyRepository
import org.example.project.feature.vocabulary.presentation.isUnauthorized
import org.example.project.feature.vocabulary.presentation.vocabularyError

/** Like the web app: wait this long after the last key before searching. */
internal const val SEARCH_DELAY_MS = 250L

class VocabularyViewModel(
    private val repository: VocabularyRepository,
    private val authSessionStore: AuthSessionStore,
) : ViewModel() {
    private val _state = MutableStateFlow(VocabularyContract())
    val state = _state.asStateFlow()
    private var request: Job? = null
    private var searchRequest: Job? = null

    init {
        viewModelScope.launch {
            repository.words.collect { words ->
                _state.setState { it.copy(words = words) }
                // A word was saved, edited or removed: the results may be out of date.
                val term = _state.value.query.trim()
                if (words != null && term.isNotEmpty() && _state.value.search != null) search(term, wait = 0)
            }
        }
        resetOnSignOut(authSessionStore) {
            request?.cancel()
            searchRequest?.cancel()
            _state.value = VocabularyContract()
        }
    }

    fun onEvent(event: VocabularyEvent) {
        when (event) {
            VocabularyEvent.LoadRequested, VocabularyEvent.RetryRequested -> load()
            is VocabularyEvent.QueryChanged -> changeQuery(event.query)
            VocabularyEvent.SearchCleared -> changeQuery("")
            VocabularyEvent.SearchRetryRequested -> search(_state.value.query.trim(), wait = 0)
        }
    }

    private fun load() {
        if (request?.isActive == true) return
        _state.setState { it.copy(isLoading = true, error = null, requiresSignIn = false) }
        request = viewModelScope.launch {
            try {
                repository.refresh()
                _state.setState { it.copy(isLoading = false) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _state.setState {
                    it.copy(
                        isLoading = false,
                        error = vocabularyError(exception, Res.string.vocabulary_error_load),
                        requiresSignIn = exception.isUnauthorized(),
                    )
                }
            }
        }
    }

    private fun changeQuery(query: String) {
        val term = query.trim()
        val previous = _state.value.query.trim()
        _state.setState { it.copy(query = query) }
        if (term != previous) search(term, wait = SEARCH_DELAY_MS)
    }

    private fun search(term: String, wait: Long) {
        searchRequest?.cancel()
        if (term.isEmpty()) {
            searchRequest = null
            _state.setState { it.copy(search = null, searchError = null) }
            return
        }
        searchRequest = viewModelScope.launch {
            delay(wait)
            try {
                val words = repository.search(term)
                _state.setState { it.copy(search = VocabularySearch(term, words), searchError = null) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _state.setState {
                    it.copy(
                        search = null,
                        searchError = vocabularyError(exception, Res.string.vocabulary_error_search),
                        requiresSignIn = exception.isUnauthorized(),
                    )
                }
            }
        }
    }
}
