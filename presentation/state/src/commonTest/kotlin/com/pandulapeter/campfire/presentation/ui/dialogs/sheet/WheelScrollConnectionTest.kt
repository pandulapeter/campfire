/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.sheet

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.test.runTest

class WheelScrollConnectionTest {

    private val clock = TestTimeSource()
    private val connection = WheelScrollConnection(clock)

    @Test
    fun `what a wheel’s steps leave over is kept from the sheet until the last of them`() {
        connection.onWheel()
        clock += 100.milliseconds
        assertEquals(STEP, takenOfStep())
    }

    @Test
    fun `a caret brought into view after a wheel is told that its steps lead nowhere`() {
        connection.onWheel()
        clock += 1.seconds
        assertEquals(Offset.Zero, takenOfStep())
    }

    @Test
    fun `a finger drags the sheet and flings it`() = runTest {
        assertEquals(Offset.Zero, takenOfStep())
        connection.onWheel()
        connection.onPress()
        assertEquals(Offset.Zero, takenOfStep())
        assertEquals(Velocity.Zero, connection.onPostFling(consumed = Velocity.Zero, available = FLING))
    }

    @Test
    fun `the fling of a swipe on a trackpad is kept from the sheet however late it ends`() = runTest {
        connection.onWheel()
        clock += 3.seconds
        assertEquals(FLING, connection.onPostFling(consumed = Velocity.Zero, available = FLING))
    }

    private fun takenOfStep() = connection.onPostScroll(consumed = Offset.Zero, available = STEP, source = NestedScrollSource.UserInput)

    private companion object {
        val STEP = Offset(0f, 12f)
        val FLING = Velocity(0f, 900f)
    }
}
