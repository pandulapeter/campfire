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

import com.pandulapeter.campfire.presentation.ui.components.WheelSwipes
import com.pandulapeter.campfire.presentation.ui.components.keepingWheelScrollsInside
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Keeps one swipe of a trackpad from doing more than one thing to the setlist: it scrolls the song it began on, stopping at
 * its end, or turns to the song beside it, resting there. Foundation lets a wheel scroll a pager by any distance, and the
 * momentum of a swipe goes on for a second or more, over songs whose columns were never seen.
 *
 * The pager is only stopped, as its nested scroll parent, at the page a swipe can reach: its steps still go to it, so the
 * page follows the fingers and the next swipe starts afresh. [turningOneSongPerSwipe] goes on the pager, before anything
 * else, and [scrollingOnlyOwnSwipes] on each of its pages.
 */
internal class SongPageWheelTurn(private val pagerState: PagerState, private val isRtl: Boolean) : NestedScrollConnection {

    val swipes = WheelSwipes()

    /** The swipe that turns the pager, and the pages it may take it between, set by its first step and never moved on by a later one. */
    private var turningSwipe = -1
    private var reach = 0..0

    /** Whether what is left of the swipe being made is not the page's to scroll by: it turned the pager, or the pager is still settling. */
    val isHeld get() = turningSwipe == swipes.current || !isOnPage

    private val pageSize get() = pagerState.layoutInfo.run { pageSize + pageSpacing }
    private val position get() = pagerState.currentPage + pagerState.currentPageOffsetFraction
    private val isOnPage get() = abs(pagerState.currentPageOffsetFraction) * pageSize < 1f

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        // A page's own scroll comes this way too, while the pager is at rest.
        if (!swipes.isScrolling || source != NestedScrollSource.UserInput || !pagerState.isScrollInProgress || available.x == 0f) return Offset.Zero
        val forward = if (isRtl) available.x else -available.x
        if (turningSwipe != swipes.current) {
            turningSwipe = swipes.current
            reach = wheelTurnReach(position = position, isOnPage = isOnPage, isForward = forward > 0, lastPage = pagerState.pageCount - 1)
        }
        val excess = wheelTurnExcess(forward = forward, position = position, reach = reach, pageSize = pageSize)
        return Offset(x = if (isRtl) excess else -excess, y = 0f)
    }

    /** The pager's fling may go one page on from the one it is on, which a swipe that has already turned to it must not. */
    override suspend fun onPreFling(available: Velocity) =
        if (swipes.isScrolling && turningSwipe == swipes.current && isOnPage) available else Velocity.Zero
}

@Composable
internal fun rememberSongPageWheelTurn(pagerState: PagerState): SongPageWheelTurn {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return remember(pagerState, isRtl) { SongPageWheelTurn(pagerState, isRtl) }
}

internal fun Modifier.turningOneSongPerSwipe(turn: SongPageWheelTurn) = pointerInput(turn) {
    awaitPointerEventScope {
        while (true) turn.swipes.onPointerEvent(awaitPointerEvent(PointerEventPass.Initial))
    }
}.nestedScroll(turn)

@Composable
internal fun Modifier.scrollingOnlyOwnSwipes(turn: SongPageWheelTurn) = keepingWheelScrollsInside(swipes = turn.swipes, isHeldByContainer = turn::isHeld)

/** The pages a swipe may take the pager between from [position]: the page it is on and the next one its way, or the two in view. */
internal fun wheelTurnReach(position: Float, isOnPage: Boolean, isForward: Boolean, lastPage: Int): IntRange {
    if (!isOnPage) return floor(position).toInt()..ceil(position).toInt()
    val page = position.roundToInt()
    return if (isForward) page..(page + 1).coerceAtMost(lastPage) else (page - 1).coerceAtLeast(0)..page
}

/** How much of a step of [forward] pixels would take the pager from [position] out of its [reach]. */
internal fun wheelTurnExcess(forward: Float, position: Float, reach: IntRange, pageSize: Int): Float {
    val back = ((reach.first - position) * pageSize).coerceAtMost(0f)
    val on = ((reach.last - position) * pageSize).coerceAtLeast(0f)
    return forward - forward.coerceIn(back, on)
}
