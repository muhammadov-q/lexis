package org.example.project.feature.history.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import org.example.project.common.presentation.ui.composables.reading.ReadingCard
import org.example.project.common.presentation.ui.composables.search.NoMatchesCard
import org.example.project.common.presentation.ui.composables.search.SearchField
import org.example.project.common.presentation.ui.helpers.asString
import org.example.project.common.presentation.ui.theme.LexisColors
import org.example.project.common.presentation.ui.theme.LexisSpacing
import org.example.project.common.presentation.ui.theme.LexisTheme
import org.example.project.common.presentation.ui.theme.LexisTypography
import org.example.project.feature.history.domain.model.RecognitionHistoryItem
import org.example.project.feature.history.presentation.composables.GuestHistoryPrompt
import org.example.project.feature.history.presentation.composables.HistoryErrorCard
import org.example.project.feature.history.presentation.composables.HistoryListItem
import org.example.project.feature.history.presentation.composables.UnauthorizedHistoryCard
import org.jetbrains.compose.resources.stringResource
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.history_action_read_page
import lexis.shared.generated.resources.history_empty_message
import lexis.shared.generated.resources.history_count_result
import lexis.shared.generated.resources.history_count_results
import lexis.shared.generated.resources.history_count_found_result
import lexis.shared.generated.resources.history_count_found_results
import lexis.shared.generated.resources.history_no_matches_message
import lexis.shared.generated.resources.history_no_matches_title
import lexis.shared.generated.resources.history_search_error_title
import lexis.shared.generated.resources.history_search_label
import lexis.shared.generated.resources.history_search_placeholder
import lexis.shared.generated.resources.history_empty_title
import lexis.shared.generated.resources.history_header_subtitle
import lexis.shared.generated.resources.history_header_title

@Composable
fun HistoryScreen(
    isAuthenticated: Boolean,
    viewModel: HistoryViewModel,
    onSignInRequested: () -> Unit,
    onCreateAccountRequested: () -> Unit,
    onReadPageRequested: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenMatch: (id: Long, wordIndex: Int) -> Unit,
) {
    if (!isAuthenticated) {
        GuestHistoryPrompt(
            onSignInRequested = onSignInRequested,
            onCreateAccountRequested = onCreateAccountRequested,
        )
        return
    }

    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.onEvent(HistoryEvent.LoadRequested)
    }

    HistoryListScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onOpenDetail = onOpenDetail,
        onOpenMatch = onOpenMatch,
        onSignInRequested = onSignInRequested,
        onReadPageRequested = onReadPageRequested,
    )
}

@Composable
private fun HistoryListScreen(
    state: HistoryContract,
    onEvent: (HistoryEvent) -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenMatch: (id: Long, wordIndex: Int) -> Unit,
    onSignInRequested: () -> Unit,
    onReadPageRequested: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            // A tap outside the search bar (and outside a result) puts the keyboard away.
            .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
            .background(LexisColors.Background)
            .padding(LexisSpacing.padding_24),
        verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_16),
    ) {
        Text(
            text = stringResource(Res.string.history_header_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(Res.string.history_header_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when {
            state.isLoading && state.items.isEmpty() -> HistorySkeleton()
            state.requiresSignIn -> UnauthorizedHistoryCard(onSignInRequested)
            state.error != null && state.items.isEmpty() -> HistoryErrorCard(
                message = state.error.asString(),
                onRetry = { onEvent(HistoryEvent.RetryRequested) },
            )

            state.items.isEmpty() -> HistoryEmptyCard(onReadPageRequested)
            else -> SearchableHistoryList(
                state = state,
                onEvent = onEvent,
                onOpenDetail = onOpenDetail,
                onOpenMatch = onOpenMatch,
            )
        }
    }
}

@Composable
private fun SearchableHistoryList(
    state: HistoryContract,
    onEvent: (HistoryEvent) -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenMatch: (id: Long, wordIndex: Int) -> Unit,
) {
    val found = state.found
    val total = state.items.size
    val searchError = state.searchError?.takeIf { state.query.isNotBlank() }
    val clear = { onEvent(HistoryEvent.SearchCleared) }

    // The same white card as the vocabulary list, so both tabs look alike.
    ReadingCard {
        SearchField(
            query = state.query,
            onQueryChange = { onEvent(HistoryEvent.QueryChanged(it)) },
            onClear = clear,
            label = stringResource(Res.string.history_search_label),
            placeholder = stringResource(Res.string.history_search_placeholder),
        )

        Text(
            text = when {
                found != null && total == 1 -> stringResource(Res.string.history_count_found_result, found.size, total)
                found != null -> stringResource(Res.string.history_count_found_results, found.size, total)
                total == 1 -> stringResource(Res.string.history_count_result, total)
                else -> stringResource(Res.string.history_count_results, total)
            },
            style = LexisTypography.Subtitle,
            color = LexisColors.Text,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )

        when {
            searchError != null -> HistoryErrorCard(
                title = stringResource(Res.string.history_search_error_title),
                message = searchError.asString(),
                onRetry = { onEvent(HistoryEvent.SearchRetryRequested) },
            )

            found != null && found.isEmpty() -> NoMatchesCard(
                title = stringResource(Res.string.history_no_matches_title, state.search?.term.orEmpty()),
                message = stringResource(Res.string.history_no_matches_message),
                onClear = clear,
            )

            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_8),
            ) {
                items(found ?: state.items, key = { it.id }) { item ->
                    HistoryListItem(
                        item = item,
                        onClick = {
                            // Like the web app, a search result opens the page at the word that matched.
                            val match = item.match
                            if (match != null) onOpenMatch(item.id, match.wordIndex) else onOpenDetail(item.id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryEmptyCard(onReadPageRequested: () -> Unit) {
    Card {
        Column(
            modifier = Modifier.padding(LexisSpacing.padding_16),
            verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_12),
        ) {
            Text(
                text = stringResource(Res.string.history_empty_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(Res.string.history_empty_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onReadPageRequested) {
                Text(text = stringResource(Res.string.history_action_read_page))
            }
        }
    }
}

@Composable
private fun HistorySkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(LexisSpacing.padding_8)) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(LexisSpacing.padding_56 + LexisSpacing.padding_12)
                    .clip(RoundedCornerShape(LexisSpacing.padding_12))
                    .background(LexisColors.Muted)
                    .border(
                        1.dp,
                        LexisColors.Border,
                        RoundedCornerShape(LexisSpacing.padding_12)
                    ),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HistoryScreenPreview() {
    LexisTheme {
        HistoryListScreen(
            state = HistoryContract(
                items = listOf(
                    RecognitionHistoryItem(
                        id = 1,
                        createdAt = "2026-01-15T10:30:00Z",
                        filename = "page.jpg",
                        modelVersion = "1.0",
                        previewText = "Example text",
                    ),
                ),
            ),
            onEvent = {},
            onOpenDetail = {},
            onOpenMatch = { _, _ -> },
            onSignInRequested = {},
            onReadPageRequested = {},
        )
    }
}
