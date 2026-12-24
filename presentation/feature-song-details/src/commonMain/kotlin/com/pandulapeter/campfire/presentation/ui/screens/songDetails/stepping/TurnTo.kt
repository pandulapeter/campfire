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
import kotlin.math.roundToInt

/** Where the pager is, in pages, on its way between two of them included. */
internal val PagerState.position get() = currentPage + currentPageOffsetFraction

/** How far [page] is from being the page at rest, in the whole pixels the pager moves by: anything less would leave it a pixel off. */
internal fun PagerState.distanceTo(page: Int) = ((page - position) * pageDistance).roundToInt().toFloat()

private val PagerState.pageDistance get() = layoutInfo.run { pageSize + pageSpacing }

/**
 * Turns to [page]. Unlike `PagerState.animateScrollToPage` it goes by pages rather than by the pixels counted as it sets
 * off: the next song's dock can take a panel's width from the pages while they turn, which would leave the pager resting
 * between two songs, or on the one after.
 */
internal suspend fun PagerState.turnTo(page: Int) = scroll {
    updateTargetPage(page)
    val start = position
    animate(initialValue = start, targetValue = page.toFloat(), animationSpec = spring(stiffness = Spring.StiffnessMedium, visibilityThreshold = 0.001f)) { value, _ ->
        scrollBy((value - position) * pageDistance)
    }
    scrollBy(distanceTo(page))
}
