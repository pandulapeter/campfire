/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.menu

/**
 * Where a dropdown stands against its anchor, all in pixels of the window: the anchor's top and bottom edges, and the
 * part of the window no inset covers, the keyboard included, from [top] to [bottom]. Each side's room keeps [margin]
 * off that part's edge, and [minimum] is the height of one entry with the menu's padding, below which neither side is
 * worth hanging from.
 */
internal class MenuBounds(
    val anchorTop: Int,
    val anchorBottom: Int,
    val top: Int,
    val bottom: Int,
    val margin: Int,
    val minimum: Int,
) {
    val roomAbove get() = anchorTop - top - margin
    val roomBelow get() = bottom - anchorBottom - margin
}

/** The side of its anchor a dropdown hangs from, or over the anchor itself where neither side has room for an entry. */
internal enum class MenuPlacement {
    BELOW,
    ABOVE,
    OVER_ANCHOR,
}

/**
 * Below the anchor where a menu of [height] fits there, else above it where it fits there, else on the larger side,
 * where it scrolls. The platforms' own placing of a popup measures the window without the keyboard on iOS, which put a
 * menu under a field being typed into behind the keyboard, so the menu decides its side by the room [bounds] gives.
 */
internal fun menuPlacement(height: Int, bounds: MenuBounds): MenuPlacement = when {
    height <= bounds.roomBelow -> MenuPlacement.BELOW
    height <= bounds.roomAbove -> MenuPlacement.ABOVE
    maxOf(bounds.roomAbove, bounds.roomBelow) < bounds.minimum -> MenuPlacement.OVER_ANCHOR
    bounds.roomAbove > bounds.roomBelow -> MenuPlacement.ABOVE
    else -> MenuPlacement.BELOW
}

/**
 * The height a menu of [contentHeight] may take: the room on the side it hangs from, or the whole of [bounds] over the
 * anchor, where a short window with the keyboard up leaves neither side room for an entry.
 */
internal fun menuHeightLimit(contentHeight: Int, bounds: MenuBounds): Int = when (menuPlacement(contentHeight, bounds)) {
    MenuPlacement.BELOW -> bounds.roomBelow
    MenuPlacement.ABOVE -> bounds.roomAbove
    MenuPlacement.OVER_ANCHOR -> bounds.bottom - bounds.top
}.coerceAtLeast(0)

/** The window's y of the top edge of a menu of [height] measured within [menuHeightLimit]. */
internal fun menuTop(height: Int, bounds: MenuBounds): Int = when (menuPlacement(height, bounds)) {
    MenuPlacement.BELOW -> bounds.anchorBottom
    MenuPlacement.ABOVE -> bounds.anchorTop - height
    MenuPlacement.OVER_ANCHOR -> (bounds.anchorTop - height / 2).coerceIn(bounds.top, maxOf(bounds.top, bounds.bottom - height))
}

/**
 * The x of the left edge of a menu [width] wide hanging from an anchor between [anchorLeft] and [anchorRight], in a
 * popup's window [windowWidth] wide, as Material's own `DropdownMenu` places one: its start at the anchor's start, else
 * its end at the anchor's end, else against the window's edge nearer the anchor, centred where it is wider than the
 * window. Material's dropdown keeps no margin off the window's edges, so a menu hanging from a button at the window's
 * edge lines up with that button's end; the placing its `DropdownMenuPopup` offers keeps 8 dp, which would move such a
 * menu off its button.
 */
internal fun menuLeft(anchorLeft: Int, anchorRight: Int, width: Int, windowWidth: Int, isRightToLeft: Boolean): Int {
    val start = if (isRightToLeft) anchorRight - width else anchorLeft
    val end = if (isRightToLeft) anchorLeft else anchorRight - width
    return when {
        start >= 0 && start + width <= windowWidth -> start
        end >= 0 && end + width <= windowWidth -> end
        width >= windowWidth -> (windowWidth - width) / 2
        (anchorLeft + anchorRight) / 2 < windowWidth / 2 -> 0
        else -> windowWidth - width
    }
}
