/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * A first-pass inline chord renderer: chords are written into the lyric line in ChordPro brackets instead of being drawn
 * above it. Sung-word highlighting can be added once the inserted chord text has an offset map back to the lyrics.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun SongLineWithInlineChords(
    line: ChordProLine.Lyrics,
    lyricsStyle: TextStyle,
    sung: SungLine?,
) {
    Text(
        modifier = Modifier.fillMaxWidth(),
        text = remember(line) { line.withChordsInlineText() },
        style = lyricsStyle,
        color = lyricsColor(line),
    )
}

private fun ChordProLine.Lyrics.withChordsInlineText() = buildString {
    var start = 0
    chords.sortedBy { it.position }.forEach { chord ->
        val position = chord.position.coerceIn(start, text.length)
        append(text, start, position)
        if (chord.isMark) append(chord.name) else append('[').append(chord.name).append(']')
        start = if (chord.isMark) minOf(position + chord.name.length, text.length) else position
    }
    append(text, start, text.length)
}
