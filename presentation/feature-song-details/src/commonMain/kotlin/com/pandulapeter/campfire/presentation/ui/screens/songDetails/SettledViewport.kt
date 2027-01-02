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

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/**
 * The height or the width a page's grid is decided against: the [live] one while the viewport is settled, the [previous]
 * one otherwise, so that the dock's rows growing or its side panel sliding in lay the song out once, at their rest.
 */
internal fun settledSize(previous: Dp, live: Dp, isSettled: Boolean) = if (isSettled) live else previous

/**
 * The [settled] width of a page that is [live] wide, where that is still changing. Less than a pixel apart they are the same one
 * rounded: what the dock's panel leaves of a window is seldom a whole number of them.
 */
internal fun Density.settledWidthOf(settled: Dp, live: Dp) = if ((settled - live).toPx() < 1f) live else settled

/** The height a page pads its rows to: the [live] one where it [followsViewport], the [settled] one otherwise. */
internal fun pageViewportHeight(live: Dp, settled: Dp, followsViewport: Boolean) = if (followsViewport) live else settled

/**
 * The page's height and the width its grid was decided against when the viewport was last at rest. Not state: it is
 * written while composing, and that composition is the one that reads it.
 */
internal class SettledViewport(var height: Dp, var width: Dp) {

    private var isWidthHeld = false

    /** Whether the page is being laid out as its width is let go of, which its sections glide to. */
    var isLettingWidthGo = false
        private set

    /**
     * Takes the [liveHeight] and the [liveWidth] of a viewport that [isSettled], or that [holdsWidth] until it is, as the
     * fullscreen mode does: the song's lines wrapped anew at every width on the way would push the ones below down the screen
     * and off it. A dock changing as the songs are swiped does not, whose columns stay under the finger only by following it.
     */
    fun follow(liveHeight: Dp, liveWidth: Dp, isSettled: Boolean, holdsWidth: Boolean) {
        isLettingWidthGo = isWidthHeld && !holdsWidth
        isWidthHeld = holdsWidth
        height = settledSize(previous = height, live = liveHeight, isSettled = isSettled)
        width = settledSize(previous = width, live = liveWidth, isSettled = isSettled)
    }

    /** How wide the song is laid out in a page [live] wide: past its end, under the dock's panel coming back, while the width is held. */
    fun pageWidthOf(live: Dp) = if (isWidthHeld) maxOf(live, width) else live
}
