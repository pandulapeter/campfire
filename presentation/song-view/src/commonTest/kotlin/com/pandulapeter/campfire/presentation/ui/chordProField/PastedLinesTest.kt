/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import com.pandulapeter.campfire.chordpro.edit.ChordProChordLinesAbove
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PastedLinesTest {

    @Test
    fun `typing and a one line paste are not pasted lines`() {
        assertNull(pastedLinesOf(listOf(4 to "a")))
        assertNull(pastedLinesOf(listOf(4 to "\n")))
        assertNull(pastedLinesOf(listOf(4 to "Hello world")))
        assertNull(pastedLinesOf(listOf(4 to "Hello world\n\n")))
    }

    @Test
    fun `a character typed as the whole text replaced is narrowed to that character`() {
        val before = "{title: Song}\n{meta: language en}\n\n[C]Hello\n"
        val after = "{title: Song}\n{meta: language en}\n{\n[C]Hello\n"
        val (start, inserted) = narrowedInsertion(start = 0, replaced = before, inserted = after, isWholeText = true)
        assertEquals(before.indexOf("\n\n") + 1, start)
        assertEquals("{", inserted.toString())
        assertNull(pastedLinesOf(listOf(start to inserted)))
    }

    @Test
    fun `a paste reported as the whole text replaced is narrowed to the paste`() {
        val before = "{title: Song}\n"
        val paste = "Am  C\nHello world\n"
        val (start, inserted) = narrowedInsertion(start = 0, replaced = before, inserted = before + paste, isWholeText = true)
        assertEquals(PastedLines(start = before.length, text = paste), pastedLinesOf(listOf(start to inserted)))
    }

    @Test
    fun `an insertion with nothing replaced is left as it is`() {
        val (start, inserted) = narrowedInsertion(start = 7, replaced = "", inserted = "Am  C\nHello world", isWholeText = false)
        assertEquals(7, start)
        assertEquals("Am  C\nHello world", inserted.toString())
    }

    @Test
    fun `a paste over a selection keeps the lines it shares with the selection`() {
        val selected = "Hello world\nSecond line\n"
        val paste = "C     G\nHello world\nAm\nSecond line\n"
        val (start, inserted) = narrowedInsertion(start = 4, replaced = selected, inserted = paste, isWholeText = false)
        assertEquals(PastedLines(start = 4, text = paste), pastedLinesOf(listOf(start to inserted)))
    }

    @Test
    fun `a narrowed insertion never splits a surrogate pair`() {
        val (start, inserted) = narrowedInsertion(start = 0, replaced = "a🎸b", inserted = "a🎹b", isWholeText = true)
        assertEquals(1, start)
        assertEquals("🎹", inserted.toString())
    }

    @Test
    fun `a paste of two lines or more is recorded where it starts`() {
        assertEquals(PastedLines(start = 7, text = "Am  C\nHello world"), pastedLinesOf(listOf(7 to "Am  C\nHello world")))
    }

    @Test
    fun `the last of several insertions is the one recorded`() {
        assertEquals(PastedLines(start = 20, text = "G\nla"), pastedLinesOf(listOf(0 to "C\nla", 20 to "G\nla")))
    }

    @Test
    fun `a pasted chord sheet is converted and the song prettified - the caret after the paste`() {
        val paste = "Chorus:\nG       D\nSing it loud\n"
        val text = "{title: Song}\n[C]Hello\n" + paste
        val (formatted, caret) = assertNotNull(formattedAfterPaste(text, PastedLines(start = text.length - paste.length, text = paste)))
        assertEquals("{title: Song}\n\n[C]Hello\n\n{start_of_chorus: Chorus}\n[G]Sing it [D]loud\n{end_of_chorus}\n", formatted)
        assertEquals(formatted.length, caret)
    }

    @Test
    fun `pasted ChordPro is not converted but the song is still prettified`() {
        val paste = "{start_of_verse}\n[G]Hi\n{end_of_verse}\n"
        val text = "{title: Song}\n" + paste
        val (formatted, _) = assertNotNull(formattedAfterPaste(text, PastedLines(start = text.length - paste.length, text = paste)))
        assertEquals("{title: Song}\n\n{start_of_verse}\n[G]Hi\n{end_of_verse}\n", formatted)
    }

    @Test
    fun `grid rows pasted into a grid stay grid rows`() {
        val paste = "| C . . . | G . . . |\n| Am . . . | F . . . |\n"
        val text = "{title: Song}\n\n{start_of_grid}\n" + paste + "{end_of_grid}\n"
        val start = text.indexOf(paste)
        assertNull(formattedAfterPaste(text, PastedLines(start = start, text = paste)))
        val afterDirective = text.indexOf(paste) - 1
        assertNull(formattedAfterPaste(text, PastedLines(start = afterDirective, text = "\n" + paste.dropLast(1))))
    }

    @Test
    fun `chords over lyrics pasted into a tab are not converted`() {
        val paste = "G       D\nSing it loud\n"
        val text = "{title: Song}\n\n{start_of_tab}\n" + paste + "{end_of_tab}\n"
        assertNull(formattedAfterPaste(text, PastedLines(start = text.indexOf(paste), text = paste)))
    }

    @Test
    fun `headings pasted with no chords become sections only on lines of their own outside a section`() {
        val paste = "Chorus:\nSing it loud\nOn the water"
        fun pastedAt(before: String, after: String) = (before + paste + after).let { text -> formattedAfterPaste(text, PastedLines(start = before.length, text = paste))?.first ?: text }
        assertEquals("{title: Song}\n\n{start_of_chorus: Chorus}\nSing it loud\nOn the water\n{end_of_chorus}\n", pastedAt("{title: Song}\n\n", "\n"))
        assertEquals("{title: Song}\n\n{start_of_verse}\n$paste\n{end_of_verse}\n", pastedAt("{title: Song}\n\n{start_of_verse}\n", "\n{end_of_verse}\n"))
        assertEquals("{title: Song}\n\nOne $paste\n", pastedAt("{title: Song}\n\nOne ", "\n"))
        assertEquals("{title: Song}\n\n$paste two\n", pastedAt("{title: Song}\n\n", " two\n"))
    }

    @Test
    fun `a song that is already in shape is left as the paste made it`() {
        val text = "{title: Song}\n\n[G]One\n[C]Two\n"
        assertNull(formattedAfterPaste(text, PastedLines(start = 15, text = "[G]One\n[C]Two\n")))
    }

    @Test
    fun `a long document is not formatted on a paste`() {
        val text = "Am     C\nHello world\n" + "x".repeat(LONG_DOCUMENT_LENGTH)
        assertNull(formattedAfterPaste(text, PastedLines(start = 0, text = "Am     C\nHello world\n")))
    }

    @Test
    fun `bracketed chords pasted on lines of their own over the lyrics are left for the banner to offer`() {
        val paste = "[Am]        [E]\nDown by the river\n[C]     [G]\nLight on the water\n"
        assertNull(formattedAfterPaste("{title: Song}\n\n$paste", PastedLines(start = 15, text = paste)))
        assertTrue(ChordProChordLinesAbove.hasChordLinesAbove(paste))
    }
}
