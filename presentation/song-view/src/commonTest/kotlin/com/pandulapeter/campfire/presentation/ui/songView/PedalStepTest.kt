/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import kotlin.test.Test
import kotlin.test.assertEquals

internal class PedalStepTest {

    @Test
    fun `a short step still takes a while and a long one no longer than a screen’s worth`() {
        assertEquals(400, pedalStepMillisOf(distance = 10, viewport = 400))
        assertEquals(700, pedalStepMillisOf(distance = -4_000, viewport = 400))
        assertEquals(560, pedalStepMillisOf(distance = 320, viewport = 400))
    }
}
