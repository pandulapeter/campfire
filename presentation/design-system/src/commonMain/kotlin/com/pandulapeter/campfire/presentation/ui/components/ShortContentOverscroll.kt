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

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.pandulapeter.campfire.presentation.ui.platform.OverscrollMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Hands the drags content that fits cannot scroll by to [effect] (`bounceScrollableContent`), and records in
 * [overscrollPull] how far the effect draws the content up for them, by its [motion]: as far as the finger under
 * Android's stretch, by the rubber band under iOS's bounce, and not at all under Android's glow before 12, where the
 * content stays put and a fade following the finger would fade cards that never moved.
 */
internal class ShortContentOverscroll(
    private val state: ScrollableState,
    private val effect: OverscrollEffect,
    private val orientation: Orientation,
    private val dispatcher: NestedScrollDispatcher,
    private val scope: CoroutineScope,
    private val overscrollPull: OverscrollPull,
    private val motion: OverscrollMotion,
    private val density: Float,
) : NestedScrollConnection {
    private var hasPulled = false
    private var releaseJob: Job? = null

    /**
     * The vertical drag the effect holds, as it keeps it: the finger's travel past the content's end, negative upwards,
     * each move added whichever way it goes, so a pull down at the top is undone before the content is pulled up.
     */
    private var offset = 0f

    /** The container's height, which iOS's rubber band is measured against, as the effect measures it. */
    var containerHeight = 0f

    // Only what the content left over is taken, never a drag before the content has seen it: a scrollable inside the
    // container (a song's strip of columns inside a pager holding that one song) would otherwise never move.
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (state.canScrollForward || state.canScrollBackward || source != NestedScrollSource.UserInput) return Offset.Zero
        val delta = if (orientation == Orientation.Vertical) Offset(0f, available.y) else Offset(available.x, 0f)
        // The parents are offered the drag first, as they would be offered what a list left over: a bottom sheet is
        // dragged down by its content from its post-scroll, which would otherwise only come after this took it all.
        val pull = delta - dispatcher.dispatchPostScroll(consumed = Offset.Zero, available = delta, source = source)
        if (pull != Offset.Zero) {
            hasPulled = true
            releaseJob?.cancel()
            follow(offset + pull.y)
            effect.applyToScroll(pull, source) { Offset.Zero }
        }
        return delta
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        // A glow (before Android 12) reports no stretch distance, but still has to be told that the finger let go.
        if (!hasPulled && !effect.isInProgress) return Velocity.Zero
        hasPulled = false
        releaseJob?.cancel()
        val velocity = if (orientation == Orientation.Vertical) Velocity(0f, available.y) else Velocity(available.x, 0f)
        if (offset != 0f) {
            val from = offset
            releaseJob = scope.launch {
                if (motion == OverscrollMotion.Bounce) {
                    settleBounce(offset = from, velocity = velocity.y, density = density, onOffset = ::follow)
                } else {
                    animate(
                        initialValue = from,
                        targetValue = 0f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    ) { value, _ -> follow(value) }
                }
            }
        }
        effect.applyToFling(velocity) { Velocity.Zero }
        return velocity
    }

    private fun follow(newOffset: Float) {
        offset = newOffset
        overscrollPull.towardsStart = when (motion) {
            OverscrollMotion.None -> 0f
            OverscrollMotion.Stretch -> -newOffset
            OverscrollMotion.Bounce -> -bouncedOffset(newOffset, containerHeight)
        }.coerceAtLeast(0f)
    }
}
