/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.util.lerp

/**
 * The Backing screen's two part titles, Backing style and Chart, pinned as a list's section headers are: the one whose
 * part is read stands on the transport's line (or under it, where its words do not fit beside the transport) while the
 * page scrolls on under it, and the chart's pushes the style's up and out as it arrives.
 *
 * Each title keeps its place in the page ([PinnedPartTitle]), pinned there by its part's section
 * (`PinnedTitleSection`), so that every scroll over it reaches the page and its press is the section's; pinned, it is
 * drawn by a copy over the page ([PinnedPartTitlesOverlay]), since the page fades out under the titles and they must not
 * fade with it, and the copy takes no input. Everything here is read while laying out and drawing, never composed, so a
 * scroll recomposes nothing.
 *
 * @param fadeHeight How far below the pinned titles the page fades back in, in pixels.
 */
@Stable
internal class PinnedPartTitles(
    private val scrollState: ScrollState,
    reach: TransportReach,
    private val fadeHeight: Int,
) {
    /** The page's edge, marked before its scroll, which the parts' sections measure their places in. */
    var viewport by mutableStateOf<LayoutCoordinates?>(null)

    /** Never drawn in the page: it starts the page, so it is in the pinned place from the first frame. */
    val style = PinnedPartTitleState(isLeading = true, reach = reach, scrollState = scrollState, viewport = { viewport }, isDrawnPinned = { true })

    val chart = PinnedPartTitleState(isLeading = false, reach = reach, scrollState = scrollState, viewport = { viewport }, isDrawnPinned = { placement.isChartPinned })

    /** Where the chart's title starts in the page, which is where the style's part ends; unknown until that is measured. */
    var chartTop by mutableIntStateOf(Int.MAX_VALUE)

    val placement: PinnedPartTitlesPlacement
        get() = pinnedPartTitlesPlacementOf(
            scrolled = scrollState.value,
            chartTop = chartTop,
            styleBottom = style.pinnedBottom,
            chartPinTop = chart.pinTop,
            chartPinnedBottom = chart.pinnedBottom,
            fadeHeight = fadeHeight,
        )
}

/**
 * One title's measures, written as its place in the page is measured ([PinnedPartTitle]) and read as the pinned copies
 * are placed and drawn.
 *
 * @param isLeading Whether the title starts the page, standing in the pinned place before anything is scrolled.
 * @param scrollState The page's scroll, which a press on the title moves.
 * @param viewport The page's edge, which the title's section measures its place in.
 * @param isDrawnPinned Whether the copy over the page draws the title, its place in the page then drawing nothing.
 */
@Stable
internal class PinnedPartTitleState(
    val isLeading: Boolean,
    val reach: TransportReach,
    val scrollState: ScrollState,
    val viewport: () -> LayoutCoordinates?,
    val isDrawnPinned: () -> Boolean,
) {
    /** How far the title is on its way under the transport's line, shared by its place in the page and its copy. */
    var underLine: Animatable<Float, AnimationVector1D>? = null

    /** Where the top of the title's row rests once pinned, from the page's top. */
    var pinTop by mutableIntStateOf(0)

    /** How far down the pinned title reaches, the transport's line included: what the page is hidden under. */
    var pinnedBottom by mutableIntStateOf(0)
}

/**
 * Where the pinned titles are at one scroll position, in pixels from the page's top.
 *
 * @param styleTop Where the style's title is: at the top, or as far above it as the chart's has pushed it.
 * @param styleOpacity How much of the style's title is left, gone by the time the chart's has taken its place.
 * @param chartTop Where the chart's title row is: travelling with the page, then resting in the pinned place.
 * @param isChartPinned Whether the chart's title has reached the fade under the pinned place, from where its copy over
 *   the page draws it. Below that its place in the page does, so that it travels with the page under an overscroll.
 * @param hiddenHeight How far down the page is hidden entirely, under whichever title is pinned.
 */
internal data class PinnedPartTitlesPlacement(
    val styleTop: Int,
    val styleOpacity: Float,
    val chartTop: Int,
    val isChartPinned: Boolean,
    val hiddenHeight: Float,
)

/**
 * The [PinnedPartTitlesPlacement] of a page [scrolled] this far, whose chart title starts at [chartTop] in the page
 * (`Int.MAX_VALUE` while unknown) and rests with its row's top at [chartPinTop], reaching down to [chartPinnedBottom]
 * there, under a style title reaching down to [styleBottom].
 */
internal fun pinnedPartTitlesPlacementOf(
    scrolled: Int,
    chartTop: Int,
    styleBottom: Int,
    chartPinTop: Int,
    chartPinnedBottom: Int,
    fadeHeight: Int,
): PinnedPartTitlesPlacement {
    val chartInPage = if (chartTop == Int.MAX_VALUE) Int.MAX_VALUE else chartTop - scrolled
    val shownChartTop = maxOf(chartPinTop, chartInPage)
    val pushed = (styleBottom - shownChartTop).coerceAtLeast(0)
    // How far the style's title is pushed by the time the chart's rests in its place.
    val travel = styleBottom - chartPinTop
    val pushedFraction = if (travel <= 0) (if (pushed > 0) 1f else 0f) else (pushed.toFloat() / travel).coerceIn(0f, 1f)
    return PinnedPartTitlesPlacement(
        styleTop = -pushed,
        styleOpacity = 1f - pushedFraction,
        chartTop = shownChartTop,
        isChartPinned = chartInPage < styleBottom + fadeHeight,
        hiddenHeight = lerp(styleBottom.toFloat(), chartPinnedBottom.toFloat(), pushedFraction),
    )
}
