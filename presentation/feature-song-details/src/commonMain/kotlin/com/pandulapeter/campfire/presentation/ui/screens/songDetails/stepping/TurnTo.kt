/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.pager.PagerState
import kotlin.math.roundToInt

/** Where the pager is, in pages, on its way between two of them included. */
internal val PagerState.position get() = currentPage + currentPageOffsetFraction

/**
 * How far the pager is from [position], a page or a place between two, in the whole pixels it moves by: a fraction of one it
 * would keep for its next move without its own position telling, which would then be asked for again and take it a pixel too far.
 */
internal fun PagerState.distanceTo(position: Float) = ((position - this.position) * pageDistance).roundToInt().toFloat()

private val PagerState.pageDistance get() = layoutInfo.run { pageSize + pageSpacing }

/**
 * Whether the pager is on its way from one song to another. Its `isScrollInProgress` says less: the columns of a song at
 * rest are scrolled under the pager's own scroll too ([SongsScrollState]).
 */
internal val PagerState.isBetweenSongs get() = currentPageOffsetFraction != 0f

/** Turns to [page], which is the pager's target from the start, see [glideTo]. */
internal suspend fun PagerState.turnTo(page: Int) = scroll {
    updateTargetPage(page)
    glideTo(this@turnTo, page, stiffness = Spring.StiffnessMedium)
}

/**
 * Moves [pagerState] to rest on [page], setting off at [velocity] pixels a second. Unlike `PagerState.animateScrollToPage`,
 * and Foundation's snapping, it goes by pages rather than by the pixels counted as it sets off: the next song's dock can take
 * a panel's width from the pages while they turn, which would leave the pager resting between two songs, or on the one after.
 *
 * The pager is not told where it goes: it would keep that as its target through the gesture that cuts this short.
 */
internal suspend fun ScrollScope.glideTo(pagerState: PagerState, page: Int, stiffness: Float, velocity: Float = 0f) {
    val start = pagerState.position
    val target = page.toFloat()
    if (start == target) return
    animate(
        initialValue = start,
        targetValue = target,
        initialVelocity = velocity / pagerState.pageDistance.coerceAtLeast(1),
        animationSpec = spring(stiffness = stiffness, visibilityThreshold = 0.001f),
    ) { value, _ ->
        // Set off fast enough, the spring goes past its end, where another song would come in.
        scrollBy(pagerState.distanceTo(value.coerceIn(minOf(start, target), maxOf(start, target))))
    }
    scrollBy(pagerState.distanceTo(target))
}
