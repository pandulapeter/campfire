/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DraggedThumbTest {

    @Test
    fun `a thumb pushed past the bottom is held against it`() {
        val thumb = DraggedThumb(height = 400f, top = 500f, trackHeight = 1000)
        assertEquals(1f, thumb.dragBy(delta = 300f, trackHeight = 1000))
        assertEquals(600f, thumb.top)
        assertEquals(TrackEnd.BOTTOM, thumb.end)
    }

    @Test
    fun `a thumb held at the bottom leaves it by the pointer’s own step`() {
        val thumb = DraggedThumb(height = 400f, top = 600f, trackHeight = 1000)
        assertEquals(TrackEnd.BOTTOM, thumb.end)
        assertEquals(598f / 600f, thumb.dragBy(delta = -2f, trackHeight = 1000))
        assertNull(thumb.end)
        assertEquals(1f, thumb.dragBy(delta = 2f, trackHeight = 1000))
    }

    @Test
    fun `the same pointer position always asks for the same scroll`() {
        val thumb = DraggedThumb(height = 400f, top = 300f, trackHeight = 1000)
        val first = thumb.dragBy(delta = 150f, trackHeight = 1000)
        repeat(5) {
            thumb.dragBy(delta = 1f, trackHeight = 1000)
            assertEquals(first, thumb.dragBy(delta = -1f, trackHeight = 1000))
        }
    }

    @Test
    fun `a thumb filling the track asks for no scroll`() {
        val thumb = DraggedThumb(height = 1000f, top = 0f, trackHeight = 1000)
        assertNull(thumb.fraction(trackHeight = 1000))
        assertNull(thumb.end)
        assertEquals(0f, thumb.dragBy(delta = 50f, trackHeight = 1000))
    }
}
