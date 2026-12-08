package org.example.project.feature.history.presentation.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import org.example.project.common.presentation.ui.theme.LexisColors
import org.example.project.common.presentation.ui.theme.LexisSpacing
import org.example.project.common.presentation.ui.theme.LexisTheme
import org.example.project.common.presentation.helpers.HistoryDateTimeFormatter
import org.example.project.feature.history.domain.model.HistoryMatch
import org.example.project.feature.history.domain.model.RecognitionHistoryItem
import org.jetbrains.compose.resources.stringResource
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.history_no_words
import lexis.shared.generated.resources.history_read_on
import lexis.shared.generated.resources.history_untitled_page

@Composable
internal fun HistoryListItem(
    item: RecognitionHistoryItem,
    onClick: () -> Unit,
) {
    // The same row as a vocabulary word, so the two lists look alike.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LexisSpacing.padding_12))
            .background(LexisColors.Muted)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = LexisSpacing.padding_16, vertical = LexisSpacing.padding_12),
        horizontalArrangement = Arrangement.spacedBy(LexisSpacing.padding_16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_4),
        ) {
            Text(
                text = if (item.filename.isBlank()) {
                    stringResource(Res.string.history_untitled_page)
                } else {
                    item.filename
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    Res.string.history_read_on,
                    HistoryDateTimeFormatter.format(item.createdAt)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val match = item.match
        if (match != null) {
            MatchedWord(match = match, modifier = Modifier.weight(1f))
        } else {
            Text(
                text = if (item.previewText.isBlank()) {
                    stringResource(Res.string.history_no_words)
                } else {
                    item.previewText
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The words around a search match, with the matching word highlighted like on the web. */
@Composable
private fun MatchedWord(match: HistoryMatch, modifier: Modifier = Modifier) {
    val highlight = SpanStyle(background = LexisColors.Accent, color = LexisColors.OnAccent)
    Text(
        text = buildAnnotatedString {
            if (match.before.isNotEmpty()) append("${match.before} ")
            withStyle(highlight) { append(match.word) }
            if (match.after.isNotEmpty()) append(" ${match.after}")
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun HistoryListItemPreview() {
    LexisTheme {
        HistoryListItem(
            item = RecognitionHistoryItem(
                id = 1,
                createdAt = "2026-01-15T10:30:00Z",
                filename = "page.jpg",
                modelVersion = "1.0",
                previewText = "Example text",
            ),
            onClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HistoryListItemMatchPreview() {
    LexisTheme {
        HistoryListItem(
            item = RecognitionHistoryItem(
                id = 1,
                createdAt = "2026-01-15T10:30:00Z",
                filename = "page.jpg",
                modelVersion = "1.0",
                previewText = "Example text",
                match = HistoryMatch(wordIndex = 3, before = "… σύντομοι καὶ", word = "ἐξηγήσεις", after = "ἀποριῶν φυσι-"),
            ),
            onClick = {},
        )
    }
}
