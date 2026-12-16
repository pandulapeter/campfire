/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ClickDecisionsTest {

    private val metronome = RecordingMetronome().apply { isLagging = true }
    private val pattern = MetronomePattern(bpm = 100)

    @Test
    fun `a second press before the engine shows the first one stops the click the first one started`() = runTest {
        val decisions = ClickDecisions(backgroundScope, metronome)
        decisions.toggle { pattern }
        decisions.toggle { pattern }
        runCurrent()
        metronome.catchUp()
        assertEquals(1, metronome.starts.size)
        assertEquals(1, metronome.stops)
        assertIs<MetronomePlayback.Stopped>(metronome.playback.value)
    }

    @Test
    fun `a press just after a stop the engine has not shown yet starts the click again`() = runTest {
        val decisions = ClickDecisions(backgroundScope, metronome)
        metronome.start(pattern)
        metronome.catchUp()
        metronome.stop()
        decisions.toggle { pattern }
        runCurrent()
        metronome.catchUp()
        assertEquals(pattern, metronome.pattern)
    }

    @Test
    fun `a press not yet decided as its screen stops the sound starts nothing`() = runTest {
        val decisions = ClickDecisions(backgroundScope, metronome)
        decisions.toggle { pattern }
        decisions.cancelToggles()
        runCurrent()
        assertEquals(emptyList(), metronome.starts)
    }
}
