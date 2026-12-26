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

class ChordSheetLabelledRowsTest {

    private fun converted(line: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText("$SONG\n\n$line\n\nEm           D\nAnd nobody is home"), guessesTitle = false).single()
        .substringAfter("along\n\n").substringBefore("\n\n[Em]And")

    @Test
    fun `a row of any signs after a heading is a row of its own`() {
        assertEquals("{comment: Intro}\n[Em] [Em] [C] [D] x4", converted("Intro : [Em][Em][C][D]  x4"))
        assertEquals("{comment: Intro}\n[E] [B] [A] [E] [*2x]", converted("Intro: E-B-A-E (2x)."))
        assertEquals("{comment: Intro}\n[F] [Em] [F] [Em]", converted("Intro:- F    Em     F    Em"))
        assertEquals("{comment: Intro}\n[Am]", converted("Intro: [Am]"))
    }

    @Test
    fun `a heading before chords in brackets needs no colon`() {
        val song = converted("INTRO ( Gm D# D Gm )")

        assertEquals("{comment: INTRO}", song.lines().first())
        assertEquals(listOf("[Gm]", "[D#]", "[D]", "[Gm]"), Regex("\\[[^\\]]+]").findAll(song).map { it.value }.toList())
        assertEquals("INTRO (A cappella)", converted("INTRO (A cappella)").removePrefix("{comment: ").removeSuffix("}"))
    }

    @Test
    fun `a name no list holds is a label by its colon and nothing but chords after it`() {
        assertEquals("{comment: Tail end}\n[C] [Ami] [E]", converted("Tail end: C , Ami , E"))
        assertEquals("{comment: Tail end}\n[G] [G7]", converted("Tail end: G G7"))
        assertEquals("{comment: Chords for verse 1 and 2}\n[D] [A] [Bm] [G]", converted("Chords for verse 1 and 2: D A Bm G"))
    }

    @Test
    fun `a sentence and a field of the song behind a colon stay as they are`() {
        for (line in listOf("Teacher: Am I late", "Teacher: A", "Teacher: A, B", "She said: A B C", "Range: A2 - E4", "Range: G3 - C6", "Form: A A2 B", "Tail end: a E H", "Teacher: do re mi", "And so the miller sang: Am G7", "Intro : Cmad9  Cm  G")) {
            assertEquals(line, converted(line))
        }
        assertFalse("[E] [A]" in converted("Tuning: E A D G B E"))
        assertEquals("Tail end: C, Am, E", ChordSheetConverter.convert(ChordSheet.ofPlainText("Tail end: C, Am, E\nand nothing is played here"), guessesTitle = false).single().lines().first())
    }

    @Test
    fun `a label and its row in one pair of brackets are read without it`() {
        assertEquals("[B] [A] [E] [D]", converted("(bridge: B A E D)").lines().first { it.startsWith("[") })
        assertEquals("(teacher: Am I late)", converted("(teacher: Am I late)"))
    }

    @Test
    fun `a remark in a row of chords is no label`() {
        val song = ChordSheetConverter.convert(ChordSheet.ofPlainText("The Mill\n\n$SONG\nG/D      D  (to v: Em D C G/B C)\nAnd nobody is home")).single()

        assertTrue("{comment" !in song && "[G/D]And" in song, song)
        assertEquals("Em or C: G7 D", converted("Em or C: G7 D"))
    }

    @Test
    fun `one chord behind a heading is played before the row under it on a printed page too`() {
        fun printed(text: String, size: Double = 10.0) = ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * size / 2, (index + 1) * size / 2, size) })
        val lines = listOf(printed("The Mill", size = 16.0), printed(""), printed("INTRO: MI- ....."), printed("MI-    SI    DO"), printed(""), printed("MI-       SI"), printed("The river runs along"))
        val song = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single()

        assertTrue("{comment: INTRO}\n[MI-]\n[MI-] [SI] [DO]" in song, song)
    }

    @Test
    fun `a chord behind a label over a staff keeps its place over the strings`() {
        val texts = listOf("The Mill", "", "Riff:     (A)", "e---------0-------", "B-2--3----3--2--0-", "G-----------------", "D---------2-------", "A-0---------------", "E-----------------", "", "Am        C", "The river runs along")
        val lines = texts.map { text -> ChordSheet.Line(if (text.isEmpty()) emptyList() else listOf(ChordSheet.Span(text, 0.0, text.length * 5.0, size = 10.0))) }
        val song = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single()

        assertTrue("\n          (A)\ne---" in song, song)
    }

    @Test
    fun `a lyric behind a label is not pushed in by it`() {
        fun printed(text: String, italicFrom: Int = text.length) = ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 5.0, (index + 1) * 5.0, 10.0, isItalic = index >= italicFrom) })
        val lines = listOf(printed("Dm      C"), printed("The river runs along"), printed(""), printed("                Refren: Am clad the mill", italicFrom = 23), printed("G       C"), printed("And nobody is home", italicFrom = 0))
        val song = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single()

        assertFalse("   Am clad" in song, song)
    }

    @Test
    fun `a row behind a label is set into words that start where it does`() {
        val sheet = "The Mill\n\n$SONG\n\nR/     G           C\n       Sing it out loud\n\nEm           D\nAnd nobody is home\n\nR/\n\nEm           D\nNow the lamps are out"
        val song = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet)).single()

        assertTrue("{start_of_chorus: R}\n[G]Sing it out [C]loud\n{end_of_chorus}" in song.lines().joinToString("\n") { it.trim() }, song)
        assertTrue("{chorus}\n\n[Em]Now" in song, song)
    }

    @Test
    fun `a remark under a row behind a label is no lyric of it`() {
        for (remark in listOf("        Strum", "                   two beats for each", "        G then C twice and slower")) {
            val song = ChordSheetConverter.convert(ChordSheet.ofPlainText("The Mill\n\n$SONG\n\nIntro:  G   C   D   G\n$remark\n\nEm           D\nAnd nobody is home")).single()

            assertTrue(song.lines().any { it.trim() == remark.trim() } && "[G] [C] [D] [G]" in song, song)
        }
    }

    @Test
    fun `a sign alone in brackets is no label`() {
        val song = ChordSheetConverter.convert(ChordSheet.ofPlainText("The Mill\n\n$SONG\n['] [D]\nAnd nobody is home")).single()

        assertTrue("{comment" !in song, song)
    }

    @Test
    fun `a row after a label is read in the spelling of its song`() {
        val song = ChordSheetConverter.convert(ChordSheet.ofPlainText("The Mill\n\nlam      re\nThe river runs along\nre       sol\nAnd nobody is home\n\nIntro: lam re")).single()

        assertTrue("{comment: Intro}\n[Lam] [Re]" in song, song)
    }

    private companion object {
        const val SONG = "Em           D\nThe river runs along"
    }
}
