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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** A song whose very first touch is a pinch, with both fingers landing together. */
@OptIn(ExperimentalTestApi::class)
internal class FirstPinchTest {

    @Test
    fun `the first touch of a song can be a pinch`() = runAppTest {
        openSong(RISING_SUN_TITLE)
        waitForIdle()
        val before = viewModel.fontScaleController.fontScale
        onRoot().performTouchInput {
            down(0, center - Offset(40f, 0f))
            down(1, center + Offset(40f, 0f))
            repeat(10) { step ->
                val reach = Offset(40f + (step + 1) * 10f, 0f)
                updatePointerTo(0, center - reach)
                updatePointerTo(1, center + reach)
                move()
            }
            up(0)
            up(1)
        }
        waitForIdle()
        assertTrue(viewModel.fontScaleController.fontScale > before, "The pinch did not make the text larger.")
    }
}
