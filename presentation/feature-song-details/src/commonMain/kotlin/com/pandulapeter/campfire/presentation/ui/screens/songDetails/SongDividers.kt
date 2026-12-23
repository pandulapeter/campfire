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

import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Draws a line where one song's page ends and the next one's begins while the pager is between them. Only for songs
 * turned a column at a time ([isShown]): there the same sideways swipe moves to the next column and to the next song, so
 * nothing else tells the two apart, while in every other way of reading a sideways swipe is always another song. Drawn
 * over the pager rather than spaced into it, so no page moves or narrows for it, and a page at rest has no line.
 */
@Composable
internal fun Modifier.songDividers(pagerState: PagerState, isShown: Boolean): Modifier {
    if (!isShown) return this
    val color = MaterialTheme.colorScheme.outlineVariant
    return drawWithContent {
        drawContent()
        songDividerX(
            pageOffsetFraction = pagerState.currentPageOffsetFraction,
            width = size.width,
            isRightToLeft = layoutDirection == LayoutDirection.Rtl,
        )?.let { x ->
            drawLine(color = color, start = Offset(x, 0f), end = Offset(x, size.height), strokeWidth = 1.dp.toPx())
        }
    }
}

/**
 * Where the edge between two songs is across a pager [width] wide that is [pageOffsetFraction] of a page past its current
 * one (negative before it), or null while a page is at rest and the edge is the window's own.
 */
internal fun songDividerX(pageOffsetFraction: Float, width: Float, isRightToLeft: Boolean): Float? {
    if (pageOffsetFraction == 0f) return null
    val fromStart = if (pageOffsetFraction > 0f) (1f - pageOffsetFraction) * width else -pageOffsetFraction * width
    return if (isRightToLeft) width - fromStart else fromStart
}
