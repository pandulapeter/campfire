/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TranspositionStepperTest {

    private val stepper = TranspositionStepper()

    private fun steps(text: String, vararg semitones: Int) = semitones.fold(text) { moved, step -> stepper.step(moved, step, ChordProTransposer::transposeText) }

    private fun song(vararg frets: String) = (listOf("{key: Em}", "[Em]la", "{start_of_tab}") + frets + "{end_of_tab}").joinToString("\n")

    @Test
    fun `a tab that fits the fingerboard one way only is back where it was with the chords`() {
        val song = song("e|-12-15-12-|", "E|-0--------|")
        assertEquals(song, steps(song, -1, -1, 1, 1))
        val low = song("e|-0-1-3-12-|")
        assertEquals(low, steps(low, -1, 1))
    }

    @Test
    fun `a tab that fits only the whole move is moved by it`() {
        val song = song("e|-15-|", "E|-0--|")
        assertEquals(ChordProTransposer.transposeText(song, -3), steps(song, -1, -1, -1))
    }

    @Test
    fun `an undone step is stepped back from where it stands`() {
        val song = song("e|-12-15-12-|", "E|-0--------|")
        val once = steps(song, -1)
        steps(once, -1)
        assertEquals(song, steps(once, 1))
    }

    @Test
    fun `an edited text is moved as it stands`() {
        steps("[C]la", 1, 1)
        assertEquals("[A]la", steps("[G]la", 2))
        assertEquals("[G]la", steps("[A]la", -2))
    }

    @Test
    fun `a text the stepping began from or led to is its own and one typed is not`() {
        val once = steps("[C]la", 1)
        val twice = steps(once, 1)
        assertTrue(stepper.isOwn("[C]la") && stepper.isOwn(once) && stepper.isOwn(twice))
        assertFalse(stepper.isOwn("[C]lal"))
    }
}
