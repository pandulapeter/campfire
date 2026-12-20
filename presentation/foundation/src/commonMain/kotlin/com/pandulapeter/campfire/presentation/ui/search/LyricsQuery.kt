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
 * What was typed into a search, as the songs' lyrics are asked for it ([SongLyrics.find]): its words, folded.
 *
 * @param phrase The words with a space between any two, empty for a query of none.
 */
data class LyricsQuery(val phrase: String) {

    /** Every word once, the last one being the only one that may still be being typed and so match the start of a word. */
    internal val words = phrase.split(' ').let { words -> words.dropLast(1).filter { it != words.last() }.distinct() + words.last() }

    /** Whether the lyrics are searched at all: one or two letters are in nearly every song, and would find the library. */
    val isLongEnough = phrase.count { it != ' ' } >= MIN_LETTERS

    companion object {
        val Empty = LyricsQuery("")
        private const val MIN_LETTERS = 3

        /** @param normalize The folding the titles are searched with (`NormalizeSearchTextUseCase`). */
        fun of(text: String, normalize: (String) -> String) = LyricsQuery(buildString { appendFoldedWords(text, this, normalize) })
    }
}
