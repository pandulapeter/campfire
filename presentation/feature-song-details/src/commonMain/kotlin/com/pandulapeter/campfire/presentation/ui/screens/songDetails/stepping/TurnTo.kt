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
import androidx.compose.foundation.pager.PagerState

/** Where the pager is, in pages, on its way between two of them included. */
internal val PagerState.position get() = currentPage + currentPageOffsetFraction

/**
 * Turns to [page], setting off at [velocity] in pixels a second, positive towards the pages after. Unlike
 * `PagerState.animateScrollToPage` and the pager's own fling it goes by pages rather than by the pixels counted as it sets
 * off: the next song's dock can take a panel's width from the pages while they turn, which would leave the pager resting
 * between two songs, or on the one after.
 */
internal suspend fun PagerState.turnTo(page: Int, velocity: Float = 0f, stiffness: Float = Spring.StiffnessMedium) = scroll {
    updateTargetPage(page)
    val start = position
    val distance = page - start
    fun scrollToPosition(target: Float) {
        scrollBy((target - position) * layoutInfo.run { pageSize + pageSpacing })
    }
    if (distance != 0f) {
        val pagesPerSecond = velocity / layoutInfo.run { pageSize + pageSpacing }.coerceAtLeast(1)
        animate(
            initialValue = 0f,
            targetValue = 1f,
            initialVelocity = (pagesPerSecond / distance).coerceAtLeast(0f),
            animationSpec = spring(stiffness = stiffness, visibilityThreshold = 0.001f),
        ) { value, _ -> scrollToPosition(start + distance * value.coerceAtMost(1f)) }
    }
    scrollToPosition(page.toFloat())
}
