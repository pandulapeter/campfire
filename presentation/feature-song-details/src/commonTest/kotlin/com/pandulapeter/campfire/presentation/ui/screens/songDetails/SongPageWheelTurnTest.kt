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

internal class SongPageWheelTurnTest {

    @Test
    fun `a swipe begun on a song reaches the one beside it its way`() {
        assertEquals(1..2, wheelTurnReach(position = 1f, isOnPage = true, isForward = true, lastPage = 3))
        assertEquals(0..1, wheelTurnReach(position = 1f, isOnPage = true, isForward = false, lastPage = 3))
    }

    @Test
    fun `a swipe begun on the first or the last song reaches nothing past it`() {
        assertEquals(0..0, wheelTurnReach(position = 0f, isOnPage = true, isForward = false, lastPage = 3))
        assertEquals(3..3, wheelTurnReach(position = 3f, isOnPage = true, isForward = true, lastPage = 3))
    }

    @Test
    fun `a swipe begun between two songs reaches those two`() =
        assertEquals(1..2, wheelTurnReach(position = 1.7f, isOnPage = false, isForward = true, lastPage = 3))

    @Test
    fun `a step is cut where it would leave the reach`() {
        assertEquals(0f, wheelTurnExcess(forward = 50f, position = 1.5f, reach = 1..2, pageSize = 100))
        assertEquals(30f, wheelTurnExcess(forward = 80f, position = 1.5f, reach = 1..2, pageSize = 100))
        assertEquals(-30f, wheelTurnExcess(forward = -80f, position = 1.5f, reach = 1..2, pageSize = 100))
        assertEquals(80f, wheelTurnExcess(forward = 80f, position = 2f, reach = 1..2, pageSize = 100))
    }
}
