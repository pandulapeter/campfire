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

class ChordSheetStacksTest {

    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText("The Mill\n\nAm       C\nThe river runs along\n\n$text")).single()

    @Test
    fun `chords one a line with no lyric under them are one row`() {
        val song = convert("Intro\nAm\nF\nC\nG\n\nAm       C\nAnd nobody is home")

        assertTrue("{comment: Intro}\n[Am] [F] [C] [G]\n\n[Am]And" in song, song)
    }

    @Test
    fun `the last of a stack over a lyric stays on its syllable`() {
        assertTrue("[F]\n[C]Beside the mill" in convert("F\nC\nBeside the mill"))
        assertTrue("[F] [G]\n[C]Beside the mill" in convert("F\nG\nC\nBeside the mill"))
    }

    @Test
    fun `a chord with a count behind it joins no row`() {
        val song = convert("Solo\nAm       \\\nG         \\ 3x\nE         /\n\nAm       C\nAnd nobody is home")

        assertTrue("[Am]\n[G]" in song && "[G] 3x [E]" !in song, song)
    }

    @Test
    fun `chords a fixed-width document prints one a line stay so`() {
        val texts = listOf("The Mill", "", "Am       C", "The river runs along", "", "Am", "F", "C", "Beside the mill")
        val lines = texts.map { text -> ChordSheet.Line(if (text.isEmpty()) emptyList() else listOf(ChordSheet.Span(text, 0.0, text.length * 6.0, size = 10.0, isMonospace = true))) }
        val song = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single()

        assertTrue("[Am]\n[F]\n[C]Beside the mill" in song, song)
    }
}
