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

import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class WindowSizeTest {

    /** What the platform says of a window 425 of its dp wide and 850 tall, on a screen of two pixels to the dp. */
    private val window = object : WindowInfo {
        override val isWindowFocused = true
        override val containerSize = IntSize(width = 850, height = 1_700)
        override val containerDpSize = DpSize(width = 425.dp, height = 850.dp)
    }

    @Test
    fun `a window holds more of the smaller dp a scaled interface is drawn in`() {
        val size = window.sizeIn(Density(2f * 0.85f))
        assertEquals(500f, size.width.value, absoluteTolerance = 0.01f)
        assertEquals(1_000f, size.height.value, absoluteTolerance = 0.01f)
    }

    @Test
    fun `a window of an interface drawn at its full size is as large as the platform says`() =
        assertEquals(window.containerDpSize, window.sizeIn(Density(2f)))
}
