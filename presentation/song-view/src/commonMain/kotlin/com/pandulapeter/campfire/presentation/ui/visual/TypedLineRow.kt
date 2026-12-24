/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow

/**
 * Where the actions under a line typed into ([TypedLineActions], placed by [modifier]) were last placed: part of the
 * line for the press that ends typing, so pressing one is no press outside the line, and for the keyboard, which keeps
 * them in view with the line. Read only by those, never in composition, so a move recomposes nothing.
 */
internal class TypedLineRow {

    private var coordinates by mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())

    val modifier = Modifier.onGloballyPositioned { coordinates = it }

    /** The row's bounds in the window's root, or null while it is not placed. */
    fun boundsInRoot(): Rect? = coordinates?.takeIf { it.isAttached }?.boundsInRoot()

    /** Where the row ends in the window, also past the window's own bottom, or null while it is not placed. */
    fun bottomInWindow(): Float? = coordinates?.takeIf { it.isAttached }?.let { it.positionInWindow().y + it.size.height }
}
