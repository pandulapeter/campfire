/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.detectHeldDrag
import com.pandulapeter.campfire.presentation.ui.songView.pedalStepMillisOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import sh.calvin.reorderable.DragGestureDetector
import kotlin.math.roundToInt

/**
 * Scrolls the Backing page ([scrollState]) while a lifted section of the chord lane is held near the top or the bottom of
 * its [viewport], which `ReorderableColumn` does not do by itself: within [SCROLL_THRESHOLD] of an edge (the bottom less
 * [bottomInset], the navigation bar the page scrolls under), faster the nearer, as the setlists' lazy grid scrolls.
 *
 * Each frame's step is handed to the library as a drag of the distance the page moved, in the same frame, so the section
 * stays under the finger and passes the sections the page brings under it. The loop runs only while the finger is in a
 * zone and the page can still move that way: one waiting on every frame for the whole drag would keep a UI test from
 * ever idling. [bottomInset] is read only in the gesture, never in composition.
 */
class SectionDragScroll(private val scrollState: ScrollState) {

    /**
     * Whether the page is moving by itself or under a finger: read as a press goes down, so that a press that only stops a
     * fling does nothing more (a lyric line's, `lyricLineGestures`).
     */
    val isScrolling get() = scrollState.isScrollInProgress

    /** The page's viewport in the window, where the edges the finger is measured against are; a state. */
    var viewport by mutableStateOf(Rect.Zero)

    /** The pixels at the viewport's bottom the page scrolls under (the navigation bar), no place to hold a section. */
    var bottomInset = 0f

    /**
     * Moves the page as a pedal's step moves a song (`pedalStepMillisOf`) until what stands at [y] in the window is at the
     * viewport's top, or as near as the page goes; a scroll of the reader's own takes over from it.
     */
    suspend fun stepTo(y: Float) {
        val target = (scrollState.value + (y - viewport.top).roundToInt()).coerceIn(0, scrollState.maxValue)
        val millis = pedalStepMillisOf(target - scrollState.value, scrollState.viewportSize)
        scrollState.animateScrollTo(target, tween(durationMillis = millis, easing = FastOutSlowInEasing))
    }

    /**
     * Moves the page by [pixels] at once, so that what stood somewhere on it stays there as the page grows above it, giving
     * how far it moved.
     */
    suspend fun scrollBy(pixels: Float): Float = scrollState.scrollBy(pixels)

    /** Scrolls the page to [offset], in pixels of its content, as an animation. */
    suspend fun glideTo(offset: Int) = scrollState.animateScrollTo(offset)

    /** How far the page is scrolled, in pixels of its content; a state, read where it decides what is composed. */
    val offset get() = scrollState.value

    /** Where [coordinates], just placed, stand in the page's content, in pixels from its top, however it is scrolled. */
    fun contentTopOf(coordinates: LayoutCoordinates) = (coordinates.positionInWindow().y - viewport.top).roundToInt() + offset

    /** The height of the page's viewport in pixels, 0 before it is laid out; a state. */
    val viewportHeight get() = scrollState.viewportSize

    /**
     * Moves the page by [pixels] within the layout pass it is called in, no scroll of anybody's (so the backing follow
     * takes it for nobody's), so that a part above the viewport growing as it is composed moves nothing on the screen.
     */
    fun holdBy(pixels: Int) {
        if (pixels != 0) scrollState.dispatchRawDelta(pixels.toFloat())
    }

    /**
     * A detector for a handle whose coordinates [handle] returns, pressed ([isLongPress] false) or long-pressed, as the
     * library's own `Press` and `LongPress` are, the page kept still under a finger held still
     * ([detectHeldDrag]). The library may run the gesture with a detector of an earlier composition, so it captures nothing
     * but this and [handle].
     */
    fun detector(isLongPress: Boolean, handle: () -> LayoutCoordinates?) = DragGestureDetector { onDragStart, onDragEnd, onDragCancel, onDrag ->
        coroutineScope {
            val threshold = SCROLL_THRESHOLD.toPx()
            var grabbed = Offset.Zero
            lateinit var lastChange: PointerInputChange
            var scrolling: Job? = null

            // The speed with the finger at [local] in the handle's own coordinates, as the handle was last placed.
            fun speedAt(local: Offset) = handle()?.takeIf { it.isAttached }?.localToWindow(local)?.y?.let { scrollSpeedAt(it, threshold) } ?: 0f

            fun stop() {
                scrolling?.cancel()
                scrolling = null
            }

            val onDragged: (PointerInputChange, Offset) -> Unit = { change, dragAmount ->
                lastChange = change
                onDrag(change, dragAmount)
                // The handle is placed where this drag takes it only in the next frame, so the finger is the change's own
                // position against the handle as it stands now.
                if (scrolling?.isActive != true && speedAt(change.position) != 0f) {
                    scrolling = launch {
                        var frameNanos = withFrameNanos { it }
                        while (true) {
                            // Placed once a frame has passed, the lifted section has followed the finger, and its handle with
                            // it, so the point grabbed is where the finger is, the lift and the page's scroll included.
                            val speed = speedAt(grabbed)
                            if (speed == 0f) break
                            val now = withFrameNanos { it }
                            val step = speed * (now - frameNanos) / NANOS_PER_SECOND
                            frameNanos = now
                            if (step == 0f) continue
                            // Taken at the default priority, so a scroll of the user's own cancels this job alone.
                            val consumed = scrollState.scrollBy(step)
                            if (consumed == 0f) break
                            onDrag(lastChange, Offset(0f, consumed))
                        }
                    }
                }
            }
            val onStarted: (Offset) -> Unit = { offset ->
                grabbed = offset
                onDragStart(offset)
            }
            val onEnded = {
                stop()
                onDragEnd()
            }
            val onCancelled = {
                stop()
                onDragCancel()
            }
            detectHeldDrag(isLongPress, onStarted, onEnded, onCancelled, onDragged)
        }
    }

    /**
     * The page's speed in pixels a second with the finger at [y] in the window: none outside the zones, growing linearly
     * from none at [threshold] off an edge to [MAX_SCREENS_PER_SECOND] viewports a second at the edge and beyond it (the
     * finger may be over the pinned controls), up the page near its top and down it near its bottom.
     */
    private fun scrollSpeedAt(y: Float, threshold: Float): Float {
        val top = viewport.top
        val bottom = viewport.bottom - bottomInset
        if (bottom - top <= threshold * 2) return 0f
        val maxSpeed = viewport.height * MAX_SCREENS_PER_SECOND
        return when {
            y < top + threshold -> -maxSpeed * ((top + threshold - y) / threshold).coerceAtMost(1f)
            y > bottom - threshold -> maxSpeed * ((y - bottom + threshold) / threshold).coerceAtMost(1f)
            else -> 0f
        }
    }
}

/** How near the viewport's edge a held section scrolls the page, the setlists' `ScrollThreshold`. */
private val SCROLL_THRESHOLD = 48.dp

/** The page's speed with the finger at the edge, in viewport heights a second. */
private const val MAX_SCREENS_PER_SECOND = 2.5f

private const val NANOS_PER_SECOND = 1_000_000_000f
