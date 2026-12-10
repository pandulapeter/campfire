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
import kotlin.test.assertFalse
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
    fun `a field with no words is at their start until a letter is typed`() {
        val field = fieldOf("", caret = 0)
        assertTrue(field.state.isEmptyAtStart)
        field.type { insert(selection.start, "A") }
        assertFalse(field.state.isEmptyAtStart)
        assertFalse(fieldOf("Paper boat", caret = 0).state.isEmptyAtStart)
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
    fun `several lines pasted are handed over as a paste and one line pasted with a break as a break`() {
        val field = fieldOf("Paper boat", caret = 6)
        field.type { insert(selection.start, "One\r\n\r\nTwo") }
        field.type { insert(selection.start, "Three\n") }
        assertEquals(listOf("One\n\nTwo"), field.pastes)
        assertEquals(listOf(TypedEdit(6, 6, "Three\n")), field.breaks)
        assertEquals(WORDS_START + "Paper boat", field.state.text.text.toString())
    }

    @Test
    fun `lines pasted keep their brackets for the paste to read as chordpro`() {
        val field = fieldOf("Paper boat", caret = 6)
        field.type { insert(selection.start, "[G]One\n[C]Two") }
        assertEquals(listOf("[G]One\n[C]Two"), field.pastes)
    }

    @Test
    fun `a line break typed is handed over and the words left as they were`() {
        val field = fieldOf("Paper boat", caret = 6)
        field.type { insert(selection.start, "\n") }
        assertEquals(emptyList(), field.written)
        assertEquals(listOf(TypedEdit(6, 6, "\n")), field.breaks)
        assertEquals(WORDS_START + "Paper boat", field.state.text.text.toString())
    }

    @Test
    fun `the last word of a line with no chord taken empties it`() {
        val field = fieldOf("A", caret = 1)
        field.type { delete(WORDS_START.length, WORDS_START.length + 1) }
        assertEquals(emptyList(), field.written)
        assertEquals(1, field.emptied)
    }

    @Test
    fun `the last word of a line with a chord taken leaves the chord`() {
        val field = Field(VisualLineFieldState(ChordProLine.Lyrics(text = "A", chords = listOf(ChordProLine.Lyrics.Chord(position = 0, name = "G", isAnnotation = false))), caret = 1))
        field.type { delete(WORDS_START.length, WORDS_START.length + 1) }
        assertEquals(listOf(Written(0, 1, "")), field.written)
        assertEquals(0, field.emptied)
    }

    @Test
    fun `a run goes on once the line typed is written`() {
        val field = fieldOf("", caret = 0)
        field.type { insert(selection.start, "A") }
        // The pending line written by its first letter, the field following the line written.
        field.state.follow(lyricsOf("A"))
        field.type { insert(selection.start, "b") }
        assertEquals(1, field.runs.distinct().size)
        assertEquals(2, field.runs.size)
    }

    /** What a field typed into reported. */
    private class Field(val state: VisualLineFieldState) {
        val written = mutableListOf<Written>()
        val runs = mutableListOf<TypingRun>()
        val breaks = mutableListOf<TypedEdit>()
        val pastes = mutableListOf<String>()
        var emptied = 0
        var joins = 0

        /** Edits the field as the user would, then lets it take the change as its input transformation does. */
        fun type(edit: TextFieldBuffer.() -> Unit) = state.text.edit {
            edit()
            state.change(
                buffer = this,
                typing = object : LineTyping {
                    override fun edited(edit: TypedEdit, run: TypingRun) {
                        written += Written(edit.start, edit.end, edit.words)
                        runs += run
                    }

                    override fun emptied(run: TypingRun) {
                        emptied++
                    }

                    override fun broken(edit: TypedEdit) {
                        breaks += edit
                    }

                    override fun pasted(text: String) {
                        pastes += text
                    }

                    override fun joined() {
                        joins++
                    }
                },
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
