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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.chordpro.text.Graphemes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The search of one list screen: whether its field is open, and what is in it.
 *
 * It is held by the view model for the same reason [ScrollPosition] is — selecting a tab rebuilds the back stack
 * around the destination that was picked, and everything the screen that was left remembered goes with it — and
 * because the desktop's Escape handler, which sits outside the composition entirely, has to be able to close a
 * search that is open.
 *
 * Each screen gets its own: the two lists are searched for different things, and a query typed while looking at the
 * songs would silently narrow a setlist list it means something else for.
 *
 * @param isInitiallyOpen Together with [initialQuery], the search as it was when the process was killed, which the
 *   view model reads back from its saved state; a new process starts closed and empty.
 */
class SearchState(
    isInitiallyOpen: Boolean = false,
    initialQuery: String = "",
) {

    private val _isOpen = MutableStateFlow(isInitiallyOpen)
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    /** [isOpen] as snapshot state, written together with it, so that [activeQuery] reads it and the text in one snapshot. */
    private var isOpenSnapshot by mutableStateOf(isInitiallyOpen)

    /**
     * The field's own state, held here rather than remembered in the composition so that the text *and the caret*
     * survive a trip to another screen: a search left open is come back to with the caret where the typing stopped
     * rather than in front of the word that was typed.
     *
     * It also outlives [close] by design, since the field animates away rather than disappearing and one that
     * emptied itself on the first frame of that animation would be read as the text having been deleted.
     */
    val textFieldState = TextFieldState(initialText = Graphemes.take(initialQuery, MAX_SEARCH_QUERY_LENGTH))

    /**
     * How far a back gesture that would close the search has been dragged, from 0 to 1, and 0 whenever there is no
     * such gesture. The field and the search action both draw from it, so that the gesture previews what letting go
     * of it will do instead of the search simply vanishing at the end of a drag that looked like it did nothing.
     *
     * Compose state rather than a flow because it changes on every frame of a drag and is only ever read while
     * drawing. The one back handler of the search is the only thing that writes it, see `SearchableTopAppBar`.
     */
    var backProgress by mutableFloatStateOf(0f)

    /** [activeQuery] as it stands, read from snapshot state. */
    val currentQuery: String get() = if (isOpenSnapshot) textFieldState.text.toString() else ""

    /**
     * What the list is actually narrowed by, which is nothing at all while the search is closed. The open state and the
     * text are read in one snapshot, so that reopening never narrows the list by the query it is about to clear: a
     * flow of the one combined with a snapshot flow of the other would see the search open a snapshot apply before it
     * saw the field emptied.
     */
    val activeQuery: Flow<String> = snapshotFlow { currentQuery }.distinctUntilChanged()

    /**
     * Whether the field still owes the latest opening the focus and the keyboard. The field takes it once
     * ([takeFocusOnOpen]); a field composed again with the search still open — on the way back from a song, or to its
     * tab — finds it taken, and leaves the keyboard the way the user left it. A plain field rather than state, since it
     * is only read and written on the main thread and nothing has to recompose on it.
     */
    private var isFocusOwed = false

    /** Opens onto an empty field rather than onto the last search, which is a question the user has moved on from. */
    fun open() {
        // What is typed is never logged, only that a search was opened, over whichever screen the log names before it.
        println("Search opened")
        textFieldState.clearText()
        isFocusOwed = true
        isOpenSnapshot = true
        _isOpen.value = true
    }

    fun close() {
        isFocusOwed = false
        isOpenSnapshot = false
        _isOpen.value = false
    }

    /**
     * Opens the search onto whatever its field still holds, which is what going back to a search the user left is:
     * the browser's Forward returning to it. The search button asks [open] instead, since that is a new question.
     */
    fun reopen() {
        isFocusOwed = true
        isOpenSnapshot = true
        _isOpen.value = true
    }

    /** True once per opening, for the field to take the focus and the keyboard with. */
    fun takeFocusOnOpen(): Boolean = isFocusOwed.also { isFocusOwed = false }

    private val _focusRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /**
     * Asks an open field for the caret back, with what it holds selected, see [openOrFocus]. Events rather than state,
     * since a field composed again on the way back to its screen must not take a request it has already answered for
     * a new one.
     */
    val focusRequests: Flow<Unit> = _focusRequests.asSharedFlow()

    /**
     * What Ctrl / Cmd + F does: opens the search, or hands the caret back to a field that is already open with its text
     * selected, so that typing replaces the last query the way it does in the find bar of any other application. The
     * field keeps its text in that case rather than being emptied the way [open] empties it, since a search that is
     * still narrowing the list is one the user may only want to refine.
     */
    fun openOrFocus() {
        if (_isOpen.value) _focusRequests.tryEmit(Unit) else open()
    }
}

/**
 * The longest query a search field takes. A search is a few words, and the field's text goes into the saved state of
 * the Activity - twice, for a list screen - where a paste of a few hundred thousand characters is more than one Binder
 * transaction holds, and Android crashes the app on its way to the background.
 */
const val MAX_SEARCH_QUERY_LENGTH = 100
