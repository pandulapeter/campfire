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

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt

/**
 * How much of a navigation item that comes and goes with a feature is there, from 0 to 1, or null once it has left and
 * is not to be composed at all. An item first composed as shown is there from the first frame, since only a switch
 * flipped is a change the user caused.
 */
@Composable
fun rememberItemPresence(isShown: Boolean): (() -> Float)? {
    val state = remember { MutableTransitionState(isShown) }
    state.targetState = isShown
    if (!state.currentState && !state.targetState) return null
    val presence = rememberTransition(state).animateFloat(
        transitionSpec = { MaterialTheme.motionScheme.defaultEffectsSpec() },
    ) { if (it) 1f else 0f }
    return remember(presence) { { presence.value.coerceIn(0f, 1f) } }
}

/** Fades an item with its [presence] and cuts it to the slot a layout modifier after this one shrinks. */
fun Modifier.fadingWithPresence(presence: () -> Float) = this
    .graphicsLayer { alpha = presence() }
    .clipToBounds()

/**
 * Shrinks an item of a column into nothing as its [presence] goes, fading it on the way, so that the items under it
 * close the gap rather than jumping into it. What is inside is laid out at its own size throughout.
 */
fun Modifier.collapsingVertically(presence: () -> Float) = this
    .fadingWithPresence(presence)
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val height = (placeable.height * presence()).roundToInt()
        layout(placeable.width, height) { placeable.place(0, (height - placeable.height) / 2) }
    }
