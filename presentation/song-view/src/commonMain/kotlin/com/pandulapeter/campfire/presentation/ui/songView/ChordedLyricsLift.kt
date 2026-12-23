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
import com.pandulapeter.campfire.presentation.ui.chordProField.isArabic

/**
 * How much further than [chordedLyricsLift] leaves them the chords stand from their words, as a part of the text's size:
 * the reader's Chord distance (`UserPreferences.chordDistance`). The line grows by it rather than sharing its own room out
 * anew, so a chord never comes nearer the line above. Provided by song details and the song editor's Visual pane; the PDF
 * has a setting of its own.
 */
val LocalChordDistance = staticCompositionLocalOf { 0f }

/**
 * How far the words of a chorded line of [text] are drawn above where their line height would put them, towards their
 * chords, the room going under them: a chord has to read as its own line's, not as standing between two. The line keeps
 * its height. In the unit of [fontSize] and [leading], the room the line height leaves around one line's text (below zero
 * where it is less than the text).
 *
 * Even heights do not look even: a font's room above the capitals and below the baseline is empty around a chord's name.
 * Letters of the Arabic script are mostly low and reach under the baseline, so they stand further from their own chords and
 * nearer to the next line's, and are lifted more. A part of the leading is taken too, so that a wider line spacing sets
 * the lines apart rather than the chords from their words, and the tightest one leaves accents clear of a chord's descenders.
 */
internal fun chordedLyricsLift(text: CharSequence, fontSize: Float, leading: Float) =
    (fontSize * (if (text.any { it.isArabic() }) ARABIC_LIFT_PER_EM else LIFT_PER_EM) + leading * LIFTED_LEADING).coerceAtLeast(0f)

/**
 * Where the light behind the words of a chorded line's row is, the row reaching from [top] to [bottom] with a chord row of
 * [chordLineHeight] on its top: as tall as a line of lyrics with the words in its middle, but never over the chords, whose
 * names reach down to half a leading above their row's end.
 */
internal fun sungWordsRow(top: Float, bottom: Float, chordLineHeight: Float, lyricsLineHeight: Float, lyricsLeading: Float, lift: Float): ClosedFloatingPointRange<Float> {
    val end = bottom - lift - lyricsLeading / 2
    return maxOf(end - lyricsLineHeight, top + chordLineHeight - lyricsLeading / 2)..end
}

private const val LIFT_PER_EM = 0.1f
private const val ARABIC_LIFT_PER_EM = 0.2f
private const val LIFTED_LEADING = 0.25f
