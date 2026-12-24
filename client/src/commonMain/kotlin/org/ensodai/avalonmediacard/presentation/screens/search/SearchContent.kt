package org.ensodai.avalonmediacard.presentation.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.search_btn
import avalonmediacard.client.generated.resources.search_placeholder
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.mediaGridSlot.MediaGridSlot
import org.ensodai.avalonmediacard.presentation.screens.search.viewState.SearchViewState
import org.jetbrains.compose.resources.stringResource

@Composable
fun SearchContent(
    initialQuery: String,
    state: SearchViewState,
    onAction: (Action) -> Unit,
    onSearchQueryChanged: (String) -> Unit
) {
    var query by remember { mutableStateOf(initialQuery) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AvalonTheme.colors.bgCanvas)
    ) {
        SearchHeader(
            query = query,
            onQueryChange = {
                query = it
                onSearchQueryChanged(it)
            }
        )

        Spacer(
            modifier = Modifier
                .height(AvalonTheme.elevation.borderWidth)
                .fillMaxWidth()
                .background(AvalonTheme.colors.borderSubtle)
        )

        state.resultsGrid?.let { gridUpdate ->
            Box(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                MediaGridSlot(
                    state = gridUpdate.state,
                    onAction = onAction,
                    modifier = Modifier.fillMaxSize(),
                    autoFocusFirstItem = false
                )
            }
        }
    }
}

@Composable
private fun SearchHeader(
    query: String,
    onQueryChange: (String) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.safeRequestFocus().let { } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 32.dp, top = 32.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonTextField(
            value = query,
            onValueChange = onQueryChange,
            focusRequester = focusRequester,
            placeholder = stringResource(Res.string.search_placeholder),
            leadingIcon = {
                AvalonIcon(
                    Lucide.Search,
                    contentDescription = stringResource(Res.string.search_btn),
                    tint = AvalonTheme.colors.textSecondary,
                    modifier = Modifier.size(28.dp)
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

