/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.presentation.ui.chordProField.ChordProTextField
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberFieldProblems
import com.pandulapeter.campfire.presentation.ui.chordProSearch.EditorSearch
import com.pandulapeter.campfire.presentation.ui.chordProSearch.keepsSelectionForSearch
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing.EditorBacking
import com.pandulapeter.campfire.presentation.ui.workbench.BACKING_PLAY_FAB_ROOM
import com.pandulapeter.campfire.presentation.ui.workbench.rememberSongTextPlayhead

/**
 * The Text pane: the song's field, lit where its [backing] (null while the Backing tracks are off) plays, whichever pane
 * started it.
 */
@Composable
internal fun EditorTextPane(
    modifier: Modifier = Modifier,
    textFieldState: TextFieldState,
    text: State<String>,
    textDirection: State<WritingDirection>,
    isCompactTyping: Boolean,
    scrollState: ScrollState,
    horizontalScrollState: ScrollState,
    contentPadding: PaddingValues,
    search: EditorSearch,
    focus: EditorFocus,
    backing: EditorBacking?,
    tabPlayer: TabPlayer?,
) {
    val playhead = backing?.let { rememberSongTextPlayhead(text, it.controller.backingPlayer, it.field::standardTextOf, tabPlayer, it.session.tunes) }
    ChordProTextField(
        modifier = modifier,
        // Room after the last line, inside the field's scrolling, so that it scrolls out from under the play and stop.
        fieldModifier = Modifier.padding(bottom = if (backing != null) BACKING_PLAY_FAB_ROOM else 0.dp)
            .focusRequester(focus.field)
            .onFocusChanged { focus.hasFieldFocus = it.hasFocus }.keepsSelectionForSearch(search),
        textFieldState = textFieldState,
        text = text,
        textDirection = textDirection,
        isCompactTyping = isCompactTyping,
        scrollState = scrollState,
        horizontalScrollState = horizontalScrollState,
        contentPadding = contentPadding,
        searchHighlights = remember(search) { { search.highlights } },
        problems = rememberFieldProblems(text, tabPlayer),
        searchSheetTop = remember(search) { { search.sheetTop } },
        selectionReveals = focus.selectionReveals,
        heard = remember(playhead, textFieldState) { { playhead?.highlightsIn(textFieldState.text) } },
    )
}
