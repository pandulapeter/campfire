/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LateStartTest {

    private val pad = RenderedSound(id = 0, samples = ShortArray(4 * SAMPLE_RATE), reverb = ShortArray(5 * SAMPLE_RATE), holdFrames = 4 * SAMPLE_RATE, releaseFrames = SAMPLE_RATE / 2)
    private val drum = RenderedSound(id = 1, samples = ShortArray(SAMPLE_RATE))

    @Test
    fun `a held pad due before a stall starts where it would be by now`() {
        assertEquals(LateStart(time = 10.0, offset = 0.25), LateStart.of(time = 10.0, now = 10.25, sound = pad, dampFrames = 2 * SAMPLE_RATE, sampleRate = SAMPLE_RATE))
    }

    @Test
    fun `a drum hit due before a stall is dropped`() {
        assertNull(LateStart.of(time = 10.0, now = 10.3, sound = drum, dampFrames = null, sampleRate = SAMPLE_RATE))
    }

    @Test
    fun `a damped hit whose damping has ended by now is dropped`() {
        assertNull(LateStart.of(time = 10.0, now = 10.6, sound = pad, dampFrames = SAMPLE_RATE / 10, sampleRate = SAMPLE_RATE))
    }

    @Test
    fun `a hit due within five milliseconds plays at once from its start`() {
        assertEquals(LateStart(time = 10.004, offset = 0.0), LateStart.of(time = 10.0, now = 10.004, sound = drum, dampFrames = null, sampleRate = SAMPLE_RATE))
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
