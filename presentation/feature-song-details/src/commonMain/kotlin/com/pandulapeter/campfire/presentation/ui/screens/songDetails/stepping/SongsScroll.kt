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
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.pageLeft
import androidx.compose.ui.semantics.pageRight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.bounceScrollableContent
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.launch

/**
 * Scrolls the songs of [pagerState] sideways as one surface, a song that is a strip of columns by its columns before the
 * song beside it comes in ([SongsScrollState]), and rests it on a column or a song, whichever is next, as a pager whose
 * pages are the columns would. The pager and the strips take no input of their own, so what a pager offers a screen reader is
 * offered here, by the column.
 *
 * @param isHeldToSong Whether the songs stay on the one they rest on, as while it is drawn on: its columns still go by.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.songsScroll(
    pagerState: PagerState,
    steppers: Map<Int, SongStepper>,
    scrollStates: Map<Int, ScrollState>,
    isHeldToSong: Boolean,
): Modifier {
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val effect = rememberOverscrollEffect()
    val currentIsHeldToSong by rememberUpdatedState(isHeldToSong)
    val state = remember(pagerState, steppers, scrollStates, isRtl) { SongsScrollState(pagerState, steppers, scrollStates, isRtl, isHeldToSong = { currentIsHeldToSong }) }
    val flingBehavior = remember(state, density) { RestingOnStop(state, flingVelocity = with(density) { FLING_VELOCITY.toPx() }) }
    fun turn(delta: Int): Boolean {
        state.columnStep(delta)?.let { step ->
            coroutineScope.launch { step() }
            return true
        }
        val page = pagerState.targetPage + delta
        if (isHeldToSong || page !in 0..<pagerState.pageCount) return false
        coroutineScope.launch { pagerState.turnTo(page) }
        return true
    }
    val bringIntoViewSpec = remember { ReflowBringIntoViewSpec() }
    return semantics {
        pageLeft { turn(-1) }
        pageRight { turn(1) }
    }.notScrollingAsMeasured(bringIntoViewSpec).bounceScrollableContent(state, Orientation.Horizontal).overscroll(effect).scrollable(
        state = state,
        orientation = Orientation.Horizontal,
        overscrollEffect = effect,
        reverseDirection = ScrollableDefaults.reverseDirection(layoutDirection, Orientation.Horizontal, reverseScrolling = false),
        flingBehavior = flingBehavior,
        bringIntoViewSpec = bringIntoViewSpec,
    )
}

/**
 * One scroll over the songs of [pagerState] and the columns of each, going on through every column there is between two
 * places, so nothing is passed that was not on the screen: what is scrolled goes to the strip of the song at rest, and from
 * its end to the pager, until the song beside it is at rest. That one is entered at its first column, or, going back, at
 * its last.
 *
 * A song that reads against the interface's direction has its columns the other way round from the songs, so it is only left
 * for the next song from its first column.
 */
