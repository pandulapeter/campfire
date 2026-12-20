/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * Measures the column of the pages over the dock again in the very pass the dock's height becomes [dockHeight], which
 * measures the dock before handing the pages what it leaves.
 *
 * A column is otherwise measured again only once a child turns out another size, and whatever else changed in that pass may
 * be measured before that: on a frame of the enter transition the pages come first, in the room the dock left before. A
 * song whose text arrives with the dock's new height would be laid out twice in that frame, its grid first decided for a
 * page nobody sees, and its sections would glide from there to their place.
 */
internal fun Modifier.remeasuredWithDock(dockHeight: Dp) = this then RemeasuredWithDockElement(dockHeight)

/** Another height is another element, and the update of a layout node's element is what has its layout measured again. */
private data class RemeasuredWithDockElement(private val dockHeight: Dp) : ModifierNodeElement<RemeasuredWithDockNode>() {
    override fun create() = RemeasuredWithDockNode()

    override fun update(node: RemeasuredWithDockNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "remeasuredWithDock"
        value = dockHeight
    }
}

private class RemeasuredWithDockNode : Modifier.Node(), LayoutModifierNode {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints) = measurable.measure(constraints).let { placeable ->
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}
