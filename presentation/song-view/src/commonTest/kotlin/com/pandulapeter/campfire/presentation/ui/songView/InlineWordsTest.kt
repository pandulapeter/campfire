/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricEdit
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.InlinePicture
import com.pandulapeter.campfire.presentation.ui.songLayout.withPictureRooms
import com.pandulapeter.campfire.presentation.ui.visual.LineTyping
import com.pandulapeter.campfire.presentation.ui.visual.TypingRun
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineFieldState
import kotlin.test.Test
import kotlin.test.assertEquals

/** The words of a line typed into with its chords among them: which side of a chord what is typed goes on, and how it is drawn. */
class InlineWordsTest {

    @Test
    fun `a letter goes on the side of a chord the caret is on`() {
        val state = stateOf(chords = listOf(3 to "Am"))
        state.select(3)
        state.type("n")
        assertLine("then[Am] sea", state)
        state.select(5)
        state.type("x")
        assertLine("then[Am]x sea", state)
        assertEquals(6 to 5, state.offset to state.caret)
    }

    @Test
    fun `a line selected at a chord is typed into after it`() {
        val state = VisualLineFieldState(lineOf(3 to "Am"), caret = 3, areChordsInline = true)
        state.type("!")
        assertLine("the[Am]! sea", state)
    }

    @Test
    fun `Backspace after a chord passes it and the next one takes the letter before`() {
        val state = stateOf(chords = listOf(3 to "Am"))
        state.select(4)
        state.edit { delete(selection.start - 1, selection.start) }
        assertLine("the[Am] sea", state)
        assertEquals(3, state.offset)
        state.edit { delete(selection.start - 1, selection.start) }
        assertLine("th[Am] sea", state)
    }

    @Test
    fun `Delete before a chord passes it and the next one takes the letter after`() {
        val state = stateOf(chords = listOf(4 to "Am"))
        state.select(4)
        state.edit { delete(selection.start, selection.start + 1) }
        assertLine("the [Am]sea", state)
        assertEquals(5, state.offset)
        state.edit { delete(selection.start, selection.start + 1) }
        assertLine("the [Am]ea", state)
    }

    @Test
    fun `words taken with a chord among them leave it in their place`() {
        val state = stateOf(chords = listOf(3 to "Am", 5 to "G"))
        state.select(1, 7)
        state.edit { delete(selection.min, selection.max) }
        assertLine("t[Am][G]ea", state)
    }

    @Test
    fun `letters typed between two chords standing together stay between them`() {
        val state = stateOf(chords = listOf(3 to "Am", 3 to "G"))
        state.select(4)
        state.type("n")
        assertLine("the[Am]n[G] sea", state)
        state.type("e")
        assertLine("the[Am]ne[G] sea", state)
    }

    @Test
    fun `a chord typed in brackets takes the caret after it`() {
        val state = stateOf()
        state.select(3)
        "[G]n".forEach { state.type(it.toString()) }
        assertLine("the[G]n sea", state)
    }

    @Test
    fun `a chord added at the caret by its sheet leaves the caret after it and a moved one keeps the caret by its letters`() {
        val state = stateOf()
        state.select(3)
        state.follow(lineOf(3 to "Am"))
        assertEquals(4 to 3, state.offset to state.caret)
        state.follow(lineOf(0 to "Am"))
        assertLine("[Am]the sea", state)
        assertEquals(4 to 3, state.offset to state.caret)
    }

    @Test
    fun `stand ins pasted are not written`() {
        val state = stateOf(chords = listOf(3 to "Am"))
        state.select(0)
        state.type("so${CHORD_STAND_IN} ")
        assertLine("so the[Am] sea", state)
    }

    @Test
    fun `an invisible separator of the words is a letter as any other`() {
        val state = VisualLineFieldState(ChordProLine.Lyrics(text = "a${CHORD_STAND_IN}bc", chords = emptyList()), caret = 3, areChordsInline = true)
        state.edit { delete(selection.start - 1, selection.start) }
        assertEquals("a${CHORD_STAND_IN}c", state.lyrics.text)
    }

