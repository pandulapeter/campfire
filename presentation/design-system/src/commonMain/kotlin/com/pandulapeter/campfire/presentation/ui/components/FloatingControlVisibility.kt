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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.DefaultShadowColor
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.platform.LocalWindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase

/**
 * A control floating over the screen with a shadow (a floating action button, the export screen's page pill), faded and
 * grown in while [isVisible] and faded and shrunk away again. Every such control that comes and goes does so through this,
 * so that none of them shows its shadow late. Not `fadeIn` and `scaleIn`, whose fade draws the control into an
 * offscreen buffer the size of its layer until it is opaque, cutting off the shadow around it, the further the lower on
 * the screen the control is, since the light that casts it is above the window. Here the shadow is drawn around
 * [content] by a layer of its own, in [shape] and at [elevation], its colors faded with the control, so that it never
 * shows up late or alone: the control draws none of its own. Not the elevation shrunk instead, which on Skia leaves a
 * tight, dark shadow standing out of the background until the very end. Only [content] is faded, in a layer inside the
 * shadow's, whose buffer holds no shadow to cut off. Not `ModulateAlpha` on a layer around both, which on Skia (desktop, iOS, and
 * the web) fades only what that layer draws itself and none of the layers inside it, so the control would only grow.
 * The scaling layer also reaches [SHADOW_ROOM] past the control on every side, for a platform that draws it into a
 * buffer, while the control takes up only its own size in the layout.
 *
 * Where [isFirstShownAtOnce], its first appearance is not animated: a control the screen opened with is part of the
 * screen, and what it waits for (the export's pages, a song's layout) is data arriving, not something the user did.
 * Nor is a change as the window gets another size from the system, where the bars are at their rest at once ([LocalWindowPhase]).
 * Hidden, [content] leaves the composition once it has shrunk away, so a control arriving again is composed afresh.
 *
 * [onShownChange] hears whether the control stands whole on the screen: true once its arrival has ended (in the first
 * frame for one shown at once), false as it starts to leave and as this leaves the composition, so that what points at
 * the control (a halo) never points at a place it is not, or is still on its way to.
 */
@Composable
fun FloatingControlVisibility(
    modifier: Modifier = Modifier,
    isVisible: Boolean,
    isFirstShownAtOnce: Boolean = false,
    shape: Shape,
    elevation: Dp = FLOATING_CONTROL_ELEVATION,
    onShownChange: (Boolean) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val currentOnShownChange by rememberUpdatedState(onShownChange)
    DisposableEffect(Unit) { onDispose { currentOnShownChange(false) } }
    var hasBeenShown by remember { mutableStateOf(false) }
    // Read in the composition as well as by the effect, so that a control changed at once is drawn so in its first frame
    // rather than in the frame after the effect snaps it there.
    val isChangedAtOnce = LocalWindowPhase.current == WindowPhase.LANDING || isVisible && !hasBeenShown && isFirstShownAtOnce
    LaunchedEffect(isVisible, isChangedAtOnce) {
        if (!isVisible) currentOnShownChange(false)
        // Snapped before the control counts as shown, which ends the composition's own reading of it.
        if (isChangedAtOnce) progress.snapTo(if (isVisible) 1f else 0f)
        if (isVisible) hasBeenShown = true
        if (!isChangedAtOnce) progress.animateTo(if (isVisible) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow))
        if (isVisible) currentOnShownChange(true)
    }
    val shown = { if (isChangedAtOnce && isVisible) 1f else progress.value }
    Box(modifier) {
        if (isVisible || !isChangedAtOnce && progress.value > 0f) {
            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val room = SHADOW_ROOM.roundToPx()
                        val placeable = measurable.measure(constraints.offset(horizontal = 2 * room, vertical = 2 * room))
                        layout(placeable.width - 2 * room, placeable.height - 2 * room) { placeable.place(-room, -room) }
                    }
                    .graphicsLayer {
                        scaleX = shown()
                        scaleY = shown()
                    }
                    .padding(SHADOW_ROOM)
                    .graphicsLayer {
                        shadowElevation = elevation.toPx()
                        ambientShadowColor = DefaultShadowColor.copy(alpha = DefaultShadowColor.alpha * shown())
                        spotShadowColor = ambientShadowColor
                        this.shape = shape
                        clip = false
                    },
            ) {
                Box(Modifier.graphicsLayer { alpha = shown() }) {
                    content()
                }
            }
        }
    }
}

/** A floating action button's elevation at rest, which the controls draw none of themselves. */
private val FLOATING_CONTROL_ELEVATION = 6.dp

/** How far past a floating control its shadow is drawn, which the layer fading it has to hold. */
private val SHADOW_ROOM = 16.dp
