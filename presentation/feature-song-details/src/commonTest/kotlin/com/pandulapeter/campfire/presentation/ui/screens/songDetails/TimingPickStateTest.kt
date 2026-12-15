/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimingPickStateTest {

    @Test
    fun `the click follows the screen until a change is picked`() {
        val state = TimingPickState()
        assertNull(state.followed)
        state.read(TimingReading(index = -1, anchor = 0))
        assertEquals(-1, state.followed)
        state.pick(1)
        assertEquals(1, state.followed)
    }

    @Test
    fun `a pick holds while the same screen is read again`() {
        val state = TimingPickState()
        state.read(TimingReading(index = -1, anchor = 0))
        state.pick(1)
        state.read(TimingReading(index = 0, anchor = 0))
        assertEquals(1, state.followed)
    }

    @Test
    fun `a pick ends once another screen is read`() {
        val state = TimingPickState()
        state.read(TimingReading(index = -1, anchor = 0))
        state.pick(1)
        state.read(TimingReading(index = 0, anchor = 600))
        assertEquals(0, state.followed)
        // Coming back to where it was picked reads that screen afresh.
        state.read(TimingReading(index = -1, anchor = 0))
        assertEquals(-1, state.followed)
    }

    @Test
    fun `a pick in pages holds at the offset it was made at until the song rests elsewhere`() {
        val state = TimingPickState()
        state.read(TimingReading(index = -1, anchor = Int.MIN_VALUE))
        state.pick(1, anchor = 300)
        assertTrue(state.isPicked)
        state.read(TimingReading(index = -1, anchor = 300))
        assertEquals(1, state.followed)
        state.read(TimingReading(index = 0, anchor = 900))
        assertEquals(0, state.followed)
        assertFalse(state.isPicked)
    }

    @Test
    fun `the backing heard is followed over the screen and a pick until it ends`() {
        val state = TimingPickState()
        state.read(TimingReading(index = -1, anchor = 0))
        state.pick(1)
        state.hear(0)
        assertTrue(state.isHeard)
        assertEquals(0, state.followed)
        state.hear(null)
        assertFalse(state.isHeard)
        assertEquals(1, state.followed)
    }

    @Test
    fun `nothing is picked before the song has been read`() {
        val state = TimingPickState()
        state.pick(1)
        assertNull(state.followed)
    }
}
