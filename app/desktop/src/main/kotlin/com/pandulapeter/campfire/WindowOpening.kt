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

/**
 * How the window opens.
 *
 * @param x Its left edge, null with [y] where the platform picks the place.
 */
internal data class WindowOpening(val x: Int?, val y: Int?, val width: Int, val height: Int, val isMaximized: Boolean)

/**
 * The window as it was left at [place] on the [screens] there are now (each the area its menu bar, dock, or task bar leaves
 * free, the main one first), or of the [initialWidth] and [initialHeight] where the platform likes for a null [place].
 *
 * It opens whole on the screen that held the most of it: no larger than the screen, not smaller than the minimum, and
 * moved in where it would reach past an edge, since the displays may have been rearranged or scaled since. Where no
 * screen holds any of it (a monitor unplugged), it keeps its size and the platform picks the place.
 */
internal fun windowOpeningOf(
    place: WindowPlace?,
    screens: List<WindowBounds>,
    initialWidth: Int,
    initialHeight: Int,
    minimumWidth: Int,
    minimumHeight: Int,
): WindowOpening {
    val bounds = place?.bounds
    val home = bounds?.let { screens.maxByOrNull(it::overlapWith)?.takeIf { screen -> it.overlapWith(screen) > 0 } }
    val screen = home ?: screens.first()
    val width = (bounds?.width ?: initialWidth).coerceAtLeast(minimumWidth).coerceAtMost(screen.width)
    val height = (bounds?.height ?: initialHeight).coerceAtLeast(minimumHeight).coerceAtMost(screen.height)
    return WindowOpening(
        x = if (home == null) null else bounds.x.coerceIn(screen.x, screen.x + screen.width - width),
        y = if (home == null) null else bounds.y.coerceIn(screen.y, screen.y + screen.height - height),
        width = width,
        height = height,
        isMaximized = place?.isMaximized == true,
    )
}
