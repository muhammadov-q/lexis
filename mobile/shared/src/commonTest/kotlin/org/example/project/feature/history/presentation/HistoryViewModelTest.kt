package org.example.project.feature.history.presentation

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.example.project.common.presentation.linecorrection.LineEditEvent
import org.example.project.common.presentation.linecorrection.LineEditState
import org.example.project.common.presentation.search.SEARCH_DELAY_MS
import org.example.project.common.presentation.ui.helpers.UiText
import org.example.project.core.network.ApiException
import org.example.project.feature.auth.domain.model.User
import org.example.project.feature.auth.domain.session.AuthSessionStore
import org.example.project.feature.camera.domain.model.Prediction
import org.example.project.feature.camera.domain.model.PredictionBox
import org.example.project.feature.camera.domain.model.PredictionGloss
import org.example.project.feature.camera.domain.model.WordPrediction
import org.example.project.feature.history.domain.model.HistoryMatch
import org.example.project.feature.history.domain.model.RecognitionDetail
import org.example.project.feature.history.domain.model.RecognitionHistoryItem
import org.example.project.feature.history.domain.repository.HistoryRepository
import org.example.project.feature.history.domain.usecase.CorrectLineUseCase
import org.example.project.feature.history.domain.usecase.GetRecognitionDetailUseCase
import org.example.project.feature.history.domain.usecase.RecordingVocabularyRepository
import org.example.project.feature.history.domain.usecase.GetRecognitionHistoryUseCase
import org.example.project.feature.historydetail.presentation.HistoryDetailContract
import org.example.project.feature.historydetail.presentation.HistoryDetailEvent
import org.example.project.feature.historydetail.presentation.HistoryDetailViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertNull
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.history_error_general
import lexis.shared.generated.resources.history_error_not_found
import lexis.shared.generated.resources.history_error_search
import lexis.shared.generated.resources.history_error_unauthorized
import lexis.shared.generated.resources.line_error_network

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    @Test
    fun loadRequestedPopulatesHistoryItems() = runHistoryTest {
        val items = listOf(
            RecognitionHistoryItem(1, "2026-01-01", "image1.jpg", "v1", "alpha beta"),
            RecognitionHistoryItem(2, "2026-01-02", "image2.jpg", "v1", "gamma delta"),
        )
        val viewModel = createViewModel(FakeHistoryRepository(historyItems = items))

        viewModel.onEvent(HistoryEvent.LoadRequested)
        advanceUntilIdle()

        assertEquals(items, viewModel.state.value.items)
        assertFalse(viewModel.state.value.isLoading)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun loadRequestedShowsLoadingStateWhileRequestInFlight() = runHistoryTest {
        val gate = CompletableDeferred<Unit>()
        val repository = FakeHistoryRepository(
            historyProvider = {
                gate.await()
                emptyList()
            },
        )
        val viewModel = createViewModel(repository)

        viewModel.onEvent(HistoryEvent.LoadRequested)
        runCurrent()
        assertTrue(viewModel.state.value.isLoading)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun loadRequestedMapsUnauthorizedErrorForGuests() = runHistoryTest {
        val viewModel = createViewModel(
            FakeHistoryRepository(historyError = ApiException(401)),
        )

        viewModel.onEvent(HistoryEvent.LoadRequested)
        advanceUntilIdle()

        assertEquals(
            UiText.Resource(Res.string.history_error_unauthorized),
            viewModel.state.value.error,
        )
        assertTrue(viewModel.state.value.requiresSignIn)
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun loadRequestedMapsGeneralErrors() = runHistoryTest {
        val viewModel = createViewModel(
            FakeHistoryRepository(historyError = IllegalStateException("offline")),
        )

        viewModel.onEvent(HistoryEvent.LoadRequested)
        advanceUntilIdle()

        assertEquals(
            UiText.Resource(Res.string.history_error_general),
            viewModel.state.value.error,
        )
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun openDetailRequestedLoadsSelectedDetail() = runHistoryTest {
        val detail = RecognitionDetail(
            id = 8,
            createdAt = "2026-01-05",
            filename = "result.jpg",
            modelVersion = "v2",
            prediction = samplePrediction(),
            imageBytes = byteArrayOf(1, 2, 3),
        )
        val repository = FakeHistoryRepository(detail = detail)
        val viewModel = createDetailViewModel(repository)

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(8))
        advanceUntilIdle()

        assertEquals(detail, viewModel.state.value.selectedDetail)
        assertEquals(8L, repository.lastDetailId)
        assertNull(viewModel.state.value.selectedPredictionIndex)
        assertFalse(viewModel.state.value.isLoading)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun openingAnotherDetailCancelsThePreviousLoadAndShowsTheLatestSelection() = runHistoryTest {
        val firstRequest = CompletableDeferred<Unit>()
        val firstDetail = RecognitionDetail(
            1, "2026-01-01", "first.jpg", "v1", samplePrediction(), byteArrayOf(1),
        )
        val secondDetail = RecognitionDetail(
            2, "2026-01-02", "second.jpg", "v1", samplePrediction(), byteArrayOf(2),
        )
        val repository = FakeHistoryRepository(detailProvider = { id ->
            if (id == 1L) {
                firstRequest.await()
                firstDetail
            } else {
                secondDetail
            }
        })
        val viewModel = createDetailViewModel(repository)

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(1))
        runCurrent()
        assertTrue(viewModel.state.value.isLoading)

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(2))
        advanceUntilIdle()
        firstRequest.complete(Unit)
        advanceUntilIdle()

        assertEquals(2L, repository.lastDetailId)
        assertEquals(secondDetail, viewModel.state.value.selectedDetail)
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun openDetailNotFoundMapsToNotFoundMessage() = runHistoryTest {
        val viewModel = createDetailViewModel(FakeHistoryRepository(detailError = ApiException(404)))

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(99))
        advanceUntilIdle()

        assertEquals(
            UiText.Resource(Res.string.history_error_not_found),
            viewModel.state.value.error,
        )
    }

    @Test
    fun unauthorizedDetailRequestDoesNotChangeSession() = runHistoryTest {
        val session = AuthSessionStore()
        session.setAuthenticated(User(1, "user@example.com", null, null))
        val repository = FakeHistoryRepository(detailError = ApiException(401))
        val vocabulary = RecordingVocabularyRepository()
        val viewModel = HistoryDetailViewModel(GetRecognitionDetailUseCase(repository), session, CorrectLineUseCase(repository, vocabulary))

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(99))
        advanceUntilIdle()

        assertTrue(session.isAuthenticated())
        assertNull(viewModel.state.value.selectedDetail)
    }

    @Test
    fun dismissEventClearsError() = runHistoryTest {
        val viewModel = createViewModel(
            FakeHistoryRepository(historyError = IllegalArgumentException("boom")),
        )

        viewModel.onEvent(HistoryEvent.LoadRequested)
        advanceUntilIdle()
        viewModel.onEvent(HistoryEvent.DismissErrorRequested)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun retryUsesOpenDetailWhenDetailWasOpened() = runHistoryTest {
        val repository = FakeHistoryRepository(detailError = ApiException(404))
        val viewModel = createDetailViewModel(repository)

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(77))
        advanceUntilIdle()
        assertEquals(1, repository.detailRequests)

        repository.detailError = null
        viewModel.onEvent(HistoryDetailEvent.LoadRequested(77))
        advanceUntilIdle()

        assertEquals(2, repository.detailRequests)
    }

    @Test
    fun loadSelectsTheInitialWordWhenItIsOnThePage() = runHistoryTest {
        val detail = RecognitionDetail(3, "2026-01-03", "detail.jpg", "v1", samplePrediction(), byteArrayOf(7))
        val viewModel = createDetailViewModel(FakeHistoryRepository(detail = detail))

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(3, initialWordIndex = 1))
        advanceUntilIdle()

        assertEquals(1, viewModel.state.value.selectedPredictionIndex)
    }

    @Test
    fun loadIgnoresAnInitialWordOutsideThePage() = runHistoryTest {
        val detail = RecognitionDetail(3, "2026-01-03", "detail.jpg", "v1", samplePrediction(), byteArrayOf(7))
        val viewModel = createDetailViewModel(FakeHistoryRepository(detail = detail))

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(3, initialWordIndex = 99))
        advanceUntilIdle()

        assertEquals(detail, viewModel.state.value.selectedDetail)
        assertNull(viewModel.state.value.selectedPredictionIndex)
    }

    @Test
    fun loadingTheSamePageAgainKeepsItAndTheSelectedWord() = runHistoryTest {
        val detail = RecognitionDetail(3, "2026-01-03", "detail.jpg", "v1", samplePrediction(), byteArrayOf(7))
        val repository = FakeHistoryRepository(detail = detail)
        val viewModel = createDetailViewModel(repository)
        viewModel.onEvent(HistoryDetailEvent.LoadRequested(3))
        advanceUntilIdle()
        viewModel.onEvent(HistoryDetailEvent.WordSelected(1))

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(3))
        advanceUntilIdle()

        assertEquals(1, repository.detailRequests)
        assertEquals(detail, viewModel.state.value.selectedDetail)
        assertEquals(1, viewModel.state.value.selectedPredictionIndex)
    }

    @Test
    fun selectPredictionUpdatesSelectedIndex() = runHistoryTest {
        val detail = RecognitionDetail(
            id = 3,
            createdAt = "2026-01-03",
            filename = "detail.jpg",
            modelVersion = "v1",
            prediction = samplePrediction(),
            imageBytes = byteArrayOf(7),
        )
        val viewModel = createDetailViewModel(FakeHistoryRepository(detail = detail))

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(3))
        advanceUntilIdle()
        viewModel.onEvent(HistoryDetailEvent.WordSelected(1))

        assertEquals(1, viewModel.state.value.selectedPredictionIndex)
    }

    @Test
    fun selectPredictionWithNullClearsTheSelection() = runHistoryTest {
        val detail = RecognitionDetail(3, "2026-01-03", "detail.jpg", "v1", samplePrediction(), byteArrayOf(7))
        val viewModel = createDetailViewModel(FakeHistoryRepository(detail = detail))

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(3))
        advanceUntilIdle()
        viewModel.onEvent(HistoryDetailEvent.WordSelected(1))
        viewModel.onEvent(HistoryDetailEvent.WordSelected(null))

        assertNull(viewModel.state.value.selectedPredictionIndex)
    }

    @Test
    fun selectPredictionIgnoresAnIndexOutsideThePage() = runHistoryTest {
        val detail = RecognitionDetail(3, "2026-01-03", "detail.jpg", "v1", samplePrediction(), byteArrayOf(7))
        val viewModel = createDetailViewModel(FakeHistoryRepository(detail = detail))

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(3))
        advanceUntilIdle()
        viewModel.onEvent(HistoryDetailEvent.WordSelected(1))
        viewModel.onEvent(HistoryDetailEvent.WordSelected(99))

        assertEquals(1, viewModel.state.value.selectedPredictionIndex)
    }

    @Test
    fun signOutCancelsDetailLoadAndClearsState() = runHistoryTest {
        val gate = CompletableDeferred<Unit>()
        val repository = FakeHistoryRepository(detailProvider = { _ ->
            gate.await()
            RecognitionDetail(3, "2026-01-03", "detail.jpg", "v1", samplePrediction(), byteArrayOf(7))
        })
        val session = AuthSessionStore()
        session.setAuthenticated(User(1, "user@example.com", null, null))
        val vocabulary = RecordingVocabularyRepository()
        val viewModel = HistoryDetailViewModel(GetRecognitionDetailUseCase(repository), session, CorrectLineUseCase(repository, vocabulary))

        viewModel.onEvent(HistoryDetailEvent.LoadRequested(3))
        runCurrent()
        assertTrue(viewModel.state.value.isLoading)

        session.setGuest()
        runCurrent()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(HistoryDetailContract(), viewModel.state.value)
    }

    @Test
    fun signOutCancelsHistoryRequestAndDiscardsItsResult() = runHistoryTest {
        val gate = CompletableDeferred<Unit>()
        var requestCancelled = false
        val repository = FakeHistoryRepository(historyProvider = {
            try {
                gate.await()
                listOf(RecognitionHistoryItem(4, "2026-01-04", "old.jpg", "v1", "old"))
            } finally {
                requestCancelled = true
            }
        })
        val session = AuthSessionStore()
        session.setAuthenticated(User(1, "user@example.com", null, null))
        val viewModel = HistoryViewModel(
            GetRecognitionHistoryUseCase(repository),
            session,
        )
        runCurrent()

        viewModel.onEvent(HistoryEvent.LoadRequested)
        runCurrent()
        assertTrue(viewModel.state.value.isLoading)

        session.setGuest()
        runCurrent()
        gate.complete(Unit)
        advanceUntilIdle()

        assertTrue(requestCancelled)
        assertTrue(viewModel.state.value.items.isEmpty())
        assertFalse(viewModel.state.value.isLoading)
    }

    @Test
    fun editingALineStartsFromItsText() = runHistoryTest {
        val viewModel = loadedDetailViewModel(FakeHistoryRepository())

        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.EditRequested(0)))

        assertEquals(LineEditState(line = 0, original = "λόγος ἐστίν"), viewModel.state.value.lineEdit)
    }

    @Test
    fun editingALineThatDoesNotExistDoesNothing() = runHistoryTest {
        val viewModel = loadedDetailViewModel(FakeHistoryRepository())

        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.EditRequested(4)))

        assertNull(viewModel.state.value.lineEdit)
    }

    @Test
    fun savingAnUnchangedLineClosesTheEditorWithoutARequest() = runHistoryTest {
        val repository = FakeHistoryRepository()
        val viewModel = loadedDetailViewModel(repository)

        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.EditRequested(0)))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.DraftChanged(" λόγος ἐστίν ")))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.SaveRequested))
        advanceUntilIdle()

        assertNull(viewModel.state.value.lineEdit)
        assertNull(repository.lastCorrection)
    }

    @Test
    fun aBlankLineCannotBeSaved() = runHistoryTest {
        val repository = FakeHistoryRepository()
        val viewModel = loadedDetailViewModel(repository)

        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.EditRequested(0)))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.DraftChanged("   ")))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.SaveRequested))
        advanceUntilIdle()

        assertFalse(viewModel.state.value.lineEdit!!.canSave)
        assertNull(repository.lastCorrection)
    }

    @Test
    fun savingALineShowsTheCorrectedResultAndReloadsTheVocabulary() = runHistoryTest {
        val gate = CompletableDeferred<Unit>()
        val corrected = correctedPrediction()
        val repository = FakeHistoryRepository(correctLineProvider = { _, _, _ ->
            gate.await()
            corrected
        })
        val vocabulary = RecordingVocabularyRepository()
        val viewModel = loadedDetailViewModel(repository, vocabulary)
        viewModel.onEvent(HistoryDetailEvent.WordSelected(1))

        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.EditRequested(0)))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.DraftChanged("λόγος ἐστί")))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.SaveRequested))
        runCurrent()
        assertTrue(viewModel.state.value.lineEdit!!.isSaving)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(Triple(1L, 0, "λόγος ἐστί"), repository.lastCorrection)
        assertNull(viewModel.state.value.lineEdit)
        assertEquals(corrected, viewModel.state.value.selectedDetail?.prediction)
        assertEquals(1, viewModel.state.value.selectedPredictionIndex)
        assertEquals(1, vocabulary.refreshes)
    }

    @Test
    fun cancelDoesNothingWhileTheLineIsSaving() = runHistoryTest {
        val gate = CompletableDeferred<Unit>()
        val corrected = correctedPrediction()
        val repository = FakeHistoryRepository(correctLineProvider = { _, _, _ ->
            gate.await()
            corrected
        })
        val viewModel = loadedDetailViewModel(repository)

        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.EditRequested(0)))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.DraftChanged("λόγος ἐστί")))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.SaveRequested))
        runCurrent()
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.CancelRequested))
        assertTrue(viewModel.state.value.lineEdit!!.isSaving)

        gate.complete(Unit)
        advanceUntilIdle()

        assertNull(viewModel.state.value.lineEdit)
        assertEquals(corrected, viewModel.state.value.selectedDetail?.prediction)
    }

    @Test
    fun aLineCorrectedOnAnotherScreenUpdatesThePage() = runHistoryTest {
        val corrected = correctedPrediction()
        val repository = FakeHistoryRepository()
        val viewModel = loadedDetailViewModel(repository)

        repository.correctedResults.emit(corrected.copy(savedId = 2))
        advanceUntilIdle()
        assertEquals(listOf("λόγος", "ἐστίν"), viewModel.state.value.selectedDetail!!.prediction.predictions.map { it.text })

        repository.correctedResults.emit(corrected)
        advanceUntilIdle()
        assertEquals(corrected, viewModel.state.value.selectedDetail?.prediction)
    }

    @Test
    fun aFailedSaveKeepsTheDraftAndShowsTheBackendMessage() = runHistoryTest {
        val repository = FakeHistoryRepository(correctLineProvider = { _, _, _ ->
            throw ApiException(404, "This result has no line 1.")
        })
        val viewModel = loadedDetailViewModel(repository)

        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.EditRequested(0)))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.DraftChanged("λόγος ἐστί")))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.SaveRequested))
        advanceUntilIdle()

        val lineEdit = viewModel.state.value.lineEdit!!
        assertEquals("λόγος ἐστί", lineEdit.draft)
        assertFalse(lineEdit.isSaving)
        assertEquals(UiText.Plain("This result has no line 1."), lineEdit.error)
    }

    @Test
    fun aSaveWithoutAResponseShowsTheConnectionMessage() = runHistoryTest {
        val repository = FakeHistoryRepository(correctLineProvider = { _, _, _ ->
            throw ApiException(ApiException.NO_RESPONSE)
        })
        val viewModel = loadedDetailViewModel(repository)

        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.EditRequested(0)))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.DraftChanged("λόγος ἐστί")))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.SaveRequested))
        advanceUntilIdle()

        assertEquals(UiText.Resource(Res.string.line_error_network), viewModel.state.value.lineEdit?.error)
    }

    @Test
    fun cancellingClosesTheEditor() = runHistoryTest {
        val viewModel = loadedDetailViewModel(FakeHistoryRepository())

        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.EditRequested(0)))
        viewModel.onEvent(HistoryDetailEvent.LineEdit(LineEditEvent.CancelRequested))

        assertNull(viewModel.state.value.lineEdit)
    }

    private suspend fun TestScope.loadedDetailViewModel(
        repository: FakeHistoryRepository,
        vocabulary: RecordingVocabularyRepository = RecordingVocabularyRepository(),
    ): HistoryDetailViewModel {
        val viewModel = createDetailViewModel(repository, vocabulary)
        viewModel.onEvent(HistoryDetailEvent.LoadRequested(1))
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun typingSearchesOnceThePauseIsOverAndKeepsTheMatch() = runHistoryTest {
        val match = HistoryMatch(wordIndex = 1, before = "λόγος", word = "ἐστίν", after = "")
        val repository = FakeHistoryRepository(
            historyItems = SAVED_RESULTS,
            searchProvider = { listOf(SAVED_RESULTS.first().copy(match = match)) },
        )
        val viewModel = loadedHistory(repository)

        viewModel.onEvent(HistoryEvent.QueryChanged(" εστιν "))
        advanceTimeBy(SEARCH_DELAY_MS - 1)
        runCurrent()
        assertTrue(repository.searches.isEmpty())

        advanceUntilIdle()

        assertEquals(listOf("εστιν"), repository.searches)
        assertEquals(match, viewModel.state.value.found?.single()?.match)
        assertEquals(2, viewModel.state.value.items.size)
    }

    @Test
    fun noMatchesKeepsTheTermAndClearingShowsEveryResult() = runHistoryTest {
        val repository = FakeHistoryRepository(historyItems = SAVED_RESULTS, searchProvider = { emptyList() })
        val viewModel = loadedHistory(repository)

        viewModel.onEvent(HistoryEvent.QueryChanged("χάρις"))
        advanceUntilIdle()
        assertEquals(emptyList(), viewModel.state.value.found)
        assertEquals("χάρις", viewModel.state.value.search?.term)

        viewModel.onEvent(HistoryEvent.SearchCleared)
        advanceUntilIdle()

        assertEquals("", viewModel.state.value.query)
        assertNull(viewModel.state.value.found)
        assertEquals(listOf("χάρις"), repository.searches)
    }

    @Test
    fun aFailedSearchCanBeRetried() = runHistoryTest {
        val repository = FakeHistoryRepository(historyItems = SAVED_RESULTS, searchProvider = { SAVED_RESULTS.take(1) })
        val viewModel = loadedHistory(repository)
        repository.searchError = ApiException(500)

        viewModel.onEvent(HistoryEvent.QueryChanged("page"))
        advanceUntilIdle()
        assertEquals(UiText.Resource(Res.string.history_error_search), viewModel.state.value.searchError)

        repository.searchError = null
        viewModel.onEvent(HistoryEvent.SearchRetryRequested)
        advanceUntilIdle()

        assertNull(viewModel.state.value.searchError)
        assertEquals(1, viewModel.state.value.found?.size)
    }

    @Test
    fun reloadingTheListSearchesAgain() = runHistoryTest {
        val repository = FakeHistoryRepository(historyItems = SAVED_RESULTS, searchProvider = { SAVED_RESULTS.take(1) })
        val viewModel = loadedHistory(repository)
        viewModel.onEvent(HistoryEvent.QueryChanged("page"))
        advanceUntilIdle()

        viewModel.onEvent(HistoryEvent.LoadRequested)
        advanceUntilIdle()

        assertEquals(listOf("page", "page"), repository.searches)
    }

    private suspend fun TestScope.loadedHistory(repository: FakeHistoryRepository) =
        createViewModel(repository).also {
            it.onEvent(HistoryEvent.LoadRequested)
            advanceUntilIdle()
        }

    private fun TestScope.createViewModel(repository: FakeHistoryRepository): HistoryViewModel = HistoryViewModel(
        getRecognitionHistory = GetRecognitionHistoryUseCase(repository),
        authSessionStore = AuthSessionStore(),
    )

    private fun TestScope.createDetailViewModel(
        repository: FakeHistoryRepository,
        vocabulary: RecordingVocabularyRepository = RecordingVocabularyRepository(),
    ): HistoryDetailViewModel {
        val session = AuthSessionStore()
        session.setAuthenticated(User(1, "user@example.com", null, null))
        return HistoryDetailViewModel(GetRecognitionDetailUseCase(repository), session, CorrectLineUseCase(repository, vocabulary))
    }

    private fun runHistoryTest(block: suspend TestScope.() -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            block()
        } finally {
            Dispatchers.resetMain()
        }
    }
}

