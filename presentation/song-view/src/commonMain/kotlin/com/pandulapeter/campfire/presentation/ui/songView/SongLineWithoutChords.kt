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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.drawing.LocalSongDrawing
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import com.pandulapeter.campfire.presentation.ui.drawing.lyricMarks
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * A lyrics line drawn with no chord over it: one that has none, or any line of a song shown as lyrics alone. In a section
 * sung over a grid ([sung] names the line) the words sung to the chord the backing plays are drawn in that chord's colour
 * over a chord's light ([rememberSungWordsLight]), so a song shown as lyrics alone, with no chord to light, still shows where it is.
 * The words already sung on the line are dimmed ([sungWordsPlayed]).
 */
@Composable
internal fun SongLineWithoutChords(
    line: ChordProLine.Lyrics,
    lyricsStyle: TextStyle,
    sung: SungLine?,
) {
    val light = rememberSungWordsLight(sung, SungText(line.text.length))
    val played = rememberSungLinePlayed(sung)
    val chordColor = LocalSecondAccentColor.current
    val background = MaterialTheme.colorScheme.surface
    val isDrawnOn = line.marks.isNotEmpty() || LocalSongDrawing.current != null
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .lyricMarks(line = line, layout = { layout }, places = remember { WordPlaces() })
            .sungWordsPlayed(played = played, layout = { layout })
            .sungWords(
                light = light,
                sung = sung,
                layout = { layout },
                colorOf = { it.colorOn(background, chordColor) },
                litColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
        text = rememberFormattedText(line),
        style = lyricsStyle,
        color = lyricsColor(line),
        onTextLayout = { if (light != null || played != null || isDrawnOn) layout = it },
    )
}
