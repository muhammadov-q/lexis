package org.example.project.common.presentation.ui.composables.transcript

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.ic_edit
import lexis.shared.generated.resources.line_correct
import org.example.project.common.presentation.linecorrection.LineEditEvent
import org.example.project.common.presentation.linecorrection.LineEditState
import org.example.project.common.presentation.models.PredictionLine
import org.example.project.common.presentation.helpers.groupPredictionLines
import org.example.project.common.presentation.ui.preview.previewTranslatedPrediction
import org.example.project.common.presentation.ui.theme.LexisColors
import org.example.project.common.presentation.ui.theme.LexisSpacing
import org.example.project.common.presentation.ui.theme.LexisTypography
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TranscriptLine(
    line: PredictionLine,
    showTranslation: Boolean,
    selectedPredictionIndex: Int?,
    onPredictionSelected: (Int?) -> Unit,
    lineEdit: LineEditState? = null,
    onLineEditEvent: ((LineEditEvent) -> Unit)? = null,
) {
    val editing = lineEdit?.takeIf { it.line == line.number }
    val lineTranslation = line.translation?.takeIf { showTranslation }
    val showWordGlosses = showTranslation && lineTranslation == null

    Row {
        Text(
            text = "${line.number + 1}",
            style = LexisTypography.Annotation,
            modifier = Modifier.width(28.dp).padding(top = 6.dp),
        )
        if (editing != null && onLineEditEvent != null) {
            LineEditor(state = editing, onEvent = onLineEditEvent, modifier = Modifier.weight(1f))
            return@Row
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_4),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(LexisSpacing.padding_4),
                verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_4),
            ) {
                line.words.forEach { (index, word) ->
                    val isSelected = index == selectedPredictionIndex
                    TranscriptWord(
                        word = word,
                        isSelected = isSelected,
                        showGloss = showWordGlosses,
                        onClick = { onPredictionSelected(if (isSelected) null else index) },
                    )
                }
            }
            lineTranslation?.let {
                Text(text = it, style = LexisTypography.Body, color = LexisColors.Subtext)
            }
        }
        if (onLineEditEvent != null) {
            IconButton(
                onClick = { onLineEditEvent(LineEditEvent.EditRequested(line.number)) },
                enabled = lineEdit?.isSaving != true,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_edit),
                    contentDescription = stringResource(Res.string.line_correct, line.number + 1),
                    tint = LexisColors.Subtext,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TranscriptLinePreview() {
    MaterialTheme {
        TranscriptLine(
            line = groupPredictionLines(previewTranslatedPrediction.predictions).first(),
            showTranslation = true,
            selectedPredictionIndex = 1,
            onPredictionSelected = {},
        )
    }
}
