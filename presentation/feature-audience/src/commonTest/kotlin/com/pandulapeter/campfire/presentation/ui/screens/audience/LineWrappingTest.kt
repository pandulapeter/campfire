/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class LineWrappingTest {

    @Test
    fun `a line that fits stays whole`() = assertEquals(listOf("Words to sing"), rowsOf("Words to sing", limit = 7f))

    @Test
    fun `a broken line leaves no word alone on its last row`() =
        assertEquals(listOf("One two three four", "five six seven"), rowsOf("One two three four five six seven", limit = 14.5f))

    @Test
    fun `a line is broken after a phrase where that is nearly as even`() =
        assertEquals(listOf("Oh my darling,", "oh my darling Clementine"), rowsOf("Oh my darling, oh my darling Clementine", limit = 14f))

    @Test
    fun `a script without blanks is broken between its characters and never before its punctuation`() {
        assertEquals(listOf("野", "山", "も、", "里", "も"), piecesOf("野山も、里も"))
        assertEquals(listOf("ラー", "メ", "ン"), piecesOf("ラーメン"))
    }

    @Test
    fun `a word longer than any screen is broken and a common one never`() {
        assertEquals(listOf("Donaudampfschifffahrt"), piecesOf("Donaudampfschifffahrt"))
        assertEquals(listOf(24, 24, 2), piecesOf("a".repeat(50)).map { it.length })
    }

    @Test
    fun `a character made of several is never broken`() = piecesOf("e\u0301".repeat(30) + "\uD83D\uDE00".repeat(30)).forEach { piece ->
        assertEquals(false, piece.first() == '\u0301' || piece.first().isLowSurrogate())
    }

    @Test
    fun `blanks at either end and between words belong to no word`() = assertEquals(listOf("a", "b"), piecesOf("  a   b "))

    @Test
    fun `a word wider than the row fits in none`() = assertNull(measured("Clementine").words.balancedRows(3f))

    @Test
    fun `a song written as one line takes time in proportion to its words`() = assertTakesTimeInProportion(
        wholeSize = 4096,
        inputOf = { size -> measured(List(size) { "word" }.joinToString(" ")).words },
        read = { words -> assertTrue(words.balancedRows(30f)!!.size > 1) },
    )

    private fun piecesOf(text: String) = unbreakableRunsOf(text).map { text.substring(it) }

    private fun rowsOf(text: String, limit: Float): List<String>? {
        val words = measured(text).words
        return words.balancedRows(limit)?.map { row -> text.substring(words[row.first].start, words[row.last].end) }
    }
}
