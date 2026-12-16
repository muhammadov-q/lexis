package org.example.project.common.presentation.linecorrection

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.line_error_network
import lexis.shared.generated.resources.line_error_unknown
import org.example.project.common.presentation.models.WordPredictionModel
import org.example.project.common.presentation.ui.helpers.UiText
import org.example.project.core.network.ApiException
import org.example.project.feature.camera.domain.model.Prediction
import org.example.project.feature.history.domain.usecase.CorrectLineUseCase

/**
 * Line correction, shared by every screen that shows a saved result. The screen's view model
 * keeps the [LineEditState] in its own state and passes [read] and [write] to reach it;
 * [onCorrected] receives the updated result once the backend has saved the line.
 */
class LineEditController(
    private val scope: CoroutineScope,
    private val correctLine: CorrectLineUseCase,
    private val read: () -> LineEditState?,
    private val write: (LineEditState?) -> Unit,
    private val onCorrected: (Prediction) -> Unit,
) {
    private var job: Job? = null

    /** [recognitionId] is null for a result that isn't saved, which can't be corrected. */
    fun onEvent(event: LineEditEvent, recognitionId: Long?, words: List<WordPredictionModel>) {
        when (event) {
            is LineEditEvent.EditRequested -> edit(event.line, recognitionId, words)
            is LineEditEvent.DraftChanged -> read()
                ?.takeIf { !it.isSaving }
                ?.let { write(it.copy(draft = event.text, error = null)) }
            is LineEditEvent.SaveRequested -> save(recognitionId)
            is LineEditEvent.CancelRequested -> if (read()?.isSaving != true) reset()
        }
    }

    /** Closes the editor and drops a save in flight, e.g. when another page is shown. */
    fun reset() {
        job?.cancel()
        job = null
        if (read() != null) write(null)
    }

    private fun edit(line: Int, recognitionId: Long?, words: List<WordPredictionModel>) {
        if (recognitionId == null || read()?.isSaving == true) return
        if (words.none { it.line == line }) return
        job?.cancel()
        write(LineEditState(line = line, original = lineText(words, line)))
    }

    private fun save(recognitionId: Long?) {
        val current = read() ?: return
        if (recognitionId == null || !current.canSave) return
        if (current.isUnchanged) {
            write(null)
            return
        }
        write(current.copy(isSaving = true, error = null))
        job = scope.launch {
            try {
                val prediction = correctLine(recognitionId, current.line, current.draft)
                onCorrected(prediction)
                write(null)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                read()?.let { write(it.copy(isSaving = false, error = lineCorrectionError(exception))) }
            }
        }
    }
}

/** Like the web app: the backend's message when there is one, e.g. "This result has no line 3." */
internal fun lineCorrectionError(exception: Exception): UiText {
    val api = exception as? ApiException
    val detail = api?.detail
    return when {
        api?.status == ApiException.NO_RESPONSE -> UiText.Resource(Res.string.line_error_network)
        !detail.isNullOrBlank() -> UiText.Plain(detail)
        else -> UiText.Resource(Res.string.line_error_unknown)
    }
}
