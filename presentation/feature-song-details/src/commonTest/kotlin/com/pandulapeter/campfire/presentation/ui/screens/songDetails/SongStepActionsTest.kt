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

import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.MonotonicFrameClock
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.SongAutoScroller
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.SongAutoScrolling
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.PageStepper
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.ReadingWindow
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.RowSnapFlingBehavior
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class SongStepActionsTest {

    private val confirmation = NextSongConfirmation(isAsked = true)

    @Test
    fun `a press while the nudge reaching the end still moves does not ask for the next song`() = runTest {
        // One nudge short of the end: a scroll that has not been laid out ends at the largest Int, and is nudged by the
        // least a page moves.
        val actions = actionsAt(scroll = Int.MAX_VALUE - ReadingWindow().pageHeight(viewportHeight = 0))
        actions.stepForward(from = null)
        runCurrent()
        actions.stepForward(from = null)
        assertNull(confirmation.armedPage)
    }

    @Test
    fun `a press at the end of a song at rest asks for the next song`() = runTest {
        actionsAt(scroll = Int.MAX_VALUE).stepForward(from = null)
        assertEquals(0, confirmation.armedPage)
    }

    /** The steps of the first of two songs, in one column scrolled to [scroll], whose animations never get a frame. */
    private fun TestScope.actionsAt(scroll: Int): SongStepActions {
        val scope = CoroutineScope(backgroundScope.coroutineContext + NoFrames)
        val scrollState = ScrollState(scroll)
        val pagerState = PagerState(currentPage = 0) { 2 }
        return SongStepActions(
            coroutineScope = scope,
            pagerState = pagerState,
            pageStepper = PageStepper(pagerState, scope),
            pageScrollStates = emptyMap(),
            stepper = null,
            continuousScrolling = SongAutoScrolling(scope).apply {
                scroller = SongAutoScroller(scrollState, RowSnapFlingBehavior(scrollState, exponentialDecay(), NoFling))
            },
            isHeldToSong = false,
            lastPage = 1,
            nextSongConfirmation = confirmation,
        )
    }

    private object NoFrames : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R = awaitCancellation()
    }

    private object NoFling : FlingBehavior {
        override suspend fun ScrollScope.performFling(initialVelocity: Float) = initialVelocity
    }
}
