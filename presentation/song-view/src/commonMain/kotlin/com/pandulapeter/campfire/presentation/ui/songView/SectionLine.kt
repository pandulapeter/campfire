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

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/**
 * One line of a section that is no part of a run of tablature or a grid: lyrics, with their chords over them, or a blank.
 * A line sung over a grid is dimmed once the backing has sung it ([LocalSectionPlays]).
 */
@Composable
internal fun SectionLine(
    item: SectionItem.Line,
    lyricsStyle: TextStyle,
    textMeasurements: SongTextMeasurements,
) {
    val plays = LocalSectionPlays.current
    val sung = item.sung
    if (plays == null || sung == null) {
        SectionLineContent(item, lyricsStyle, textMeasurements)
    } else {
        val dimming = remember(plays, sung) { plays.sungLineDimming(sung) }
        Box(modifier = Modifier.dimmedBy(dimming, overhang = chordOverhang(lyricsStyle))) { SectionLineContent(item, lyricsStyle, textMeasurements) }
    }
}

@Composable
private fun SectionLineContent(
    item: SectionItem.Line,
    lyricsStyle: TextStyle,
    textMeasurements: SongTextMeasurements,
) = when (val line = item.line) {
    is ChordProLine.Lyrics -> if (line.chords.isEmpty()) {
        SongLineWithoutChords(
            line = line,
            lyricsStyle = lyricsStyle,
            textMeasurements = textMeasurements,
            sung = item.sung,
        )
    } else if (LocalChordsInline.current) {
        SongLineWithInlineChords(
            line = line,
            lyricsStyle = lyricsStyle,
            textMeasurements = textMeasurements,
            sung = item.sung,
        )
    } else {
        SongLineWithChords(
            line = line,
            lyricsStyle = lyricsStyle,
            textMeasurements = textMeasurements,
            sung = item.sung,
        )
    }

    // Never reached: tablature, grid, and verbatim lines are always part of a run of their own.
    is ChordProLine.Tab, is ChordProLine.Grid, is ChordProLine.Verbatim -> Unit

    ChordProLine.Blank -> Text(text = "", style = lyricsStyle)
}
