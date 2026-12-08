package org.example.project.feature.history.data.repository

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.example.project.feature.history.data.network.HistoryApi
import org.example.project.feature.history.data.network.models.RecognitionDto
import org.example.project.feature.camera.data.network.models.mapTo
import org.example.project.feature.camera.domain.model.Prediction
import org.example.project.feature.history.domain.model.HistoryMatch
import org.example.project.feature.history.domain.model.RecognitionDetail
import org.example.project.feature.history.domain.model.RecognitionHistoryItem
import org.example.project.feature.history.domain.repository.HistoryRepository

class HistoryRepositoryImpl(
    private val api: HistoryApi,
) : HistoryRepository {
    private val corrections = MutableSharedFlow<Prediction>(extraBufferCapacity = 16)
    override val correctedResults: SharedFlow<Prediction> = corrections.asSharedFlow()

    override suspend fun getHistory(): List<RecognitionHistoryItem> {
        return api.getRecognitions().map { it.toHistoryItem() }
    }

    override suspend fun searchHistory(query: String): List<RecognitionHistoryItem> {
        return api.searchRecognitions(query).map { it.toHistoryItem() }
    }

    override suspend fun getRecognitionDetail(id: Long): RecognitionDetail {
        return coroutineScope {
            val recognition = async { api.getRecognition(id) }
            val image = async {
                try {
                    api.getRecognitionImage(id)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    null
                }
            }
            recognition.await().toDetail(image.await())
        }
    }

    override suspend fun correctLine(id: Long, line: Int, text: String): Prediction {
        val corrected = api.correctLine(id, line, text).toPrediction()
        corrections.emit(corrected)
        return corrected
    }

    private fun RecognitionDto.toPrediction(): Prediction = Prediction(
        predictions = predictions.map { mapTo(it) },
        modelVersion = modelVersion,
        savedId = id,
    )

    private fun RecognitionDto.toHistoryItem(): RecognitionHistoryItem {
        val words = predictions.take(6).joinToString(" ") { it.text }
        return RecognitionHistoryItem(
            id = id,
            createdAt = createdAt,
            filename = filename,
            modelVersion = modelVersion,
            previewText = words,
            match = matchedWord?.let { matchAround(it) },
        )
    }

    private fun RecognitionDto.matchAround(index: Int): HistoryMatch? {
        val words = predictions.map { it.text }
        if (index !in words.indices) return null
        val start = maxOf(0, index - SNIPPET_WORDS_BEFORE)
        val before = words.subList(start, index).joinToString(" ")
        return HistoryMatch(
            wordIndex = index,
            before = if (start > 0) "… $before" else before,
            word = words[index],
            after = words.subList(index + 1, minOf(words.size, index + 1 + SNIPPET_WORDS_AFTER)).joinToString(" "),
        )
    }

    private fun RecognitionDto.toDetail(imageBytes: ByteArray?): RecognitionDetail {
        return RecognitionDetail(
            id = id,
            createdAt = createdAt,
            filename = filename,
            modelVersion = modelVersion,
            prediction = toPrediction(),
            imageBytes = imageBytes,
        )
    }
}

private const val SNIPPET_WORDS_BEFORE = 2
private const val SNIPPET_WORDS_AFTER = 8
