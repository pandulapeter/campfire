/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.pandulapeter.campfire.presentation.ui.backing.BuiltInBackingStyles
import com.pandulapeter.campfire.presentation.ui.chordProField.TypingRequest
import kotlinx.coroutines.launch

/**
 * What the Backing menu of the first row does, each in the song or at the caret, every one a write the second row then
 * offers the values of: the song's style ([selectSongStyle]), a new style ([insertNewStyle]), a track
 * ([moveToStyleForTrack], New style where the song has none), what the lyric section at the caret is sung over
 * ([startSungOver]), and the style and the hiding of the grid at the caret ([selectSectionStyle], [toggleGridHidden]).
 */
internal class BackingMenuActions(
    val onStyle: () -> Unit,
    val onNewStyle: () -> Unit,
    val onAddTrack: () -> Unit,
    val onSungOver: () -> Unit,
    val onGridsStyle: () -> Unit,
    val onHidden: () -> Unit,
)

/**
 * The [BackingMenuActions] writing into [textFieldState], [typingRequest] bringing the keyboard up for a value left to
 * type and scrolling to a place moved to; New style reads the first built-in of the song's meter as it is pressed.
 */
@Composable
internal fun rememberBackingMenuActions(textFieldState: TextFieldState, typingRequest: TypingRequest): BackingMenuActions {
    val coroutineScope = rememberCoroutineScope()
    return remember(textFieldState, typingRequest) {
        val newStyle = {
            coroutineScope.launch {
                textFieldState.insertNewStyle(BuiltInBackingStyles.firstForSong(textFieldState.text.toString()))
                typingRequest.reveal()
            }
            Unit
        }
        BackingMenuActions(
            onStyle = {
                textFieldState.selectSongStyle()
                typingRequest.request()
            },
            onNewStyle = newStyle,
            onAddTrack = {
                if (textFieldState.moveToStyleForTrack()) typingRequest.reveal() else newStyle()
            },
            onSungOver = { if (textFieldState.startSungOver()) typingRequest.request() },
            onGridsStyle = { if (textFieldState.selectSectionStyle()) typingRequest.request() },
            onHidden = textFieldState::toggleGridHidden,
        )
    }
}
