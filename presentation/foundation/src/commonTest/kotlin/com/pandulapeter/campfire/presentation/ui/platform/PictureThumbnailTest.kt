/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PictureThumbnailTest {

    @Test
    fun `a thumbnail has its shorter side at the size asked and is never made larger`() {
        fun shorterSide(width: Int, height: Int): Int {
            val size = reencodedSizeOf(width, height, thumbnailScale(width, height, side = 120))
            return minOf(size.width, size.height)
        }
        assertEquals(120, shorterSide(1200, 1200))
        assertEquals(120, shorterSide(1600, 900))
        assertEquals(1f, thumbnailScale(60, 60, side = 120))
        assertTrue(thumbnailScale(8000, 8000, side = 120) < 1f)
    }
}
