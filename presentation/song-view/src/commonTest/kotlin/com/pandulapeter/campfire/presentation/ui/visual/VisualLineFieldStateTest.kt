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

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineFieldState.Companion.WORDS_START
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VisualLineFieldStateTest {

    @Test
    fun `a letter typed is written and drawn at once`() {
        val field = fieldOf("Paper boat", caret = 0)
        field.type { insert(selection.start, "A ") }
        assertEquals(listOf(Written(0, 0, "A ")), field.written)
        assertEquals("A Paper boat", field.state.lyrics.text)
        assertEquals(WORDS_START + "A Paper boat", field.state.text.text.toString())
    }

    @Test
    fun `the draft catching up with what was typed puts nothing back`() {
        val field = fieldOf("Paper boat", caret = 10)
        field.type { insert(selection.start, "s") }
        field.type { insert(selection.start, "!") }
        // The draft comes back with the first letter while the second is still on its way.
        field.state.follow(lyricsOf("Paper boats"))
        assertEquals("Paper boats!", field.state.lyrics.text)
        assertEquals(WORDS_START + "Paper boats!", field.state.text.text.toString())
    }

    @Test
    fun `a change from elsewhere is followed and the caret kept in the words`() {
        val field = fieldOf("Paper boat", caret = 6)
        field.state.follow(lyricsOf("Boat"))
        assertEquals("Boat", field.state.lyrics.text)
        assertEquals(WORDS_START + "Boat", field.state.text.text.toString())
        assertEquals(TextRange(WORDS_START.length + 4), field.state.text.selection)
    }

    @Test
    fun `Backspace at the start of the words joins the line`() {
        val field = fieldOf("Paper boat", caret = 0)
        field.type { delete(0, WORDS_START.length) }
        assertEquals(1, field.joins)
        assertEquals(WORDS_START + "Paper boat", field.state.text.text.toString())
    }

    @Test
    fun `Delete before the words joins nothing and leaves the caret in the words`() {
        val field = fieldOf("Paper boat", caret = 0)
        field.state.text.edit { selection = TextRange(0) }
        field.type { delete(0, WORDS_START.length) }
        assertEquals(0, field.joins)
        assertEquals(WORDS_START + "Paper boat", field.state.text.text.toString())
        assertTrue(field.state.text.selection.start >= WORDS_START.length, "${field.state.text.selection}")
    }

    @Test
    fun `a zero width space pasted is not written`() {
        val field = fieldOf("Paper boat", caret = 5)
        field.type { insert(selection.start, "$WORDS_START!") }
        assertEquals(listOf(Written(5, 5, "!")), field.written)
        assertEquals(WORDS_START + "Paper! boat", field.state.text.text.toString())
    }

    @Test
    fun `a no break space pasted is written as a space`() {
        val field = fieldOf("Paperboat", caret = 5)
        field.type { insert(selection.start, NO_BREAK_SPACE) }
        assertEquals(listOf(Written(5, 5, " ")), field.written)
        assertEquals("Paper boat", field.state.lyrics.text)
    }

    @Test
    fun `brackets typed are left out`() {
        val field = fieldOf("Paper boat", caret = 5)
        field.type { insert(selection.start, "[G]") }
        assertEquals(listOf(Written(5, 5, "G")), field.written)
        assertEquals(WORDS_START + "PaperG boat", field.state.text.text.toString())
    }

    @Test
    fun `a line break typed splits the line`() {
        val field = fieldOf("Paper boat", caret = 6)
        field.type { insert(selection.start, "\n") }
        assertEquals(listOf(Written(6, 6, "\n")), field.written)
        assertEquals(listOf(1 to 0), field.splits)
        assertEquals(WORDS_START + "Paper boat", field.state.text.text.toString())
    }

    /** What a field typed into reported. */
    private class Field(val state: VisualLineFieldState) {
        val written = mutableListOf<Written>()
        val splits = mutableListOf<Pair<Int, Int>>()
        var joins = 0

        /** Edits the field as the user would, then lets it take the change as its input transformation does. */
        fun type(edit: TextFieldBuffer.() -> Unit) = state.text.edit {
            edit()
            state.change(
                buffer = this,
                onEdited = { start, end, words, _ -> written += Written(start, end, words) },
                onSplit = { lines, caret -> splits += lines to caret },
                onJoined = { joins++ },
            )
        }
    }

    private data class Written(val start: Int, val end: Int, val words: String)

    private fun lyricsOf(text: String) = ChordProLine.Lyrics(text = text, chords = emptyList())

    private fun fieldOf(text: String, caret: Int) = Field(VisualLineFieldState(lyricsOf(text), caret))

    private companion object {
        const val NO_BREAK_SPACE = "\u00A0"
    }
}
