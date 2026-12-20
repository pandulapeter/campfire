/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider

/** Which side of its anchor a tooltip prefers; it takes the other where the preferred one has no room inside the safe area. */
enum class TooltipPlacement { ABOVE, BELOW, END }

/**
 * The side the tooltips of a surface prefer: [TooltipPlacement.BELOW] inside a dialog, whose anchors are all in its last
 * row with the scrim under them, so that a bubble never covers the dialog's own text; [TooltipPlacement.END] in a
 * navigation rail, whose items are stacked, so that a bubble above one would cover the label of the one before it; above
 * everywhere else, where the content a control belongs to is under it.
 */
val LocalTooltipPlacement = staticCompositionLocalOf { TooltipPlacement.ABOVE }

/**
 * Places a tooltip on the side the surface prefers ([LocalTooltipPlacement]), or on the other where there is no room
 * there, and never over the system bars, the display cutout, or the keyboard: Material's own provider keeps a tooltip
 * inside the window only, which on an edge-to-edge screen puts one over the status bar for a button in the app bar, or
 * under a gesture bar's handle.
 */
@Composable
internal fun rememberTooltipPositionProvider(): PopupPositionProvider {
    val popupRoom = LocalPopupRoom.current ?: rememberPopupRoom()
    val density = LocalDensity.current
    val placement = LocalTooltipPlacement.current
    return remember(popupRoom, density, placement) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ) = tooltipPosition(
                anchorBounds = anchorBounds,
                safeBounds = popupRoom.safeBounds(windowSize, density, layoutDirection),
                popupSize = popupContentSize,
                spacing = with(density) { TOOLTIP_SPACING.roundToPx() },
                placement = placement,
                layoutDirection = layoutDirection,
            )
        }
    }
}

/**
 * Where a tooltip of [popupSize] goes: centred on [anchorBounds], [spacing] away from it on the side [placement]
 * prefers, or on the other where it does not fit inside [safeBounds] there (above, for one that does not fit at the end
 * side), then moved inside [safeBounds]. A tooltip larger than the safe area keeps to its top start corner, so that the
 * start of its text stays readable.
 */
internal fun tooltipPosition(
    anchorBounds: IntRect,
    safeBounds: IntRect,
    popupSize: IntSize,
    spacing: Int,
    placement: TooltipPlacement,
    layoutDirection: LayoutDirection,
): IntOffset {
    if (placement == TooltipPlacement.END) {
        val x = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.right + spacing else anchorBounds.left - spacing - popupSize.width
        if (x >= safeBounds.left && x + popupSize.width <= safeBounds.right) {
            val centeredY = anchorBounds.top + (anchorBounds.height - popupSize.height) / 2
            return IntOffset(x = x, y = centeredY.coerceAtMost(safeBounds.bottom - popupSize.height).coerceAtLeast(safeBounds.top))
        }
    }
    val centeredX = anchorBounds.left + (anchorBounds.width - popupSize.width) / 2
    val above = anchorBounds.top - spacing - popupSize.height
    val below = anchorBounds.bottom + spacing
    val y = when (placement) {
        TooltipPlacement.ABOVE, TooltipPlacement.END -> if (above >= safeBounds.top) above else below
        TooltipPlacement.BELOW -> if (below + popupSize.height <= safeBounds.bottom) below else above
    }
    return IntOffset(
        x = centeredX.coerceAtMost(safeBounds.right - popupSize.width).coerceAtLeast(safeBounds.left),
        y = y.coerceAtMost(safeBounds.bottom - popupSize.height).coerceAtLeast(safeBounds.top),
    )
}

/** Material's own spacing between a tooltip and its anchor. */
private val TOOLTIP_SPACING = 4.dp
