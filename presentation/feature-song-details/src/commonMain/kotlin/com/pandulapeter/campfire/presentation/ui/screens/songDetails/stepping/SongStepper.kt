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
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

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

    // Only a new layout changes the stops, so the list is built once per layout rather than once per pixel scrolled. A song
    // read whole has none, not even for the frames it scrolls while the dock grows, laid out again once that is done.
    private val stops = derivedStateOf { if (flingBehavior.rows.isReadWhole) emptyList() else reachableStops(flingBehavior.rows, scrollState.maxValue, flingBehavior.readingWindow.lineHeight) }
    val stopCount by derivedStateOf { stops.value.size }
    // Changes with every pixel scrolled, so it is only to be read where that invalidates nothing but drawing.
    val stopProgress get() = stopProgress(scrollState.value, stops.value)

    // Where the step being animated is headed, which the next press is counted from: the step is slow enough to be
    // followed, and a pedal pressed twice in quick succession means two steps from where the song was, not one step and
    // a bit from wherever the first had got to. Snapshot state, since it is also where the reader is headed (see
    // [headedOffset]).
    private var currentStep by mutableStateOf<Step?>(null)
    private val stepTarget get() = currentStep?.let(::targetOf)

    /** Whether the song is being scrolled by a step rather than by a finger or a fling. */
    val isStepping get() = currentStep != null

    /** Where the next step is counted from: where the one being animated is headed, or where the song is. */
    val origin get() = stepTarget ?: scrollState.value

    /**
     * Where the reader is headed: where a step or a fling being animated comes to rest, or where the song is once it is
     * at rest. Null while a finger is still dragging it, or something else moves it, which says nothing yet about where
     * it will be read.
     */
    val headedOffset get() = stepTarget ?: flingBehavior.flingTarget ?: scrollState.value.takeUnless { flingBehavior.isBeingMoved }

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
     * from [from] - where a gesture the step stands in for began - or from [origin] where it is null. A song laid out anew
     * meanwhile, as the dock's panel comes in beside it, has that stop somewhere else, which the step then goes on to.
     */
    suspend fun step(direction: Int, from: Int? = null) {
        var step = Step(target = stepTargetFrom(from ?: origin, direction) ?: return, rows = flingBehavior.rows)
        currentStep = step
        try {
            animateTo(step.target)
            while (step.rows != flingBehavior.rows) {
                step = Step(target = targetOf(step), rows = flingBehavior.rows)
                currentStep = step
                animateTo(step.target)
            }
        } finally {
            if (currentStep === step) currentStep = null
        }
    }

    /** Has the song, about to come in by a step from the one beside it, be read from its start, or at its end ([isAtEnd]), see [RowSnapFlingBehavior.enter]. */
    suspend fun enter(isAtEnd: Boolean) {
        // Whatever still moves the song would go on from there.
        scrollState.stopScroll()
        flingBehavior.enter(isAtEnd)
    }

    /** Where [step] is headed among the rows laid out now. */
    private fun targetOf(step: Step): Int {
        val rows = flingBehavior.rows
        if (step.rows == rows) return step.target
        val window = flingBehavior.readingWindow
        val maxValue = scrollState.maxValue
        val place = readingAnchorOf(step.target, step.rows, window.top) ?: return step.target
        val target = anchoredScrollOffset(place, rows, scrollState.viewportSize, maxValue, window) ?: return step.target
        return settledScrollTarget(target, rows, scrollState.viewportSize, window, maxValue)
    }

    /** A step being animated to [target], a scroll position among the [rows] it was counted in. */
    private class Step(val target: Int, val rows: SongRows)

    private suspend fun animateTo(target: Int) {
        val duration = pedalStepMillisOf(target - scrollState.value, scrollState.viewportSize)
        scrollState.animateScrollTo(target, tween(durationMillis = duration, easing = FastOutSlowInEasing))
    }

    private fun stepTargetFrom(from: Int, direction: Int): Int? {
        val rows = flingBehavior.rows
        val viewport = scrollState.viewportSize
        val window = flingBehavior.readingWindow
        return if (direction < 0) previousStepTarget(from, rows, viewport, window, scrollState.maxValue) else nextStepTarget(from, rows, viewport, window, scrollState.maxValue)
    }
}
