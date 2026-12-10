/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songView.SongLineWithChords

/**
 * A line of the Visual pane typed into before it is written ([VisualLineEditing.pending]): drawn as a line with no words
 * and no chord, its field focused, what is typed handed to [typing] ([PendingLineTyping]), so its first character writes
 * it and typing goes on in the line written.
 */
@Composable
internal fun PendingLyricLine(
    styles: VisualLineStyles,
    editing: VisualLineEditing,
    typing: (words: () -> String) -> LineTyping,
) {
    val state = remember(editing.session) { VisualLineFieldState(EMPTY_LINE, caret = 0, run = editing.run) }
    SongLineWithChords(
        line = state.lyrics,
        lyricsStyle = styles.lyrics,
        textMeasurements = styles.measurements,
        emptyChordRowHeight = styles.chordRowHeight,
        field = rememberLyricLineField(state = state, written = EMPTY_LINE, editing = editing, typing = typing { state.lyrics.text }),
    )
}

/** The words of a line not yet written. */
private val EMPTY_LINE = ChordProLine.Lyrics(text = "", chords = emptyList())
