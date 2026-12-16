package org.example.project.common.presentation.ui.composables.transcript

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.line_cancel
import lexis.shared.generated.resources.line_label
import lexis.shared.generated.resources.line_save
import lexis.shared.generated.resources.line_saving
import org.example.project.common.presentation.linecorrection.LineEditEvent
import org.example.project.common.presentation.linecorrection.LineEditState
import org.example.project.common.presentation.ui.composables.buttons.LexisButton
import org.example.project.common.presentation.ui.composables.buttons.LexisButtonSize
import org.example.project.common.presentation.ui.composables.buttons.LexisButtonStyle
import org.example.project.common.presentation.ui.helpers.asString
import org.example.project.common.presentation.ui.theme.LexisColors
import org.example.project.common.presentation.ui.theme.LexisSpacing
import org.example.project.common.presentation.ui.theme.LexisTheme
import org.example.project.common.presentation.ui.theme.LexisTypography
import org.jetbrains.compose.resources.stringResource

/** Edits the text of one transcript line, like the web app's line editor. */
@Composable
internal fun LineEditor(
    state: LineEditState,
    onEvent: (LineEditEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(state.line) { focus.requestFocus() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_8),
    ) {
        OutlinedTextField(
            value = state.draft,
            onValueChange = { onEvent(LineEditEvent.DraftChanged(it)) },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            enabled = !state.isSaving,
            label = { Text(stringResource(Res.string.line_label, state.line + 1)) },
            textStyle = LexisTypography.Body.copy(fontSize = 17.sp, color = LexisColors.Text),
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onEvent(LineEditEvent.SaveRequested) }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = LexisColors.Muted,
                unfocusedContainerColor = LexisColors.Muted,
                disabledContainerColor = LexisColors.Muted,
                focusedBorderColor = LexisColors.Text,
                unfocusedBorderColor = LexisColors.Border,
                focusedLabelColor = LexisColors.Subtext,
                cursorColor = LexisColors.Text,
            ),
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(LexisSpacing.padding_8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LexisButton(
                text = stringResource(if (state.isSaving) Res.string.line_saving else Res.string.line_save),
                onClick = { onEvent(LineEditEvent.SaveRequested) },
                enabled = state.canSave,
                buttonStyle = LexisButtonStyle.Primary,
                buttonSize = LexisButtonSize.Medium,
                modifier = Modifier.weight(1f, fill = false),
            )
            TextButton(
                onClick = { onEvent(LineEditEvent.CancelRequested) },
                enabled = !state.isSaving,
            ) {
                Text(text = stringResource(Res.string.line_cancel), color = LexisColors.Subtext)
            }
        }

        state.error?.let {
            Text(
                text = it.asString(),
                style = LexisTypography.BodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LineEditorPreview() {
    LexisTheme {
        LineEditor(
            state = LineEditState(line = 0, original = "λόγος ἐστίν", draft = "λόγος ἐστί"),
            onEvent = {},
        )
    }
}
