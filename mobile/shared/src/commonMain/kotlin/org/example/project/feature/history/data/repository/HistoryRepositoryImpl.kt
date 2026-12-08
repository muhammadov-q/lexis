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
