/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.settingsPage

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView

/**
 * Has a row of a section with a pinned title, asking to be brought into view (a row taking focus, a caret), brought
 * clear of that title as well: a scroll counts as in view all that is inside its edges, and the title with its backdrop
 * stands over the top of them. Belongs on the section's rows, whose first row's top is where [room] is counted from: it
 * answers, in pixels, what the title covers above a row whose top lies that far below the first row's. Only the top is
 * widened, never past a [viewportHeight] tall rect (null while the viewport is unknown, when nothing is added), so a
 * move downwards, the keyboard's, and a tall row's own top behave as without it.
 */
internal fun Modifier.broughtIntoViewBelowTitle(
    room: (belowRowsTop: Float) -> Float,
    viewportHeight: () -> Float?,
) = this then BelowTitleElement(room = room, viewportHeight = viewportHeight)

private data class BelowTitleElement(
    private val room: (belowRowsTop: Float) -> Float,
    private val viewportHeight: () -> Float?,
) : ModifierNodeElement<BelowTitleNode>() {

    override fun create() = BelowTitleNode(room = room, viewportHeight = viewportHeight)

    override fun update(node: BelowTitleNode) {
        node.room = room
        node.viewportHeight = viewportHeight
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "broughtIntoViewBelowTitle"
    }
}

private class BelowTitleNode(
    var room: (belowRowsTop: Float) -> Float,
    var viewportHeight: () -> Float?,
) : Modifier.Node(), BringIntoViewModifierNode {

    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) = bringIntoView {
        if (!isAttached || !childCoordinates.isAttached) return@bringIntoView null
        boundsProvider()?.let { bounds ->
            val offset = requireLayoutCoordinates().localBoundingBoxOf(childCoordinates, clipBounds = false).topLeft
            val rect = bounds.translate(offset)
            val height = viewportHeight() ?: return@let rect
            rect.withRoomBelowPinnedTitle(room = room(rect.top), viewportHeight = height)
        }
    }
}

/**
 * What a pinned title covers above a row whose top is [belowRowsTop] under its section's first row's: the room the title
 * is pinned under ([pinTop]), the title, and its fade, which is only as strong as rows have been scrolled under the
 * title ([stickyTitleBackdropStrength]), so none over the section's first row, whose own title stands right above it.
 */
internal fun pinnedTitleRoom(pinTop: Float, titleHeight: Float, fadeHeight: Float, belowRowsTop: Float) =
    pinTop + titleHeight + belowRowsTop.coerceIn(0f, fadeHeight)

/** These bounds with [room] more above them, never past a [viewportHeight] tall rect, so that a tall row still shows its top. */
internal fun Rect.withRoomBelowPinnedTitle(room: Float, viewportHeight: Float) =
    copy(top = top - room.coerceAtMost((viewportHeight - height).coerceAtLeast(0f)))
