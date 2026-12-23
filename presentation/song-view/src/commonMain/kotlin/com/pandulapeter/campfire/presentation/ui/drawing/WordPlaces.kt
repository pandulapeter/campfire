/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

/**
 * Where the characters of a line's words are in the text it is drawn as, which holds padding or chords among them: from
 * [written], ascending places in the words, on, they stand at [drawn], until the next. Before the first the two agree.
 */
internal class WordPlaces(val written: List<Int> = emptyList(), val drawn: List<Int> = emptyList()) {

    fun drawnOf(position: Int): Int {
        val piece = written.indexOfLast { it <= position }
        return if (piece < 0) position else drawn[piece] + position - written[piece]
    }

    /** The place in the words of [offset], one among what stands between two pieces of them being where the next starts. */
    fun writtenOf(offset: Int): Int {
        val piece = drawn.indexOfLast { it <= offset }
        val position = if (piece < 0) offset else written[piece] + offset - drawn[piece]
        return position.coerceAtMost(written.getOrNull(piece + 1) ?: Int.MAX_VALUE)
    }
    /** Where the words are in a text that this one, as drawn, is written into by [next]. */
    fun then(next: WordPlaces): WordPlaces {
        val places = written.indices.map { written[it] to next.drawnOf(drawn[it]) } + next.written.indices.map { writtenOf(next.written[it]) to next.drawn[it] }
        return places.sortedBy { it.second }.let { sorted -> WordPlaces(written = sorted.map { it.first }, drawn = sorted.map { it.second }) }
    }
}
