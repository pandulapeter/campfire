/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.settingsPage

import kotlin.test.Test
import kotlin.test.assertEquals

class StickySectionTitlesTest {

    @Test
    fun `a title travels with its section until the section reaches the pinned place`() {
        assertEquals(0, stickyTitleOffset(scrolledPast = -40, travel = 300))
        assertEquals(0, stickyTitleOffset(scrolledPast = 0, travel = 300))
    }

    @Test
    fun `a title stays in the pinned place while its rows scroll under it`() {
        assertEquals(120, stickyTitleOffset(scrolledPast = 120, travel = 300))
    }

    @Test
    fun `a title leaves with the end of its section`() {
        assertEquals(300, stickyTitleOffset(scrolledPast = 340, travel = 300))
        assertEquals(0, stickyTitleOffset(scrolledPast = 50, travel = 0))
    }

    @Test
    fun `the backdrop comes in as rows scroll under the title`() {
        assertEquals(0f, stickyTitleBackdropStrength(scrolledPast = -10, fadeHeight = 24f))
        assertEquals(0.5f, stickyTitleBackdropStrength(scrolledPast = 12, fadeHeight = 24f))
        assertEquals(1f, stickyTitleBackdropStrength(scrolledPast = 200, fadeHeight = 24f))
    }

    @Test
    fun `the words of a title fade out over its own height as it leaves`() {
        assertEquals(0f, stickyTitleLeaving(scrolledPast = 300, travel = 300, titleHeight = 28))
        assertEquals(0.5f, stickyTitleLeaving(scrolledPast = 314, travel = 300, titleHeight = 28))
        assertEquals(1f, stickyTitleLeaving(scrolledPast = 400, travel = 300, titleHeight = 28))
    }

    @Test
    fun `a press on a title brings the start of its section to the pinned place`() {
        assertEquals(500, sectionStartScroll(scrolled = 620, scrolledPast = 120, startRoom = 8))
        assertEquals(500, sectionStartScroll(scrolled = 300, scrolledPast = -200, startRoom = 8))
    }

    @Test
    fun `a press on the first title goes to the very top of the page`() {
        assertEquals(0, sectionStartScroll(scrolled = 128, scrolledPast = 120, startRoom = 8))
    }
}
