package org.example.project.common.presentation.ui.composables.search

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
import lexis.shared.generated.resources.search_clear_search
import org.example.project.common.presentation.ui.composables.buttons.LexisButton
import org.example.project.common.presentation.ui.composables.buttons.LexisButtonSize
import org.example.project.common.presentation.ui.theme.LexisColors
import org.example.project.common.presentation.ui.theme.LexisSpacing
import org.example.project.common.presentation.ui.theme.LexisTheme
import org.example.project.common.presentation.ui.theme.LexisTypography
import org.jetbrains.compose.resources.stringResource

/** Shown instead of a list when the search found nothing: what was searched, and Clear search. */
@Composable
internal fun NoMatchesCard(title: String, message: String, onClear: () -> Unit) {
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
                text = title,
                style = LexisTypography.Subtitle,
                color = LexisColors.Text,
            )
            Text(
                text = message,
                style = LexisTypography.BodySmall,
                color = LexisColors.Subtext,
            )
        }
        LexisButton(
            text = stringResource(Res.string.search_clear_search),
            onClick = onClear,
            buttonSize = LexisButtonSize.Medium,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun NoMatchesCardPreview() {
    LexisTheme {
        NoMatchesCard(
            title = "No words match “χάρις”",
            message = "Search looks at the word, its translation, its dictionary form and your note.",
            onClear = {},
        )
    }
}
