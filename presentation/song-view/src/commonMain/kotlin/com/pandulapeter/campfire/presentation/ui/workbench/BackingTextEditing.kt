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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import com.pandulapeter.campfire.presentation.ui.chordProField.EditorKeyboard
import com.pandulapeter.campfire.presentation.ui.chordProField.TypingRequest
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberEditorKeyboard
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberTypingRequest
import com.pandulapeter.campfire.presentation.ui.chordProSearch.EditorSearch
import com.pandulapeter.campfire.presentation.ui.chordProSearch.EditorSearchMode
import com.pandulapeter.campfire.presentation.ui.chordProSearch.rememberEditorSearch

/**
 * The Text side's editing, the song editor's own parts over the draft's field: its search, its Shortcuts rows and
 * whether they are folded away, and what brings the keyboard up over the field. Held by the workbench rather than by
 * [BackingTextPane], since the screen's menu, which stands in the pinned row above the pane, opens the search and folds
 * the rows; the menu is handed it only while Text is shown.
 */
@Stable
class BackingTextEditing internal constructor(
    internal val textFieldState: TextFieldState,
    internal val text: State<String>,
    internal val search: EditorSearch,
    internal val fieldFocus: FocusRequester,
    internal val typingRequest: TypingRequest,
    areShortcutsShown: MutableState<Boolean>,
) {

    /** Whether the Shortcuts rows stand over the field. */
    var areShortcutsShown by areShortcutsShown
        private set

    fun toggleShortcuts() {
        areShortcutsShown = !areShortcutsShown
        println("Backing text shortcuts ${if (areShortcutsShown) "shown" else "hidden"}")
    }

    /** Folds the Shortcuts rows away for the keyboard, which is no pick of the player's and so is not logged. */
    internal fun foldShortcuts() {
        areShortcutsShown = false
    }

    fun find() = open(EditorSearchMode.FIND)

    fun findAndReplace() = open(EditorSearchMode.REPLACE)

    private fun open(mode: EditorSearchMode) {
        println("Backing text search opened: ${mode.name.lowercase()}")
        search.open(mode)
    }
}

/**
 * The editing of a field that starts as [draft]. The Shortcuts rows start folded where the song editor's do (a window
 * whose shorter side is a phone's, [EditorKeyboard.isSmallScreen]).
 */
@Composable
internal fun rememberBackingTextEditing(draft: String): BackingTextEditing {
    val textFieldState = rememberTextFieldState(draft)
    val text = remember(textFieldState) { derivedStateOf { textFieldState.text.toString() } }
    val search = rememberEditorSearch(textFieldState = textFieldState, text = text)
    val fieldFocus = remember { FocusRequester() }
    val typingRequest = rememberTypingRequest(fieldFocus)
    val isSmallScreen = rememberEditorKeyboard().isSmallScreen
    val areShortcutsShown = rememberSaveable { mutableStateOf(!isSmallScreen) }
    return remember(textFieldState, search, typingRequest) {
        BackingTextEditing(
            textFieldState = textFieldState,
            text = text,
            search = search,
            fieldFocus = fieldFocus,
            typingRequest = typingRequest,
            areShortcutsShown = areShortcutsShown,
        )
    }
}
