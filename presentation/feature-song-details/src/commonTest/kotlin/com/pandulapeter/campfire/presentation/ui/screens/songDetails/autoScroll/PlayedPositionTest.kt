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

import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.ui.unit.IntSize
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.ReadingWindow
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.RowSnapFlingBehavior
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class PlayedPositionTest {

    private val scrollState = ScrollState(0)
    private val flingBehavior = flingBehaviorOf(scrollState)
    private val scroller = SongAutoScroller(scrollState, flingBehavior)

    @Test
    fun `a song about to play its lead-in is at its first line and one without is at the reading line`() {
        flingBehavior.readingWindow = ReadingWindow(top = 300)
        flingBehavior.onRowsPlaced(
            SongRows(
                lineTops = listOf(20, 100, 200, 300),
                lineBottoms = listOf(100, 200, 300, 400),
                lineSections = listOf(0, 0, 0, 0),
                playedLines = listOf(1, 1, 1, 1),
            ),
            IntSize.Zero,
        )
        assertEquals(20f, scroller.playedPosition(hasLeadIn = true))
        assertEquals(200f, scroller.playedPosition(hasLeadIn = false))
    }

    @Test
    fun `a scroller plays the song of its own page alone`() {
        assertTrue(scroller.playsSongOf(SongStepper(scrollState, flingBehavior)))
        val beside = ScrollState(0)
        assertFalse(scroller.playsSongOf(SongStepper(beside, flingBehaviorOf(beside))))
    }

    private fun flingBehaviorOf(scrollState: ScrollState) = RowSnapFlingBehavior(
        scrollState = scrollState,
        decay = exponentialDecay(),
        defaultFling = object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float) = initialVelocity
        },
    )
}
