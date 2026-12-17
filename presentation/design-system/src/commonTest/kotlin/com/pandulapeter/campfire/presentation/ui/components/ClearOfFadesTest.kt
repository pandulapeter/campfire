/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals

class ClearOfFadesTest {

    @Test
    fun `a line in the middle of its content asks for the fades’ room on both sides`() =
        assertEquals(Rect(10f, 76f, 12f, 178f), roomAround(top = 100f, bottom = 120f))

    @Test
    fun `the first line asks for nothing above the content`() =
        assertEquals(Rect(10f, 0f, 12f, 88f), roomAround(top = 10f, bottom = 30f))

    @Test
    fun `the last line asks for nothing under the content`() =
        assertEquals(Rect(10f, 946f, 12f, 1000f), roomAround(top = 970f, bottom = 990f))

    private fun roomAround(top: Float, bottom: Float) =
        Rect(left = 10f, top = top, right = 12f, bottom = bottom).withRoomForFades(top = 24f, bottom = 58f, contentHeight = 1000f)
}