internal class SongsScrollState(
    private val pagerState: PagerState,
    private val steppers: Map<Int, SongStepper>,
    private val scrollStates: Map<Int, ScrollState>,
    private val isRtl: Boolean,
    private val isHeldToSong: () -> Boolean,
) : ScrollableState {

    override val isScrollInProgress get() = pagerState.isScrollInProgress
    override val canScrollForward get() = pagerState.canScrollForward || strip?.canScroll(1) == true
    override val canScrollBackward get() = pagerState.canScrollBackward || strip?.canScroll(-1) == true

    /** The strip of the song at rest, null between two songs, and in a song that is no strip. */
    private val strip get() = if (pagerState.isBetweenSongs) null else stripOf(pagerState.currentPage)

    /** The scroll of the strip this one began on, which it has to itself, null while it does not run. */
    private var ownStripScroll: ScrollState? = null

    /** The other strips it has moved since it began. */
    private val heldStrips = mutableSetOf<RowSnapFlingBehavior>()

    /** The pager's scroll and the strip's are held for as long as this one lasts, so that a step of either ends it, or is ended by it. */
    override suspend fun scroll(scrollPriority: MutatePriority, block: suspend ScrollScope.() -> Unit) = pagerState.scroll(scrollPriority) {
        val scope = object : ScrollScope {
            override fun scrollBy(pixels: Float) = dispatchRawDelta(pixels)
        }
        try {
            val began = strip?.scroll
            ownStripScroll = began
            if (began == null) scope.block() else began.scroll(scrollPriority) { scope.block() }
        } finally {
            ownStripScroll = null
            strip?.noteReaderMoved()
            heldStrips.forEach { it.release(isPassed = it !== strip?.flingBehavior) }
            heldStrips.clear()
        }
    }

    /** The pager alone, for a move that ends at a song, of which nothing is left for that song's columns. */
    private val pagerScope = object : ScrollScope {
        override fun scrollBy(pixels: Float) = pagerState.dispatchRawDelta(pixels)
    }

    override fun dispatchRawDelta(delta: Float): Float {
        var left = delta
        while (left != 0f && strip?.let(::isStepped) != true) {
            val moved = strip?.also(::hold)?.scrollBy(left) ?: 0f
            left -= moved
            val turned = if (abs(left) < MOVED_TOLERANCE) 0f else turnBy(left)
            left -= turned
            if (moved == 0f && turned == 0f || abs(left) < MOVED_TOLERANCE) break
        }
        return delta - left
    }

    /** Only while [scroll] runs, which is what lets go of it. */
    private fun hold(strip: Strip) {
        if (pagerState.isScrollInProgress && strip.scroll !== ownStripScroll && heldStrips.add(strip.flingBehavior)) strip.flingBehavior.hold()
    }

    /** The step that brings the next column of the song at rest in, on ([delta] over zero) or back, null at that end of it. */
    fun columnStep(delta: Int): (suspend () -> Unit)? = strip?.takeIf { pagerState.targetPage == pagerState.currentPage }?.columnStep(delta)

    /** Turns the pager by [delta], as far as the next song at rest, from where that song's strip goes on. */
    private fun turnBy(delta: Float): Float {
        val position = pagerState.position
        val isAtRest = !pagerState.isBetweenSongs
        val direction = if (delta > 0) 1 else -1
        val next = if (isAtRest) pagerState.currentPage + direction else (if (delta > 0) ceil(position) else floor(position)).toInt()
        if (next !in 0..<pagerState.pageCount) return 0f
        if (isAtRest) {
            if (isHeldToSong()) return 0f
            // A song that is not laid out yet cannot say how many columns it has, so it is neither left nor entered from its end.
            if (steppers[pagerState.currentPage]?.flingBehavior?.isLaidOut != true) return 0f
            if (delta < 0 && steppers[next]?.flingBehavior?.isLaidOut != true) return 0f
            steppers[next]?.takeIf { it.isAcross }?.flingBehavior?.enter(isAtEnd = delta < 0)
        }
        val distance = pagerState.distanceTo(next.toFloat())
        return pagerState.dispatchRawDelta(if (delta > 0) minOf(delta, distance) else maxOf(delta, distance))
    }

    /** Whether the songs rest on a column, or on a song that has none, or are left to the step taking one to its column. */
    val isOnStop get() = if (pagerState.isBetweenSongs) false else strip?.let { isStepped(it) || it.isOnStop } != false

    /**
     * Takes the songs from where they were let go of at [velocity] to the stop on that side, or to the nearest one where that is
     * under [flingVelocity]: a column within a song, a song between two.
     */
    suspend fun rest(velocity: Float, flingVelocity: Float) {
        val strip = strip
        when {
            strip == null -> {
                val position = pagerState.position
                val page = stopFlungTo(before = floor(position), after = ceil(position), position = position, velocity = velocity, flingVelocity = flingVelocity)
                pagerScope.glideTo(pagerState, page.toInt(), stiffness = FLING_STIFFNESS, velocity = velocity)
            }
            !isStepped(strip) -> {
                hold(strip)
                strip.rest(velocity, flingVelocity, isStepped = { isStepped(strip) })
            }
        }
    }

    /**
     * Whether a step, which has its scroll to itself, took over the song this scroll had only just brought in: the song is on
     * its way to a column, and what is left of the scroll would add up with the step and rest it beside that.
     */
    private fun isStepped(strip: Strip) = strip.scroll.isScrollInProgress && strip.scroll !== ownStripScroll

    private fun stripOf(page: Int): Strip? {
        val stepper = steppers[page]?.takeIf { it.isAcross } ?: return null
        return Strip(scroll = scrollStates[page] ?: return null, stepper = stepper, isReversed = stepper.readsLeftwards != isRtl)
    }

    /** The columns of one song, scrolled the way the songs are. */
    private class Strip(val scroll: ScrollState, private val stepper: SongStepper, isReversed: Boolean) {
        private val sign = if (isReversed) -1 else 1

        fun canScroll(direction: Int) = if (direction * sign > 0) scroll.canScrollForward else scroll.canScrollBackward

        fun scrollBy(delta: Float) = if (canScroll(if (delta > 0) 1 else -1)) scroll.dispatchRawDelta(delta * sign) * sign else 0f

        fun columnStep(direction: Int): (suspend () -> Unit)? = (direction * sign).takeIf { stepper.canStep(it) }?.let { { stepper.step(it) } }

        val flingBehavior get() = stepper.flingBehavior

        fun noteReaderMoved() = flingBehavior.noteReaderMoved()

        val isOnStop get() = scroll.value in stops

        private val stops get() = reachableStops(flingBehavior.rows, scroll.maxValue) + 0 + scroll.maxValue

        /** [SongsScrollState.rest] within the song, until a step takes it over ([isStepped]). */
        suspend fun rest(velocity: Float, flingVelocity: Float, isStepped: () -> Boolean) {
            val value = scroll.value
            val stops = stops
            val target = stopFlungTo(
                before = stops.filter { it <= value }.max().toFloat(),
                after = stops.filter { it >= value }.min().toFloat(),
                position = value.toFloat(),
                velocity = velocity * sign,
                flingVelocity = flingVelocity,
            )
            val distance = target - value
            if (distance == 0f) return
            flingBehavior.flungTo(target.toInt()) {
                var scrolled = 0f
                animate(
                    initialValue = 0f,
                    targetValue = distance,
                    initialVelocity = velocity * sign,
                    animationSpec = spring(stiffness = FLING_STIFFNESS, visibilityThreshold = 0.5f),
                ) { moved, _ ->
                    val delta = moved.coerceIn(minOf(0f, distance), maxOf(0f, distance)) - scrolled
                    if (!isStepped()) scrolled += scroll.dispatchRawDelta(delta)
                }
                // The scroll keeps the fraction of a pixel a drag left it at, which can leave it one short.
                if (!isStepped()) scroll.dispatchRawDelta(target - scroll.value)
            }
        }
    }

    private companion object {
        const val MOVED_TOLERANCE = 0.01f
    }
}

/** Which of the stops on either side of [position] a scroll let go of at [velocity] rests on: the one ahead, or the nearest where that is under [flingVelocity]. */
private fun stopFlungTo(before: Float, after: Float, position: Float, velocity: Float, flingVelocity: Float) = when {
    velocity >= flingVelocity -> after
    velocity <= -flingVelocity -> before
    position - before < after - position -> before
    else -> after
}

/** Rests the songs exactly on a stop, one beside the place a new layout or the end of a song left them at included. */
private class RestingOnStop(private val state: SongsScrollState, private val flingVelocity: Float) : FlingBehavior {

    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        state.rest(initialVelocity, flingVelocity)
        if (!state.isOnStop) state.rest(velocity = 0f, flingVelocity)
        return 0f
    }
}

private const val FLING_STIFFNESS = Spring.StiffnessMediumLow

/** How fast the songs have to be let go of to go on to the next stop from less than halfway there, in dp a second: as for Foundation's pager. */
private val FLING_VELOCITY = 400.dp
