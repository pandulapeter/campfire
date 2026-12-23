/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** When a pointer drawing a stroke counts as held still. */
internal class StrokeHoldTest {

    private val hold = StrokeHold(reach = 4f)

    @Test
    fun `a pointer wavering in place is held after half a second - once`() {
        assertNull(hold.timeLeft)
        assertFalse(hold.follow(Offset(0f, 0f), time = 1_000))
        assertFalse(hold.follow(Offset(3f, 0f), time = 1_200))
        assertEquals(300, hold.timeLeft)
        assertFalse(hold.follow(Offset(-3f, 0f), time = 1_499))
        assertTrue(hold.follow(Offset(0f, 2f), time = 1_500))
        assertNull(hold.timeLeft)
        assertFalse(hold.follow(Offset(0f, 0f), time = 2_500))
    }

    @Test
    fun `a pointer that moves away is waited for again where it comes to rest`() {
        hold.follow(Offset(0f, 0f), time = 1_000)
        assertFalse(hold.follow(Offset(5f, 0f), time = 1_600))
        assertEquals(500, hold.timeLeft)
        hold.runOut()
        assertNull(hold.timeLeft)
        hold.follow(Offset(10f, 0f), time = 2_200)
        assertEquals(500, hold.timeLeft)
        hold.reset()
        assertNull(hold.timeLeft)
    }
}
