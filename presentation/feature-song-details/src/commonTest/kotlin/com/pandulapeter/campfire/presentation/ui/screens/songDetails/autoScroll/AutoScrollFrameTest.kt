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
import kotlin.test.assertEquals

/**
 * A missing track after the first layout ends playing, which is right only because a song with lines to play never loses
 * its track in passing: `RowSnapFlingBehavior.rows` has one writer, handed whole rows built in one placement, so nothing
 * may ever set it to a partial layout.
 */
internal class AutoScrollFrameTest {

    @Test
    fun `a frame waits for a layout - ends on a song with nothing to play - and plays otherwise`() {
        assertEquals(AutoScrollFrame.WAIT, autoScrollFrameOf(hasTrack = false, isLaidOut = false, canScrollForward = true, holdsAtEnd = false))
        // An empty song is drawn without a scroll, whose unmeasured state can always scroll forward.
        assertEquals(AutoScrollFrame.END, autoScrollFrameOf(hasTrack = false, isLaidOut = true, canScrollForward = true, holdsAtEnd = false))
        assertEquals(AutoScrollFrame.WAIT, autoScrollFrameOf(hasTrack = false, isLaidOut = true, canScrollForward = true, holdsAtEnd = true))
        assertEquals(AutoScrollFrame.END, autoScrollFrameOf(hasTrack = true, isLaidOut = true, canScrollForward = false, holdsAtEnd = false))
        assertEquals(AutoScrollFrame.WAIT, autoScrollFrameOf(hasTrack = true, isLaidOut = true, canScrollForward = false, holdsAtEnd = true))
        assertEquals(AutoScrollFrame.PLAY, autoScrollFrameOf(hasTrack = true, isLaidOut = true, canScrollForward = true, holdsAtEnd = false))
    }
}
