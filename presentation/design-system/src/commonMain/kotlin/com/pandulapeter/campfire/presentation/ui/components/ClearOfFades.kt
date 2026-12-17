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

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.Dp

/**
 * Has whatever asks to be scrolled into view in here (the caret as it moves) brought clear of the fades of the
 * [fadingOverNavigationBar] around it, which takes the same [bottomInset] and [isBottomCovered]: a scroll container counts
 * as in view all that is inside its edges, faded out or not. Belongs right inside the scroll, whose content it then stands
 * for, since nothing is asked for past the content's own ends.
 */
fun Modifier.broughtIntoViewClearOfFades(
    bottomInset: Dp,
    isBottomCovered: () -> Boolean,
) = this then ClearOfFadesElement(bottomInset = bottomInset, isBottomCovered = isBottomCovered)

private data class ClearOfFadesElement(
    private val bottomInset: Dp,
    private val isBottomCovered: () -> Boolean,
) : ModifierNodeElement<ClearOfFadesNode>() {

    override fun create() = ClearOfFadesNode(bottomInset = bottomInset, isBottomCovered = isBottomCovered)

    override fun update(node: ClearOfFadesNode) {
        node.bottomInset = bottomInset
        node.isBottomCovered = isBottomCovered
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "broughtIntoViewClearOfFades"
        properties["bottomInset"] = bottomInset
    }
}

private class ClearOfFadesNode(
    var bottomInset: Dp,
    var isBottomCovered: () -> Boolean,
) : Modifier.Node(), BringIntoViewModifierNode {

    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) = bringIntoView {
        if (!isAttached || !childCoordinates.isAttached) return@bringIntoView null
        boundsProvider()?.let { bounds ->
            val content = requireLayoutCoordinates()
            val offset = content.localBoundingBoxOf(childCoordinates, clipBounds = false).topLeft
            with(requireDensity()) {
                bounds.translate(offset).withRoomForFades(
                    top = EDGE_FADE_SIZE.toPx(),
                    bottom = if (bottomInset.value > 0f && !isBottomCovered()) (bottomInset + EDGE_FADE_SIZE).toPx() else 0f,
                    contentHeight = content.size.height.toFloat(),
                )
            }
        }
    }
}

/** These bounds with [top] above and [bottom] under them, as far as the content, [contentHeight] tall, goes. */
internal fun Rect.withRoomForFades(top: Float, bottom: Float, contentHeight: Float) = Rect(
    left = left,
    top = minOf(this.top, (this.top - top).coerceAtLeast(0f)),
    right = right,
    bottom = maxOf(this.bottom, (this.bottom + bottom).coerceAtMost(contentHeight)),
)