    @Test
    fun `a caret put between two chords types between them`() {
        val state = VisualLineFieldState(lineOf(3 to "Am", 3 to "G"), caret = 3, areChordsInline = true, caretChords = 1)
        state.type(" ")
        assertLine("the[Am] [G] sea", state)
    }

    @Test
    fun `what is selected is copied as its words alone`() {
        val state = stateOf(chords = listOf(3 to "Am"))
        state.text.edit {
            selection = TextRange(0, 7)
            assertEquals("the s", selectedWords(wordsStart = 1))
        }
    }

    @Test
    fun `the field draws the line as the line itself is drawn`() {
        listOf(listOf(), listOf(0 to "Am"), listOf(3 to "Am", 3 to "D/F#", 7 to "G")).forEach { chords ->
            listOf(false, true).forEach { hasBackgrounds ->
                val state = stateOf(chords = chords)
                val expected = state.lyrics.drawn(hasBackgrounds)
                val field = TextFieldState(state.text.text.toString())
                field.edit { with(InlineWords(line = { state.lyrics }, drawnOf = { { it.drawn(hasBackgrounds) } }, wordsStart = 1)) { transformOutput() } }
                assertEquals(expected.text.text, field.text.toString())
            }
        }
    }

    @Test
    fun `the field draws the room of the pictures among its words`() {
        val pictures = listOf(0, 4, 7).map { InlinePicture(position = it, isBeforeChords = it == 4, src = "a", size = InlinePicture.Size(width = 12f, height = 12f)) }
        listOf(listOf(), listOf(0 to "Am"), listOf(4 to "Am", 4 to "D/F#", 7 to "G")).forEach { chords ->
            val line = lineOf(*chords.toTypedArray()).copy(pictures = pictures)
            val state = VisualLineFieldState(line, caret = 0, areChordsInline = true)
            fun ChordProLine.Lyrics.drawnWithRooms() = withPictureRooms(em = 12f, paddingWidth = 4f, columnWidth = 16f).line.drawn(hasBackgrounds = false)
            val field = TextFieldState(state.text.text.toString())
            field.edit { with(InlineWords(line = { state.lyrics }, drawnOf = { { it.drawnWithRooms() } }, wordsStart = 1)) { transformOutput() } }
            assertEquals(line.drawnWithRooms().text.text, field.text.toString())
            state.text.edit {
                selection = TextRange(0, length)
                assertEquals("the sea", selectedWords(wordsStart = 1))
            }
        }
    }

    private fun ChordProLine.Lyrics.drawn(hasBackgrounds: Boolean) = inlineChordText(background = Color.White, isRightToLeft = false, hasBackgrounds = hasBackgrounds) { Color.Red }

    private fun assertLine(expected: String, state: VisualLineFieldState) {
        assertEquals(expected, state.lyrics.withChordsInline())
        assertEquals(VisualLineFieldState.WORDS_START + state.lyrics.withChordStandIns(), state.text.text.toString())
    }

    private fun stateOf(chords: List<Pair<Int, String>> = emptyList()) = VisualLineFieldState(lineOf(*chords.toTypedArray()), caret = 0, areChordsInline = true)

    private fun lineOf(vararg chords: Pair<Int, String>) =
        ChordProLine.Lyrics(text = "the sea", chords = chords.map { (position, name) -> ChordProLine.Lyrics.Chord(position = position, name = name, isAnnotation = false) })

    /** Where the caret stands in the words and the chords among them. */
    private val VisualLineFieldState.offset get() = text.selection.start - 1

    private fun VisualLineFieldState.select(start: Int, end: Int = start) = text.edit { selection = TextRange(start + 1, end + 1) }

    private fun VisualLineFieldState.type(words: String) = edit { insert(selection.start, words) }

    private fun VisualLineFieldState.edit(edit: TextFieldBuffer.() -> Unit) = text.edit {
        edit()
        change(this, IgnoredTyping, chordOf = { it })
    }

    private object IgnoredTyping : LineTyping {
        override fun edited(edit: ChordProLyricEdit, run: TypingRun?) = Unit
        override fun emptied(run: TypingRun?) = Unit
        override fun broken(edit: ChordProLyricEdit) = Unit
        override fun pasted(text: String) = Unit
        override fun joined() = Unit
    }
}
