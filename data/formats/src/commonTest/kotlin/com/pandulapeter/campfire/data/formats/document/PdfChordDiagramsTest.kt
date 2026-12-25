/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.document

import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.Positioned
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals

class PdfChordDiagramsTest {

    @Test
    fun `a row of one long word takes time in proportion to its length`() {
        assertTakesTimeInProportion(
            wholeSize = 160_000,
            inputOf = { size -> List(size) { Positioned(ChordSheet.Span("a", it * 6.0, it * 6.0 + 6.0, 10.0), 0.0) } },
        ) { word ->
            assertEquals(word.size, PdfChordDiagrams.withoutDiagrams(word).size)
        }
    }

    @Test
    fun `a row of words with a band between every two takes time in proportion to its length`() {
        assertTakesTimeInProportion(
            wholeSize = 64_000,
            inputOf = { size -> List(size) { Positioned(ChordSheet.Span("a", it * 3.0, it * 3.0 + 0.6, 1.0), 0.0) } },
        ) { words ->
            assertEquals(words.size, PdfChordDiagrams.withoutDiagrams(words).size)
        }
    }

    @Test
    fun `a column of diagrams beside the song is left out of its rows`() {
        val song = listOf(
            text("C", x = 60.0, y = 80.0, size = 11.0),
            text("Oh Danny boy", x = 40.0, y = 94.0, size = 11.0),
            text("F", x = 60.0, y = 160.0, size = 11.0),
            text("From glen to glen", x = 40.0, y = 174.0, size = 11.0),
        )
        val diagrams = listOf(
            text("C", x = 530.0, y = 80.0, size = 11.0),
            text("1", x = 545.0, y = 105.0, size = 6.0),
            text("2", x = 529.0, y = 113.0, size = 6.0),
            text("3", x = 521.0, y = 121.0, size = 6.0),
            text("F", x = 530.0, y = 158.0, size = 11.0),
            text("1", x = 513.0, y = 180.0, size = 6.0),
            text("1", x = 553.0, y = 180.0, size = 6.0),
        )
        assertEquals(song.flatten(), PdfChordDiagrams.withoutDiagrams((song + diagrams).flatten()))
    }

    @Test
    fun `a second column of the song beside it stays`() {
        val glyphs = listOf(
            text("C", x = 60.0, y = 80.0, size = 11.0),
            text("Oh Danny boy", x = 40.0, y = 94.0, size = 11.0),
            text("G", x = 330.0, y = 80.0, size = 11.0),
            text("The summer's gone", x = 310.0, y = 94.0, size = 11.0),
            text("Am", x = 330.0, y = 120.0, size = 11.0),
            text("4", x = 330.0, y = 134.0, size = 6.0),
        ).flatten()
        assertEquals(glyphs, PdfChordDiagrams.withoutDiagrams(glyphs))
    }

    @Test
    fun `the signs of a diagram named in the type of the song are left out`() {
        val names = text("Am", x = 130.0, y = 94.0, size = 9.0)
        val song = text("Oh Danny boy", x = 40.0, y = 114.0, size = 10.0) + text("the pipes are calling", x = 40.0, y = 140.0, size = 10.0)
        val signs = listOf(
            text("\u00d7", x = 119.0, y = 100.0, size = 7.0),
            text("\u25e6", x = 126.0, y = 101.0, size = 10.0),
            text("\u25e6", x = 149.0, y = 101.0, size = 10.0),
            text("\u2022", x = 143.0, y = 107.0, size = 12.0),
            // The muted string of a diagram further along, whose dots are further down.
            text("\u00d7", x = 300.0, y = 100.0, size = 7.0),
            // On the baseline of a line of the song.
            text("\u2022", x = 137.0, y = 114.0, size = 12.0),
        ).flatten()
        assertEquals(names + song, PdfChordDiagrams.withoutDiagrams(names + song + signs))
    }

    @Test
    fun `the bullets of a list stay`() {
        val list = List(6) { line -> text("\u2022", x = 40.0, y = 80.0 + line * 12.0, size = 10.0) + text("Oh Danny boy", x = 52.0, y = 80.0 + line * 12.0, size = 10.0) }
        // Those of a second column, half a line lower.
        val beside = List(6) { line -> text("\u2022", x = 300.0, y = 86.0 + line * 12.0, size = 10.0) + text("The pipes", x = 312.0, y = 86.0 + line * 12.0, size = 10.0) }
        assertEquals((list + beside).flatten(), PdfChordDiagrams.withoutDiagrams((list + beside).flatten()))
    }

    @Test
    fun `a page of nothing but signs takes time in proportion to them`() {
        assertTakesTimeInProportion(
            wholeSize = 128_000,
            inputOf = { size -> List(size) { Positioned(ChordSheet.Span("\u2022", it * 6.0, it * 6.0 + 6.0, 10.0), it % 2 * 5.0) } },
        ) { signs ->
            assertEquals(0, PdfChordDiagrams.withoutDiagrams(signs).size)
        }
    }

    /** [value]'s glyphs, each 0.6 of [size] wide, from [x] on the baseline [y]. */
    private fun text(value: String, x: Double, y: Double, size: Double) = value.mapIndexed { index, character ->
        val start = x + index * size * 0.6
        Positioned(ChordSheet.Span(character.toString(), start, start + size * 0.6, size), y)
    }
}
