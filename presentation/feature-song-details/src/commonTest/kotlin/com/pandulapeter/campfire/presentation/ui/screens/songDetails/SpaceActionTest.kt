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

import kotlin.test.Test
import kotlin.test.assertEquals

class SpaceActionTest {

    @Test
    fun `a backing playing is stopped whatever else Space would do`() {
        listOf(true, false).forEach { isAutoScrollTaking ->
            assertEquals(SpaceAction.STOP_BACKING, spaceActionOf(isBackingActive = true, isAutoScrollTaking = isAutoScrollTaking, hasBacking = true))
        }
    }

    @Test
    fun `auto scroll running or offered keeps Space though the song has a backing`() {
        assertEquals(SpaceAction.TOGGLE_AUTO_SCROLL, spaceActionOf(isBackingActive = false, isAutoScrollTaking = true, hasBacking = true))
        assertEquals(SpaceAction.TOGGLE_AUTO_SCROLL, spaceActionOf(isBackingActive = false, isAutoScrollTaking = true, hasBacking = false))
    }

    @Test
    fun `elsewhere Space starts the backing where the song has one and does nothing where it has none`() {
        assertEquals(SpaceAction.START_BACKING, spaceActionOf(isBackingActive = false, isAutoScrollTaking = false, hasBacking = true))
        assertEquals(SpaceAction.NONE, spaceActionOf(isBackingActive = false, isAutoScrollTaking = false, hasBacking = false))
    }
}
