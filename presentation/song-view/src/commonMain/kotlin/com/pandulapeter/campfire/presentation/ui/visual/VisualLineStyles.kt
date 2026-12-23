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

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.presentation.ui.songView.LocalBoldLyrics
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordsInline
import com.pandulapeter.campfire.presentation.ui.songView.SongTextMeasurements
import com.pandulapeter.campfire.presentation.ui.songView.rememberSongTextMeasurements

/**
 * How the Visual pane draws a song's lines: as the song view draws them at its usual size and the reader's Line spacing ([LocalVisualLineSpacing]) and Bold lyrics ([LocalBoldLyrics]; [lyrics], its chords bold and
 * its annotations italic, measured app-wide as the song view's are), in the song's own [direction], and how tall a chord
 * row is ([chordRowHeight]), the room a line with no chord keeps over its words for one to be added in.
 */
@Immutable
internal class VisualLineStyles(
    val lyrics: TextStyle,
    val chord: TextStyle,
    val measurements: SongTextMeasurements,
    val chordRowHeight: Int,
)

/** The styles of [direction]'s lines ([VisualLineStyles]). */
@Composable
internal fun rememberVisualLineStyles(direction: WritingDirection): VisualLineStyles {
    val base = LocalTextStyle.current.merge(MaterialTheme.typography.bodyLarge)
    val lineSpacing = LocalVisualLineSpacing.current
    val isBold = LocalBoldLyrics.current
    val lyrics = remember(base, direction, lineSpacing, isBold) {
        base.copy(
            lineHeight = base.lineHeight * lineSpacing,
            fontWeight = if (isBold) FontWeight.Bold else base.fontWeight,
            color = Color.Unspecified,
            textDirection = if (direction == WritingDirection.RIGHT_TO_LEFT) TextDirection.Rtl else TextDirection.Ltr,
        )
    }
    val chord = remember(lyrics) { lyrics.copy(fontWeight = FontWeight.Bold, textDirection = TextDirection.Ltr) }
    val annotation = remember(lyrics) { lyrics.copy(fontStyle = FontStyle.Italic, textDirection = TextDirection.Ltr) }
    val measurements = rememberSongTextMeasurements(lyrics, chord, annotation)
    val areChordsInline = LocalChordsInline.current
    return remember(lyrics, chord, measurements, areChordsInline) {
        VisualLineStyles(
            lyrics = lyrics,
            chord = chord,
            measurements = measurements,
            chordRowHeight = if (areChordsInline) 0 else measurements.textMeasurer.measure(AnnotatedString(CHORD_SAMPLE), chord).size.height,
        )
    }
}

/**
 * What the height of the Visual pane's lines is multiplied by: the reader's Line spacing (`LineSpacing`), provided by the
 * song editor; 1 where nothing provides it (the Backing screen, whose draft is no song of the library).
 */
val LocalVisualLineSpacing = staticCompositionLocalOf { 1f }

private const val CHORD_SAMPLE = "C"
