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

import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import com.pandulapeter.campfire.presentation.ui.songView.pedalStepMillisOf
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

/**
 * Steps the song scrolled by [scrollState] from one stop to the next or the previous one, through the [SongRows.stepOffsets]
 * its [flingBehavior] is handed with the rows, paging through a stop that does not fit the screen on the way
 * ([nextStepTarget], [previousStepTarget]): what the buttons at the end of the screen and Page Up / Page Down do. The two
 * targets are derived state, so that whatever shows a way to step is only told when there starts or stops being one.
 */
internal class SongStepper(
    private val scrollState: ScrollState,
    val flingBehavior: RowSnapFlingBehavior,
) {
    private val previous = derivedStateOf {
        previousStepTarget(scrollState.value, flingBehavior.rows, scrollState.viewportSize, flingBehavior.readingWindow, scrollState.maxValue)
    }
    private val next = derivedStateOf {
        nextStepTarget(scrollState.value, flingBehavior.rows, scrollState.viewportSize, flingBehavior.readingWindow, scrollState.maxValue)
    }

    /** Whether the song has been laid out in anything to step between. */
    val hasStops get() = flingBehavior.rows.stepOffsets.isNotEmpty()

    val isSteppedByRow get() = flingBehavior.rows.isSteppedByRow

    /** Whether the song is a strip turned a column at a time, stepped sideways, see [SongRows.isAcross]. */
    val isAcross get() = flingBehavior.rows.isAcross

    /** Whether a strip reads from the right, so that stepping on moves it the other way, see [SongRows.readsLeftwards]. */
    val readsLeftwards get() = flingBehavior.rows.readsLeftwards
    // The target changes with every pixel scrolled, but the screen only needs to know whether a target exists, and
    // whether it is a stop or a page of the one being read.
    val canStepBack by derivedStateOf { previous.value != null }
    val canStepForward by derivedStateOf { next.value != null }
    val isPagingBack by derivedStateOf { previous.value?.let { !isStepStop(it, flingBehavior.rows, scrollState.maxValue) } == true }
    val isPagingForward by derivedStateOf { next.value?.let { !isStepStop(it, flingBehavior.rows, scrollState.maxValue) } == true }

    // Only a new layout changes the stops, so the list is built once per layout rather than once per pixel scrolled.
    private val stops = derivedStateOf { reachableStops(flingBehavior.rows, scrollState.maxValue, flingBehavior.readingWindow.lineHeight) }
    val stopCount by derivedStateOf { stops.value.size }
    // Changes with every pixel scrolled, so it is only to be read where that invalidates nothing but drawing.
    val stopProgress get() = stopProgress(scrollState.value, stops.value)

    // Where the step being animated is headed, which the next press is counted from: the step is slow enough to be
    // followed, and a pedal pressed twice in quick succession means two steps from where the song was, not one step and
    // a bit from wherever the first had got to. Snapshot state, since it is also where the reader is headed (see
    // [headedOffset]).
    private var stepTarget by mutableStateOf<Int?>(null)

    /** Whether the song is being scrolled by a step rather than by a finger or a fling. */
    val isStepping get() = stepTarget != null

    /** Where the next step is counted from: where the one being animated is headed, or where the song is. */
    val origin get() = stepTarget ?: scrollState.value

    /**
     * Where the reader is headed: where a step or a fling being animated comes to rest, or where the song is once it is
     * at rest. Null while a finger is still dragging it, or something else moves it, which says nothing yet about where
     * it will be read.
     */
    val headedOffset get() = stepTarget ?: flingBehavior.flingTarget ?: scrollState.value.takeUnless { scrollState.isScrollInProgress }

    /**
     * The pieces of the song on the screen ([piecesOnScreen]): the screen a step or a fling being animated comes to rest
     * on where one is known, else the one shown now, so they follow a finger dragging the song and a song scrolling by
     * itself (`SongAutoScroller`, which moves the same scroll) as they go. Null before the song has been laid out.
     * Changes with every pixel scrolled, so it is to be read through derived state, which tells only of new pieces.
     */
    val shownPieces get() = piecesOnScreen(
        offset = shownOffset,
        viewport = scrollState.viewportSize,
        rows = flingBehavior.rows,
        window = flingBehavior.readingWindow,
    )

    /** Where the line being played is with the song in one column ([ReadingWindow.readingLine]), on the screen of [shownPieces]. */
    val readingLine get() = flingBehavior.readingWindow.readingLine(shownOffset, scrollState.viewportSize)

    /** Whether the screen of [shownPieces] is the song's first, or its last. */
    val isAtStart get() = shownOffset <= 0
    val isAtEnd get() = shownOffset >= scrollState.maxValue
    private val shownOffset get() = stepTarget ?: flingBehavior.flingTarget ?: scrollState.value

    /**
     * What [shownPieces] depends on besides where the reader is: while it stays equal, other pieces on the screen are the
     * reader's doing, and with another they are the same place laid out anew.
     */
    val layout get() = Layout(rows = flingBehavior.rows, window = flingBehavior.readingWindow, viewport = scrollState.viewportSize, extent = scrollState.maxValue)

    data class Layout(val rows: SongRows, val window: ReadingWindow, val viewport: Int, val extent: Int)

    /** Whether there is anything to step to in [direction] from [from], or from [origin] where it is null. */
    fun canStep(direction: Int, from: Int? = null) = when {
        from != null -> stepTargetFrom(from, direction) != null
        direction < 0 -> canStepBack
        else -> canStepForward
    }

    /**
     * Scrolls to the previous stop where [direction] is negative and to the next one otherwise, if there is one, counted
     * from [from] - where a gesture the step stands in for began - or from [origin] where it is null.
     */
    suspend fun step(direction: Int, from: Int? = null) {
        val target = stepTargetFrom(from ?: origin, direction) ?: return
        stepTarget = target
        try {
            val duration = pedalStepMillisOf(target - scrollState.value, scrollState.viewportSize)
            scrollState.animateScrollTo(target, tween(durationMillis = duration, easing = FastOutSlowInEasing))
        } finally {
            if (stepTarget == target) stepTarget = null
        }
    }

    /**
     * Rests a song let go between two stops while it was moving in [direction]: on the one ahead once a third of the way
     * there, else back on the one behind.
     */
    suspend fun settle(direction: Int) {
        val from = scrollState.value
        if (direction == 0 || isStepStop(from, flingBehavior.rows, scrollState.maxValue)) return
        val ahead = stepTargetFrom(from, direction) ?: return
        val behind = stepTargetFrom(from, -direction) ?: return
        step(if (abs(from - behind) * 3 >= abs(ahead - behind)) direction else -direction, from)
    }

    private fun stepTargetFrom(from: Int, direction: Int): Int? {
        val rows = flingBehavior.rows
        val viewport = scrollState.viewportSize
        val window = flingBehavior.readingWindow
        return if (direction < 0) previousStepTarget(from, rows, viewport, window, scrollState.maxValue) else nextStepTarget(from, rows, viewport, window, scrollState.maxValue)
    }
}
