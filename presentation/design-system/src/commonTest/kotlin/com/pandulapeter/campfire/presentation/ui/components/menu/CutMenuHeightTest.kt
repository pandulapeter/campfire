/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.menu

import kotlin.test.Test
import kotlin.test.assertEquals

class CutMenuHeightTest {

    @Test
    fun `a menu that fits may take the whole room`() {
        assertEquals(400, cut(limit = 400, contentHeight = 400))
    }

    @Test
    fun `a menu that has to scroll ends in the middle of an entry`() {
        assertEquals(136, cut(limit = 160, contentHeight = 400))
        assertEquals(136, cut(limit = 183, contentHeight = 400))
        assertEquals(184, cut(limit = 184, contentHeight = 400))
    }

    @Test
    fun `a menu with no room for an entry and a half takes what there is`() {
        assertEquals(80, cut(limit = 80, contentHeight = 400))
    }

    private fun cut(limit: Int, contentHeight: Int) = cutMenuHeightPx(limit = limit, contentHeight = contentHeight, padding = 8, entryHeight = 48)
}
