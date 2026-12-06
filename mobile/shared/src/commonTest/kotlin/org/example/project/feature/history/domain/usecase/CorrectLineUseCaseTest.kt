package org.example.project.feature.history.domain.usecase

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.example.project.feature.camera.domain.model.Prediction
import org.example.project.feature.history.domain.model.RecognitionDetail
import org.example.project.feature.history.domain.model.RecognitionHistoryItem
import org.example.project.feature.history.domain.repository.HistoryRepository
import org.example.project.feature.vocabulary.domain.model.VocabularyWord
import org.example.project.feature.vocabulary.domain.repository.VocabularyRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class CorrectLineUseCaseTest {
    @Test
    fun sendsTheTrimmedLineAndReloadsTheVocabulary() = runTest {
        val corrected = Prediction(predictions = emptyList(), modelVersion = "v1", savedId = 7)
        val history = LineHistoryRepository { _, _, _ -> corrected }
        val vocabulary = RecordingVocabularyRepository()

        val result = CorrectLineUseCase(history, vocabulary)(7, 2, "  λόγος ἐστί  ")

        assertSame(corrected, result)
        assertEquals(Triple(7L, 2, "λόγος ἐστί"), history.lastCorrection)
        assertEquals(1, vocabulary.refreshes)
    }

    @Test
    fun keepsTheCorrectionWhenTheVocabularyCannotReload() = runTest {
        val corrected = Prediction(predictions = emptyList(), modelVersion = "v1", savedId = 7)
        val vocabulary = RecordingVocabularyRepository(refreshError = IllegalStateException("offline"))

        val result = CorrectLineUseCase(LineHistoryRepository { _, _, _ -> corrected }, vocabulary)(7, 0, "x")

        assertSame(corrected, result)
    }

    @Test
    fun leavesTheVocabularyAloneWhenTheCorrectionFails() = runTest {
        val vocabulary = RecordingVocabularyRepository()
        val history = LineHistoryRepository { _, _, _ -> throw IllegalArgumentException("no words") }

        assertFailsWith<IllegalArgumentException> { CorrectLineUseCase(history, vocabulary)(7, 0, "x") }
        assertEquals(0, vocabulary.refreshes)
    }
}

/** A history repository that only corrects lines. */
internal class LineHistoryRepository(
    private val correct: suspend (Long, Int, String) -> Prediction = { _, _, _ -> error("Not expected") },
) : HistoryRepository {
    var lastCorrection: Triple<Long, Int, String>? = null

    override suspend fun getHistory(): List<RecognitionHistoryItem> = error("Not expected")

    override suspend fun getRecognitionDetail(id: Long): RecognitionDetail = error("Not expected")

    override suspend fun searchHistory(query: String): List<RecognitionHistoryItem> = error("Not expected")

    override suspend fun correctLine(id: Long, line: Int, text: String): Prediction {
        lastCorrection = Triple(id, line, text)
        return correct(id, line, text).also { correctedResults.emit(it) }
    }

    override val correctedResults = MutableSharedFlow<Prediction>(extraBufferCapacity = 16)
}

internal class RecordingVocabularyRepository(
    private val refreshError: Throwable? = null,
) : VocabularyRepository {
    var refreshes = 0
    override val words: StateFlow<List<VocabularyWord>?> = MutableStateFlow(null)

    override suspend fun refresh(): List<VocabularyWord> {
        refreshes += 1
        refreshError?.let { throw it }
        return emptyList()
    }

    override suspend fun search(query: String): List<VocabularyWord> = error("Not expected")

    override suspend fun get(id: Long): VocabularyWord = error("Not expected")

    override suspend fun add(recognitionId: Long, wordIndex: Int, note: String): VocabularyWord = error("Not expected")

    override suspend fun updateNote(id: Long, note: String): VocabularyWord = error("Not expected")

    override suspend fun remove(id: Long) = error("Not expected")
}