private class FakeHistoryRepository(
    private val historyItems: List<RecognitionHistoryItem> = emptyList(),
    private val detail: RecognitionDetail = RecognitionDetail(
        id = 1,
        createdAt = "2026-01-01",
        filename = "default.jpg",
        modelVersion = "v1",
        prediction = samplePrediction(),
        imageBytes = byteArrayOf(1),
    ),
    var historyError: Throwable? = null,
    var detailError: Throwable? = null,
    private val historyProvider: (suspend () -> List<RecognitionHistoryItem>)? = null,
    private val detailProvider: (suspend (Long) -> RecognitionDetail)? = null,
    private val correctLineProvider: (suspend (Long, Int, String) -> Prediction)? = null,
    private val searchProvider: (suspend (String) -> List<RecognitionHistoryItem>)? = null,
) : HistoryRepository {
    var lastCorrection: Triple<Long, Int, String>? = null

    var detailRequests: Int = 0
    var lastDetailId: Long? = null
    var searchError: Throwable? = null
    val searches = mutableListOf<String>()

    override suspend fun searchHistory(query: String): List<RecognitionHistoryItem> {
        searches += query
        searchError?.let { throw it }
        return searchProvider?.invoke(query) ?: emptyList()
    }

    override suspend fun getHistory(): List<RecognitionHistoryItem> {
        historyError?.let { throw it }
        return historyProvider?.invoke() ?: historyItems
    }

    override suspend fun getRecognitionDetail(id: Long): RecognitionDetail {
        detailRequests += 1
        lastDetailId = id
        detailError?.let { throw it }
        return detailProvider?.invoke(id) ?: detail
    }

    override suspend fun correctLine(id: Long, line: Int, text: String): Prediction {
        lastCorrection = Triple(id, line, text)
        val corrected = correctLineProvider?.invoke(id, line, text) ?: error("Not expected")
        correctedResults.emit(corrected)
        return corrected
    }

    override val correctedResults = MutableSharedFlow<Prediction>(extraBufferCapacity = 16)
}

