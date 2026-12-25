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

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PdfParagraphsTest {
    private suspend fun read(lines: List<Pair<Double, String>>): List<String> {
        var y = 760.0
        val content = lines.joinToString(" ", prefix = "BT /F1 10 Tf ", postfix = " ET") { (step, text) ->
            y -= step
            "1 0 0 1 50 $y Tm ($text) Tj"
        }
        return PdfTextExtractor.extract(PdfTestWriter.song(content)).pages.single().lines.map { line -> line.spans.joinToString("") { it.text } }
    }

    @Test
    fun `a stanza break set tighter than two lines is read from the document’s own leading`() = runTest {
        val stanza = listOf(18.0 to "First line", 12.0 to "Second line", 12.0 to "Third line", 12.0 to "Fourth line")
        assertEquals(
            listOf("First line", "Second line", "Third line", "Fourth line", "", "First line", "Second line", "Third line", "Fourth line", "", "First line", "Second line", "Third line", "Fourth line"),
            read(stanza + stanza + stanza),
        )
    }

    @Test
    fun `the longer step from a lyric to the next chord row is no stanza break but a gap beyond it is`() = runTest {
        val pair = listOf(13.0 to "G C", 11.0 to "Lyric line")
        val stanza = listOf(19.0 to "G C", 11.0 to "Lyric line") + pair + pair
        assertEquals(
            listOf("G C", "Lyric line", "G C", "Lyric line", "G C", "Lyric line", "", "G C", "Lyric line", "G C", "Lyric line", "G C", "Lyric line"),
            read(stanza + stanza),
        )
    }

    @Test
    fun `a line set apart on both sides by a gap is no stanza of its own`() = runTest {
        val stanza = listOf(18.0 to "First line", 12.0 to "Second line", 12.0 to "Third line", 12.0 to "Fourth line")
        val lyrics = listOf("First line", "Second line", "Third line", "Fourth line")
        assertEquals(
            listOf("Title", "Words by someone", "Music by someone else") + lyrics + "" + lyrics + "" + lyrics,
            read(listOf(0.0 to "Title", 18.0 to "Words by someone", 18.0 to "Music by someone else") + stanza + stanza + stanza),
        )
    }

    @Test
    fun `a line of spaces alone is a blank line only where the lines around it leave room for one`() = runTest {
        val stanza = listOf(12.0 to "G    C", 6.0 to "   ", 6.0 to "First line", 12.0 to "Am   F", 12.0 to "Second line", 12.0 to "G    C", 12.0 to "Third line", 12.0 to "Am   F", 12.0 to "Fourth line")
        assertEquals(
            (stanza.map { it.second }.filter { it.isNotBlank() } + "").let { it + it }.dropLast(1),
            read(stanza + (12.0 to "   ") + stanza).map { it.trim() },
        )
        // An editor's empty line in a small type parts two stanzas by little.
        val verse = listOf("First line", "Second line", "Third line", "Fourth line").map { 12.0 to it }
        assertEquals((verse.map { it.second } + "").let { it + it }.dropLast(1), read(verse + (7.0 to "   ") + (7.0 to "First line") + verse.drop(1)).map { it.trim() })
    }

    @Test
    fun `chords set right of the words at heights of their own put no blank line between the words`() = runTest {
        val lyrics = (0..9).map { Triple(50, 760.0 - it * 13.4, "Line $it of the song") }
        val chords = (0..5).map { Triple(400, 754.0 - it * 19.6, "G    C    D") }
        val content = (lyrics + chords).joinToString(" ", prefix = "BT /F1 10 Tf ", postfix = " ET") { (x, y, text) -> "1 0 0 1 $x $y Tm ($text) Tj" }
        val lines = PdfTextExtractor.extract(PdfTestWriter.song(content)).pages.single().lines.map { line -> line.spans.joinToString("") { it.text } }

        assertEquals((0..9).map { "Line $it" }, lines.filter { it.isEmpty() || it.startsWith("Line") }.map { it.take(6) })
    }

    @Test
    fun `a chord row right of the words beside a blank line between two stanzas leaves it`() = runTest {
        val lyrics = (0..9).map { Triple(50, 760.0 - it * 13.4 - (if (it >= 4) 13.4 else 0.0), "Line $it of the song") }
        val chords = (0..5).map { Triple(400, 754.0 - it * 19.6, "G    C    D") }
        val content = (lyrics + chords).joinToString(" ", prefix = "BT /F1 10 Tf ", postfix = " ET") { (x, y, text) -> "1 0 0 1 $x $y Tm ($text) Tj" }
        val lines = PdfTextExtractor.extract(PdfTestWriter.song(content)).pages.single().lines.map { line -> line.spans.joinToString("") { it.text } }

        assertEquals(((0..3).map { "Line $it" } + "" + (4..9).map { "Line $it" }), lines.filter { it.isEmpty() || it.startsWith("Line") }.map { it.take(6) })
    }

    @Test
    fun `a column set more than two ems apart throughout has blank lines only where a gap stands out from its leading`() = runTest {
        // Chrome sets an Indic script's lines this far apart, its chord rows too.
        val pair = listOf(22.5 to "G C", 22.0 to "Lyric line")
        val stanza = listOf(45.0 to "G C", 22.0 to "Lyric line") + pair + pair
        assertEquals(
            listOf("G C", "Lyric line", "G C", "Lyric line", "G C", "Lyric line", "", "G C", "Lyric line", "G C", "Lyric line", "G C", "Lyric line"),
            read(stanza + stanza),
        )
    }
}
