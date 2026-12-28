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

class ChordSheetDefinitionsTest {
    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    /** The `{define}` lines of a song that ends in [list]. */
    private fun defined(list: String) = convert("$SONG\n\n$list").lines().filter { it.startsWith("{define") }

    @Test
    fun `several shapes on a line define a chord each`() {
        val song = convert("$SONG\n\nChords used:\nG     320033  Am x02210\nDm7 (x57565)   Bb  (688766)")
        assertEquals(
            "{define: G base-fret 1 frets 3 2 0 0 3 3}\n{define: Am base-fret 1 frets x 0 2 2 1 0}\n" +
                "{define: Dm7 base-fret 5 frets x 1 3 1 2 1}\n{define: Bb base-fret 6 frets 1 3 3 2 1 1}",
            song.substringBefore("\n\n"),
        )
        assertTrue("Chords" !in song && "320033" !in song, song)
    }

    @Test
    fun `a shape of a line that no name can define is kept as a comment`() {
        val song = convert("$SONG\n\nG 320003  G* 355433  Am x02210  AmII xx7555")
        assertEquals(
            "{define: G base-fret 1 frets 3 2 0 0 0 3}\n{define: Am base-fret 1 frets x 0 2 2 1 0}\n" +
                "{comment: G*: 3 5 5 4 3 3}\n{comment: AmII: x x 7 5 5 5}",
            song.substringBefore("\n\n"),
        )
    }

    @Test
    fun `a line with more than shapes stays and keeps the label of its list`() {
        assertEquals(emptyList(), defined("G 320033 then Am x02210"))
        val song = convert("$SONG\n\nChords used:\nG 320033  Am x02210\nDm xx0231  F 13321  C x32010")
        assertTrue("Chords used:\nDm xx0231  F 13321  C x32010" in song, song)
        assertTrue("{define: G " in song && "{define: Dm " !in song, song)
    }

    @Test
    fun `a table of shapes defines a chord a column`() {
        val expected = "{define: A base-fret 1 frets x 0 2 2 2 0}\n{define: D base-fret 1 frets x x 0 2 3 2}\n" +
            "{define: G base-fret 1 frets 3 2 0 0 0 3}\n{comment: Wide: 1 x x x x 1}"
        fun assertTable(rows: String) = convert("$SONG\n\nChords used:\n$rows").let { song ->
            assertEquals(expected, song.substringBefore("\n\n"), song)
            assertTrue("Chords" !in song && "{start_of_tab}" !in song, song)
        }
        assertTable("    A  D  G*  Wide\ne   0  2  3   1\nb   2  3  0   x\ng   2  2  0   x\nd   2  0  0   x\na   0  x  2   x\nE   x  x  3   1")
        assertTable("    A  D  G*  Wide\n1   0  2  3   1\n2   2  3  0   x\n3   2  2  0   x\n4   2  0  0   x\n5   0  x  2   x\n6   x  x  3   1")
        assertTable("  A   D   G*  Wide\n -0- -2- -3- -1-\n -2- -3- -0- ---\n -2- -2- -0- ---\n -2- -0- -0- ---\n -0- --- -2- ---\n --- --- -3- -1-")
        assertTable(
            "    A   D   G*  Wide\ne|-0-|-2-|-3-|-1-|\nB|-2-|-3-|-0-|-x-|\nG|-2-|-2-|-0-|-x-|\nD|-2-|-0-|-0-|-x-|\n" +
                "A|-0-|-x-|-2-|-x-|\nE|-x-|-x-|-3-|-1-|\n__/",
        )
    }

    @Test
    fun `a staff strummed once a chord stays a tab`() {
        fun staff(names: String) = "$names\ne|-0-|-2-|-0-|\nB|-2-|-3-|-2-|\nG|-2-|-2-|-2-|\nD|-2-|-0-|-2-|\nA|-0-|-x-|-0-|\nE|-x-|-x-|-x-|"
        for (song in listOf("$SONG\n\n${staff("   A   D   A")}", "$SONG\n\n[Solo]\n${staff("   A   D   E")}", "$SONG\n\n${staff("   A   D   E")}\n\n$SONG")) {
            val converted = convert(song)
            assertTrue("e|-0-|-2-|-0-|" in converted && "{define" !in converted, converted)
        }
    }

    @Test
    fun `a chord picked over an empty staff stays a tab`() {
        val picked = convert("   D5\ne|----------|\nB|----------|\nG|---7------|\nD|-----7----|\nA|-5--------|\nE|----------|\n\n$SONG")
        assertTrue("A|-5--------|" in picked && "{define" !in picked, picked)
    }

    @Test
    fun `a riff or a strum on unnamed strings stays a tab`() {
        val riff = "|-------0-|-------0-|\n|-----1---|-----1---|\n|---2-----|---0-----|\n|---------|---------|\n|-0-------|-3-------|\n|---------|---------|"
        val strum = "|----0----|----0----|\n|----1----|----1----|\n|----2----|----0----|\n|----2----|----2----|\n|----0----|----3----|\n|---------|---------|"
        val unbarred = riff.lines().joinToString("\n") { it.trim('|').replace('|', ' ') }
        for (tab in listOf(riff, strum, unbarred)) {
            val song = convert("The Mill\n\nAm        C\n$tab\n\nAm   C\nThe river runs")
            assertTrue(tab in song && "{define" !in song, song)
        }
    }

    @Test
    fun `counts and repeats and a string of a tab are no shape`() {
        for (line in listOf(
            "C 1, 2, 3, 4", "C | 1 2 3 4", "D 1, 2, 3, 4, 5, 6", "D 1,2,3,4,5,6", "Am x2 x4",
            "E|3-0-2-3|", "E |3-0-2-3-2-0|", "E---3---3-----3--3-----3--", "C 1969",
        )) assertEquals(emptyList(), defined(line), line)
    }

    @Test
    fun `a long run of dashes or spaces is told from a shape in proportion to its length`() {
        for ((run, end) in listOf("-" to "x", "-" to "1", " " to "1")) assertTakesTimeInProportion(wholeSize = 16_000, inputOf = { size -> "green" + run.repeat(size) + end }) { val _ = ChordSheetDefinitions.isShape(it) }
    }

    private companion object {
        const val SONG = "Am      C\nThe river runs\nG       Em\nBeside the mill"
    }
}
