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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * Whether each chord of a lyric line draws a line from beside its name down through the words at the character it changes on, the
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
 * The line beside a chord, down its starting edge from the top of its name's capitals, [capTop] (or from [nameBottom] where the name was
 * pushed along, [isAtChange]) to [bottom], through the words, in a softer tint of the chord's own [color]
 * ([CHANGE_LINE_ALPHA]): as strong as the chord it reads as a letter of the word it cuts, and in a gray as one of the
 * words'. It stands outside the chord's start ([chordChangeLineCenter]), so it cuts neither the chord's
 * first letter nor the word's; on a line's first character that is outside the row, in the page's margin, which the
 * chords' clip leaves it ([CHANGE_LINE_WIDTH]).
 */
internal fun DrawScope.drawChordChangeLine(
    anchor: Float,
    isRunRightToLeft: Boolean,
    isAtChange: Boolean,
    capTop: Float,
    nameBottom: Float,
    bottom: Float,
    color: Color,
    alpha: Float,
) {
    val width = CHANGE_LINE_WIDTH.toPx()
    // The round end reaches half the width past its start, so it is drawn that much lower to stand level with the letters.
    val top = (if (isAtChange) capTop else nameBottom) + width / 2
    if (bottom <= top || alpha <= 0f) return
    val x = chordChangeLineCenter(anchor = anchor, lineWidth = width, isRunRightToLeft = isRunRightToLeft)
    drawLine(color = color, start = Offset(x, top), end = Offset(x, bottom), strokeWidth = width, cap = StrokeCap.Round, alpha = alpha * CHANGE_LINE_ALPHA)
}

/**
 * Where the middle of a change line [lineWidth] wide stands for a chord hanging from [anchor]: just before it, on the side
 * the chord does not hang to (left of it in a left-to-right run, right of it in a right-to-left one), so the stroke
 * touches the chord's start without covering it.
 */
internal fun chordChangeLineCenter(anchor: Float, lineWidth: Float, isRunRightToLeft: Boolean) =
    if (isRunRightToLeft) anchor + lineWidth / 2 else anchor - lineWidth / 2

/**
 * Whether a chord's name drawn at [chordLeft] stands at its change, [wantedLeft]. A name pushed along by the one before it
 * stands elsewhere, so its line starts under the chord row rather than beside a name that is not its own.
 */
internal fun chordStandsAtItsChange(chordLeft: Float, wantedLeft: Float) = abs(chordLeft - wantedLeft) < 0.5f

/** How wide a change line is, and so how far past the row's edges the chords' clip reaches to leave room for one. */
internal val CHANGE_LINE_WIDTH = 1.5.dp

/** How much of the chord's color a change line keeps. Much fainter and it is lost between the letters at a small size. */
private const val CHANGE_LINE_ALPHA = 0.75f
