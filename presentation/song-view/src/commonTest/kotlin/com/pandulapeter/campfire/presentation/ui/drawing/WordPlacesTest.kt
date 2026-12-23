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

import kotlin.test.Test
import kotlin.test.assertEquals

class WordPlacesTest {

    /** "One two" with three characters of padding before "two". */
    private val padded = WordPlaces(written = listOf(0, 4), drawn = listOf(0, 7))

    @Test
    fun `every character is found where it is drawn and back`() {
        (0..7).forEach { assertEquals(it, padded.writtenOf(padded.drawnOf(it))) }
        assertEquals(listOf(0, 3, 7, 10), listOf(0, 3, 4, 7).map(padded::drawnOf))
    }

    @Test
    fun `a place among the padding is where the words go on`() {
        assertEquals(listOf(4, 4, 4), listOf(4, 5, 6).map(padded::writtenOf))
    }

    @Test
    fun `words before the first chord and words of a line with none stand as written`() {
        assertEquals(1, WordPlaces(written = listOf(2), drawn = listOf(5)).drawnOf(1))
        assertEquals(1, WordPlaces(written = listOf(2), drawn = listOf(5)).writtenOf(1))
        assertEquals(9, WordPlaces().writtenOf(WordPlaces().drawnOf(9)))
    }

    @Test
    fun `a text written into another one is followed through both`() {
        // "One two" with a picture's room of two before "two", then padded by three before the chord on "wo".
        val both = WordPlaces(written = listOf(4), drawn = listOf(6)).then(WordPlaces(written = listOf(0, 7), drawn = listOf(0, 10)))

        assertEquals(listOf(0, 3, 6, 10, 11), listOf(0, 3, 4, 5, 6).map(both::drawnOf))
        assertEquals(listOf(4, 4, 4, 5, 5), listOf(4, 5, 6, 9, 10).map(both::writtenOf))
    }
}
