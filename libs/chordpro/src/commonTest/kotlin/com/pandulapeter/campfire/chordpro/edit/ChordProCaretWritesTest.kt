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

import com.pandulapeter.campfire.chordpro.edit.ChordProCaretWrites.Written
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProCaretWritesTest {

    private fun caretIn(marked: String) = marked.replace("¦", "") to marked.indexOf('¦')

    /** [written]'s text with its selection marked: `¦` for a caret, `«` and `»` around a selection. */
    private fun marked(written: Written?): String? = written?.let {
        if (it.selectionStart == it.selectionEnd) {
            it.text.replaceRange(it.selectionStart, it.selectionStart, "¦")
        } else {
            it.text.substring(0, it.selectionStart) + "«" + it.text.substring(it.selectionStart, it.selectionEnd) + "»" + it.text.substring(it.selectionEnd)
        }
    }

    private fun value(marked: String, value: String) = caretIn(marked).let { (text, caret) -> marked(ChordProCaretWrites.valueWritten(text, caret, value)) }

    private fun attribute(marked: String, name: String, default: String = "") =
        caretIn(marked).let { (text, caret) -> marked(ChordProCaretWrites.attributeSelected(text, caret, name, default)) }

    @Test
    fun `a value picked replaces the part the caret is in — the caret past its quote`() {
        assertEquals("{start_of_grid: label=\"A\"¦}", value("{start_of_grid: label=\"¦B\"}", "A"))
        assertEquals("{x_campfire_over: label=\"Intro\" times=\"4\"¦}", value("{x_campfire_over: label=\"Intro\" times=\"¦\"}", "4"))
        assertEquals("{x_campfire_start_of_groove: label=\"A\" time=\"6/8\"¦}", value("{x_campfire_start_of_groove: label=\"A\" time=\"¦4/4\"}", "6/8"))
    }

    @Test
    fun `a value of the directive’s own goes past its closing brace`() {
        assertEquals("{x_campfire_groove: folk}¦\nWords", value("{x_campfire_groove: funk}¦\nWords", "folk"))
        assertEquals("{start_of_grid}\n{x_campfire_groove: folk}¦", value("{start_of_grid}\n{x_campfire_groove}¦", "folk"))
        assertEquals("{time: 3/4}¦", value("{time¦}", "3/4"))
        assertEquals("{x_campfire_over: Verse}¦", value("{x_campfire_over: Int¦ro}", "Verse"))
    }

    @Test
    fun `a value never closes the quotes it is written into`() {
        assertEquals("{x_campfire_over: label=\"My groove\"¦}", value("{x_campfire_over: label=\"¦\"}", "My \"groove\""))
    }

    @Test
    fun `an attribute written is selected — one missing is added after the others`() {
        assertEquals("{x_campfire_start_of_groove: label=\"A\" time=\"«6/8»\"}", attribute("{x_campfire_start_of_groove: label=\"A\" time=\"6/8\"}¦", "time"))
        assertEquals("{x_campfire_start_of_groove: label=\"A\" future=\"1\" time=\"¦\"}", attribute("{x_campfire_start_of_groove: label=\"A\" future=\"1\"}¦", "time"))
        assertEquals("{x_campfire_start_of_groove: label=\"A\" swing=\"«0.5»\"}", attribute("{x_campfire_start_of_groove: label=\"A\"}¦", "swing", default = "0.5"))
    }

    @Test
    fun `a plain name is the name — and is written as an attribute before another is added`() {
        assertEquals("{x_campfire_start_of_groove: «Driving rock»}", attribute("{x_campfire_start_of_groove: Driving rock}¦", "label"))
        assertEquals("{x_campfire_start_of_groove: label=\"Driving rock\" time=\"¦\"}", attribute("{x_campfire_start_of_groove: Driving rock}¦", "time"))
        assertEquals("{x_campfire_over: label=\"Intro\" times=\"¦\"}", attribute("{x_campfire_over: Intro}¦", "times"))
        assertEquals("{x_campfire_over: «Intro»}", attribute("{x_campfire_over: Intro}¦", "label"))
    }

    @Test
    fun `a grid’s start line keeps its label and shape when an attribute is added`() {
        assertEquals("{start_of_grid: «Chorus»}", attribute("{start_of_grid: Chorus}¦", "label"))
        assertEquals("{start_of_grid: label=\"¦\"}", attribute("{start_of_grid}¦", "label"))
        assertEquals("  {sog: shape=\"2\" label=\"Chorus\" cc=\"¦\"}", attribute("  {sog: 2 Chorus}¦", "cc"))
    }

    @Test
    fun `a grid is hidden by a line of its own and shown again — its start line never rewritten`() {
        val (text, caret) = caretIn("{start_of_grid: label=\"A\" cc=\"x\"}¦\n| G |")
        val hidden = ChordProCaretWrites.hiddenSet(text, caret, isHidden = true)!!
        assertEquals("{start_of_grid: label=\"A\" cc=\"x\"}\n{x_campfire_hidden}\n| G |", hidden.text)
        assertEquals(text, ChordProCaretWrites.hiddenSet(hidden.text, caret, isHidden = false)!!.text)
    }

    @Test
    fun `nothing is written off a directive`() {
        assertNull(value("Just words¦", "funk"))
        assertNull(attribute("{x_campfire_track: kick: x}¦", "time"))
    }

    private fun removed(marked: String, name: String) = caretIn(marked).let { (text, caret) -> marked(ChordProCaretWrites.attributeRemoved(text, caret, name)) }

    @Test
    fun `a sung over line’s times taken off leaves the plain name where nothing else is left`() {
        assertEquals("{x_campfire_over: Intro¦}", removed("{x_campfire_over: label=\"Intro\" times=\"¦2\"}", "times"))
    }

    private fun grooveRemoved(marked: String) = caretIn(marked).let { (text, caret) -> marked(ChordProCaretWrites.grooveRemoved(text, caret)) }

    @Test
    fun `a section’s groove taken off takes its line - every other line kept`() {
        assertEquals(
            "{x_campfire_over: label=\"Intro\" times=\"2\"}\n¦[G]Words",
            grooveRemoved("{x_campfire_over: label=\"Intro\" times=\"2\"}\n{x_campfire_groove: Fo¦lk}\n[G]Words"),
        )
        assertEquals("{start_of_grid: label=\"Intro\"}\n¦| G |", grooveRemoved("{start_of_grid: label=\"Intro\"}\n{x_campfire_groove: ¦Folk}\n| G |"))
        assertNull(grooveRemoved("{start_of_grid: label=\"Intro\"¦}\n| G |"))
    }

    @Test
    fun `the last line’s groove taken off takes the whole line break before it in a file of CRLF lines`() {
        assertEquals("{title: T}¦", grooveRemoved("{title: T}\r\n{x_campfire_groove: fo¦lk}"))
        assertEquals("{title: T}\r\n¦[G]Words", grooveRemoved("{title: T}\r\n{x_campfire_groove: fo¦lk}\r\n[G]Words"))
    }

    @Test
    fun `an attribute the line does not write is not taken off`() {
        assertNull(removed("{x_campfire_over: Intro¦}", "times"))
    }

    @Test
    fun `no backing is written as the reserved name the readers read as none`() {
        assertEquals("{x_campfire_over: none}¦", value("{x_campfire_over: In¦tro}", ChordProCaretWrites.NO_BACKING))
        assertTrue(ChordProSungSections.isReservedName(ChordProCaretWrites.NO_BACKING))
    }
}
