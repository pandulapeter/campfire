/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class VisualSourceFieldStateTest {

    @Test
    fun `a fret typed is written as the stretch that changed at the item’s place in the text`() {
        val text = "{title: A}\n\n{start_of_tab}\ne|--0--|\n{end_of_tab}\n"
        val written = "{start_of_tab}\ne|--0--|\n{end_of_tab}"
        val state = VisualSourceFieldState(written, caret = startCaretOf(written))
        var result = text
        state.typedNow(written.replace("--0--", "--03--"), caret = written.indexOf("0") + 2) { previous, edit, _ ->
            result = withSourceEdited(result, line = 2, previous = previous, edit = edit)
        }
        assertEquals(text.replace("--0--", "--03--"), result)
    }

    @Test
    fun `a fret and a line typed into a text with Windows line breaks are written with its line breaks`() {
        val text = "{title: A}\r\n\r\n{start_of_tab}\r\ne|--0--|\r\n{end_of_tab}\r\nLast\r\n"
        val written = "{start_of_tab}\ne|--0--|\n{end_of_tab}"
        val fret = withSourceEdited(text, line = 2, previous = written, edit = TypedEdit(20, 20, "3"))
        assertEquals(text.replace("--0--", "--03--"), fret)
        val line = withSourceEdited(text, line = 2, previous = written, edit = TypedEdit(23, 23, "\nB|-----|"))
        assertEquals(text.replace("e|--0--|\r\n", "e|--0--|\r\nB|-----|\r\n"), line)
        assertEquals("{title: A}\r\n\r\nLast\r\n", withSourceEdited(text, line = 2, previous = written, edit = TypedEdit(0, written.length, "")))
    }

    @Test
    fun `a fret typed into a text of mixed line breaks leaves every line break as it was written`() {
        val text = "{title: A}\n\n{start_of_tab}\r\ne|--0--|\r\n{end_of_tab}\nLast\n"
        val written = "{start_of_tab}\ne|--0--|\n{end_of_tab}"
        assertEquals(text.replace("--0--", "--03--"), withSourceEdited(text, line = 2, previous = written, edit = TypedEdit(20, 20, "3")))
        val line = withSourceEdited(text, line = 2, previous = written, edit = TypedEdit(23, 23, "\nB|-----|"))
        assertEquals(text.replace("e|--0--|\r\n", "e|--0--|\r\nB|-----|\r\n"), line)
    }

    @Test
    fun `letters typed one after another are one run and a caret moved writes nothing`() {
        val state = VisualSourceFieldState("ab", caret = 2)
        val runs = mutableListOf<TypingRun>()
        state.typedNow("abc", caret = 3) { _, _, run -> runs += run }
        state.typedNow("abc", caret = 1) { _, _, run -> runs += run }
        state.typedNow("abcd", caret = 4) { _, _, run -> runs += run }
        assertEquals(2, runs.size)
        assertSame(runs[0], runs[1])
    }

    @Test
    fun `an undo is followed and what was typed but not yet read back is not`() {
        val state = VisualSourceFieldState("ab", caret = 2)
        state.type("abc")
        state.type("abcd")
        // The draft reaches the first letter typed while the second is on its way, then the second.
        state.follow("abc")
        assertEquals("abcd", state.text.text.toString())
        state.follow("abcd")
        assertEquals("abcd", state.text.text.toString())
        // An undo of the whole run, from the editor's history.
        state.follow("ab")
        assertEquals("ab", state.text.text.toString())
        assertEquals("ab", state.typed.value)
    }

    @Test
    fun `the caret stays by its letters as an undo changes the lines before it`() {
        val state = VisualSourceFieldState("A\nXYZBC", caret = 5)
        state.follow("A\nBC")
        assertEquals(TextRange(2), state.text.selection)
        state.follow("A\nXYZBC")
        assertEquals(TextRange(5), state.text.selection)
        state.follow("New\nA\nXYZBC")
        assertEquals(TextRange(9), state.text.selection)
        // Letters typed that were not handed on yet.
        state.text.edit { append("DEF") }
        state.text.edit { selection = TextRange(length) }
        state.follow("A")
        assertEquals(TextRange(1), state.text.selection)
    }

    @Test
    fun `an edit is not written where the item’s lines are no longer at its place`() {
        val text = "One\nTwo\n"
        assertEquals(text, withSourceEdited(text, line = 1, previous = "Three", edit = TypedEdit(0, 0, "x")))
    }

    @Test
    fun `every letter of an item taken takes the item and its lines out`() {
        val text = "{start_of_verse}\nOne\n{end_of_verse}\n\n{start_of_tab}\ne|--0--|\n{end_of_tab}\n\n{start_of_chorus}\nTwo\n{end_of_chorus}\n"
        val item = "{start_of_tab}\ne|--0--|\n{end_of_tab}"
        assertEquals(text.replace("$item\n\n", ""), withSourceEdited(text, line = 4, previous = item, edit = TypedEdit(0, item.length, "")))
    }

    @Test
    fun `typing starts on an item’s second line where its first is a start line`() {
        assertEquals(17, startCaretOf("{start_of_tab}\ne|--0--|\n{end_of_tab}"))
        assertEquals(16, startCaretOf("{start_of_tab}\ne---0---\n{end_of_tab}"))
        assertEquals(15, startCaretOf("{start_of_tab}\n-3-|--0--\n{end_of_tab}"))
        assertEquals(15, startCaretOf("{start_of_tab}\nRiff twice\ne|--0--|\n{end_of_tab}"))
        assertEquals(15, startCaretOf("{start_of_abc}\nX:1\n{end_of_abc}"))
        assertEquals(10, startCaretOf("{new_page}"))
        assertEquals(8, startCaretOf("# a note\n# more"))
    }

    /** [now] typed into the field, the caret at its end, as the field hands it on. */
    private fun VisualSourceFieldState.type(now: String) {
        text.edit { replace(0, length, now) }
        typedNow(now, caret = now.length) { _, _, _ -> }
    }
}
