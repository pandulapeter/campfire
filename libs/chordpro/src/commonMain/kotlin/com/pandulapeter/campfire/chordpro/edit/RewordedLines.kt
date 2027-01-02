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

import kotlin.math.abs

/**
 * The lines of lyrics that are not in the text it was changed into as they were, looked for among the new ones standing where
 * they did: a typo corrected, a word replaced. A guess, however good, so nothing found here may be written into a song.
 */
internal object RewordedLines {

    /**
     * Where the lines of [before] that [places] has nowhere (-1) are in [after], both by their words: among the lines there that
     * no line was before. Lines missing side by side keep their order, paired so that the most of their words are kept.
     */
    fun of(before: List<String>, after: List<String>, places: IntArray): Map<Int, Int> {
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

    private fun pair(before: List<String>, lines: List<Int>, after: List<String>, candidates: List<Int>): List<Pair<Int, Int>> {
        if (lines.size.toLong() * candidates.size > MAX_PAIRS) return emptyList()
        val alike = lines.mapIndexed { line, place ->
            val across = line * candidates.size / lines.size
            candidates.mapIndexed { candidate, now -> if (abs(candidate - across) > REACH) 0 else LineRewording.of(before[place], after[now])?.keptLetters ?: 0 }
        }
        // The most letters kept by the lines from one on among the candidates from one on.
        val kept = Array(lines.size + 1) { IntArray(candidates.size + 1) }
        for (line in lines.indices.reversed()) {
            for (candidate in candidates.indices.reversed()) {
                val paired = if (alike[line][candidate] > 0) alike[line][candidate] + kept[line + 1][candidate + 1] else 0
                kept[line][candidate] = maxOf(paired, kept[line + 1][candidate], kept[line][candidate + 1])
            }
        }
        val pairs = mutableListOf<Pair<Int, Int>>()
        var line = 0
        var candidate = 0
        while (line < lines.size && candidate < candidates.size) {
            val letters = alike[line][candidate]
            when {
                letters > 0 && kept[line][candidate] == letters + kept[line + 1][candidate + 1] -> pairs += lines[line++] to candidates[candidate++]
                kept[line][candidate] == kept[line][candidate + 1] -> candidate++
                else -> line++
            }
        }
        return pairs
    }

    /** How far from where it would be among the new lines a missing one is looked for, or every two lines of a long song would be compared. */
    private const val REACH = 20

    /** A thousand lines missing side by side, far over any song's. */
    private const val MAX_PAIRS = 1_000_000L
}
