/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp

/**
 * How far in from the end edge the Backing screen's pinned transport (its pill and play button) reaches, so that the
 * style's title, laid on the transport's line ([TransportLineTitle]), keeps clear of it. Written while the transport is
 * measured, which [BackingWorkbench] does before it measures the page, and read while the title is laid out, never
 * composed: the first frame is right, and a transport that narrows or widens moves the title without recomposing the
 * page.
 */
@Stable
internal class TransportReach {
    var px by mutableIntStateOf(0)
}

/** Records the transport's width, and the [endPadding] beyond it, as the [reach]. */
internal fun Modifier.measuredAsTransport(reach: TransportReach, endPadding: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    reach.px = placeable.width + endPadding.roundToPx()
    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
}
