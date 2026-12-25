/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.presentation.ui.components.appBar.SearchableTopAppBar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_search
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.SharedTabChrome
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.TOOL_LINE_Z_INDEX
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.TabChromeElement
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.drawnContainerColor
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.rememberSharedTabChrome
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.sharedTabChrome
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.tabChromeDiffering
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.painterResource

/**
 * A field narrowing the list it stands over, which never takes the focus on its own: both assignment sheets and the
 * Chords tab open with their lists visible, and tapping the field brings up the keyboard.
 *
 * It is drawn as the list screens' search is (see [SearchableTopAppBar]): the same tonal pill, height, text, and compact
 * clear button, so that every search in the app reads as one control. Unlike the bar's, it carries the search mark
 * itself, since no search action stands next to it to say what it is. The whole pill is the text field, so a tap
 * anywhere on it places the caret, not only one on the text.
 *
 * @param focusRequests Ctrl / Cmd + F's requests for the caret, each answered with the query selected, so that typing
 *   replaces it the way it does in the find bar of any other application.
 * @param isTabChromePart Whether it is the search of the Chords or the Scales tab, which a tab swap carries over to the
 *   other's as one field (see SharedTabChrome), drawing its container in its stead: the search mark stays, and only the
 *   hint or the query and the clear button cross with the other tab's.
 */
@Composable
fun SearchField(
    modifier: Modifier = Modifier,
    query: String,
    placeholder: String,
    focusRequests: Flow<Unit>? = null,
    isTabChromePart: Boolean = false,
    onQueryChange: (String) -> Unit,
) {
    val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val chrome = if (isTabChromePart) rememberSharedTabChrome(element = TabChromeElement.TOOL_SEARCH, containerColor = containerColor) else null
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            .sharedTabChrome(chrome = chrome, zIndex = TOOL_LINE_Z_INDEX, isContainerDrawnOutsideSwaps = true)
            .height(SEARCH_FIELD_HEIGHT),
        shape = CircleShape,
        color = chrome.drawnContainerColor(containerColor),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        CompositionLocalProvider(LocalDensity provides densityFitting(SEARCH_FIELD_HEIGHT, listOf(MaterialTheme.typography.bodyLarge.lineHeight))) {
            SearchFieldContent(
                query = query,
                placeholder = placeholder,
                focusRequests = focusRequests,
                chrome = chrome,
                onQueryChange = onQueryChange,
            )
        }
    }
}

/** What the [SearchField]'s pill holds: the text field, decorated with the search mark, the hint, and the clear button. */
@Composable
private fun SearchFieldContent(
    query: String,
    placeholder: String,
    focusRequests: Flow<Unit>?,
    chrome: SharedTabChrome?,
    onQueryChange: (String) -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    // The query is the caller's, and the selection the field's own, which a focus request selects the query with: a
    // query changed from outside, cleared or restored, puts the caret at its end.
    var fieldValue by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    val shownValue = if (fieldValue.text == query) fieldValue else TextFieldValue(query, TextRange(query.length))
    val currentQuery by rememberUpdatedState(query)
    LaunchedEffect(focusRequests) {
        focusRequests?.collect {
            fieldValue = TextFieldValue(currentQuery, TextRange(0, currentQuery.length))
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }
    // The value based text field, deprecated in Compose 1.13 for the TextFieldState one, which this has not moved to yet.
    @Suppress("DEPRECATION")
    BasicTextField(
        modifier = Modifier.fillMaxSize().focusRequester(focusRequester),
        value = shownValue,
        onValueChange = {
            val text = it.text.replace("\n", "").take(MAX_SEARCH_QUERY_LENGTH)
            fieldValue = if (text == it.text) it else TextFieldValue(text, TextRange(text.length))
            onQueryChange(text)
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        // Autocorrect is off for the reason it is off in the list screens' search, see SearchableTopAppBar.
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    modifier = Modifier.padding(end = 8.dp).size(SEARCH_ICON_SIZE),
                    painter = painterResource(Res.drawable.ic_search),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                    modifier = Modifier.weight(1f).padding(end = 8.dp).tabChromeDiffering(chrome),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        // A hint is read whole or not at all, and the field is as narrow as a third of a phone beside the
                        // key stepper, so it shrinks before it is cut, as the navigation labels do.
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            autoSize = ShrinkToFit(minFontSize = MIN_HINT_FONT_SIZE, maxFontSize = MaterialTheme.typography.bodyLarge.fontSize),
                        )
                    }
                    innerTextField()
                }
                // It takes no focus, so that Tab leaves the field for what follows it rather than stopping at the button.
                SearchClearButton(
                    modifier = Modifier.tabChromeDiffering(chrome),
                    isVisible = query.isNotEmpty(),
                    isFocusable = false,
                    onClear = { onQueryChange("") },
                )
            }
        },
    )
}

private val SEARCH_ICON_SIZE = 20.dp

/** What the longest hints need beside both the key stepper and the floating pill, once the field is pinned. */
private val MIN_HINT_FONT_SIZE = 11.sp
