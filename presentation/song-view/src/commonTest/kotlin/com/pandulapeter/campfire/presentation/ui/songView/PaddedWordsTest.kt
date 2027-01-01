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

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricEdit
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.InlinePicture
import com.pandulapeter.campfire.presentation.ui.songLayout.padLyricsToFitChords
import com.pandulapeter.campfire.presentation.ui.songLayout.withPictureRooms
import com.pandulapeter.campfire.presentation.ui.visual.LineTyping
import com.pandulapeter.campfire.presentation.ui.visual.TypingRun
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineFieldState
import kotlin.test.Test
import kotlin.test.assertEquals

class PaddedWordsTest {

    private val state = VisualLineFieldState(LINE, caret = LINE.text.length)
    private val drawing = PaddedWords(
        line = { state.lyrics },
        padOf = { PAD },
        background = { Color.White },
        wordsStart = VisualLineFieldState.WORDS_START,
    )

    @Test
    fun `each change typed is drawn padded at once`() {
        assertDrawn("")
        type { insert(selection.start, " abc") }
        assertDrawn(" abc")
        type { delete(selection.start - 1, selection.start) }
        assertDrawn(" ab")
        type { insert(selection.start, " teh") }
        assertDrawn(" ab teh")
    }

    @Test
    fun `the words before the last change are drawn unpadded`() {
        val before = state.text.text.toString()
        type { insert(selection.start, " abc") }
        assertEquals(LINE.text, drawn(before).text.toString())
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Test
    fun `the room of a picture is put in before the space written after it`() {
        val line = ChordProLine.Lyrics(
            text = "Hold  on",
            chords = emptyList(),
            pictures = listOf(InlinePicture(position = 5, src = "a", size = InlinePicture.Size(width = 12f, height = 12f))),
        )
        val drawing = PaddedWords(line = { line }, padOf = { { it.withPictureRooms(em = 12f, paddingWidth = 4f).line.let { roomed -> PaddedLine(roomed = roomed, padded = roomed) } } }, background = { Color.White }, wordsStart = "")
        TextFieldState(line.text).edit {
            with(drawing) { transformOutput() }
            // The field places a caret by what the drawing changed, so the space after the picture is none of it.
            assertEquals(listOf(TextRange(5) to TextRange(5, 9)), (0 until changes.changeCount).map { changes.getOriginalRange(it) to changes.getRange(it) })
        }
    }

    @Test
    fun `a line of chords alone is drawn with the room of every chord`() = listOf(
        "" to listOf(0 to "G"),
        "" to listOf(0 to "G", 0 to "C", 0 to "Am"),
        " " to listOf(0 to "C", 1 to "G"),
        " " to listOf(0 to "C", 1 to "G", 1 to "D"),
        "   " to listOf(2 to "C"),
    ).forEach { (text, chords) ->
        val line = ChordProLine.Lyrics(text = text, chords = chords.map { (position, name) -> ChordProLine.Lyrics.Chord(position = position, name = name, isAnnotation = false) })
        val padded = line.padLyricsToFitChords(chordWidths = chords.map { 10f }, gap = 2f, paddingWidth = 1f, measureWidth = { it.length.toFloat() }, widestJoined = 200f, paragraphDirection = null)
        val drawing = PaddedWords(line = { line }, padOf = { { PaddedLine(roomed = line, padded = padded) } }, background = { Color.White }, wordsStart = VisualLineFieldState.WORDS_START)
        val drawn = TextFieldState(VisualLineFieldState.WORDS_START + text).apply { edit { with(drawing) { transformOutput() } } }
        assertEquals(padded.text, drawn.text.toString())
    }

    /** Asserts that the field, with no recomposition since its last edit, draws [typed] after its padded words, its caret at the end. */
    private fun assertDrawn(typed: String) {
        val drawn = drawn(state.text.text.toString())
        assertEquals("For all of the ${BREAK}cities so ${BREAK}bright$typed", drawn.text.toString())
        assertEquals(TextRange(drawn.text.length), drawn.selection)
    }

    /** [text] as the field draws it, its selection that of the field where it is the field's text. */
    private fun drawn(text: String) = TextFieldState(text, if (text == state.text.text.toString()) state.text.selection else TextRange(text.length)).apply {
        edit { with(drawing) { transformOutput() } }
    }

    /** Edits the field as the user would, then lets it take the change as its input transformation does. */
    private fun type(edit: TextFieldBuffer.() -> Unit) = state.text.edit {
        edit()
        state.change(this, IgnoredTyping, chordOf = { null })
    }

    private object IgnoredTyping : LineTyping {
        override fun edited(edit: ChordProLyricEdit, run: TypingRun?) = Unit
        override fun emptied(run: TypingRun?) = Unit
        override fun broken(edit: ChordProLyricEdit) = Unit
        override fun pasted(text: String) = Unit
        override fun joined() = Unit
    }

    private companion object {
        const val BREAK = "\u200B"

        /** `For [G]all of the [D7]cities so [G]bright` */
        val LINE = ChordProLine.Lyrics(
            text = "For all of the cities so bright",
            chords = listOf(4 to "G", 15 to "D7", 25 to "G").map { (position, name) -> ChordProLine.Lyrics.Chord(position = position, name = name, isAnnotation = false) },
        )

        /** Chords of no width, so that only the places a line may wrap at are put in. */
        val PAD = { line: ChordProLine.Lyrics ->
            PaddedLine(
                roomed = line,
                padded = line.padLyricsToFitChords(chordWidths = line.chords.map { 0f }, gap = 0f, paddingWidth = 1f, measureWidth = { 0f }, widestJoined = 200f, paragraphDirection = null),
            )
        }
    }
}
