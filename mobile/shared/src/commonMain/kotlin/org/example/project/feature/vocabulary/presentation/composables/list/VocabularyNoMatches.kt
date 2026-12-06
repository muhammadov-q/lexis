package org.example.project.feature.vocabulary.presentation.composables.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.vocabulary_clear_search
import lexis.shared.generated.resources.vocabulary_no_matches_message
import lexis.shared.generated.resources.vocabulary_no_matches_title
import org.example.project.common.presentation.ui.composables.buttons.LexisButton
import org.example.project.common.presentation.ui.composables.buttons.LexisButtonSize
import org.example.project.common.presentation.ui.theme.LexisColors
import org.example.project.common.presentation.ui.theme.LexisSpacing
import org.example.project.common.presentation.ui.theme.LexisTheme
import org.example.project.common.presentation.ui.theme.LexisTypography
import org.jetbrains.compose.resources.stringResource

/** Shown instead of the list when no saved word matches [term]. */
@Composable
internal fun VocabularyNoMatches(term: String, onClear: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(LexisColors.Muted)
            .padding(LexisSpacing.padding_20),
        verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_16),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_4)) {
            Text(
                text = stringResource(Res.string.vocabulary_no_matches_title, term),
                style = LexisTypography.Subtitle,
                color = LexisColors.Text,
            )
            Text(
                text = stringResource(Res.string.vocabulary_no_matches_message),
                style = LexisTypography.BodySmall,
                color = LexisColors.Subtext,
            )
        }
        LexisButton(
            text = stringResource(Res.string.vocabulary_clear_search),
            onClick = onClear,
            buttonSize = LexisButtonSize.Medium,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VocabularyNoMatchesPreview() {
    LexisTheme {
        VocabularyNoMatches(term = "χάρις", onClear = {})
    }
}
