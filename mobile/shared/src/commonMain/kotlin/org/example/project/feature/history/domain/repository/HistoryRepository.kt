package org.example.project.feature.history.domain.repository

import kotlinx.coroutines.flow.Flow
import org.example.project.feature.camera.domain.model.Prediction
import org.example.project.feature.history.domain.model.RecognitionDetail
import org.example.project.feature.history.domain.model.RecognitionHistoryItem

interface HistoryRepository {
    suspend fun getHistory(): List<RecognitionHistoryItem>

    /** The saved results that match [query], each with the word that matched. */
    suspend fun searchHistory(query: String): List<RecognitionHistoryItem>
    suspend fun getRecognitionDetail(id: Long): RecognitionDetail

    /** Replaces the words of [line] (from 0) of saved result [id] with [text]; returns the updated result. */
    suspend fun correctLine(id: Long, line: Int, text: String): Prediction

    /** Every result [correctLine] saved, so other screens can update. */
    val correctedResults: Flow<Prediction>
}

