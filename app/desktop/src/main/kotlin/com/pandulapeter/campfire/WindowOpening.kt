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
    val home = bounds?.homeAmong(screens)
    val opened = WindowBounds(
        x = bounds?.x ?: 0,
        y = bounds?.y ?: 0,
        width = (bounds?.width ?: initialWidth).coerceAtLeast(minimumWidth),
        height = (bounds?.height ?: initialHeight).coerceAtLeast(minimumHeight),
    ).within(home ?: screens.first())
    return WindowOpening(
        x = if (home == null) null else opened.x,
        y = if (home == null) null else opened.y,
        width = opened.width,
        height = opened.height,
        isMaximized = place?.isMaximized == true,
    )
}
