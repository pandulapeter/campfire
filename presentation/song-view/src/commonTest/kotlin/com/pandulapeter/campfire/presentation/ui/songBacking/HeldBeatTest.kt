/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPause
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HeldBeatTest {

    @Test
    fun `a page paused is held at the first beat of the bar the backing comes in at`() {
        val beat = heldBeatOf(SongBackingPause(fileName = "song.cho", bar = 5, text = ""), "song.cho")
        assertEquals(5, beat?.accompanimentBar)
        assertEquals(0, beat?.beatIndex)
    }

    @Test
    fun `another song’s pause or none holds nothing on the page`() {
        assertNull(heldBeatOf(SongBackingPause(fileName = "other.cho", bar = 5, text = ""), "song.cho"))
        assertNull(heldBeatOf(null, "song.cho"))
    }
}
