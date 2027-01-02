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

/**
 * How the words of one line became another's, told by the words nearly the same in both, whatever their case and punctuation:
 * what stands on a word goes to where that word is.
 *
 * @property keptLetters How many letters of the line are still there.
 */
internal class LineRewording private constructor(private val kept: List<Pair<IntRange, IntRange>>, val keptLetters: Int, private val before: String, private val after: String) {

    /** Where the character at [position] of the line is now, one of a word that is gone standing between those around it. */
    fun moved(position: Int): Int {
        val previous = kept.indexOfLast { (word, _) -> word.first <= position }
        val (word, wordNow) = kept.getOrNull(previous) ?: (-1..-1 to -1..-1)
        val offset = position - word.first
        if (previous >= 0 && position <= word.last + 1) return wordNow.first + movedWithin(before.substring(word), after.substring(wordNow), offset)
        val next = kept.getOrNull(previous + 1)?.second?.first ?: after.length
        return minOf(wordNow.last + position - word.last, next)
    }

    /** The place [offset] of [word] in [wordNow], a letter that is gone standing right after the one before it. */
    private fun movedWithin(word: String, wordNow: String, offset: Int): Int {
        if (offset == word.length) return wordNow.length
        val places = placesOf(word, wordNow)
        return places[offset].takeIf { it >= 0 } ?: ((places.take(offset).lastOrNull { it >= 0 } ?: -1) + 1)
    }

    companion object {

        /** How [before] became [after], null unless at least half of the letters of both are kept: a new line sharing a word is another line. */
        fun of(before: String, after: String): LineRewording? {
            if (before.isEmpty() || before.length.toLong() * after.length > MAX_COMPARISONS) return null
            val letters = lettersOf(before)
            // Divided into words or syllables otherwise, if at all: no word need be there, and every letter is.
            if (letters == lettersOf(after)) return LineRewording(listOf(before.indices to after.indices), keptLetters = letters.length, before = before, after = after)
            val words = wordsOf(before)
            val wordsNow = wordsOf(after)
            val kept = Array(words.size + 1) { IntArray(wordsNow.size + 1) }
            val alike = words.map { word -> IntArray(wordsNow.size) { keptLettersOf(word.letters, wordsNow[it].letters) } }
            for (word in words.indices.reversed()) {
                for (now in wordsNow.indices.reversed()) {
                    val paired = if (alike[word][now] > 0) alike[word][now] + kept[word + 1][now + 1] else 0
                    kept[word][now] = maxOf(paired, kept[word + 1][now], kept[word][now + 1])
                }
            }
            val keptLetters = kept[0][0]
            if (keptLetters == 0 || keptLetters * 2 < maxOf(words.sumOf { it.letters.length }, wordsNow.sumOf { it.letters.length })) return null
            val pairs = mutableListOf<Pair<IntRange, IntRange>>()
            var word = 0
            var now = 0
            while (word < words.size && now < wordsNow.size) {
                val paired = alike[word][now]
                when {
                    paired > 0 && kept[word][now] == paired + kept[word + 1][now + 1] -> pairs += words[word++].range to wordsNow[now++].range
                    kept[word][now] == kept[word][now + 1] -> now++
                    else -> word++
                }
            }
            return LineRewording(kept = pairs, keptLetters = keptLetters, before = before, after = after)
        }

        /** The letters two words have in common in order, 0 where those are not most of both: a corrected word, not another one. */
        private fun keptLettersOf(word: String, other: String): Int {
            if (word == other) return word.length
            val needed = maxOf(word.length, other.length) * 3
            if (minOf(word.length, other.length) * 4 < needed) return 0
            return placesOf(word, other).count { it >= 0 }.takeIf { it * 4 >= needed } ?: 0
        }

        private fun placesOf(word: String, other: String) = MovedLines.placesInOrder(word.map { it.lowercase() }, other.map { it.lowercase() })

        /** What [words] are whatever their case, punctuation, and spaces. */
        fun lettersOf(words: String) = words.filter(Char::isLetterOrDigit).lowercase()

        /** Two lines of a thousand characters, far over any song's. */
        private const val MAX_COMPARISONS = 1_000_000L

        private class Word(val range: IntRange, val letters: String)

        /** The words of [line] with a letter in them. */
        private fun wordsOf(line: String): List<Word> {
            val words = mutableListOf<Word>()
            var start = -1
            for (index in 0..line.length) {
                val isInWord = index < line.length && !line[index].isWhitespace()
                if (isInWord && start < 0) start = index
                if (!isInWord && start >= 0) {
                    val letters = lettersOf(line.substring(start, index))
                    if (letters.isNotEmpty()) words += Word(start until index, letters)
                    start = -1
                }
            }
            return words
        }
    }
}
