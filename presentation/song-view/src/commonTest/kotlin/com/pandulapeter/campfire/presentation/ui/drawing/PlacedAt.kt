/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize

/** What is laid out at [offset] of the screen with no scale between them. */
internal class PlacedAt(private val offset: Offset, override val size: IntSize, override val isAttached: Boolean = true) : LayoutCoordinates {
    override val providedAlignmentLines = emptySet<AlignmentLine>()
    override val parentLayoutCoordinates = null
    override val parentCoordinates = null
    override fun windowToLocal(relativeToWindow: Offset) = relativeToWindow - offset
    override fun localToWindow(relativeToLocal: Offset) = relativeToLocal + offset
    override fun localToRoot(relativeToLocal: Offset) = relativeToLocal + offset
    override fun localPositionOf(sourceCoordinates: LayoutCoordinates, relativeToSource: Offset) = sourceCoordinates.localToRoot(relativeToSource) - offset
    override fun localBoundingBoxOf(sourceCoordinates: LayoutCoordinates, clipBounds: Boolean) = Rect(localPositionOf(sourceCoordinates, Offset.Zero), sourceCoordinates.size.toSize())
    override fun get(alignmentLine: AlignmentLine) = AlignmentLine.Unspecified
}
