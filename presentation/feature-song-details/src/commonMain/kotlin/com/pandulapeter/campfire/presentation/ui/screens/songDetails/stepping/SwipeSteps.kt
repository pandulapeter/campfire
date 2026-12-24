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

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.presentation.ui.platform.wheelNotchDistance
import com.pandulapeter.campfire.presentation.ui.platform.wheelNotches
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Has a swipe of a trackpad, or a notch of a wheel, step through a song read in pages as a press of a step button does: one
 * page or column on, or, from the end of a strip and by a sideways swipe over a song read down, one song on. Left to
 * Foundation a swipe scrolls by all of its momentum, which is several songs long, over columns that were never seen. A swipe
 * slower than a flick drags the song along instead, to its end at most. A song in one column ([isPaged] false) scrolls as
 * Foundation has it, and only a sideways swipe is taken, to turn one song.
 *
 * Every step is counted from where the last one is headed, so quick swipes are never lost to an animation. The events are
 * taken before the pager and the pages see them. A finger's drag is none of them ([oneSwipeOneStep]), but finds the strip
 * before the song at its end just the same.
 *
 * @param steppers The stepper of every page that is composed, by page, as [scrollStates] are their scrolls.
 */
@Composable
internal fun Modifier.steppedBySwipes(
    isPaged: Boolean,
    pagerState: PagerState,
    steppers: Map<Int, SongStepper>,
    scrollStates: Map<Int, ScrollState>,
): Modifier {
    val coroutineScope = rememberCoroutineScope()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current.density
    val steps = remember(pagerState, steppers, scrollStates, isRtl, density) {
        SwipeSteps(coroutineScope, pagerState, steppers, scrollStates, isRtl, density)
    }
    LaunchedEffect(steps) {
        pagerState.interactionSource.interactions.filterIsInstance<DragInteraction.Start>().collect { steps.onDragged() }
    }
    return pointerInput(steps, isPaged) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                // With Ctrl or Cmd held it changes the text size.
                val isZoom = event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed
                if (event.type != PointerEventType.Scroll || isZoom || event.changes.any { it.isConsumed }) continue
                if (steps.onWheel(event.changes.first().uptimeMillis, event.wheelNotches() * wheelNotchDistance.value, isPaged)) {
                    event.changes.forEach { it.consume() }
                }
            }
        }
    }
}

private class SwipeSteps(
    private val coroutineScope: CoroutineScope,
    private val pagerState: PagerState,
    private val steppers: Map<Int, SongStepper>,
    private val scrollStates: Map<Int, ScrollState>,
    private val isRtl: Boolean,
    private val density: Float,
) {
    private val reader = SwipeReader()
    private val pageStepper = PageStepper(pagerState, coroutineScope)
    private var drag: SongDrag? = null

    /** How far a slow swipe has gone where the song cannot follow it, and the swipe. */
    private var pulled = 0f
    private var pullingSwipe = -1

    /**
     * Takes a step of the wheel, [distance] in dp; false leaves it to the page: one going down a song that is not stepped
     * through. That is read all the same, or its drift to the side would be taken for a swipe of its own.
     */
    fun onWheel(millis: Long, distance: Offset, isPaged: Boolean): Boolean {
        val composed = steppers[pageStepper.headedPage]
        val stepper = composed?.takeIf { isPaged && it.hasStops }
        val move = reader.onWheel(millis, across = distance.x, down = distance.y)
        if (stepper == null && abs(distance.y) >= abs(distance.x)) return false
        // A song that is not even composed yet would be turned past before it was ever seen.
        if (composed == null) return true
        when (move) {
            is SwipeReader.Move.Step -> step(stepper, move)
            is SwipeReader.Move.Drag -> drag(stepper, move)
            null -> Unit
        }
        return true
    }

    private fun step(stepper: SongStepper?, move: SwipeReader.Move.Step) {
        val dragged = drag?.takeIf { it.swipe == reader.swipe }
        drag?.end()
        drag = null
        if (stepper != null && stepper.isAcross == move.isAcross) {
            val direction = move.direction * stepper.towardsEnd
            val from = dragged?.scrollState?.value
            if (stepper.canStep(direction, from ?: stepper.origin)) {
                coroutineScope.launch { stepper.step(direction, from) }
                return
            }
        }
        // A swipe that has dragged the song to its end stops there: the next one is what leaves it.
        if (move.isAcross && dragged == null) turnSong(move.direction)
    }

    private fun drag(stepper: SongStepper?, move: SwipeReader.Move.Drag) {
        val scrollState = scrollStates[pageStepper.headedPage]
        val ongoing = drag?.takeIf { it.swipe == reader.swipe }
        val direction = move.distance.sign.toInt() * (stepper?.towardsEnd ?: 1)
        when {
            ongoing != null -> ongoing.by(abs(move.distance) * direction * density)
            stepper != null && scrollState != null && stepper.isAcross == move.isAcross && stepper.canStep(direction, stepper.origin) -> {
                drag?.end()
                drag = SongDrag(reader.swipe, stepper, scrollState).also { it.by(abs(move.distance) * direction * density) }
            }
            move.isAcross -> {
                if (pullingSwipe != reader.swipe) pulled = 0f
                pullingSwipe = reader.swipe
                pulled += move.distance
                if (abs(pulled) >= TURNING_DISTANCE) {
                    reader.finishSwipe()
                    turnSong(pulled.sign.toInt())
                }
            }
        }
    }

    private fun turnSong(direction: Int) {
        val pageDirection = if (isRtl) -direction else direction
        if (pageDirection < 0) restAtEnd(pageStepper.headedPage - 1)
        pageStepper.step(pageDirection)
    }

    /** A finger took hold of the pager, which may be on its way to the song before; not one that is in view already. */
    fun onDragged() {
        if (abs(pagerState.currentPageOffsetFraction) < UNSEEN_FRACTION) restAtEnd(pagerState.currentPage - 1)
    }

    /** Has the strip on [page] come in from its last column, the one beside the song it is left for. */
    private fun restAtEnd(page: Int) {
        val state = scrollStates[page]?.takeIf { steppers[page]?.isAcross == true } ?: return
        coroutineScope.launch { state.scrollTo(state.maxValue) }
    }

    /** 1 where scrolling a song on goes right or down the screen, -1 for a strip read from the right. */
    private val SongStepper.towardsEnd get() = if (isAcross && readsLeftwards) -1 else 1

    /** The song scrolled along with one slow [swipe], as one scroll from its start until no step has come for a while, and then rested on a stop. */
    private inner class SongDrag(val swipe: Int, stepper: SongStepper, val scrollState: ScrollState) {
        private val distances = Channel<Float>(Channel.UNLIMITED)
        private val job = coroutineScope.launch {
            var towards = 0
            scrollState.scroll(MutatePriority.UserInput) {
                while (true) {
                    val distance = withTimeoutOrNull(DRAG_PAUSE_MILLIS) { distances.receive() } ?: break
                    towards = distance.sign.toInt()
                    scrollBy(distance)
                }
            }
            stepper.settle(towards)
        }

        fun by(distance: Float) {
            distances.trySend(distance)
        }

        fun end() = job.cancel()
    }

    private companion object {
        /** How far a slow swipe goes before it turns to the next song, in dp. */
        const val TURNING_DISTANCE = 80f

        /** Longer than the pause between two swipes, so that a song dragged by several is not rested in between. */
        const val DRAG_PAUSE_MILLIS = 80L

        const val UNSEEN_FRACTION = 0.05f
    }
}
