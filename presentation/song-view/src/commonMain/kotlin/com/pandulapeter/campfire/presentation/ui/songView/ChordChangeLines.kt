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

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * Whether each chord of a lyric line draws a thin line down through the words at the character it changes on, the
 * reader's Chord change lines (`UserPreferences.areChordChangeLinesShown`). Provided by song details alone: the editor's
 * Visual pane places chords by hand and the PDF has settings of its own.
 */
val LocalChordChangeLines = staticCompositionLocalOf { false }

/**
 * Whether [chord] of [line] marks its change with a line: only a chord played over words. An annotation is no change, nor
 * is a chord row's mark (`x4`, `|`, an annotation too), and a line with no words has nothing to cut.
 */
internal fun hasChordChangeLine(line: ChordProLine.Lyrics, chord: ChordProLine.Lyrics.Chord) =
    !chord.isAnnotation && line.text.isNotBlank()

/**
 * The line at [x] from [top] to [bottom], under the chord's name and through the words, a hairline in the chord's own
 * [color]: any fainter and it is lost between the letters at a small size. Kept inside the row by half its width, since
 * a chord on the line's first character changes at its very edge, where the row's clip would cut half of it away.
 */
internal fun DrawScope.drawChordChangeLine(x: Float, top: Float, bottom: Float, color: Color, alpha: Float) {
    if (bottom <= top || alpha <= 0f) return
    val width = CHANGE_LINE_WIDTH.toPx()
    val clampedX = x.coerceIn(width / 2, (size.width - width / 2).coerceAtLeast(width / 2))
    drawLine(
        color = color,
        start = Offset(clampedX, top),
        end = Offset(clampedX, bottom),
        strokeWidth = width,
        alpha = alpha,
    )
}

private val CHANGE_LINE_WIDTH = 1.dp
