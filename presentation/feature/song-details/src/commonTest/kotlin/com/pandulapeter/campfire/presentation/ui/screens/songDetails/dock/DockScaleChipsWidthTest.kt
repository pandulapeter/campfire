/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class DockScaleChipsWidthTest {

    @Test
    fun `the scale row waits only for a page drawn without its scales`() {
        assertTrue(isWaitingForScales(hasScaleRow = true, hasContent = true, hasPageScales = false))
        assertFalse(isWaitingForScales(hasScaleRow = true, hasContent = true, hasPageScales = true))
        assertFalse(isWaitingForScales(hasScaleRow = true, hasContent = false, hasPageScales = false))
        assertFalse(isWaitingForScales(hasScaleRow = false, hasContent = true, hasPageScales = false))
    }

    @Test
    fun `the first width a screen measures for a song is data arriving`() {
        assertTrue(isScalesWidthArriving(isMeasured = true, isSameSong = true, wasMeasuredForSong = false, wasWaitingForScales = false))
        // A transposition or a text size changing a width already measured is the reader's.
        assertFalse(isScalesWidthArriving(isMeasured = true, isSameSong = true, wasMeasuredForSong = true, wasWaitingForScales = false))
        // Another song is a song change, animated as one.
        assertFalse(isScalesWidthArriving(isMeasured = true, isSameSong = false, wasMeasuredForSong = false, wasWaitingForScales = false))
        assertFalse(isScalesWidthArriving(isMeasured = false, isSameSong = true, wasMeasuredForSong = false, wasWaitingForScales = false))
        // The scales a switch brought are the reader's change, staged.
        assertFalse(isScalesWidthArriving(isMeasured = true, isSameSong = true, wasMeasuredForSong = false, wasWaitingForScales = true))
    }

    @Test
    fun `a row of scale chips is its items and the gaps between them`() {
        assertEquals(166, dockScaleRowWidthPx(listOf(40, 60, 50), gap = 8))
        assertEquals(40, dockScaleRowWidthPx(listOf(40), gap = 8))
        assertEquals(0, dockScaleRowWidthPx(emptyList(), gap = 8))
    }
}
