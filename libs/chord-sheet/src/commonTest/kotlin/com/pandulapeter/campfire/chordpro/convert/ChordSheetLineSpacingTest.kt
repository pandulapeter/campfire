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

class ChordSheetLineSpacingTest {

    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    @Test
    fun `lyrics a blank line apart are one stanza where two part the stanzas`() {
        val song = "[Chorus]\nG     D\nHello world\n\nEm   C\nSing along\n\nG\nall day long\n\n\n" +
            "[Verse]\nG      D\nSecond verse\n\nEm   C\nof the song\n\nG\nall night long"
        assertEquals(
            "{start_of_chorus: Chorus}\n[G]Hello [D]world\n[Em]Sing [C]along\n[G]all day long\n\n{end_of_chorus}\n" +
                "{start_of_verse: Verse}\n[G]Second [D]verse\n[Em]of th[C]e song\n[G]all night long\n{end_of_verse}\n",
            convert(song),
        )
    }

    @Test
    fun `a page’s lines with their chords in brackets are one stanza where they stand a blank line apart`() {
        val song = "[Chorus]\n[G]Hello [D]world\n\nSing a[C]long\n\n[Em]all day long [D]\n\n\n" +
            "[Verse]\n[G]Second verse\n\nof the [C]song\n\n[D]all night long\n\n\n[Outro]\n[G]Hello"
        assertEquals(
            "{start_of_chorus: Chorus}\n[G]Hello [D]world\nSing a[C]long\n[Em]all day long [D]\n\n{end_of_chorus}\n" +
                "{start_of_verse: Verse}\n[G]Second verse\nof the [C]song\n[D]all night long\n\n{end_of_verse}\n\n{comment: Outro}\n[G]Hello\n",
            ChordSheetConverter.convert(ChordSheet.ofPlainText(song), isPage = true).single(),
        )
    }

    @Test
    fun `an intro’s distance from the first line with chords in brackets is no line’s`() {
        val chorus = "[Chorus]\n\n[G]Hello [D]world\n\nSing a[C]long"
        val text = listOf("[Intro]\n\n[G] [Am] [C]", "[G]Over the hill and far a[D]way\n\nHello [Am]there", chorus, "[C]Second verse\n\nof the [G]song", chorus).joinToString("\n\n\n\n")
        val song = ChordSheetConverter.convert(ChordSheet.ofPlainText(text), isPage = true).single()

        assertTrue("[G]Hello [D]world\nSing a[C]long\n{end_of_chorus}\n" in song && "[C]Second verse\nof the [G]song\n" in song, song)
    }

    @Test
    fun `a page’s stanzas of one line with their chords in brackets stay apart under a heading`() {
        val verses = List(5) { "${it + 1}. [G]Hello [D]world" }
        val song = ChordSheetConverter.convert(ChordSheet.ofPlainText((verses + "[Chorus]\n[C]Sing a[G]long" + "Last updated on May 3").joinToString("\n\n")), isPage = true).single()

        assertTrue(verses.joinToString("\n\n") in song && "[C]Sing a[G]long\n{end_of_chorus}\n\nLast updated" in song, song)
    }

    @Test
    fun `lyrics a blank line apart stay so where nothing on the page says where a stanza ends`() {
        val song = List(6) { "G     D\nHello world" }.joinToString("\n\n")
        assertEquals(List(6) { "[G]Hello [D]world" }.joinToString("\n\n", postfix = "\n"), convert(song))
        // One larger gap is as likely the page’s.
        assertEquals(List(6) { "[G]Hello [D]world" }.joinToString("\n\n", postfix = "\n"), convert(song.replaceFirst("\n\n", "\n\n\n")))
    }

    @Test
    fun `a usual gap beside a line sung twice as long is no stanza’s either`() {
        val pair = "G     D\nHello world"
        val song = "[Verse]\n" + List(5) { pair }.joinToString("\n\n") + "\n\nEm   C\nSing along\nsing it all day\n\n$pair"
        assertEquals(
            "{start_of_verse: Verse}\n" + "[G]Hello [D]world\n".repeat(5) + "[Em]Sing [C]along\nsing it all day\n[G]Hello [D]world\n{end_of_verse}\n",
            convert(song),
        )
    }

