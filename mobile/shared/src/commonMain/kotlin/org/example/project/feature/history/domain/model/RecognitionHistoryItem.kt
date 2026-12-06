package org.example.project.feature.history.domain.model

import org.example.project.feature.camera.domain.model.Prediction

data class RecognitionHistoryItem(
    val id: Long,
    val createdAt: String,
    val filename: String,
    val modelVersion: String,
    val previewText: String,
    /** Where the search matched, for a search result. */
    val match: HistoryMatch? = null,
)

/**
 * The word a search matched and a few words around it, like the web app's snippet:
 * up to two words before (with "…" when there are more) and eight after.
 */
data class HistoryMatch(
    val wordIndex: Int,
    val before: String,
    val word: String,
    val after: String,
)

data class RecognitionDetail(
    val id: Long,
    val createdAt: String,
    val filename: String,
    val modelVersion: String,
    val prediction: Prediction,
    val imageBytes: ByteArray?,
)
