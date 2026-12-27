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

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.pandulapeter.campfire.presentation.ui.components.collapsingVertically
import com.pandulapeter.campfire.presentation.ui.components.fadingWithPresence
import com.pandulapeter.campfire.presentation.ui.components.rememberItemPresence

/**
 * An item of the navigation chrome that comes and goes with the feature it belongs to, see
 * `PreferencesController.topLevelDestinations`. It is composed for as long as it is shown or still leaving, and [content]
 * is handed how much of it is there, from 0 to 1, to give its slot with [collapsingNavigationItem].
 */
@Composable
internal fun NavigationItemPresence(
    isShown: Boolean,
    content: @Composable (presence: () -> Float) -> Unit,
) {
    rememberItemPresence(isShown)?.let { content(it) }
}

/**
 * Shrinks an item of the navigation chrome into nothing along the axis the chrome lays its items out on, fading it on
 * the way, so that the items beside it close the gap rather than jumping into it. What is inside is laid out at its own
 * size throughout and clipped to the shrinking slot: a label measured into a sliver of a slot would wrap a letter per
 * line and push the item out of the bar.
 *
 * @param isHorizontal True for the navigation bar, whose slots are fixed widths that the bar hands out by weight, so
 * the shrinking itself is the item's weight there and this only lets its content keep its width; false for the rails,
 * whose items are stacked at their own heights, which this scales.
 */
internal fun Modifier.collapsingNavigationItem(presence: () -> Float, isHorizontal: Boolean) =
    if (!isHorizontal) {
        collapsingVertically(presence)
    } else {
        fadingWithPresence(presence).layout { measurable, constraints ->
            if (presence() >= 1f) {
                measurable.measure(constraints).let { placeable ->
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }
            } else {
                measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)).let { placeable ->
                    layout(constraints.maxWidth, placeable.height) { placeable.place((constraints.maxWidth - placeable.width) / 2, 0) }
                }
            }
        }
    }