    @Test
    fun `chord rows a blank line apart from their lyrics are set over them though the header’s lines touch`() {
        val song = "Riverlight\nby The Invented Band\n\nG     D\n\nHello world\n\nEm   C\n\nSing along\n\n\nG      D\n\nSecond verse"
        assertEquals(
            "{title: Riverlight}\n{artist: The Invented Band}\n\n[G]Hello [D]world\n[Em]Sing [C]along\n\n[G]Second [D]verse\n",
            convert(song),
        )
    }

    @Test
    fun `stanzas whose lines touch stay apart in a song whose chord rows do not`() {
        val song = "G     D\n\nHello world\n\nEm   C\n\nSing along\n\nG      D\n\nSecond verse\n\none two three\nfour five six\n\nseven eight\nnine and ten"
        assertEquals(
            "[G]Hello [D]world\n[Em]Sing [C]along\n[G]Second [D]verse\n\none two three\nfour five six\n\nseven eight\nnine and ten\n",
            convert(song),
        )
    }

    @Test
    fun `stanzas whose chord rows stand under their lyrics stay apart`() {
        for (stanza in listOf("one two three\nG  D", "one two three\nG  D\nfour five six\nC  D")) {
            assertEquals(4, Regex("\n\n").findAll(convert(List(4) { stanza }.joinToString("\n\n"))).count())
        }
    }

    @Test
    fun `chord rows under their lyrics are not set over the next ones where the song ends in a lyric`() {
        val song = convert("Riverlight\n\n" + "one two three\nG  D\n\n".repeat(4) + "four five six")

        assertTrue("one two three\n[G] [D]\n\none two three" in song, song)
    }

    @Test
    fun `chord rows under their lyrics are not set over the next ones under a heading either`() {
        val song = convert("Riverlight\n\n[Verse 1]\n" + "one two three\nG  D\n\n".repeat(4) + "four five six")

        assertTrue("one two three\n[G] [D]\n\none two three" in song, song)
    }

    @Test
    fun `an ordinary song keeps the blank lines between its stanzas and around its tab`() {
        val song = "G     D\nHello world\nEm   C\nSing along\n\nG      D\nSecond verse\nand its end\n\ne|--0--2--|\nB|--1--3--|\n\nG\nThe last line"
        assertEquals(
            "[G]Hello [D]world\n[Em]Sing [C]along\n\n[G]Second [D]verse\nand its end\n\n" +
                "{start_of_tab}\ne|--0--2--|\nB|--1--3--|\n{end_of_tab}\n\n[G]The last line\n",
            convert(song),
        )
    }

    @Test
    fun `a long song of lyrics a blank line apart is read in proportion to its length`() {
        assertTakesTimeInProportion(
            wholeSize = 6_400,
            inputOf = { size -> List(size) { "G     D\nHello world" + if (it % 4 == 3) "\n" else "" }.joinToString("\n\n") },
        ) { convert(it) }
    }

    @Test
    fun `a blank line between each chord row and its lyric with none after the lyric is left out`() {
        val text = "C      G\n\nPaper boat upon the river\nAm     F\n\nLantern in the window\nC      G\n\nDown to the sea\n\nC      G\n\nHome again by morning"

        assertEquals(
            "[C]Paper [G]boat upon the river\n[Am]Lantern [F]in the window\n[C]Down to [G]the sea\n\n[C]Home ag[G]ain by morning\n",
            ChordSheetConverter.convert(ChordSheet.ofPlainText(text), guessesTitle = false).single(),
        )
    }

    @Test
    fun `a remark a blank line under the only chord row of a page of tabs is not sung to it`() {
        val song = convert("Verse riff\n\ne|--0--2--|\nB|--1--3--|\nG|--0--0--|\n\nC  G  Am  F\n\nPlay it twice then go on")
        assertTrue("\nPlay it twice then go on" in song, song)
    }

    @Test
    fun `a sheet with a blank line after every line keeps its chords over its lyrics beside a tab`() {
        val song = "Am  C\n\nThe river runs\n\nG      Em\n\nBeside the mill\n\ne|--0--2--|\n\nB|--1--3--|\n\nG|--0--0--|"
        assertEquals(
            "[Am]The [C]river runs\n[G]Beside [Em]the mill\n\n{start_of_tab}\ne|--0--2--|\nB|--1--3--|\nG|--0--0--|\n{end_of_tab}\n",
            convert(song),
        )
    }
}
