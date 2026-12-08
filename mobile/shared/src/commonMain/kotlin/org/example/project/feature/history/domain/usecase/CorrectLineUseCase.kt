package org.example.project.feature.history.domain.usecase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.example.project.feature.camera.domain.model.Prediction
import org.example.project.feature.history.domain.repository.HistoryRepository
import org.example.project.feature.vocabulary.domain.repository.VocabularyRepository

/**
 * Corrects one line of a saved result. Saved vocabulary words can move to another position
 * when the line gets more or fewer words, so the vocabulary is reloaded afterwards.
 */
class CorrectLineUseCase(
    private val history: HistoryRepository,
    private val vocabulary: VocabularyRepository,
) {
    val corrections: Flow<Prediction> get() = history.correctedResults

    suspend operator fun invoke(recognitionId: Long, line: Int, text: String): Prediction {
        val prediction = history.correctLine(recognitionId, line, text.trim())
        try {
            vocabulary.refresh()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // The correction is saved; the vocabulary reloads the next time it is opened.
        }
        return prediction
    }
}
