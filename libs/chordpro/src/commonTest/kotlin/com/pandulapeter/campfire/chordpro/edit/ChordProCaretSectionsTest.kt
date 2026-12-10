/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProCaretSectionsTest {

    @Test
    fun `the song’s groove line is added to the header with the caret in its value`() {
        val written = ChordProCaretSections.songGrooveNamed("{title: Song}\n\n{start_of_verse}\nWords\n{end_of_verse}\n")
        assertEquals("{title: Song}\n{x_campfire_groove: }\n\n{start_of_verse}\nWords\n{end_of_verse}\n", written.text)
        assertEquals(written.text.indexOf(": }") + 2, written.selectionStart)
    }

    @Test
    fun `the song’s groove line is added before an over line in the header - whose section it would head`() {
        val written = ChordProCaretSections.songGrooveNamed("{title: T}\n{x_campfire_over: Intro}\n{key: G}\n\n[G]Words")
        assertEquals("{title: T}\n{x_campfire_groove: }\n{x_campfire_over: Intro}\n{key: G}\n\n[G]Words", written.text)
        assertEquals(written.text.indexOf(": }") + 2, written.selectionStart)
    }

    @Test
    fun `the song’s own groove line has its value selected - never a section’s`() {
        val text = "{title: Song}\n{x_campfire_groove: folk}\n\n{start_of_verse}\n{x_campfire_groove: funk}\nWords\n{end_of_verse}\n"
        val written = ChordProCaretSections.songGrooveNamed(text)
        assertEquals(text, written.text)
        assertEquals("folk", text.substring(written.selectionStart, written.selectionEnd))
        val sectionOnly = text.replace("{x_campfire_groove: folk}\n", "")
        assertEquals(text.replace("folk", ""), ChordProCaretSections.songGrooveNamed(sectionOnly).text)
    }

    @Test
    fun `a grid’s groove line goes first after its start line - and is selected once there`() {
        val text = "{start_of_grid: Intro}\n{x_campfire_hidden}\n| G |\n{end_of_grid}\n"
        val written = ChordProCaretSections.grooveNamed(text, text.indexOf("G |"))!!
        assertEquals("{start_of_grid: Intro}\n{x_campfire_groove: }\n{x_campfire_hidden}\n| G |\n{end_of_grid}\n", written.text)
        assertEquals(written.text.indexOf(": }") + 2, written.selectionStart)
        val named = written.text.replace(": }", ": folk}")
        val selected = ChordProCaretSections.grooveNamed(named, named.indexOf("{end_of_grid}"))!!
        assertEquals(named, selected.text)
        assertEquals("folk", named.substring(selected.selectionStart, selected.selectionEnd))
        assertEquals(ChordProCaretSections.GrooveScope.GRID, ChordProCaretSections.grooveScopeOf(named, 1))
    }

    @Test
    fun `a lyric section’s groove line goes after its sung over line - else first in it`() {
        val over = "{start_of_verse}\n{x_campfire_over: Intro}\nOne\n{end_of_verse}\n"
        assertEquals(
            "{start_of_verse}\n{x_campfire_over: Intro}\n{x_campfire_groove: }\nOne\n{end_of_verse}\n",
            ChordProCaretSections.grooveNamed(over, over.indexOf("One"))!!.text,
        )
        val bare = "{start_of_verse}\nOne\n{end_of_verse}\n"
        val written = ChordProCaretSections.grooveNamed(bare, bare.indexOf("One"))!!.text
        assertEquals("{start_of_verse}\n{x_campfire_groove: }\nOne\n{end_of_verse}\n", written)
        assertEquals(ChordProCaretSections.GrooveScope.SECTION, ChordProCaretSections.grooveScopeOf(written, 1))
        assertEquals(ChordProCaretSections.GrooveScope.SONG, ChordProCaretSections.grooveScopeOf("{x_campfire_groove: folk}\n$bare", 0))
        assertNull(ChordProCaretSections.grooveScopeOf(bare, 1))
    }

    @Test
    fun `no groove line is written outside a grid or a lyric section`() {
        assertNull(ChordProCaretSections.grooveNamed("{title: Song}\n", 0))
    }

    @Test
    fun `a sung over line goes first in the lyric section at the caret`() {
        val text = "{start_of_verse}\nOne\nTwo\n{end_of_verse}\n\nThree\nFour\n"
        val verse = ChordProCaretSections.sungOverStarted(text, text.indexOf("Two"))!!
        assertEquals("{start_of_verse}\n{x_campfire_over: }\nOne\nTwo\n{end_of_verse}\n\nThree\nFour\n", verse.text)
        assertEquals(verse.text.indexOf(": }") + 2, verse.selectionStart)
        val paragraph = ChordProCaretSections.sungOverStarted(text, text.indexOf("Four"))!!
        assertEquals("{start_of_verse}\nOne\nTwo\n{end_of_verse}\n\n{x_campfire_over: }\nThree\nFour\n", paragraph.text)
    }

    @Test
    fun `a section’s own sung over line has its name selected`() {
        val text = "{start_of_grid: Intro}\n| G |\n{end_of_grid}\n{start_of_verse}\n{x_campfire_over: label=\"Intro\" times=\"2\"}\nOne\n{end_of_verse}\n"
        val written = ChordProCaretSections.sungOverStarted(text, text.indexOf("One"))!!
        assertEquals(text, written.text)
        assertEquals("Intro", text.substring(written.selectionStart, written.selectionEnd))
    }

    @Test
    fun `no sung over line is written outside a lyric section`() {
        val text = "{start_of_grid: Intro}\n| G |\n{end_of_grid}\n"
        assertNull(ChordProCaretSections.sungOverStarted(text, text.indexOf("G")))
    }

    @Test
    fun `the grid around the caret is found from its start line to its end`() {
        val text = "{start_of_verse}\nOne\n{end_of_verse}\n{start_of_grid}\n{x_campfire_hidden}\n|: G | C :|\n{end_of_grid}\nAfter\n"
        val grid = ChordProCaretSections.gridAt(text, text.indexOf("C :|"))!!
        assertEquals(text.indexOf("{start_of_grid"), grid.startOffset)
        assertTrue(grid.isHidden)
        assertEquals(0, grid.environment)
        assertEquals(2, grid.passes)
        assertEquals(grid, ChordProCaretSections.gridAt(text, text.indexOf("{end_of_grid}")))
        assertNull(ChordProCaretSections.gridAt(text, text.indexOf("After")))
        assertNull(ChordProCaretSections.gridAt(text, text.indexOf("One")))
    }

    @Test
    fun `a grid holding no line is found too and numbers nothing`() {
        val text = "{start_of_grid}\n{end_of_grid}\n"
        val grid = ChordProCaretSections.gridAt(text, 0)!!
        assertFalse(grid.isHidden)
        assertNull(grid.environment)
    }

    @Test
    fun `a groove’s meter is the one in force where it plays`() {
        val text = "{time: 3/4}\n{x_campfire_groove: waltz}\n{start_of_grid: A}\n{x_campfire_groove: a}\n| G |\n{end_of_grid}\n{time: 6/8}\n" +
            "{start_of_grid: B}\n{x_campfire_groove: b}\n| C |\n{end_of_grid}\n{start_of_verse}\n{x_campfire_over: label=\"B\"}\n{x_campfire_groove: }\nWords\n{end_of_verse}\n"
        assertEquals(3 to 4, ChordProCaretSections.meterAt(text, text.indexOf("waltz")))
        assertEquals(3 to 4, ChordProCaretSections.meterAt(text, text.indexOf(": a}")))
        assertEquals(6 to 8, ChordProCaretSections.meterAt(text, text.indexOf(": b}")))
        assertEquals(6 to 8, ChordProCaretSections.meterAt(text, text.indexOf(": }")))
        assertNull(ChordProCaretSections.meterAt(text, text.indexOf("A}")))
        assertNull(ChordProCaretSections.meterAt(text, text.indexOf("Words")))
    }

    @Test
    fun `a chord in brackets on a lyric line is found and written over`() {
        val text = "[*soft]Paper [G]boat [] on\n{start_of_tab}\n[C]\n{end_of_tab}\n"
        val chord = ChordProCaretChords.at(text, text.indexOf("G]"))!!
        assertEquals(0, chord.line)
        assertEquals(1, chord.bracket)
        val written = ChordProCaretChords.chordWritten(text, chord, "Am")
        assertEquals("[*soft]Paper [Am]boat [] on\n{start_of_tab}\n[C]\n{end_of_tab}\n", written.text)
        assertEquals(written.text.indexOf("]boat") + 1, written.selectionStart)
        assertNull(ChordProCaretChords.at(text, text.indexOf("G]") - 1))
        assertNull(ChordProCaretChords.at(text, text.indexOf("soft")))
        assertNull(ChordProCaretChords.at(text, text.indexOf("C]")))
        assertNull(ChordProCaretChords.at(text, text.indexOf("] on"))!!.bracket)
    }
}
