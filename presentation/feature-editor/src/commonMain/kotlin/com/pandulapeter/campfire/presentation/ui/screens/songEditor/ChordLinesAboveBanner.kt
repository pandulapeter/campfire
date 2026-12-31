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

import androidx.compose.ui.unit.TextUnit
import com.pandulapeter.campfire.presentation.ui.chordProField.replaceAll
import com.pandulapeter.campfire.presentation.ui.chordProField.LONG_DOCUMENT_LENGTH
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.chordpro.edit.ChordProChordLinesAbove
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_chord_lines_above
import com.pandulapeter.campfire.presentation.resources.song_editor_keep_chord_lines
import com.pandulapeter.campfire.presentation.resources.song_editor_move_chords_into_lyrics

/**
 * **Move into lyrics**, under the editor's bar while the [text] holds chords written in brackets on a line of their own
 * over a lyric, spaced out to stand over its syllables (`ChordProChordLinesAbove`): ChordPro would show them as a row of
 * their own, each slid away from its syllable. The move is one edit of the field, so Undo takes it back; dismissing
 * the card keeps the lines as written for as long as this editor is open, since such a line may be an instrumental bar
 * after all. A document past [LONG_DOCUMENT_LENGTH] is not looked at, as it is not reformatted after a paste either.
 */
@Composable
internal fun ColumnScope.ChordLinesAboveBanner(
    text: State<String>,
    textFieldState: TextFieldState,
    contentPadding: PaddingValues,
    songRoom: TextUnit,
    isCompact: Boolean,
    isUnderToolbar: Boolean,
) {
    var isDismissed by rememberSaveable { mutableStateOf(false) }
    val isOffered by remember(text) {
        derivedStateOf {
            !isDismissed && text.value.length <= LONG_DOCUMENT_LENGTH && ChordProChordLinesAbove.hasChordLinesAbove(text.value)
        }
    }
    SongOffer(
        isOffered = isOffered,
        text = stringResource(Res.string.song_editor_chord_lines_above),
        action = stringResource(Res.string.song_editor_move_chords_into_lyrics),
        onAction = { textFieldState.moveChordLinesIntoLyrics() },
        dismissal = stringResource(Res.string.song_editor_keep_chord_lines),
        onDismiss = {
            println("Editor: chords above the lyrics kept as written")
            isDismissed = true
        },
        contentPadding = contentPadding,
        songRoom = songRoom,
        isCompact = isCompact,
        isUnderToolbar = isUnderToolbar,
    )
}

private fun TextFieldState.moveChordLinesIntoLyrics() {
    val merged = ChordProChordLinesAbove.merged(text.toString()) ?: return
    println("Editor: chords above the lyrics moved into them")
    replaceAll(merged, isSelectionMapped = true)
}
