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

import kotlin.test.Test
import kotlin.test.assertEquals

class SpaceActionTest {

    @Test
    fun `a backing playing is paused whatever else Space would do`() {
        listOf(true, false).forEach { isAutoScrollTaking ->
            assertEquals(SpaceAction.PAUSE_BACKING, spaceActionOf(isBackingActive = true, isBackingPaused = false, isAutoScrollTaking = isAutoScrollTaking, hasBacking = true))
        }
    }

    @Test
    fun `a backing paused is resumed though auto scroll is offered`() {
        listOf(true, false).forEach { isAutoScrollTaking ->
            assertEquals(SpaceAction.START_BACKING, spaceActionOf(isBackingActive = false, isBackingPaused = true, isAutoScrollTaking = isAutoScrollTaking, hasBacking = true))
        }
    }

    @Test
    fun `auto scroll running or offered keeps Space though the song has a backing`() {
        assertEquals(SpaceAction.TOGGLE_AUTO_SCROLL, spaceActionOf(isBackingActive = false, isBackingPaused = false, isAutoScrollTaking = true, hasBacking = true))
        assertEquals(SpaceAction.TOGGLE_AUTO_SCROLL, spaceActionOf(isBackingActive = false, isBackingPaused = false, isAutoScrollTaking = true, hasBacking = false))
    }

    @Test
    fun `elsewhere Space starts the backing where the song has one and does nothing where it has none`() {
        assertEquals(SpaceAction.START_BACKING, spaceActionOf(isBackingActive = false, isBackingPaused = false, isAutoScrollTaking = false, hasBacking = true))
        assertEquals(SpaceAction.NONE, spaceActionOf(isBackingActive = false, isBackingPaused = false, isAutoScrollTaking = false, hasBacking = false))
    }
}
