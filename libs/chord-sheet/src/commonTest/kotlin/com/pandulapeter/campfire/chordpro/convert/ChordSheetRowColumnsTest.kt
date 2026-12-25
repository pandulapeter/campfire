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
import kotlin.test.assertTrue

class ChordSheetRowColumnsTest {

    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText("The Mill\n\n$text")).single()

    @Test
    fun `every row of a song whose rows all lost their spaces is written above its lyric`() {
        val song = convert("Am F\nThe river runs along the mill\nC Em\nAnd nobody is home today\nAm F\nThe wheel is turning slowly")

        assertTrue("[Am] [F]\nThe river runs" in song && "[C] [Em]\nAnd nobody" in song && "[Am] [F]\nThe wheel" in song, song)
    }

    @Test
    fun `one row that kept a gap or its indent leaves every row where it stands`() {
        for (kept in listOf("Am       F", "    Am")) {
            val song = convert("Am F\nThe river runs along the mill\nC Em\nAnd nobody is home today\nAm F\nThe wheel is turning slowly\n$kept\nBeside the mill")

            assertTrue("[Am]The" in song && "[C]An[Em]d" in song, song)
        }
    }

    @Test
    fun `two such rows say nothing of their song`() {
        val song = convert("Am F\nThe river runs along the mill\nC Em\nAnd nobody is home today")

        assertTrue("[Am]The" in song && "[C]An[Em]d" in song, song)
    }

    @Test
    fun `a row written above a right-to-left lyric is played from its last name`() {
        val song = convert("Am F\nسلام ای دوست خوب من\nC Em\nامشب باز تنها هستم\nAm F Dm\nباد از کوه می آید")

        assertTrue("[F] [Am]\nسلام" in song && "[Em] [C]\nامشب" in song && "[Dm] [F] [Am]\nباد" in song, song)
    }

    @Test
    fun `chords a label names over a right-to-left lyric are played as they are written`() {
        val song = convert("Am       F\nسلام ای دوست خوب من\nIntro: Am F Dm\nباد از کوه می آید\nG F C\nامشب باز تنها هستم")

        assertTrue("[Am] [F] [Dm]" in song && "[C] [F] [G]\nامشب" in song, song)
    }

    @Test
    fun `chords one space apart over a longer lyric are written above it where they are set in too`() {
        val song = convert("   G D Em C\nUnder my breast the river runs along the mill")

        assertTrue("[G] [D] [Em] [C]\nUnder my breast the river" in song, song)
        // A line of two words, whose second one a row from the margin reaches too.
        assertTrue("[C] [G] [Am] [F] [C]\n春が来て" in convert("C G Am F C\n春が来て 桜が咲いて歩き出す道で"))
    }

    @Test
    fun `chords one space apart that reach the last word of their lyric are played where they stand`() {
        val over = convert("                 Dm Am G\nUnder my breast the river")
        val past = convert("                              F#m A E B\nLook how the water dances")

        assertTrue("[Dm] [Am] [G]" !in over && "Under my breast" in over, over)
        assertTrue("Look how the water dances" in past && "[F#m] [A] [E] [B]\nLook" !in past, past)
    }

    @Test
    fun `chords one space apart set in over a right-to-left lyric are written above it`() {
        val song = convert("                    Am F Dm\nباد از کوه می آید و شب")

        assertTrue("[Dm] [F] [Am]\nباد" in song, song)
    }

    @Test
    fun `rows a fixed-width document places at the end of their lyrics stay there`() {
        fun printed(text: String, column: Int = 0) = ChordSheet.Line(listOf(ChordSheet.Span(text, column * 6.0, (column + text.length) * 6.0, size = 10.0, isMonospace = true)))
        val rows = List(3) { listOf(printed("Am F", column = 25), printed("The river runs along the mill")) }.flatten()
        val song = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(printed("The Mill"), ChordSheet.Line(emptyList())) + rows)))).single()

        assertTrue("The river runs along the [Am]" in song && "[Am] [F]\n" !in song, song)
    }
}
