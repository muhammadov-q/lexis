package org.example.project.feature.history.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.example.project.common.presentation.ui.helpers.UiText
import org.example.project.common.presentation.search.SEARCH_DELAY_MS
import org.example.project.core.mvi.setState
import org.example.project.core.network.ApiException
import org.example.project.feature.auth.domain.session.AuthSessionStore
import org.example.project.feature.auth.presentation.resetOnSignOut
import org.example.project.feature.history.domain.usecase.GetRecognitionHistoryUseCase
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.history_error_general
import lexis.shared.generated.resources.history_error_search
import lexis.shared.generated.resources.history_error_not_found
import lexis.shared.generated.resources.history_error_unauthorized

class HistoryViewModel(
    private val getRecognitionHistory: GetRecognitionHistoryUseCase,
    private val authSessionStore: AuthSessionStore,
) : ViewModel() {
    private val _state = MutableStateFlow(HistoryContract())
    val state = _state.asStateFlow()
    private var historyRequest: Job? = null
    private var searchRequest: Job? = null
    private var requestId = 0L

    init {
        resetOnSignOut(authSessionStore) {
            cancelHistoryRequest()
            searchRequest?.cancel()
            _state.value = HistoryContract()
        }
    }

    fun onEvent(event: HistoryEvent) {
        when (event) {
            HistoryEvent.LoadRequested -> loadHistory()
            HistoryEvent.RetryRequested -> loadHistory()
            HistoryEvent.DismissErrorRequested -> _state.setState { it.copy(error = null) }
            is HistoryEvent.QueryChanged -> changeQuery(event.query)
            HistoryEvent.SearchCleared -> changeQuery("")
            HistoryEvent.SearchRetryRequested -> search(_state.value.query.trim(), wait = 0)
        }
    }

    private fun loadHistory() {
        if (historyRequest?.isActive == true) return

        val currentRequestId = ++requestId
        historyRequest = viewModelScope.launch {
            _state.setState { it.copy(isLoading = true, error = null) }
            try {
                val items = getRecognitionHistory()
                if (currentRequestId != requestId) return@launch
                _state.setState {
                    it.copy(
                        isLoading = false,
                        items = items,
                        error = null,
                        requiresSignIn = false,
                    )
                }
                // Coming back to the tab reloads the list; keep the search results in step with it.
                val term = _state.value.query.trim()
                if (term.isNotEmpty() && _state.value.search != null) search(term, wait = 0)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                if (currentRequestId != requestId) return@launch
                _state.setState {
                    it.copy(
                        isLoading = false,
                        error = historyError(exception),
                        requiresSignIn = exception is ApiException && exception.isUnauthorized,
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
                val items = getRecognitionHistory(term)
                _state.setState { it.copy(search = HistorySearch(term, items), searchError = null) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _state.setState {
                    it.copy(
                        search = null,
                        searchError = historySearchError(exception),
                        requiresSignIn = exception is ApiException && exception.isUnauthorized,
                    )
                }
            }
        }
    }

    private fun cancelHistoryRequest() {
        requestId++
        historyRequest?.cancel()
        historyRequest = null
    }
}

private fun historySearchError(exception: Exception): UiText {
    val status = (exception as? ApiException)?.status
    return if (status == ApiException.UNAUTHORIZED || status == ApiException.NOT_FOUND) {
        historyError(exception)
    } else {
        UiText.Resource(Res.string.history_error_search)
    }
}

internal fun historyError(exception: Exception): UiText {
    if (exception is ApiException) {
        return when (exception.status) {
            ApiException.UNAUTHORIZED -> UiText.Resource(Res.string.history_error_unauthorized)
            ApiException.NOT_FOUND -> UiText.Resource(Res.string.history_error_not_found)
            else -> UiText.Resource(Res.string.history_error_general)
        }
    }
    return UiText.Resource(Res.string.history_error_general)
}
