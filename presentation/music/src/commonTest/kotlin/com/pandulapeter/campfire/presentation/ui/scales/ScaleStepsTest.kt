/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.scales

import kotlin.test.Test
import kotlin.test.assertEquals

class ScaleStepsTest {

    @Test
    fun `steps written as figures are parted by dashes that start no line`() {
        assertEquals(
            "1\u00A0– ½\u00A0– 1½\u00A0– ½",
            joinScaleSteps(steps = listOf(2, 1, 3, 1), whole = "1", half = "½", augmented = "1½"),
        )
    }

    @Test
    fun `steps written as letters are parted by blanks - whatever figure stands for three semitones`() {
        assertEquals("W H 3 H", joinScaleSteps(steps = listOf(2, 1, 3, 1), whole = "W", half = "H", augmented = "3"))
    }
}
