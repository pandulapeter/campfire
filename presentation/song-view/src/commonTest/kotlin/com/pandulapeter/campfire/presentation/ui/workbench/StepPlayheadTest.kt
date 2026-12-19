/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StepPlayheadTest {

    private fun lit(patternBar: Int = 0, beatIndex: Int, millis: Long, bpm: Int = 120, beats: Int = 4, steps: Int = 8, bars: Int = 1) =
        heardStepOf(loopBar = 0, barIntoSection = patternBar, beatIndex = beatIndex, millisSinceBeat = millis, bpm = bpm, beats = beats, steps = steps).litIn(bars)

    @Test
    fun `a beat lights its first step and the playhead moves on by the tempo`() {
        assertEquals(LitStep(0, 2), lit(beatIndex = 1, millis = 0))
        assertEquals(LitStep(0, 2), lit(beatIndex = 1, millis = 249))
        assertEquals(LitStep(0, 3), lit(beatIndex = 1, millis = 250))
    }

    @Test
    fun `a late beat holds the playhead on its last step rather than running into the next beat`() =
        assertEquals(LitStep(0, 3), lit(beatIndex = 1, millis = 2_000))

    @Test
    fun `sixteenths and triplets move four and three times a beat`() {
        assertEquals(LitStep(0, 15), lit(beatIndex = 3, millis = 400, steps = 16))
        assertEquals(LitStep(0, 5), lit(beatIndex = 1, millis = 400, steps = 12))
    }

    @Test
    fun `the bar into the section comes round the pattern bars`() {
        assertEquals(1, lit(patternBar = 3, beatIndex = 0, millis = 0, bars = 2).bar)
        assertEquals(0, lit(patternBar = 3, beatIndex = 0, millis = 0, bars = 1).bar)
    }

    @Test
    fun `a fill’s row lights only in a bar playing the fills and the track it fills is dark there`() {
        val tracks = StepGridTrack(index = 0, instrument = BackingInstrument.GUITAR, written = "guitar", name = null, sameInstrumentBefore = 0, bars = null)
        val fill = tracks.copy(index = 1, isFill = true)
        val filled = tracks.copy(isFilled = true)
        val inFillBar = LitStep(bar = 1, step = 3, isFillBar = true)
        val elsewhere = LitStep(bar = 1, step = 3)
        assertTrue(inFillBar.lights(fill, bar = 1, step = 3))
        assertFalse(inFillBar.lights(fill, bar = 0, step = 3))
        assertFalse(inFillBar.lights(fill, bar = 1, step = 2))
        assertFalse(elsewhere.lights(fill, bar = 0, step = 3))
        assertFalse(inFillBar.lights(filled, bar = 1, step = 3))
        assertTrue(elsewhere.lights(filled, bar = 1, step = 3))
        assertTrue(inFillBar.lights(tracks, bar = 1, step = 3))
        assertTrue(elsewhere.lights(tracks, bar = 1, step = 3))
    }

    @Test
    fun `a row the grid does not fit lights the bar of its own pattern it plays`() {
        val fitting = StepGridTrack(index = 0, instrument = BackingInstrument.KICK, written = "kick", name = null, sameInstrumentBefore = 0, bars = List(16) { List(4) { BackingStep.Rest } })
        val cutShort = fitting.copy(index = 1, bars = List(5) { List(4) { BackingStep.Rest } }, fitsGrid = false)
        val heard = lit(patternBar = 7, beatIndex = 0, millis = 0, steps = 4, bars = 16)
        assertTrue(heard.lights(fitting, bar = 7, step = 0))
        assertTrue(heard.lights(cutShort, bar = 2, step = 0))
        assertFalse(heard.lights(cutShort, bar = 7, step = 0))
    }

    @Test
    fun `a 3 4 grid of six steps moves by eighths`() =
        assertEquals(LitStep(0, 5), lit(beatIndex = 2, millis = 300, beats = 3, steps = 6))

    @Test
    fun `a step is as wide as fits - a crowded row keeping the smallest and a wide window capping them`() {
        assertEquals(36.dp, stepWidthOf(288.dp, steps = 8, bars = 1))
        assertEquals(MIN_STEP_WIDTH, stepWidthOf(288.dp, steps = 16, bars = 1))
        assertEquals(MAX_STEP_WIDTH, stepWidthOf(900.dp, steps = 8, bars = 1))
    }

    @Test
    fun `a row of two bars shares the width with the bar line between them`() {
        assertEquals(40.dp, stepWidthOf(648.dp, steps = 8, bars = 2))
        assertEquals(MIN_STEP_WIDTH, stepWidthOf(288.dp, steps = 8, bars = 2))
    }

    @Test
    fun `the playhead wakes for the beat’s next step and not past its last`() {
        // Eighths at 120: 250 ms a step, two to a beat.
        assertEquals(250L, millisToNextStepOf(millisSinceBeat = 0, bpm = 120, beats = 4, steps = 8))
        assertEquals(1L, millisToNextStepOf(millisSinceBeat = 249, bpm = 120, beats = 4, steps = 8))
        assertNull(millisToNextStepOf(millisSinceBeat = 250, bpm = 120, beats = 4, steps = 8))
        assertEquals(100L, millisToNextStepOf(millisSinceBeat = 25, bpm = 120, beats = 4, steps = 16))
    }
}
