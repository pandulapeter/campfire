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

    /** The one of [screens] holding the most of it, null where none holds any. */
    fun homeAmong(screens: List<WindowBounds>): WindowBounds? = screens.maxByOrNull(::overlapWith)?.takeIf { overlapWith(it) > 0 }

    /** Moved, and made smaller where it has to be, to lie whole on [screen]. */
    fun within(screen: WindowBounds): WindowBounds {
        val width = width.coerceAtMost(screen.width)
        val height = height.coerceAtMost(screen.height)
        return WindowBounds(
            x = x.coerceIn(screen.x, screen.x + screen.width - width),
            y = y.coerceIn(screen.y, screen.y + screen.height - height),
            width = width,
            height = height,
        )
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
 * null where there is nothing new to say. Maximized, its bounds are the screen's, so the last ones of its own are kept,
 * moved onto that one of the [screens] where they lie on another: a window can reach another screen without ever coming to
 * rest there unmaximized (dragged to its top edge in one go, or moved there maximized), and the next launch maximizes it on
 * the screen its own bounds are on.
 * Minimized or in full screen nothing is: neither is how the next launch should open it, and the bounds are no window's.
 */
internal fun windowPlaceAfter(
    last: WindowPlace?,
    bounds: WindowBounds,
    screens: List<WindowBounds>,
    isMaximized: Boolean,
    isFullscreen: Boolean,
    isMinimized: Boolean,
): WindowPlace? = when {
    isMinimized || isFullscreen -> null
    isMaximized -> last?.let { WindowPlace(bounds = it.bounds.movedToScreenOf(bounds, screens), isMaximized = true) }
    else -> WindowPlace(bounds = bounds, isMaximized = false)
}.takeIf { it != last }

/** These bounds on the one of [screens] that holds the most of [maximized], as far from its corner as they were from their own screen's. */
private fun WindowBounds.movedToScreenOf(maximized: WindowBounds, screens: List<WindowBounds>): WindowBounds {
    val from = homeAmong(screens)
    val to = maximized.homeAmong(screens)
    return when {
        to == null || to == from -> this
        from == null -> within(to)
        else -> copy(x = x - from.x + to.x, y = y - from.y + to.y).within(to)
    }
}
