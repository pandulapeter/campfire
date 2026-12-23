/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

/** What was typed over the words of one line, as the stretches of it that changed, in order: what makes one or more lines of it. */
internal class WordChange private constructor(private val stretches: List<Stretch>) {

    /** The characters from [start] until [end] of the line replaced by [words], which hold a line break where it was split. */
    private class Stretch(val start: Int, val end: Int, val words: String)

    /** The [stroke] drawn on the line as it is written after the change, and which of the lines it is on then ([LyricMarkLines.edited]). */
    fun moved(stroke: String): Pair<Int, String> {
        var written = stroke
        stretches.indices.reversed().forEach { index ->
            val stretch = stretches[index]
            val lines = LyricMarkLines.edited(listOf(written), stretch.start, stretch.end, stretch.words)
            val line = lines.indexOfFirst { it.isNotEmpty() }
            written = lines[line].single()
            if (line > 0) return line + stretches.take(index).sumOf { before -> before.words.count { it == '\n' } } to written
        }
        return 0 to written
    }

    companion object {

        /**
         * How the words [before] became [after], the lines they may have been split into, those past their last word left out.
         * Null where too few of the letters are still there to say that they are the same words.
         */
        fun of(before: String, after: List<String>): WordChange? {
            val whole = after.joinToString("\n")
            val last = stretchesOf(before, whole).lastOrNull()
            // Only what follows the last of the words reaches the end, so the lines starting in it are none of theirs.
            val keptEnd = if (last == null || last.end < before.length) whole.length else whole.length - last.words.length
            var count = 1
            var start = after.first().length + 1
            while (count < after.size && start < keptEnd) start += after[count++].length + 1
            val words = after.take(count).joinToString("\n")
            val stretches = stretchesOf(before, words)
            val letters = before.count { !it.isWhitespace() }
            val kept = letters - stretches.sumOf { stretch -> before.substring(stretch.start, stretch.end).count { !it.isWhitespace() } }
            return if (kept == 0 || kept * 2 < minOf(letters, words.count { !it.isWhitespace() })) null else WordChange(stretches)
        }

        /** The stretches between the words the two have in common in order, each without the letters it starts and ends with in both. */
        private fun stretchesOf(before: String, after: String): List<Stretch> {
            val wordsBefore = wordsOf(before)
            val wordsAfter = wordsOf(after)
            val places = MovedLines.placesInOrder(wordsBefore.map { before.substring(it) }, wordsAfter.map { after.substring(it) })
            val stretches = mutableListOf<Stretch>()
            var start = 0
            var startAfter = 0
            fun close(end: Int, endAfter: Int) {
                val old = before.substring(start, end)
                val new = after.substring(startAfter, endAfter)
                if (old == new) return
                val opening = old.commonPrefixWith(new).length
                val closing = old.drop(opening).commonSuffixWith(new.drop(opening)).length
                stretches += Stretch(start + opening, end - closing, new.substring(opening, new.length - closing))
            }
            places.forEachIndexed { word, place ->
                if (place < 0) return@forEachIndexed
                close(wordsBefore[word].first, wordsAfter[place].first)
                start = wordsBefore[word].last + 1
                startAfter = wordsAfter[place].last + 1
            }
            close(before.length, after.length)
            return stretches
        }

        private fun wordsOf(text: String): List<IntRange> {
            val words = mutableListOf<IntRange>()
            var start = -1
            for (index in 0..text.length) {
                val isLetter = index < text.length && !text[index].isWhitespace()
                if (isLetter && start < 0) start = index
                if (!isLetter && start >= 0) {
                    words += start until index
                    start = -1
                }
            }
            return words
        }
    }
}
