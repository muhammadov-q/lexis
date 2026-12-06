package org.example.project.common.presentation.ui.composables.transcript

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.project.common.presentation.models.WordPredictionModel
import org.example.project.common.presentation.ui.preview.previewTranslatedPrediction
import org.example.project.common.presentation.ui.theme.LexisColors
import org.example.project.common.presentation.ui.theme.LexisTypography

@Composable
internal fun TranscriptWord(
    word: WordPredictionModel,
    isSelected: Boolean,
    showGloss: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSelected) LexisColors.Accent else LexisColors.Surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        val textColor = if (isSelected) LexisColors.OnAccent else LexisColors.Text
        Text(
            text = word.text,
            style = LexisTypography.Body.copy(fontSize = 17.sp, lineHeight = 26.sp),
            color = textColor,
            modifier = if (word.corrected) Modifier.dottedUnderline(textColor) else Modifier,
        )
        if (showGloss) {
            Text(
                text = word.gloss.translation.ifBlank { "·" },
                style = LexisTypography.Annotation,
                color = if (isSelected) LexisColors.OnAccent else LexisColors.Subtext,
            )
        }
    }
}

/** Marks a word the user typed in, like the web app's dotted underline. */
private fun Modifier.dottedUnderline(color: Color): Modifier = drawBehind {
    val stroke = 1.5.dp.toPx()
    val y = size.height - stroke
    drawLine(
        color = color,
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = stroke,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx())),
    )
}

@Preview(showBackground = true)
@Composable
private fun TranscriptWordPreview() {
    MaterialTheme {
        TranscriptWord(
            word = previewTranslatedPrediction.predictions.first(),
            isSelected = true,
            showGloss = true,
            onClick = {},
        )
    }
}
