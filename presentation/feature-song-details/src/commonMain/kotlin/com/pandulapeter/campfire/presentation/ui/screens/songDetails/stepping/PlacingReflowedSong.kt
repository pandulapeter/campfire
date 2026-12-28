/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp

/**
 * Around the scroll of a song page: has [flingBehavior] take the reader to their place in a new layout of the song in the
 * pass that placed it ([RowSnapFlingBehavior.placeReflowed]), between the scroll measuring the song and placing it. Not where
 * it is not [isEnabled]: under a pinch, whose every frame is a new layout, the text grows where it is.
 *
 * The song is laid out [width] wide, past the end of a page that is narrower for now (`SettledViewport.pageWidthOf`).
 */
internal fun Modifier.placingReflowedSong(
    flingBehavior: RowSnapFlingBehavior,
    width: Dp,
    isEnabled: Boolean,
    isAcross: Boolean,
    readsLeftwards: Boolean,
) = layout { measurable, constraints ->
    val songWidth = maxOf(width.roundToPx(), constraints.maxWidth)
    val placeable = flingBehavior.bringIntoViewSpec.measuring { measurable.measure(constraints.copy(minWidth = songWidth, maxWidth = songWidth)) }
    // Unobserved, or every scroll and every beat of the backing would measure the song again.
    if (isEnabled) Snapshot.withoutReadObservation { flingBehavior.placeReflowed(isAcross = isAcross, readsLeftwards = readsLeftwards) }
    layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(0, 0) }
}
