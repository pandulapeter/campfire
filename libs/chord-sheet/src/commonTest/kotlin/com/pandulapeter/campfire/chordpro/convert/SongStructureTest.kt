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

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SongStructureTest {

    private fun converted(sheet: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet.trimMargin())).single()

    @Test
    fun `a grid’s shape printed over it is the grid’s not a section’s label`() {
        fun line(text: String, bold: Boolean = false, size: Double = 12.0) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 7.0, (index + 1) * 7.0, size, isBold = bold) })
        // ChordPro reads a shape's x in lowercase only, so a printed X is written as one.
        listOf("4x4", "4X4").forEach { shape ->
            val lines = listOf(
                line("Song", bold = true, size = 20.0),
                line(shape, bold = true, size = 11.0),
                line("| A7 . . . | D7 . . . |", bold = true),
                line("| E7 . . . | A7 . . . |", bold = true),
                line("Verse", bold = true, size = 11.0),
                line("A7          D7", bold = true),
                line("Woke up this morning"),
            )
            assertEquals(
                "{title: Song}\n\n{start_of_grid: 4x4}\n| A7 . . . | D7 . . . |\n| E7 . . . | A7 . . . |\n{end_of_grid}\n" +
                    "{start_of_verse: Verse}\n[A7]Woke up this [D7]morning\n{end_of_verse}\n",
                ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
                shape,
            )
        }
    }

    @Test
    fun `verses numbered at the start of their first line are verse sections under their numbers`() {
        val sheet = """
            |Am           C
            |1. Hello my old friend
            |G
            |Sing it again
            |
            |Am           C
            |2. The second verse is here
            |G
            |Sing it again
            |
            |In 1. place a line is sung
        """.trimMargin()
        assertEquals(
            "{start_of_verse: 1}\n[Am]Hello my [C]old friend\n[G]Sing it again\n{end_of_verse}\n\n" +
                "{start_of_verse: 2}\n[Am]The second [C]verse is here\n[G]Sing it again\n{end_of_verse}\n\nIn 1. place a line is sung\n",
            ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single(),
        )
    }

    @Test
    fun `a verse’s number on a line of its own or from a second verse on opens the verse under it`() {
        val alone = "1.\nAm           C\nHello my old friend\nSing it again\n\n2.\nAm           C\nThe second verse is here\nSing it again"
        assertEquals(
            "{start_of_verse: 1}\n[Am]Hello my old [C]friend\nSing it again\n{end_of_verse}\n\n" +
                "{start_of_verse: 2}\n[Am]The second ve[C]rse is here\nSing it again\n{end_of_verse}\n",
            ChordSheetConverter.convert(ChordSheet.ofPlainText(alone), guessesTitle = false).single(),
        )
        val fromTwo = "Am    C\nHello my old friend\nSing it again\n\nAm    C\n2. The second verse\nSing it again\n\nAm    C\n3.The third verse\nSing it again"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(fromTwo), guessesTitle = false).single()
        assertTrue(result.contains("{start_of_verse: 2}\n[Am]The [C]second verse\n"), result)
        assertTrue(result.contains("{start_of_verse: 3}\n[Am]The [C]third verse\n"), result)
    }

    @Test
    fun `a heading in a sheet that leaves its verses unlabelled names only the paragraph under it`() {
        val sheet = "G     C\nFirst verse here\n\nChorus:\nD     G\nSing the chorus\n\nG     C\nSecond verse here"
        assertEquals(
            "[G]First [C]verse here\n\n{start_of_chorus: Chorus}\n[D]Sing [G]the chorus\n{end_of_chorus}\n\n[G]Second [C]verse here\n",
            ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single(),
        )
    }

    @Test
    fun `a pickup sung straight into the first heading leaves its section to the next heading`() {
        val sheet = "    G\nOh,\n[Verse 1]\nG         C\nFirst line here\nG          C\nSecond line here\n\nG         C\nThird line here\n\n[Chorus]\nD     G\nSing the chorus"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()
        assertTrue(
            "{start_of_verse: Verse 1}\n[G]First line [C]here\n[G]Second line [C]here\n\n[G]Third line [C]here\n\n{end_of_verse}" in result,
            result,
        )
    }

    @Test
    fun `a heading over a long run of blank lines takes time in proportion to them`() {
        // Only the structure is timed: reading each line costs enough to hide what it does at every blank one.
        assertTakesTimeInProportion(
            wholeSize = 200_000,
            inputOf = { size ->
                val texts = listOf("G     C", "First verse here", "", "Chorus:") + List(size) { "" } + "Sing the chorus"
                val lines = ChordSheet.ofPlainText(texts.joinToString("\n")).pages.single().lines.mapIndexed { index, line ->
                    Rendered(texts[index], DoubleArray(texts[index].length) { it.toDouble() }, line)
                }
                val kinds = listOf(LineKind.CHORD, LineKind.LYRIC, LineKind.BLANK, LineKind.SECTION) + List(size) { LineKind.BLANK } + LineKind.LYRIC
                val features = LineFeatures.of(lines)
                val candidates = lines.map(ChordSheetChordWords::chordTokens)
                val structure = { SongStructure.of(lines, features, kinds, candidates, emptySet(), emptyMap(), convertParentheses = false) }
                structure
            },
        ) { structure ->
            val _ = structure()
        }
    }

    @Test
    fun `a heading in a sheet labelling its first verse too holds every paragraph up to the next heading`() {
        val sheet = "Verse 1:\nG     C\nFirst verse here\n\nG     C\nStill the verse\n\nChorus:\nD     G\nSing the chorus"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()
        assertTrue("{start_of_verse: Verse 1}\n[G]First [C]verse here\n\n[G]Still [C]the verse\n" in result, result)
    }

    @Test
    fun `a known heading or a bracketed label before a chord row is cut from it`() {
        assertEquals(
            "{comment: Intro}\n[Em] [D] [G]\n\n{comment: Wamp}\n[G]\n\n[C]Walking down the [G]road\n",
            converted("Intro Em D G\n\n[Wamp] G\n\nC                G\nWalking down the road"),
        )
    }
}
