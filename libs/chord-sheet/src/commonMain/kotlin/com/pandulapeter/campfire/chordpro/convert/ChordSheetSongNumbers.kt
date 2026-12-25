/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

/** The numbers a songbook counts its songs by, printed before their titles. */
internal object ChordSheetSongNumbers {
    /**
     * How many characters of each opening's text, from its first that is not blank, are the book's number, for the
     * openings of [songs], in the document's order, that have one: nearly all from the first numbered one on do, rising by
     * one at most steps (a song the reading lost skips one, a chapter starts over). Titles that merely start with a number
     * (`7 Years`, `99 Problems`) do not count like that, and one among the counted ones follows no neighbour's number.
     */
    fun <T> leading(songs: Map<T, String>): Map<T, Int> {
        val numbered = songs.mapNotNull { (place, text) -> of(text)?.let { place to it } }
        val first = numbered.firstOrNull()?.first ?: return emptyMap()
        // `7a)` is the song after `7)`.
        val steps = numbered.zipWithNext { previous, next -> (next.second.value - previous.second.value).let { if (it == 0 && next.second.isLettered) 1 else it } }
        if (numbered.size < 3 || numbered.size * 5 < songs.keys.dropWhile { it != first }.size * 4 || steps.count { it == 1 } * 5 < steps.size * 4) return emptyMap()
        return numbered.filterIndexed { index, _ -> isStep(steps.getOrNull(index - 1)) || isStep(steps.getOrNull(index)) }.associate { (place, number) -> place to number.length }
    }

    private fun isStep(step: Int?) = step != null && step in 1..MOST_SKIPPED

    /** The number a [line] of the document opens with, and whether the numbering starts over behind it, with one no larger. */
    class Numbered(val line: Int, val value: Int, val isStartedOver: Boolean)

    /**
     * The longest run of lines in the document's order whose numbers rise by a few at most, as indices into [numbers].
     * Of two as long, the one with more lines the numbering starts over behind: a book's numbered verses rise as its songs
     * do, but a title has a first verse behind it, and a verse the next one. A link shorter than [fewestLines] lines is a
     * list's, no song's, and counts for nothing. Each number is looked up by the few before it, so the time is in
     * proportion to the lines.
     */
    fun longestChain(numbers: List<Numbered>, fewestLines: Int): List<Int> {
        val previous = IntArray(numbers.size) { -1 }
        val lengths = IntArray(numbers.size)
        val startsOver = IntArray(numbers.size)
        val byLength = compareBy<Int>({ lengths[it] }, { startsOver[it] })
        val bestByNumber = mutableMapOf<Int, Int>()
        numbers.forEachIndexed { index, number ->
            val from = (1..MOST_SKIPPED).mapNotNull { bestByNumber[number.value - it] }.maxWithOrNull(byLength)
            previous[index] = from ?: -1
            lengths[index] = if (from == null) 1 else lengths[from] + if (number.line - numbers[from].line >= fewestLines) 1 else 0
            startsOver[index] = (from?.let { startsOver[it] } ?: 0) + if (number.isStartedOver) 1 else 0
            if (bestByNumber[number.value]?.let { byLength.compare(it, index) <= 0 } != false) bestByNumber[number.value] = index
        }
        val last = lengths.indices.maxWithOrNull(byLength) ?: return emptyList()
        return generateSequence(last) { previous[it].takeIf { index -> index >= 0 } }.toList().asReversed()
    }

    class Number(val value: Int, val length: Int, val isLettered: Boolean)

    /** The number [text] opens with (`12`, `12.`, `012 -`, `12a)`), its length with the marks and blanks after it, where words follow. */
    fun of(text: String): Number? {
        val digits = text.takeWhile { it in '0'..'9' }
        if (digits.isEmpty() || digits.length > 4) return null
        val isLettered = text.getOrNull(digits.length)?.let { it in 'a'..'z' } == true && text.getOrNull(digits.length + 1)?.let { it in MARKS } == true
        val end = digits.length + if (isLettered) 1 else 0
        val between = text.drop(end).takeWhile { it.isWhitespace() || it in MARKS }
        val marks = between.length
        val next = text.getOrNull(end + marks) ?: return null
        // A title may open with a number of its own, which a mark and a blank set off (`88. 20 miles`).
        val isApart = between.any { it in MARKS } && between.last().isWhitespace() && text.any(Char::isLetter)
        return if (marks == 0 || next.isDigit() && !isApart) null else Number(digits.toInt(), end + marks, isLettered)
    }

    private const val MARKS = ".)|:-–"
    private const val MOST_SKIPPED = 3
}
