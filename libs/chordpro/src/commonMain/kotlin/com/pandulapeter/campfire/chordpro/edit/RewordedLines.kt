/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.math.abs

/**
 * The lines of lyrics that are not in the text it was changed into as they were, looked for among the new ones standing where
 * they did: a typo corrected, a word replaced, the chords of a line of them. A guess, however good, so nothing found here may
 * be written into a song.
 */
internal object RewordedLines {

    /**
     * Where the lines of [before] that [places] has nowhere (-1) are in [after]: among the lines there that no line was before.
     * Lines missing side by side keep their order, paired so that the most of their words are kept.
     */
    fun of(before: List<ChordProLine.Lyrics>, after: List<ChordProLine.Lyrics>, places: IntArray): Map<Int, Int> {
        val taken = places.filterTo(HashSet()) { it >= 0 }
        val found = HashMap<Int, Int>()
        var start = 0
        while (start < before.size) {
            var end = start
            while (end < before.size && places[end] < 0) end++
            if (end > start) {
                // Parted where the line above and the one below went to different places, as a part that was moved has them.
                val belowPrevious = newFrom(if (start == 0) 0 else places[start - 1] + 1, step = 1) { it < after.size && it !in taken }
                val aboveNext = newFrom((if (end == before.size) after.size else places[end]) - 1, step = -1) { it >= 0 && it !in taken && it != belowPrevious.lastOrNull() }
                pair(before, (start until end).toList(), after, belowPrevious + aboveNext.asReversed()).forEach { (line, place) ->
                    found[line] = place
                    taken += place
                }
            }
            start = end + 1
        }
        return found
    }

    /** The places from [from] on, up to the first that is not [isNew]. */
    private inline fun newFrom(from: Int, step: Int, isNew: (Int) -> Boolean): List<Int> = buildList {
        var place = from
        while (isNew(place)) {
            add(place)
            place += step
        }
    }

    private fun pair(before: List<ChordProLine.Lyrics>, lines: List<Int>, after: List<ChordProLine.Lyrics>, candidates: List<Int>): List<Pair<Int, Int>> {
        if (lines.size.toLong() * candidates.size > MAX_PAIRS) return emptyList()
        val added = candidates.size - lines.size
        val alike = lines.mapIndexed { line, place ->
            IntArray(candidates.size) { candidate -> if (minOf(abs(candidate - line), abs(candidate - line - added)) > REACH) 0 else alikenessOf(before[place], after[candidates[candidate]]) }
        }
        return AlikePairs.of(alike, candidates.size).map { (line, candidate) -> lines[line] to candidates[candidate] }
    }

    /**
     * How much two lines have in common. Any two of chords alone are a pair, as all of the chords change in a song moved to
     * another key, and two of the same chords the better one: but not by so much that as many rows as before are not each the
     * one in its place, where one became what another was.
     */
    private fun alikenessOf(line: ChordProLine.Lyrics, lineNow: ChordProLine.Lyrics) = when {
        line.isOfChordsAlone != lineNow.isOfChordsAlone -> 0
        !line.isOfChordsAlone -> LineRewording.of(line.text, lineNow.text)?.keptLetters ?: 0
        line.chords.map { it.name } == lineNow.chords.map { it.name } -> SAME_CHORDS
        else -> OTHER_CHORDS
    }

    /** Whether the line is a row of chords with no words: nothing but its place and its chords tells it from another. */
    val ChordProLine.Lyrics.isOfChordsAlone get() = chords.isNotEmpty() && text.none(Char::isLetterOrDigit)

    private const val SAME_CHORDS = 3
    private const val OTHER_CHORDS = 2

    /**
     * How far from where it would be, were all the lines added in one place after it or before it, a missing line is looked for:
     * every two lines of a long song would be compared otherwise.
     */
    private const val REACH = 20

    /** A thousand lines missing side by side, far over any song's. */
    private const val MAX_PAIRS = 1_000_000L
}
