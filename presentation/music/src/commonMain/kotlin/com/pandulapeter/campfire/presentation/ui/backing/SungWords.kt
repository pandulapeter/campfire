/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.grid.SungBars
import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * A chord over a sung section's words: its [line] (its index among the section's lines as written), its [chord] (the
 * index in that line's chords, annotations counted), and its [position] in the line's text as written. A line's start
 * ([startOf]) is a place too, of no chord.
 */
@Immutable
data class SungWordPlace(val line: Int, val chord: Int, val position: Int) {

    companion object {

        /** Where the section's line [line] starts, before any chord of it. */
        fun startOf(line: Int) = SungWordPlace(line = line, chord = -1, position = 0)
    }
}

/**
 * The words sung while a chord is heard: from that chord ([from]) up to the next chord heard ([until], not included), or
 * to the section's end where none follows. The grid times nothing finer than a chord's statement, so this is the stretch
 * that can be lit truthfully. A line's words before its first chord are the chord's before (they are sung while it still
 * sounds), and so are a line's with no chord at all. [color] is the chord's own `{chordcolour}`, null for the reader's.
 */
@Immutable
data class SungWords(val from: SungWordPlace, val until: SungWordPlace?, val color: Int?) {

    /**
     * The part of the section's line [line] (of [length] characters) these words take, as a range of its characters, or
     * null where they take none of it. [positionOf] places a chord in the line's text as drawn, which a drawing that
     * pads the words under wide chords moves.
     */
    fun rangeOn(line: Int, length: Int, positionOf: (SungWordPlace) -> Int = SungWordPlace::position): IntRange? {
        val start = when {
            from.line == line -> positionOf(from)
            from.line < line -> 0
            else -> return null
        }
        val end = when {
            until == null || until.line > line -> length
            until.line == line -> positionOf(until)
            else -> return null
        }
        return (start.coerceIn(0, length) until end.coerceIn(0, length)).takeUnless { it.isEmpty() }
    }
}

/**
 * The words of each chord [bars] matched to the section's [lines] ([SungBars.chords], in order). A chord the grid sounds
 * over the same stretch as the one before (a run the lyrics write more often than the grid states it) is never the one
 * heard, so the words run on past it to the next chord that starts later.
 */
internal fun sungWordsOf(lines: List<ChordProLine>, bars: SungBars): List<SungWords> {
    val chords = bars.chords
    val words = arrayOfNulls<SungWords>(chords.size)
    var next: SungWordPlace? = null
    for (index in chords.indices.reversed()) {
        val chord = chords[index]
        val place = lines.placeOf(chord.line, chord.chord)
        words[index] = SungWords(from = place, until = next, color = lines.chordOf(chord.line, chord.chord)?.color)
        if (chords.getOrNull(index - 1)?.from != chord.from) next = place
    }
    return words.map { it!! }
}

/**
 * The words of each of [bars]' pickups ([SungBars.pickups], in order): from it to the next pickup, the last one's up to
 * the first chord its play sounds.
 */
internal fun pickupWordsOf(lines: List<ChordProLine>, bars: SungBars): List<SungWords> {
    val next = bars.chords.firstOrNull()?.let { lines.placeOf(it.line, it.chord) }
    return bars.pickups.mapIndexed { index, pickup ->
        SungWords(
            from = lines.placeOf(pickup.line, pickup.chord),
            until = bars.pickups.getOrNull(index + 1)?.let { lines.placeOf(it.line, it.chord) } ?: next,
            color = lines.chordOf(pickup.line, pickup.chord)?.color,
        )
    }
}

/**
 * The words a section opens with before the first chord of [bars], its play's first (`Oh, [G]give me a home`): sung while
 * the play before it still sounds, in the page's chord colour, as that play's chord is none of this section's. Null where
 * there are none: the chord opens its line or follows nothing sung (a verse number such as `2.` or `3)`, a quote mark,
 * no letter or digit), a line of words stands before it (a part of the song, never a lead-in), or the section opens
 * with pickups, which are placed by their chords ([pickupWordsOf]).
 */
internal fun leadInWordsOf(lines: List<ChordProLine>, bars: SungBars): SungWords? {
    val first = bars.chords.firstOrNull()?.takeIf { bars.pickups.isEmpty() } ?: return null
    val place = lines.placeOf(first.line, first.chord)
    val line = lines[first.line] as? ChordProLine.Lyrics ?: return null
    if (!line.text.take(place.position).isSung() || lines.take(first.line).any { it is ChordProLine.Lyrics && it.text.isNotBlank() }) return null
    return SungWords(from = SungWordPlace.startOf(first.line), until = place, color = null)
}

/** Whether these words before a line's first chord hold something sung: a letter or a digit past a verse number. */
private fun String.isSung() = replaceFirst(VERSE_NUMBER, "").any { it.isLetterOrDigit() }

private val VERSE_NUMBER = Regex("""^\s*\d+[.)]""")

private fun List<ChordProLine>.chordOf(line: Int, chord: Int) = (getOrNull(line) as? ChordProLine.Lyrics)?.chords?.getOrNull(chord)

private fun List<ChordProLine>.placeOf(line: Int, chord: Int) = SungWordPlace(line = line, chord = chord, position = chordOf(line, chord)?.position ?: 0)
