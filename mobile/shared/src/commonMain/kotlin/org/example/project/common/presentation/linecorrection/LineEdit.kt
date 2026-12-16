package org.example.project.common.presentation.linecorrection

import org.example.project.common.presentation.models.WordPredictionModel
import org.example.project.common.presentation.ui.helpers.UiText

/** The transcript line the reader is correcting. [line] counts from 0, like the API. */
data class LineEditState(
    val line: Int,
    val original: String,
    val draft: String = original,
    val isSaving: Boolean = false,
    val error: UiText? = null,
) {
    val isUnchanged: Boolean get() = draft.trim() == original
    val canSave: Boolean get() = !isSaving && draft.isNotBlank()
}

sealed interface LineEditEvent {
    data class EditRequested(val line: Int) : LineEditEvent
    data class DraftChanged(val text: String) : LineEditEvent
    data object SaveRequested : LineEditEvent
    data object CancelRequested : LineEditEvent
}

/** The text of a line as the reader sees it: its words, separated by spaces. */
fun lineText(words: List<WordPredictionModel>, line: Int): String =
    words.filter { it.line == line }.joinToString(" ") { it.text }
