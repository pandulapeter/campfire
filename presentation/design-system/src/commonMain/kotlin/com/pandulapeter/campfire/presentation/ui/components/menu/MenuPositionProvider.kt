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

import androidx.compose.material3.DropdownMenuPopupPositionProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection

/**
 * Places an [OverflowMenu]'s dropdown: across by [menuLeft], and up or down by [menuTop], from [bounds] (null before the
 * anchor has been placed, when the menu hangs below it). Those are the window's pixels, and a popup is placed in its own,
 * which on iOS start below the status bar, so the anchor handed in tells the two apart.
 */
internal class MenuPositionProvider(
    private val bounds: () -> MenuBounds?,
) : DropdownMenuPopupPositionProvider {

    override var transformOrigin by mutableStateOf(TransformOrigin(0.5f, 0f))
        private set

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = menuLeft(
            anchorLeft = anchorBounds.left,
            anchorRight = anchorBounds.right,
            width = popupContentSize.width,
            windowWidth = windowSize.width,
            isRightToLeft = layoutDirection == LayoutDirection.Rtl,
        )
        val bounds = bounds()
        val top = if (bounds == null) anchorBounds.bottom else menuTop(popupContentSize.height, bounds) + anchorBounds.top - bounds.anchorTop
        val y = if (popupContentSize.height < windowSize.height) top.coerceIn(0, windowSize.height - popupContentSize.height) else 0
        transformOrigin = TransformOrigin(
            pivotFractionX = if (popupContentSize.width == 0) 0.5f else ((anchorBounds.center.x - x).toFloat() / popupContentSize.width).coerceIn(0f, 1f),
            pivotFractionY = if (popupContentSize.height == 0 || y >= anchorBounds.bottom) 0f else ((anchorBounds.top - y).toFloat() / popupContentSize.height).coerceIn(0f, 1f),
        )
        return IntOffset(x, y)
    }
}
