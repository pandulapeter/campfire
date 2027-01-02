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

import com.pandulapeter.campfire.chordpro.ChordProParser

/** Where the lines of a text are in the text it was changed into meanwhile, by their words: a line's chords may have changed too. */
internal object MovedLines {

    /**
     * Where each of [wanted], places in [before], is in [after], one that is gone left out and no two at one place. The lines
     * keep their order, so that one of several equal ones is still told from the others by what stands around it; one out of
     * that order (its part was moved) is the equal one nearest that is no other line's. Two lines are equal where [wordsOf] is.
     */
    fun placesOf(before: List<String>, after: List<String>, wanted: Set<Int>, wordsOf: (String) -> String = ::wordsOf): Map<Int, Int> {
        val shorter = minOf(before.size, after.size)
        var start = 0
        while (start < shorter && before[start] == after[start]) start++
        var end = 0
        while (end < shorter - start && before[before.lastIndex - end] == after[after.lastIndex - end]) end++
        val changedBefore = before.subList(start, before.size - end).map(wordsOf)
        val changedAfter = after.subList(start, after.size - end).map(wordsOf)
        val inOrder = placesInOrder(changedBefore, changedAfter)
        val free by lazy { FreePlaces(changedAfter, taken = inOrder.filter { it >= 0 }.toSet()) }
        return buildMap {
            wanted.sorted().forEach { place ->
                val changed = place - start
                when {
                    changed < 0 -> put(place, place)
                    changed >= changedBefore.size -> put(place, place + after.size - before.size)
                    inOrder[changed] >= 0 -> put(place, start + inOrder[changed])
                    else -> free.takeNearest(changedBefore[changed], changed)?.let { put(place, start + it) }
                }
            }
        }
    }

    /** The places of [lines] no line has yet, by what the lines say; each but those [taken] is handed out once. */
    private class FreePlaces(lines: List<String>, taken: Set<Int>) {

        private val byWords = lines.indices.filter { it !in taken }.groupBy { lines[it] }.mapValues { (_, places) -> Places(places) }

        fun takeNearest(words: String, place: Int): Int? = byWords[words]?.takeNearest(place)

        /**
         * Some places in order, each step leading past those handed out: a song of one line over and over would otherwise be
         * looked through whole for each of them. [next] is the first one left from an index on, [previous] the one after the
         * last one left before it.
         */
        private class Places(private val places: List<Int>) {

            private val next = IntArray(places.size + 1) { it }
            private val previous = IntArray(places.size + 1) { it }

            /** The one nearest to [place], the earlier of two as near, null where none is left. */
            fun takeNearest(place: Int): Int? {
                val from = places.binarySearch(place).let { if (it < 0) -it - 1 else it }
                val after = next.endOf(from)
                val before = previous.endOf(from) - 1
                val isBefore = before >= 0 && (after == places.size || place - places[before] <= places[after] - place)
                val nearest = if (isBefore) before else after
                if (nearest == places.size) return null
                next[nearest] = nearest + 1
                previous[nearest + 1] = nearest
                return places[nearest]
            }

            private fun IntArray.endOf(from: Int): Int {
                var end = from
                while (this[end] != end) end = this[end]
                var at = from
                while (this[at] != end) at = this[at].also { this[at] = end }
                return end
            }
        }
    }

    /** A line of lyrics by its words alone, which strokes hang from, and any other as written. */
    private fun wordsOf(line: String) = if (line.trimStart().startsWith('{')) line else ChordProParser.parseLyrics(line).text

    /**
     * Where each of [before] is among [after] in their longest common subsequence, -1 for one that is not in it: every one of
     * two texts too long to compare every line with every other.
     */
    fun placesInOrder(before: List<String>, after: List<String>): IntArray {
        val places = IntArray(before.size) { -1 }
        val width = after.size + 1
        if ((before.size + 1L) * width > MAX_COMPARISONS) return places
        val common = IntArray((before.size + 1) * width)
        for (i in before.indices.reversed()) {
            for (j in after.indices.reversed()) {
                common[i * width + j] = if (before[i] == after[j]) common[(i + 1) * width + j + 1] + 1 else maxOf(common[(i + 1) * width + j], common[i * width + j + 1])
            }
        }
        var i = 0
        var j = 0
        while (i < before.size && j < after.size) {
            when {
                before[i] == after[j] -> places[i++] = j++
                common[(i + 1) * width + j] >= common[i * width + j + 1] -> i++
                else -> j++
            }
        }
        return places
    }

    /** Two texts of a thousand changed lines, far over any song's and little enough to be compared at once. */
    private const val MAX_COMPARISONS = 1_000_000L
}
