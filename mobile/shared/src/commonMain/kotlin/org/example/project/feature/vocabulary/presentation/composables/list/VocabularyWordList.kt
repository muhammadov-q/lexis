package org.example.project.feature.vocabulary.presentation.composables.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.vocabulary_count_found_word
import lexis.shared.generated.resources.vocabulary_count_found_words
import lexis.shared.generated.resources.vocabulary_count_word
import lexis.shared.generated.resources.vocabulary_count_words
import lexis.shared.generated.resources.vocabulary_machine_translations
import org.example.project.common.presentation.ui.composables.reading.ReadingCard
import org.example.project.common.presentation.ui.composables.search.NoMatchesCard
import org.example.project.common.presentation.ui.composables.search.SearchField
import org.example.project.common.presentation.ui.theme.LexisColors
import org.example.project.common.presentation.ui.theme.LexisSpacing
import org.example.project.common.presentation.ui.theme.LexisTheme
import org.example.project.common.presentation.ui.theme.LexisTypography
import org.example.project.feature.vocabulary.domain.model.VocabularyWord
import org.example.project.feature.vocabulary.presentation.composables.common.previewVocabularyWords
import org.jetbrains.compose.resources.stringResource

/**
 * The saved words under the search bar. [found] is the number of matches while a search is on,
 * and [message] replaces the list, e.g. when nothing matches.
 */
@Composable
internal fun VocabularyWordList(
    words: List<VocabularyWord>,
    total: Int,
    onOpenWord: (Long) -> Unit,
    found: Int? = null,
    searchField: @Composable () -> Unit = {},
    message: (@Composable () -> Unit)? = null,
) {
    ReadingCard {
        searchField()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = wordCount(total, found),
                style = LexisTypography.Subtitle,
                color = LexisColors.Text,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(
                text = stringResource(Res.string.vocabulary_machine_translations),
                style = LexisTypography.Annotation,
            )
        }

        if (message != null) {
            message()
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_8)) {
                items(words, key = { it.id }) { word ->
                    VocabularyWordRow(word = word, onClick = { onOpenWord(word.id) })
                }
            }
        }
    }
}

/** "3 words", or "1 of 3 words" while searching, like the web app. */
@Composable
private fun wordCount(total: Int, found: Int?): String = when {
    found != null && total == 1 -> stringResource(Res.string.vocabulary_count_found_word, found, total)
    found != null -> stringResource(Res.string.vocabulary_count_found_words, found, total)
    total == 1 -> stringResource(Res.string.vocabulary_count_word, total)
    else -> stringResource(Res.string.vocabulary_count_words, total)
}

@Preview(showBackground = true)
@Composable
private fun VocabularyWordListPreview() {
    LexisTheme {
        VocabularyWordList(
            words = previewVocabularyWords,
            total = previewVocabularyWords.size,
            onOpenWord = {},
            searchField = { PreviewSearchField(query = "") },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VocabularyWordListNoMatchesPreview() {
    LexisTheme {
        VocabularyWordList(
            words = emptyList(),
            total = previewVocabularyWords.size,
            onOpenWord = {},
            found = 0,
            searchField = { PreviewSearchField(query = "χάρις") },
            message = {
                NoMatchesCard(
                    title = "No words match “χάρις”",
                    message = "Search looks at the word, its translation, its dictionary form and your note.",
                    onClear = {},
                )
            },
        )
    }
}

@Composable
private fun PreviewSearchField(query: String) {
    SearchField(
        query = query,
        onQueryChange = {},
        onClear = {},
        label = "Search your words",
        placeholder = "Word, translation or note",
    )
}
