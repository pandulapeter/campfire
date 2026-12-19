/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chrome

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How far a navigation label that does not fit its item is made smaller before it is cut short instead. */
internal const val MIN_NAVIGATION_LABEL_SCALE = 0.75f

/** Material's gap between the navigation bar's items, which it keeps to itself. */
private val NAVIGATION_BAR_ITEM_SPACING = 8.dp

/**
 * A dp off each item's share, since the bar hands its width out in whole pixels: a label measured to the pixel is never
 * left a fraction short.
 */
private val NAVIGATION_BAR_ROUNDING_ROOM = 1.dp

/**
 * Whether the navigation bar names every item: when every label, [labelWidths] wide on one line at the bar's full text
 * size, fits an equal share of the bar [barWidth] wide (its insets left out) once shrunk to [MIN_NAVIGATION_LABEL_SCALE]
 * at most, as a label shrinks before it is cut. Material gives a label its item's whole width. Otherwise the bar names
 * the selected item alone, widened for it, since one label cut would be read as a broken word.
 */
internal fun areAllNavigationBarLabelsShown(barWidth: Dp, labelWidths: List<Dp>): Boolean {
    if (labelWidths.isEmpty()) return true
    val itemWidth = (barWidth - NAVIGATION_BAR_ITEM_SPACING * (labelWidths.size - 1)) / labelWidths.size
    return labelWidths.all { it * MIN_NAVIGATION_LABEL_SCALE <= itemWidth - NAVIGATION_BAR_ROUNDING_ROOM }
}
