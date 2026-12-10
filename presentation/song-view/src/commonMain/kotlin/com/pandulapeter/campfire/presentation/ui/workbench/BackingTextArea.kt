/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas
import com.pandulapeter.campfire.presentation.ui.chordProField.TypingRequest
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberTypingRequest
import com.pandulapeter.campfire.presentation.ui.chordProSearch.EditorSearch
import com.pandulapeter.campfire.presentation.ui.chordProSearch.rememberEditorSearch

/**
 * One of the Text view's two fields, the groove's or the chart's ([area], `BackingDraftAreas`): its text, its search, what
 * brings the keyboard up over it, and how far it is scrolled, kept while it is folded away for the keyboard.
 */
@Stable
internal class BackingTextArea(
    val area: BackingDraftAreas.Area,
    val textFieldState: TextFieldState,
    val text: State<String>,
    val search: EditorSearch,
    val fieldFocus: FocusRequester,
    val typingRequest: TypingRequest,
    val scrollState: ScrollState,
    val horizontalScrollState: ScrollState,
)

/** The field of [area], starting as [text]. */
@Composable
internal fun rememberBackingTextArea(area: BackingDraftAreas.Area, text: String): BackingTextArea {
    val textFieldState = rememberTextFieldState(text)
    val fieldText = remember(textFieldState) { derivedStateOf { textFieldState.text.toString() } }
    val search = rememberEditorSearch(textFieldState = textFieldState, text = fieldText)
    val fieldFocus = remember { FocusRequester() }
    val typingRequest = rememberTypingRequest(fieldFocus)
    val scrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()
    return remember(textFieldState, search, typingRequest) {
        BackingTextArea(
            area = area,
            textFieldState = textFieldState,
            text = fieldText,
            search = search,
            fieldFocus = fieldFocus,
            typingRequest = typingRequest,
            scrollState = scrollState,
            horizontalScrollState = horizontalScrollState,
        )
    }
}
