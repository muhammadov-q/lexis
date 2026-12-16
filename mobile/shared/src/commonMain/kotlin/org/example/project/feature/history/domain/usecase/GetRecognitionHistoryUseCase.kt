package org.example.project.feature.history.domain.usecase

import org.example.project.feature.history.domain.model.RecognitionHistoryItem
import org.example.project.feature.history.domain.repository.HistoryRepository

class GetRecognitionHistoryUseCase(
    private val repository: HistoryRepository,
) {
    /** Every saved result, or with a [query] only those that match it. */
    suspend operator fun invoke(query: String = ""): List<RecognitionHistoryItem> =
        if (query.isBlank()) repository.getHistory() else repository.searchHistory(query.trim())
}

