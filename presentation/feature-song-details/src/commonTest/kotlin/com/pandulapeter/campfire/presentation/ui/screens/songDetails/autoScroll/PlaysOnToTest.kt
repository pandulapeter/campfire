/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class PlaysOnToTest {

    @Test
    fun `a step on to the next song of a setlist plays on`() =
        assertTrue(playsOnTo(page = 3, settledPage = 2, isPlayedThroughSetlist = true))

    @Test
    fun `a swipe onward let go of before the next song plays on`() =
        assertTrue(playsOnTo(page = 2, settledPage = 2, isPlayedThroughSetlist = true))

    @Test
    fun `a step back to the song before stops playing`() =
        assertFalse(playsOnTo(page = 1, settledPage = 2, isPlayedThroughSetlist = true))

    @Test
    fun `with the switch off or outside a setlist moving on stops playing`() =
        assertFalse(playsOnTo(page = 3, settledPage = 2, isPlayedThroughSetlist = false))
}
