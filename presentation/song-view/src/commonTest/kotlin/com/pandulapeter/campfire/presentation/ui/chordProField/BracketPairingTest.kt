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

import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BracketPairingTest {

    /** [before] with the caret or selection at its `|`s, edited at the caret into the text [after] marks the same way. */
    private fun typed(before: String, inserted: String, isWholeText: Boolean = false): String {
        val selectionStart = before.indexOf('|')
        val selectionEnd = before.lastIndexOf('|').let { if (it == selectionStart) it else it - 1 }
        val old = before.replace("|", "")
        val new = old.replaceRange(selectionStart, selectionEnd, inserted)
        val caret = selectionStart + inserted.length
        val edit = if (isWholeText) {
            pairedBracketEdit(text = new, start = 0, replaced = old, inserted = new, caret = caret, wasSelection = selectionEnd > selectionStart)
        } else {
            pairedBracketEdit(
                text = new,
                start = selectionStart,
                replaced = old.substring(selectionStart, selectionEnd),
                inserted = inserted,
                caret = caret,
                wasSelection = selectionEnd > selectionStart,
            )
        }
        val text = edit?.let { new.replaceRange(it.start, it.end, it.replacement) } ?: new
        val selection = edit?.selection ?: TextRange(caret)
        return if (selection.collapsed) {
            text.substring(0, selection.start) + "|" + text.substring(selection.start)
        } else {
            text.substring(0, selection.start) + "|" + text.substring(selection.start, selection.end) + "|" + text.substring(selection.end)
        }
    }

    @Test
    fun `an opening bracket gets its closer whatever follows`() {
        assertEquals("Hello [|] world", typed("Hello | world", "["))
        assertEquals("{|}\n", typed("|\n", "{"))
        assertEquals("[|]", typed("|", "["))
    }

    @Test
    fun `an opening bracket typed before a word or a bracket gets its closer`() {
        assertEquals("[|]Hello", typed("|Hello", "["))
        assertEquals("Wo[|]rd", typed("Wo|rd", "["))
        assertEquals("[|][Am]", typed("|[Am]", "["))
        assertEquals("{x: [|]}", typed("{x: |}", "["))
    }

    @Test
    fun `a chord put inside a word is done once its name is typed`() {
        var text = "Wo|rd"
        "[C".forEach { text = typed(text, it.toString()) }
        assertEquals("Wo[C|]rd", text)
        assertEquals("Wo[C]|rd", typed(text, "]"))
    }

    @Test
    fun `a closer typed before the same closer steps over it`() {
        assertEquals("[Am]|", typed("[Am|]", "]"))
        assertEquals("{title}|\n", typed("{title|}\n", "}"))
        assertEquals("[Am]|}", typed("[Am|}", "]"))
    }

    @Test
    fun `typing a whole chord before a space writes it once`() {
        var text = "Hello | world"
        "[Am]".forEach { text = typed(text, it.toString()) }
        assertEquals("Hello [Am]| world", text)
    }

    @Test
    fun `an opening bracket typed over a selection on one line wraps it`() {
        assertEquals("[|Am|] world", typed("|Am| world", "["))
        assertEquals("[| world", typed("|Am\nC| world", "["))
    }

    @Test
    fun `a backspace between an empty pair takes both away`() {
        val edit = pairedBracketEdit(text = "x]", start = 1, replaced = "[", inserted = "", caret = 1, wasSelection = false)
        assertEquals(BracketEdit(start = 1, end = 2, replacement = "", selection = TextRange(1)), edit)
        // iOS selects what a backspace takes before taking it.
        assertEquals(edit, pairedBracketEdit(text = "x]", start = 1, replaced = "[", inserted = "", caret = 1, wasSelection = true))
        assertNull(pairedBracketEdit(text = "x)", start = 1, replaced = "[", inserted = "", caret = 1, wasSelection = false))
    }

    @Test
    fun `an edit reported as the whole text replaced pairs at the caret`() {
        assertEquals("Hello [|]\n", typed("Hello |\n", "[", isWholeText = true))
        assertEquals("x[[|]]", typed("x[|]", "[", isWholeText = true))
        assertEquals("Wo[|]rd", typed("Wo|rd", "[", isWholeText = true))
        assertEquals("[Am]|", typed("[Am|]", "]", isWholeText = true))
    }

    @Test
    fun `a square bracket typed inside a tune gets no closer while a brace there and a bracket after it do`() {
        val tune = "{start_of_abc}\nK:C\nCDEF :|[\n{end_of_abc}\n["
        val inTune = tune.indexOf('[')
        assertNull(pairedBracketEdit(text = tune, start = inTune, replaced = "", inserted = "[", caret = inTune + 1, wasSelection = false))
        val afterTune = tune.lastIndexOf('[')
        assertEquals(
            BracketEdit(start = afterTune + 1, end = afterTune + 1, replacement = "]", selection = TextRange(afterTune + 1)),
            pairedBracketEdit(text = tune, start = afterTune, replaced = "", inserted = "[", caret = afterTune + 1, wasSelection = false),
        )
        val braced = "{start_of_abc}\n{\n{end_of_abc}"
        assertEquals(
            BracketEdit(start = 16, end = 16, replacement = "}", selection = TextRange(16)),
            pairedBracketEdit(text = braced, start = 15, replaced = "", inserted = "{", caret = 16, wasSelection = false),
        )
    }

    @Test
    fun `a paste or a word is left alone`() {
        assertEquals("[Am]|", typed("|", "[Am]"))
        assertEquals("Hello|", typed("|", "Hello"))
    }
}
