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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordSheetInlineBracketsTest {

    private fun line(text: String, size: Double = 10.0) = ChordSheet.Line(
        if (text.isEmpty()) emptyList()
        else text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), 20.0 + index * size * 0.6, 20.0 + (index + 1) * size * 0.6, size) },
    )

    /** A document's page: a title in a larger type, then its lines. */
    private fun page(title: String, vararg lines: String) = ChordSheet.Page(listOf(line(title, size = 18.0)) + lines.map(::line))

    @Test
    fun `a book with one chord in brackets among its words is still cut into its songs and their chord rows set`() {
        val songs = ChordSheetConverter.convert(
            ChordSheet(
                listOf(
                    page("Paper Boat", "Am         C", "Paper boat on the river"),
                    page("Tin Lantern", "G        D", "Lantern in the window", "", "What a [Em]quiet evening"),
                ),
            ),
        )

        assertEquals(
            listOf("{title: Paper Boat}\n\n[Am]Paper boat [C]on the river\n", "{title: Tin Lantern}\n\n[G]Lantern [D]in the window\n\nWhat a [Em]quiet evening\n"),
            songs,
        )
    }

    @Test
    fun `a book of chords in brackets among the words is cut into its songs and its chords stay where they stand`() {
        val songs = ChordSheetConverter.convert(
            ChordSheet(
                listOf(
                    page("Paper Boat", "Chorus", "[Am]Paper []boat [C]on the [N/A] river", "Down [] to the [F♯m]sea"),
                    page("Tin Lantern", "[G] [D]", "[G] Lantern in the [D] window", "[G] Lantern on the [D] wall", "[G] Lantern by the [D] door"),
                ),
            ),
        )

        assertEquals(2, songs.size, songs.toString())
        assertTrue("{start_of_chorus: Chorus}\n[Am]Paper boat [C]on the (N/A) river\nDown to the [F#m]sea\n{end_of_chorus}" in songs[0], songs[0])
        assertTrue("[G] [D]\n[G] Lantern in the [D] window\n" in songs[1], songs[1])
    }

    @Test
    fun `a chord row in brackets over a lyric without any is set into it in a song that has chords among its words too`() {
        val song = ChordSheetConverter.convert(ChordSheet(listOf(page("Paper Boat", "[Am]       [C]", "Paper boat on the river", "Down to [F]the sea")))).single()

        assertTrue("[Am]Paper boat [C]on the river\nDown to [F]the sea" in song, song)
    }

    @Test
    fun `a chord row over a lyric with a chord in brackets of its own stays above it`() {
        val song = ChordSheetConverter.convert(ChordSheet(listOf(page("Tin Lantern", "G        D", "What a [Em]quiet evening")))).single()

        assertTrue("[G] [D]\nWhat a [Em]quiet evening" in song.replace(Regex(" +"), " "), song)
    }

    @Test
    fun `a chord in brackets whose name ends in parentheses is a chord like any other`() {
        val song = ChordSheetConverter.convert(ChordSheet(listOf(page("Tin Lantern", "[Bb(add9)]Lantern in the [E7(#9)]window", "[C]Lantern on the [G]wall")))).single()

        assertTrue("[Bb(add9)]Lantern in the [E7(#9)]window\n[C]Lantern on the [G]wall" in song, song)
    }

    @Test
    fun `a short song of chords spaced in brackets keeps them and loses its empty ones`() {
        val song = ChordSheetConverter.convert(ChordSheet(listOf(page("Tin Lantern", "[G] Lantern in the [D] window", "Lantern [] on the wall")))).single()

        assertTrue("[G] Lantern in the [D] window\nLantern on the wall" in song, song)
    }

    @Test
    fun `a letter in brackets after a word is a footnote’s mark`() {
        val song = ChordSheetConverter.convert(ChordSheet(listOf(page("Paper Boat", "Am       C", "Paper boat on the river [A]", "Down to the sea", "Home again by morning", "All the way")))).single()

        assertTrue("river (A)" in song, song)
    }

    @Test
    fun `a ChordPro file printed out is handed back as it is`() {
        val lines = listOf("{title: Paper Boat}", "", "{start_of_chorus}", "[Am]Paper boat [C]on the river", "{end_of_chorus}")

        assertEquals(listOf(lines.joinToString("\n")), ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines.map(::line))))))
        val long = listOf("{title: Paper Boat}") + List(80) { "[Am]Paper boat [C]on the river $it" }
        assertEquals(listOf(long.joinToString("\n")), ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(long.map(::line))))))
        // One line in braces among a book's songs is no directive of theirs.
        val book = ChordSheet(listOf(page("Paper Boat", *Array(80) { "Paper boat on the river $it" }, "{comment: twice}")))
        assertFalse(ChordSheetConverter.convert(book).single().contains("{comment"))
    }
}
