/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class GridEditsTest {

    @Test
    fun `strokes picked one after the other fill a new strum pattern`() {
        val state = TextFieldState("La la", TextRange(5))

        state.insertStrumPattern()
        listOf("d", "u", "|", "x").forEach(state::insertGridCell)

        assertEquals("La la\n{start_of_grid}\n|S d u | x \n{end_of_grid}", state.text.toString())
    }

    @Test
    fun `a strum pattern in a grid is a row of it`() {
        val text = "{start_of_grid}\n| C . |\n{end_of_grid}"
        val state = TextFieldState(text, TextRange(text.indexOf('C')))

        state.insertStrumPattern()

        assertEquals("{start_of_grid}\n| C . |\n|S \n{end_of_grid}", state.text.toString())
    }

    @Test
    fun `a strum pattern goes above the strokes of a line drawn on`() {
        val text = "One\n{x_campfire_mark: tool=pen at=0 path='0 0'}\nTwo"
        assertEquals(4, strumPatternEdit(text, text.indexOf("Two")).start)
    }

    @Test
    fun `a strum pattern takes the place of an empty line of a grid`() {
        val state = TextFieldState("{start_of_grid}\n\n{end_of_grid}", TextRange(16))

        state.insertStrumPattern()

        assertEquals("{start_of_grid}\n|S \n{end_of_grid}", state.text.toString())
    }

    @Test
    fun `a strum pattern added from a line that opens or closes a grid is a row of it`() {
        val text = "{start_of_grid}\n| C . |\n{end_of_grid}"
        val opened = TextFieldState(text, TextRange(text.indexOf('\n')))
        val closed = TextFieldState(text, TextRange(text.indexOf("{end")))

        opened.insertStrumPattern()
        closed.insertStrumPattern()

        assertEquals("{start_of_grid}\n|S \n| C . |\n{end_of_grid}", opened.text.toString())
        assertEquals("{start_of_grid}\n| C . |\n|S \n{end_of_grid}", closed.text.toString())
    }

    @Test
    fun `a stroke after a tilde shares the beat before it`() {
        val state = TextFieldState("|S d~ |", TextRange(5))

        state.insertGridCell("u")

        assertEquals("|S d~u |", state.text.toString())
    }
}
