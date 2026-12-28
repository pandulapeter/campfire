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

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout

/**
 * How a song page, and the scroll all the songs share, scroll to what takes the focus: as any does, but never because they were
 * themselves measured anew ([measuring]). Foundation scrolls a viewport that shrinks to what has the focus in it, a section's
 * play chip pressed a while ago, which would take the page from the reader's place in the new layout
 * ([RowSnapFlingBehavior.placeReflowed]) and from the backing it follows, as if the reader had scrolled. It asks the spec
 * whether to while it measures the viewport, never later, so a spec that then finds nothing to scroll keeps it from it.
 */
@OptIn(ExperimentalFoundationApi::class)
internal class ReflowBringIntoViewSpec : BringIntoViewSpec {

    private var isMeasuring = false

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) =
        if (isMeasuring) 0f else super.calculateScrollDistance(offset, size, containerSize)

    /** Runs [measure], which measures the scroll this is the spec of. */
    fun <T> measuring(measure: () -> T): T {
        isMeasuring = true
        return try {
            measure()
        } finally {
            isMeasuring = false
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
internal fun ReflowBringIntoViewSpec.provided() = LocalBringIntoViewSpec provides this

/** Around the scroll [spec] is given to, telling it when that is measured. */
internal fun Modifier.notScrollingAsMeasured(spec: ReflowBringIntoViewSpec) = layout { measurable, constraints ->
    val placeable = spec.measuring { measurable.measure(constraints) }
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}