private val SAVED_RESULTS = listOf(
    RecognitionHistoryItem(1, "2026-01-01", "page.jpg", "v1", "λόγος ἐστίν"),
    RecognitionHistoryItem(2, "2026-01-02", "other.jpg", "v1", "θεοῦ"),
)

private fun samplePrediction() = Prediction(
    predictions = listOf(
        WordPrediction(
            text = "λόγος",
            probabilities = mapOf("λόγος" to 0.9),
            box = PredictionBox(1.0, 2.0, 3.0, 4.0),
            line = 0,
            gloss = PredictionGloss("λόγος", "word", "A word"),
        ),
        WordPrediction(
            text = "ἐστίν",
            probabilities = mapOf("ἐστίν" to 0.8),
            box = PredictionBox(5.0, 6.0, 7.0, 8.0),
            line = 0,
            gloss = PredictionGloss("εἰμί", "is", "To be"),
        ),
    ),
    modelVersion = "v1",
)

private fun correctedPrediction() = Prediction(
    predictions = listOf(
        WordPrediction(
            text = "λόγος",
            probabilities = mapOf("λόγος" to 0.9),
            box = PredictionBox(1.0, 2.0, 3.0, 4.0),
            line = 0,
            gloss = PredictionGloss("λόγος", "word", "A word"),
        ),
        WordPrediction(
            text = "ἐστί",
            probabilities = emptyMap(),
            box = PredictionBox(5.0, 6.0, 7.0, 8.0),
            line = 0,
            gloss = PredictionGloss("εἰμί", "is", "To be"),
            corrected = true,
        ),
    ),
    modelVersion = "v1",
    savedId = 1,
)
