package org.example.project.feature.camera.domain.model

data class Prediction(
    val predictions: List<WordPrediction>,
    val modelVersion: String,
    val savedId: Long? = null,
)

data class WordPrediction(
    val text: String,
    val probabilities: Map<String, Double>,
    val box: PredictionBox,
    val line: Int,
    val gloss: PredictionGloss,
    val lineTranslation: String? = null,
    /** True when the reader typed this word in a line correction, so it is not machine output. */
    val corrected: Boolean = false,
)

data class PredictionBox(
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
)

data class PredictionGloss(
    val lemma: String,
    val translation: String,
    val definition: String,
)
