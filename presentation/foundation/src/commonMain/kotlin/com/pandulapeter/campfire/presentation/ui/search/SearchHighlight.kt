/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.search

/**
 * What a search is for, as the texts it found are marked with it ([rangesIn]): folded the way the search itself
 * compares, so that `acdc` marks `AC/DC` and `ete` marks `Été`.
 */
class SearchHighlight private constructor(
    private val query: String,
    private val words: List<String>,
    private val normalize: (String) -> String,
) {

    /**
     * The parts of [text] to mark, in order and never overlapping: every place that holds the query, else, for a query of
     * several words, each of them where they all stand in it, which is how the lyrics are found too ([SongLyrics.find]).
     */
    fun rangesIn(text: String): List<IntRange> = FoldedText(text).placesOf(query).ifEmpty { if (words.size > 1) wordsIn(text) else emptyList() }

    /** Every word of [text] that is one of [words], the last of which may only have been begun; none unless all are there. */
    private fun wordsIn(text: String): List<IntRange> {
        val found = mutableSetOf<String>()
        val ranges = mutableListOf<IntRange>()
        forEachWord(text) { start, end ->
            val word = text.substring(start, end)
            val folded = normalize(word)
            if (folded in words) {
                found += folded
                ranges += start until end
            } else if (folded.startsWith(words.last())) {
                found += words.last()
                FoldedText(word).placesOf(words.last()).firstOrNull()?.let { ranges += start + it.first..start + it.last }
            }
        }
        return if (found.size == words.size) ranges else emptyList()
    }

    /** A text folded a character at a time, so that every folded one is known by the character it came from. */
    private inner class FoldedText(private val text: String) {
        private val origins = mutableListOf<Int>()
        private val folded = buildString {
            text.forEachIndexed { index, character ->
                normalize(character.toString()).forEach {
                    append(it)
                    origins += index
                }
            }
        }

        fun placesOf(part: String): List<IntRange> = buildList {
            var start = folded.indexOf(part)
            while (start >= 0) {
                val end = start + part.length
                var last = origins[end - 1]
                // The marks written on the last letter, which the folding drops, are a part of it.
                while (last < text.lastIndex && text[last + 1].category in MARKS) last++
                add(origins[start]..last)
                start = folded.indexOf(part, startIndex = end)
            }
        }
    }

    companion object {
        private val MARKS = setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK)

        /**
         * The highlight of what was typed, null where it folds to nothing, which searches nothing.
         *
         * @param normalize The folding the search compares with (`NormalizeSearchTextUseCase`).
         */
        fun of(query: String, normalize: (String) -> String): SearchHighlight? = normalize(query).takeIf { it.isNotEmpty() }?.let { folded ->
            SearchHighlight(query = folded, words = LyricsQuery.of(query, normalize).words, normalize = normalize)
        }
    }
}
