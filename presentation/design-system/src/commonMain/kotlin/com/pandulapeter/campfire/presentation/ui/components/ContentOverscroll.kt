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

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import com.pandulapeter.campfire.presentation.ui.platform.OverscrollMotion
import com.pandulapeter.campfire.presentation.ui.platform.overscrollMotion

/**
 * Lets content that fits its container stretch or bounce under a drag the way content that scrolls does. Foundation
 * only hands a drag to the overscroll effect while there is something to scroll, so a short list or form felt dead
 * under the finger. This takes the drags such content cannot scroll by and gives them to the platform's effect
 * (`rememberOverscrollEffect`: Android's stretch, its glow before 12, and none on the desktop and the web, where it does
 * nothing; on iOS the app's own bounce, [BounceOverscrollEffect]); content that does scroll is left to Foundation's own.
 *
 * Content pulled up this way is carried to the top edge of its viewport, where a sheet's header or an app bar sits, and
 * fades out there as it would scrolled under them, as strong as it has been carried (not under the glow, which carries
 * nothing: `overscrollMotion`): a container's own top fade follows
 * its scroll position, which content that fits never leaves. A container whose content fades somewhere other than its
 * viewport's top edge (the list screens' cards, under the pinned header) passes a [pull] of its own and fades by it
 * instead.
 */
@Composable
fun Modifier.bounceScrollableContent(
    state: ScrollableState,
    orientation: Orientation = Orientation.Vertical,
    pull: OverscrollPull? = null,
): Modifier {
    // A list hands in the bounce it applies itself (ListTopFade), so that its drags past the ends and the short content's
    // here carry it by one offset, which its header and fade then follow.
    val listBounce = pull?.listBounce
    val effect = listBounce ?: rememberContentOverscrollEffect() ?: return this
    // Installed whether or not the content fits, which is only known once it has been measured: decided here, a list or
    // a row of labels would be composed a second time as the first measure told it otherwise. The connection asks at
    // every drag instead, and leaves content that scrolls to Foundation.
    val dispatcher = remember { NestedScrollDispatcher() }
    val scope = rememberCoroutineScope()
    val ownPull = remember { OverscrollPull() }
    val usedPull = pull ?: ownPull
    // A pull handed in outlives this modifier, and the screen holding it may take it away mid-drag or mid-release, with
    // the spring cancelled with the scope: the cards would be left carried up.
    DisposableEffect(usedPull) { onDispose { usedPull.stretched = 0f } }
    val connection = remember(state, effect, orientation, dispatcher, scope, usedPull) {
        if (effect is BounceOverscrollEffect) usedPull.bounce = effect
        ShortContentOverscroll(state, effect, orientation, dispatcher, scope, usedPull, overscrollMotion)
    }
    // Content that fits is clipped to keep its stretch inside the container. Content that scrolls is clipped along its
    // main axis by its own container and not across it, where the chips' ripples and focus rings and a sheet's sideways
    // overflow are drawn past the bounds, so it is left unclipped; asked while drawing, as whether it fits changes. The
    // clip is drawn rather than set on a layer: on Android a layer's clip can keep the size the layer had when it was
    // first drawn while the content grows under it, cutting a panel that fills in as the library arrives down to its
    // first few letters, and its controls with it, until the screen is composed again.
    return drawWithContent {
        if (state.canScrollForward || state.canScrollBackward) drawContent() else clipRect { this@drawWithContent.drawContent() }
    }
        .then(if (orientation == Orientation.Vertical && pull == null) Modifier.fadingTopEdge { ownPull.towardsStart.toInt() } else Modifier)
        .then(if (listBounce == null) Modifier.overscroll(effect) else Modifier)
        .nestedScroll(connection, dispatcher)
}

/** The platform's overscroll effect, null where it has none. iOS's bounce is the app's own ([BounceOverscrollEffect]), so that what follows the content can ask where it is. */
@Composable
fun rememberContentOverscrollEffect(): OverscrollEffect? = if (overscrollMotion == OverscrollMotion.Bounce) {
    val density = LocalDensity.current.density
    remember(density) { BounceOverscrollEffect(density) }
} else {
    rememberOverscrollEffect()
}

/**
 * How far the overscroll effect draws content up past its end, carrying its top under whatever sits above the
 * container: what iOS's bounce says it carries ([BounceOverscrollEffect.carried]), or, under Android's stretch, which
 * does not say, how far the finger has pulled content that fits ([stretched]).
 *
 * @param listBounce The bounce a list applies itself (its grid's `overscrollEffect`), which the short content's drags
 * are handed to as well rather than to an effect of their own.
 */
@Stable
class OverscrollPull internal constructor(internal val listBounce: BounceOverscrollEffect?) {

    constructor() : this(listBounce = null)

    internal var bounce: BounceOverscrollEffect? = listBounce

    internal var stretched by mutableFloatStateOf(0f)

    val towardsStart: Float
        get() = bounce?.let { (-it.carried.y).coerceAtLeast(0).toFloat() } ?: stretched
}

/** Explicit scroll containers share one state with their short-content bounce, even when state is created inline. */
@Composable
fun Modifier.bounceVerticalScroll(
    state: ScrollState = rememberScrollState(),
    enabled: Boolean = true,
    flingBehavior: FlingBehavior? = null,
    reverseScrolling: Boolean = false,
): Modifier = (if (enabled) bounceScrollableContent(state) else this)
    .verticalScroll(state, enabled = enabled, flingBehavior = flingBehavior, reverseScrolling = reverseScrolling)

@Composable
fun Modifier.bounceHorizontalScroll(
    state: ScrollState = rememberScrollState(),
    enabled: Boolean = true,
    flingBehavior: FlingBehavior? = null,
    reverseScrolling: Boolean = false,
): Modifier = (if (enabled) bounceScrollableContent(state, Orientation.Horizontal) else this)
    .horizontalScroll(state, enabled = enabled, flingBehavior = flingBehavior, reverseScrolling = reverseScrolling)
