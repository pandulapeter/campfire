/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Interpolatable
import androidx.compose.ui.graphics.Shape

/**
 * The shapes of the button at [index] of [count] in a connected button group: Material's own, morphing into a pill as the
 * button is selected, but never changing while it is pressed.
 *
 * The morph is animated here, and the button given its current shape for every state, because Material has one pressed
 * shape for a selected and an unselected button alike, and restarts its own animation when the shapes it is given change:
 * a pressed shape that followed the selection would make the selection snap.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun connectedButtonShapes(index: Int, count: Int, isSelected: Boolean): ToggleButtonShapes {
    val selection by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    )
    val shapes = when (index) {
        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
        count - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
    }
    val shape = when (selection) {
        0f -> shapes.shape
        1f -> shapes.checkedShape
        else -> Interpolatable.lerp(shapes.shape, shapes.checkedShape, selection) as Shape
    }
    return ToggleButtonShapes(shape = shape, pressedShape = shape, checkedShape = shape)
}
