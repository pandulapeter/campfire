/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.TextFieldState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@OptIn(ExperimentalFoundationApi::class)
class EditorBackingFieldTest {

    private val typed = "{title: T}\n{tempo: 120}\n\n{start_of_verse}\nOne more word\n{end_of_verse}\n"
    private val notation = UserPreferences.Notation.STANDARD
    private val songRenderer = testSongRenderer()
    private val textFieldState = TextFieldState(typed.replace(" more word", ""))
    private val field = EditorBackingField(textFieldState, songRenderer, notation, builtIns = emptyList())

    /** The words typed, then the tempo stepped through [tempos] as one run. */
    private fun typeThenStep(vararg tempos: Int) {
        textFieldState.edit { (toString().indexOf("One") + 3).let { replace(it, it, " more word") } }
        tempos.forEach { field.write(typed.replace("120", it.toString()), merge = "tempo") }
    }

    @Test
    fun `a run of steps is undone as one and the words typed before it stay`() {
        typeThenStep(121, 122, 121)
        textFieldState.undoState.undo()
        assertEquals(typed, textFieldState.text.toString())
    }

    @Test
    fun `a run passing back through where it began still leaves the words typed before it`() {
        typeThenStep(121, 120, 121)
        textFieldState.undoState.undo()
        assertEquals(typed, textFieldState.text.toString())
    }

    @Test
    fun `steps going on past where the run began stay one step`() {
        typeThenStep(121, 120, 119, 118)
        textFieldState.undoState.undo()
        assertEquals(typed, textFieldState.text.toString())
    }

    @Test
    fun `a letter typed into a lyric line clears no summary`() {
        val summaryCache = songRenderer.editorSummaryCache(notation)
        val song = "{title: Song}\n\n{start_of_grid}\n| G . . . | C . . . |\n{end_of_grid}\n\n{start_of_verse}\n[G]Words go [C]here\n{end_of_verse}\n"
        val state = TextFieldState(song)
        val field = EditorBackingField(state, songRenderer, notation, builtIns = emptyList())
        summaryCache.summaryOf(state.text.toString())
        field.write(song.replace("Words", "Wordsy"), merge = null)
        val first = summaryCache.summaryOf(state.text.toString())
        field.write(song.replace("Words", "Wordsys"), merge = null)
        assertSame(first, summaryCache.summaryOf(state.text.toString()), "A letter typed into a lyric line read the whole song again.")
    }
}
