/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.barGlide

/**
 * How much of the screen the dock takes: the [height] of its rows from the bottom and the [panelWidth] of its side panel from
 * the end, each followed to where it is on its way to.
 *
 * @param shownHeight The rows' height where the fullscreen mode does not hide them.
 * @param isHidden Whether it does, or is about to.
 * @param isSliding Whether the whole dock is hidden or on its way there or back, sliding over the screen's edge as it is.
 */
internal class DockExtent(
    val shownHeight: Dp,
    val panelTarget: Dp,
    val isHidden: Boolean,
    val isSliding: Boolean,
    animatedHeight: State<Dp>,
    animatedPanelWidth: State<Dp>,
) {
    val heightTarget get() = dockHeightTarget(shownHeight, isHidden)
    val height by animatedHeight
    val panelWidth by animatedPanelWidth
    val isSettled get() = height == heightTarget && panelWidth == panelTarget
}

/** The [DockExtent] of a dock whose changes animate, or [snaps]; on the bars' own spring where the fullscreen mode brings them. */
@Composable
internal fun rememberDockExtent(shownHeight: Dp, panelTarget: Dp, isHidden: Boolean, snaps: Boolean): DockExtent {
    val slide = remember { DockSlide(isHidden) }
    val spec: AnimationSpec<Dp> = if (isHidden || slide.isOn) barGlide(Dp.VisibilityThreshold) else spring()
    val height = animateDockDp(dockHeightTarget(shownHeight, isHidden), snaps = snaps, spec = spec)
    val panelWidth = animateDockDp(panelTarget, snaps = snaps, spec = spec)
    slide.isOn = isHidden || slide.isOn && (height.value != shownHeight || panelWidth.value != panelTarget)
    return DockExtent(
        shownHeight = shownHeight,
        panelTarget = panelTarget,
        isHidden = isHidden,
        isSliding = slide.isOn,
        animatedHeight = height,
        animatedPanelWidth = panelWidth,
    )
}

private fun dockHeightTarget(shownHeight: Dp, isHidden: Boolean) = if (isHidden) 0.dp else shownHeight

/** Whether the dock slides ([DockExtent]). Not a state: it is written and read in the same composition. */
private class DockSlide(var isOn: Boolean)

/**
 * [target] as the dock's height or the side panel's width follows it: animated, as a switch flipped, a window resized,
 * or a setlist's next song changes it, but snapped where [snaps] says the change is a song's page saying what it has,
 * and snapped in the very composition that learns of it rather than a frame later, so that the page is laid out once.
 */
@Composable
internal fun animateDockDp(target: Dp, snaps: Boolean, spec: AnimationSpec<Dp> = spring()): State<Dp> {
    val dp = remember { DockDp(Animatable(target, Dp.VectorConverter)) }
    // A value at its target already has nothing to snap to; one still gliding there is taken the rest of the way.
    if (snaps && target != dp.animatable.value) dp.snapped = target
    LaunchedEffect(target, snaps) {
        if (snaps) dp.animatable.snapTo(target) else dp.animatable.animateTo(target, spec)
        dp.snapped = null
    }
    return dp
}

/**
 * The value of [animateDockDp]: the one it [snapped] to until its animatable has caught up, else the animatable's. Not
 * a state of its own: the snap is written and read in the same composition, and the animatable's value is one.
 */
private class DockDp(val animatable: Animatable<Dp, *>) : State<Dp> {
    var snapped: Dp? = null
    override val value get() = snapped ?: animatable.value
}
