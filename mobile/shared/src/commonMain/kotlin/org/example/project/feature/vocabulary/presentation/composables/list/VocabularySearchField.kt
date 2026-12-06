package org.example.project.feature.vocabulary.presentation.composables.list

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import lexis.shared.generated.resources.Res
import lexis.shared.generated.resources.ic_close
import lexis.shared.generated.resources.ic_search
import lexis.shared.generated.resources.vocabulary_search_clear
import lexis.shared.generated.resources.vocabulary_search_label
import lexis.shared.generated.resources.vocabulary_search_placeholder
import org.example.project.common.presentation.ui.theme.LexisColors
import org.example.project.common.presentation.ui.theme.LexisTheme
import org.example.project.common.presentation.ui.theme.LexisTypography
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The search bar above the saved words, like the web app's. Clearing it keeps the keyboard up. */
@Composable
internal fun VocabularySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val label = stringResource(Res.string.vocabulary_search_label)

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .semantics { contentDescription = label },
        placeholder = { Text(stringResource(Res.string.vocabulary_search_placeholder)) },
        leadingIcon = {
            Icon(
                painter = painterResource(Res.drawable.ic_search),
                contentDescription = null,
                tint = LexisColors.Subtext,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = if (query.isEmpty()) null else {
            {
                IconButton(onClick = {
                    onClear()
                    focus.requestFocus()
                }) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_close),
                        contentDescription = stringResource(Res.string.vocabulary_search_clear),
                        tint = LexisColors.Subtext,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        singleLine = true,
        textStyle = LexisTypography.Body.copy(color = LexisColors.Text),
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Search,
        ),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = LexisColors.Muted,
            unfocusedContainerColor = LexisColors.Muted,
            focusedBorderColor = LexisColors.Text,
            unfocusedBorderColor = LexisColors.Border,
            cursorColor = LexisColors.Text,
        ),
    )
}

@Preview(showBackground = true)
@Composable
private fun VocabularySearchFieldPreview() {
    LexisTheme {
        VocabularySearchField(query = "εστι", onQueryChange = {}, onClear = {})
    }
}
