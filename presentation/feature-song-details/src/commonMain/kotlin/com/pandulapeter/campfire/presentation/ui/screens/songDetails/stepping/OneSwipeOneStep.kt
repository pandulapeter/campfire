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

import androidx.compose.animation.core.Spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.rememberContentOverscrollEffect
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Keeps a finger's swipe over a page to one step, as [steppedBySwipes] does a trackpad's: neither its drag nor its fling
 * takes the song further than a step from where the finger took hold of it ([RowSnapFlingBehavior.grab]), and one that has
 * scrolled a strip to its end stops there rather than pulling the next song in with what is left of it, whose turn takes a
 * swipe of its own ([oneSwipeOneSong]). What is left goes to the platform's overscroll effect instead, since the strip's own
 * is only handed what no parent has taken.
 */
@Composable
internal fun Modifier.oneSwipeOneStep(scrollState: ScrollState, stepper: SongStepper): Modifier {
    val scrolledDistance = with(LocalDensity.current) { SCROLLED_DISTANCE.toPx() }
    val effect = rememberContentOverscrollEffect()
    val bounds = remember(scrollState, stepper, scrolledDistance, effect) { SongDragBounds(scrollState, stepper, scrolledDistance, effect) }
    return overscroll(effect).boundedBy(bounds)
}

/**
 * Keeps a finger's swipe over the setlist's pager to one song: Foundation holds its fling to that, but lets the finger itself
 * drag through as many songs as it goes the width of, which in a small window it does by going on outside of it. It also
 * drops the speed of a finger that began to turn the song from a strip's end, which would then only turn it from halfway,
 * so a turn begun by a finger is ended here ([turnTo]).
 */
@Composable
internal fun Modifier.oneSwipeOneSong(pagerState: PagerState): Modifier {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val flingVelocity = with(LocalDensity.current) { FLING_VELOCITY.toPx() }
    val bounds = remember(pagerState, isRtl, flingVelocity) { PagerDragBounds(pagerState, isRtl, flingVelocity) }
    return boundedBy(bounds)
}

/**
 * What a finger may do to the content it holds. Only while it does: a screen reader scrolls as a finger as far as nested
 * scrolling tells, from wherever the last one let go, and goes as far as it likes.
 */
internal abstract class DragBounds : NestedScrollConnection {
    var isHeld = false
        private set

    fun takeHold() {
        isHeld = true
        onTakenHold()
    }

    fun letGo() {
        isHeld = false
    }

    /** Notes where the content is, before anything the finger stops has been stopped. */
    protected abstract fun onTakenHold()
}

/** Holds a finger to [bounds], and a trackpad on Android and iOS, whose swipes are scrolled as a finger's. */
private fun Modifier.boundedBy(bounds: DragBounds) = pointerInput(bounds) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pressed = event.changes.count { it.pressed }
            when {
                event.type == PointerEventType.PanStart || event.type == PointerEventType.Press && pressed == 1 -> bounds.takeHold()
                event.type != PointerEventType.PanMove && pressed == 0 -> bounds.letGo()
            }
        }
    }
}.nestedScroll(bounds)

internal class SongDragBounds(
    private val scrollState: ScrollState,
    private val stepper: SongStepper,
    private val scrolledDistance: Float,
    private val effect: OverscrollEffect?,
) : DragBounds() {
    private var heldAt = 0

    /** Whether the strip has been pulled past its end and not let go since. */
    private var isPulled = false

    /** Whether the finger has scrolled the strip, rather than wavered on its way to the song beside it. */
    private val hasScrolled get() = stepper.isAcross && abs(scrollState.value - heldAt) > scrolledDistance

    override fun onTakenHold() {
        heldAt = scrollState.value
        stepper.flingBehavior.grab = SongGrab(at = heldAt, headedTo = stepper.headedOffset ?: heldAt)
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!isHeld || source != NestedScrollSource.UserInput) return Offset.Zero
        val released = releasedPull(available)
        return released + beyondOneStep(available - released)
    }

    /** What of a drag takes up the pull, which it does before the strip follows the finger back. */
    private fun releasedPull(available: Offset): Offset {
        if (effect == null || !isPulled) return Offset.Zero
        val across = Offset(available.x, 0f)
        var left = across
        effect.applyToScroll(across, NestedScrollSource.UserInput) { remaining -> remaining.also { left = it } }
        return across - left
    }

    /** What of a drag would take the song further than a step from where it was. */
    private fun beyondOneStep(available: Offset): Offset {
        val along = if (stepper.isAcross) available.x else available.y
        // The song goes on as the finger goes back, but in a strip read from the right.
        val scrolled = if (stepper.isAcross && stepper.readsLeftwards) along else -along
        if (scrolled == 0f) return Offset.Zero
        val reach = stepper.flingBehavior.dragReach(scrolled.sign.toInt()) ?: return Offset.Zero
        val allowed = ((reach - scrollState.value) * scrolled.sign).coerceAtLeast(0f)
        val beyond = (abs(along) - allowed).coerceAtLeast(0f) * along.sign
        return if (stepper.isAcross) Offset(beyond, 0f) else Offset(0f, beyond)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (!isHeld || !hasScrolled || source != NestedScrollSource.UserInput) return Offset.Zero
        val across = Offset(available.x, 0f)
        if (across != Offset.Zero) {
            isPulled = true
            effect?.applyToScroll(across, source) { Offset.Zero }
        }
        return across
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (!isPulled && !hasScrolled) return Velocity.Zero
        val across = Velocity(available.x, 0f)
        if (isPulled || across != Velocity.Zero) {
            isPulled = false
            effect?.applyToFling(across) { Velocity.Zero }
        }
        return across
    }
}

private class PagerDragBounds(private val pagerState: PagerState, isRtl: Boolean, private val flingVelocity: Float) : DragBounds() {
    /** Which way the pages go for a finger going right. */
    private val pagesPerDrag = if (isRtl) 1 else -1
    private var heldPage = 0

    /** How far the pager is from the page the finger found it on, or on its way to, in pages. */
    private val turned get() = pagerState.position - heldPage

    override fun onTakenHold() {
        heldPage = pagerState.targetPage
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val pageWidth = pagerState.layoutInfo.run { pageSize + pageSpacing }
        val direction = available.x.sign * pagesPerDrag
        if (!isHeld || source != NestedScrollSource.UserInput || pageWidth == 0 || direction == 0f) return Offset.Zero
        val allowed = ((1 - turned * direction) * pageWidth).coerceAtLeast(0f)
        return Offset((abs(available.x) - allowed).coerceAtLeast(0f) * available.x.sign, 0f)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (abs(turned) < TURNED_TOLERANCE) return Velocity.Zero
        val velocity = available.x * pagesPerDrag
        val pages = when {
            abs(velocity) < flingVelocity -> turned.roundToInt()
            turned * velocity > 0 -> turned.sign.toInt()
            else -> 0
        }
        pagerState.turnTo((heldPage + pages).coerceIn(0, pagerState.pageCount - 1), velocity, stiffness = Spring.StiffnessMediumLow)
        return Velocity(available.x, 0f)
    }

    private companion object {
        const val TURNED_TOLERANCE = 0.001f
    }
}

/** How fast a finger has to leave for its swipe to turn a song from less than halfway, in dp a second: as fast as for Foundation's pager. */
private val FLING_VELOCITY = 400.dp

private val SCROLLED_DISTANCE = 16.dp
