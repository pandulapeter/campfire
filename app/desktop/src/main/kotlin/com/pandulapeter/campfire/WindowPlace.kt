/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

/** A window's or a screen's rectangle, in AWT's units. */
internal data class WindowBounds(val x: Int, val y: Int, val width: Int, val height: Int) {

    /** The area the two share, 0 where they do not overlap. */
    fun overlapWith(other: WindowBounds): Long {
        val sharedWidth = minOf(x.toLong() + width, other.x.toLong() + other.width) - maxOf(x, other.x)
        val sharedHeight = minOf(y.toLong() + height, other.y.toLong() + other.height) - maxOf(y, other.y)
        return sharedWidth.coerceAtLeast(0) * sharedHeight.coerceAtLeast(0)
    }
}

/**
 * Where the window was left, which the next launch opens it at ([windowOpeningOf]).
 *
 * @param bounds Its bounds while it was neither maximized nor full screen, which is what it goes back to from either.
 */
internal data class WindowPlace(val bounds: WindowBounds, val isMaximized: Boolean)

/**
 * The place to remember once the window has come to rest with these [bounds], [last] being the one remembered so far, or
 * null where there is nothing new to say. Maximized, its bounds are the screen's, so the last ones of its own are kept.
 * Minimized or in full screen nothing is: neither is how the next launch should open it, and the bounds are no window's.
 */
internal fun windowPlaceAfter(last: WindowPlace?, bounds: WindowBounds, isMaximized: Boolean, isFullscreen: Boolean, isMinimized: Boolean): WindowPlace? = when {
    isMinimized || isFullscreen -> null
    isMaximized -> last?.copy(isMaximized = true)
    else -> WindowPlace(bounds = bounds, isMaximized = false)
}.takeIf { it != last }
