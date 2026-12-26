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

import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** A long conversion that lets its caller's other work go on ([ChordSheetConverter.convertInSteps]). */
class ChordSheetConverterStepsTest {

    private fun line(text: String, size: Double = 10.0) =
        ChordSheet.Line(listOf(ChordSheet.Span(text = text, start = 0.0, end = text.length * size / 2, size = size, isMonospace = true)))

    private val book = ChordSheet(
        List(SONGS) { song ->
            val name = "Song " + ('A' + song / 26) + ('a' + song % 26)
            ChordSheet.Page(listOf(line(name, size = 20.0), line("G         D"), line("Down by the river of $name"), line("C         G"), line("We sang until morning")))
        },
    )

    @Test
    fun `a book is converted in several pieces a song into what it is converted into at once`() = runTest {
        var pauses = 0
        val songs = ChordSheetConverter.convertInSteps(book) {
            pauses++
            yield()
        }

        assertEquals(SONGS, songs.size)
        assertEquals(ChordSheetConverter.convert(book), songs)
        assertTrue(pauses > SONGS * 8, "$pauses pauses")
    }

    @Test
    fun `a pause that throws ends the conversion`() = runTest {
        var pauses = 0
        assertFailsWith<IllegalStateException> { ChordSheetConverter.convertInSteps(book) { if (++pauses == SONGS * 3) error("Left") } }
        assertEquals(SONGS * 3, pauses)
    }

    private companion object {
        const val SONGS = 60
    }
}
