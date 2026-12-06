package org.example.project.common.presentation.models

data class PredictionModel (
    val predictions: List<WordPredictionModel>,
    val modelVersion: String,
    val savedId: Long? = null,
)

data class WordPredictionModel(
    val text: String,
    val probabilities: Map<String, Double>,
    val box: PredictionBoxModel,
    val line: Int,
    val gloss: PredictionGlossModel,
    val lineTranslation: String? = null,
    val corrected: Boolean = false,
)

data class PredictionBoxModel(
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
)

data class PredictionGlossModel(
    val lemma: String,
    val translation: String,
    val definition: String,
)
