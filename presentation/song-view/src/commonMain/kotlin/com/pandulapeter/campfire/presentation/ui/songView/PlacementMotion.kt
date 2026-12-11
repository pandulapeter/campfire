/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Where each thing a block draws ([SongChordsSection]'s diagrams) is drawn while it travels, by its key. The animations
 * are started where the new positions are known, the drawing, and read there too, so a frame of the travel only draws
 * the items again rather than measuring them.
 */
internal class PlacementMotion(private val coroutineScope: CoroutineScope) {

    private val offsets = mutableMapOf<Any, Animatable<IntOffset, *>>()

    /** Where the item of [key] is now that it is headed for [target], which is state: reading it follows the travel. */
    fun positionOf(key: Any, target: IntOffset): IntOffset {
        val offset = offsets.getOrPut(key) { Animatable(target, IntOffset.VectorConverter) }
        if (offset.targetValue != target) {
            coroutineScope.launch {
                offset.animateTo(
                    targetValue = target,
                    animationSpec = SongMotionSpec,
                )
            }
        }
        return offset.value
    }

    /** Forgets every item that is no longer among [keys], so that one coming back is placed rather than sent travelling. */
    fun retain(keys: Set<Any>) {
        offsets.keys.retainAll(keys)
    }

    /**
     * Forgets every item, while the layout is not animated: a change that keeps coming and resizes the items (a pinch) is
     * followed frame by frame, and a travel that started before it would otherwise go on from a place the item has left.
     */
    fun clear() = offsets.clear()
}

/**
 * The one spring everything on a song page moves on: the sections, and the controls and diagrams inside them.
 * On the same spring, what a section holds travels with it rather than drifting apart from it on the way.
 */
internal val SongMotionSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
