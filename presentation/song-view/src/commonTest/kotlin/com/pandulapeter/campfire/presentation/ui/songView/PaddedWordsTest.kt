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
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songLayout.padLyricsToFitChords
import com.pandulapeter.campfire.presentation.ui.visual.LineTyping
import com.pandulapeter.campfire.presentation.ui.visual.TypedEdit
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
        wordsStart = VisualLineFieldState.WORDS_START.length,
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
        override fun edited(edit: TypedEdit, run: TypingRun) = Unit
        override fun chordTyped(letters: TypedEdit, name: String, run: TypingRun?) = Unit
        override fun emptied(run: TypingRun) = Unit
        override fun broken(edit: TypedEdit) = Unit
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
            line.padLyricsToFitChords(chordWidths = line.chords.map { 0f }, gap = 0f, paddingWidth = 1f, measureWidth = { 0f }, paragraphDirection = null)
        }
    }
}
