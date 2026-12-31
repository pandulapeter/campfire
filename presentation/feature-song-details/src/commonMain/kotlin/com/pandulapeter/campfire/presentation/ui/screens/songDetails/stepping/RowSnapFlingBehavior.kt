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

import com.pandulapeter.campfire.presentation.ui.songView.SectionGlideCarry
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The fling of a song read across the columns, which comes to rest at [snappedScrollTarget] rather than wherever the
 * decay would leave it, so that a row is read from its divider rather than from somewhere in the middle of its first
 * line. The [rows] are written by the layout every time it places them, in the scroll's own coordinates; the first
 * resting offset is the top of the song. With none (a song laid out in a single column) the fling
 * is the ordinary one. They are state, since the buttons that step through the song are
 * shown from them; the layout writes them only when they change.
 *
 * However hard the song is flung, it goes no further than a press of a step button would take it from where the finger
 * let go ([nextStepTarget], [previousStepTarget]): a guitarist reaching for the screen between two strums swipes as
 * often as they tap, and a swipe that skipped a row would have them hunting for their place in the middle of the song.
 * A drag is the finger's own, and still takes the song anywhere.
 */
internal class RowSnapFlingBehavior(
    private val scrollState: ScrollState,
    private val decay: DecayAnimationSpec<Float>,
    private val defaultFling: FlingBehavior,
) : FlingBehavior {

    /**
     * What the page last laid out, only ever replaced whole: [onRowsPlaced] is handed rows built in one placement, and
     * [onNothingPlaced] empties them. The scroll that plays the song by itself ends on a missing track once [isLaidOut],
     * so rows set to a partial layout in passing would stop a song that still has lines to play.
     */
    var rows by mutableStateOf(SongRows())
        private set

    /**
     * Whether the page has laid its song out, as rows ([onRowsPlaced]) or as nothing at all ([onNothingPlaced]: a song with
     * no section, or one whose text could not be read, drawn without a scroll): until then a missing track is a layout
     * still to come, after it a song with nothing to play.
     */
    var isLaidOut by mutableStateOf(false)
        private set

    /** Where the fling being animated comes to rest, null while none is: where the reader is headed, before they are there. */
    var flingTarget by mutableStateOf<Int?>(null)
        private set

    /**
     * Whether a fling goes no further than a step would, see the class. Off for a song that scrolls by itself, whose
     * reader is not stepped through it and has no stop to be held at.
     */
    var isCapped = true

    /** What of the viewport the page leaves its song, which it writes whenever its insets or text size change. */
    private var pageWindow by mutableStateOf(ReadingWindow())

    /** What of the viewport the song is read through: [pageWindow], less what the song leaves the step buttons under it. */
    val readingWindow get() = pageWindow.above(rows)

    private var isViewportSettled by mutableStateOf({ true })

    /**
     * Whether a new layout has been placed that the reader has not been put back into yet, so the scroll's pixels say
     * nothing about where they are: they are still the previous layout's, somewhere else entirely in this one.
     */
    var isFollowingLayout by mutableStateOf(false)
        private set

    /** Whether the scroll all the songs share moves this one along, which its own scroll knows nothing of, see [hold]. */
    private var isHeld by mutableStateOf(false)

    /** Whether the reader, or a step, is moving the song, which is then not to be put back on the place it had before. */
    val isBeingMoved get() = isHeld || scrollState.isScrollInProgress

    /** Where the reader is in the song, see [keepReaderInPlace], null before it is known. */
    private var place by mutableStateOf<ReaderPlace?>(null)

    /** The scroll position [place] was taken at, or a layout last answered it with, -1 before either. */
    private var placedValue = -1

    /**
     * Whether the reader is still at the end of the song a step brought them to: a scroll that ended where it began, as a swipe
     * there is no way on for does, is no move of theirs, nor is a longer viewport leaving the scroll less far to go.
     */
    private val isWhereStepped get() = (place == ReaderPlace.Start || place is ReaderPlace.End) && scrollState.value == placedValue.coerceAtMost(scrollState.maxValue)

    /** The scroll as a new layout came to it, until [placeReflowed] has taken the reader along with that. */
    private var reflow: Reflow? = null

    /**
     * Where the page is to be instead of at a scroll it is about to be put at, for the backing it follows to be read there,
     * null where it is or where none is followed. Put by [BackingFollowEffect][com.pandulapeter.campfire.presentation.ui.screens.songDetails.BackingFollowEffect].
     */
    var playedScrollTarget: ((scroll: Int) -> Int?)? = null

    /** Has the song's sections glide on the screen from where they were seen as [placeReflowed] moves it. */
    val glideCarry = SectionGlideCarry()

    val bringIntoViewSpec = ReflowBringIntoViewSpec()

    /** The viewport the last [rows] were placed in. */
    private var placedViewport: IntSize? = null

    /**
     * Takes the [placedRows] the layout put the song in within a [viewport], in the layout pass that placed them, for
     * [placeReflowed] to take the reader along once the scroll around them is measured too.
     */
    fun onRowsPlaced(placedRows: SongRows, viewport: IntSize) {
        val previousViewport = placedViewport
        placedViewport = viewport
        isLaidOut = true
        if (placedRows == rows) return
        // Set in the layout pass that writes the rows rather than once keepReaderInPlace sees them, so that no frame of a
        // song scrolling by itself moves it in between. The place is read unobserved, or every rest of the scroll would lay
        // the song out again.
        if (Snapshot.withoutReadObservation { place } != null) {
            isFollowingLayout = true
            // Never a strip's, whose viewport is as high as the page is wide: its lines are wrapped to that.
            val isHeightAlone = !placedRows.isAcross && previousViewport != null && previousViewport.width == viewport.width && previousViewport.height != viewport.height
            reflow = reflow?.also { it.isHeightAlone = it.isHeightAlone && isHeightAlone }
                ?: Reflow(value = scrollState.value, maxValue = scrollState.maxValue, isAcross = rows.isAcross, isHeightAlone = isHeightAlone)
        }
        rows = placedRows
    }

    /**
     * Takes the reader to their place in a new layout in the pass that placed it, once the scroll has measured the song and
     * before it places it. Without it the song would first come apart at the old scroll position, the line read or played off
     * the screen, and be scrolled back a moment later. Nothing, and left to [keepReaderInPlace], while the reader moves the
     * song. Where the scroll does not lie the way the new layout is read yet ([isAcross]), it waits for the pass that turns it.
     *
     * Where only the viewport's height changed - the dock growing or shrinking under the page, a window's bottom edge
     * dragged - they are kept exactly where they are in their row: every row is padded to that height, so every divider below
     * the top of the song moves with it, on every frame of the change. Any other layout is a reflow, which they are put in at
     * [readerTarget], the sections gliding there from where they were seen ([glideCarry]). Where those do not glide the layout
     * is one of a burst, which the reader is held still through, the page turned to what plays only once it is over.
     *
     * A reader at an end of the song is put there on every pass, which need not come with new rows: a song in one column is
     * the same in a viewport of another height, with its end further down.
     *
     * @param readsLeftwards Whether a strip's scroll is counted from its right edge.
     */
    fun placeReflowed(isAcross: Boolean, readsLeftwards: Boolean) {
        val reflow = reflow ?: return keepWhereStepped()
        reflow.isGliding = reflow.isGliding || glideCarry.isGliding
        if (rows.isAcross != isAcross) return
        this.reflow = null
        val currentPlace = place ?: return
        if (isBeingMoved) return
        if (reflow.isHeightAlone) {
            val target = offsetOf(currentPlace, rows) ?: return
            placeAt(target)
            // Short of it the scroll is not at the reader's place, and an anchor taken from there would be kept instead of theirs.
            if (scrollState.value == target) isFollowingLayout = false
            return
        }
        val (target, isPlayed) = readerTarget(currentPlace, rows, followsPlayed = reflow.isGliding) ?: return
        placeAt(target)
        if (isPlayed) takePlace()
        if (!reflow.isGliding) return
        if (scrollState.value == target) isFollowingLayout = false
        glideCarry.carry(
            songStartOf(scrollState.value, scrollState.maxValue, isAcross, readsLeftwards) -
                songStartOf(reflow.value, reflow.maxValue, reflow.isAcross, readsLeftwards),
        )
    }

    /**
     * Where the reader at [place] is put in [placedRows], and whether that is for what plays rather than for their own place,
     * which they then have no more. Snapped as a fling is, since the place kept can fall between two rows of the new layout - a
     * reader deep in a row taller than a smaller window held, or the end of a scroll that has not caught up with the new
     * layout - and nothing else moves the song once it is there, leaving the divider in the middle of the screen.
     */
    private fun readerTarget(place: ReaderPlace, placedRows: SongRows, followsPlayed: Boolean): Pair<Int, Boolean>? {
        val maxValue = scrollState.maxValue
        val target = offsetOf(place, placedRows) ?: return null
        // The ends of a song are stops of their own.
        val kept = if (place is ReaderPlace.Line) settledScrollTarget(target.coerceAtMost(maxValue), placedRows, scrollState.viewportSize, readingWindow, maxValue) else target
        val played = if (followsPlayed) playedScrollTarget?.invoke(kept) else null
        return (played ?: kept) to (played != null)
    }

    /** The scroll position of [place] among [placedRows], which can be past what the scroll has measured yet for a line. */
    private fun offsetOf(place: ReaderPlace, placedRows: SongRows) = when (place) {
        ReaderPlace.Start -> 0
        is ReaderPlace.End -> scrollState.maxValue
        is ReaderPlace.Line -> anchoredScrollOffset(place.anchor, placedRows, scrollState.viewportSize, Int.MAX_VALUE, readingWindow)
    }

    /** Puts a reader a step brought to an end of the song there again, unless they, or a step, moved the song since or still do. */
    private fun keepWhereStepped() {
        if (isWhereStepped && !isBeingMoved) place?.let { offsetOf(it, rows) }?.let(::placeAt)
    }

    /** Scrolls the song to [target], as far as it goes, where the reader's [place] is now. */
    private fun placeAt(target: Int) {
        scrollState.dispatchRawDelta(target - scrollState.value.toFloat())
        placedValue = scrollState.value
    }

    /** Takes what the page leaves its song ([pageWindow]), and whether the bars around it are at rest. */
    fun onPageComposed(pageWindow: ReadingWindow, isViewportSettled: () -> Boolean) {
        this.pageWindow = pageWindow
        this.isViewportSettled = isViewportSettled
    }

    /**
     * Returns once the bars around the page are at rest and the song is laid out for that rest. Nothing scrolls the page to a
     * place in a layout that only stands until then: the move would still run as the last one comes, and be one of two.
     */
    suspend fun awaitViewportRest() {
        if (isViewportSettled()) return
        snapshotFlow { isViewportSettled() }.first { it }
        // The rest is what lays the song out, which it has by the end of the frame it is reached in.
        withFrameNanos {}
    }

    /** The page drew its song as nothing to scroll: no rows, and nothing left of an earlier layout's. */
    fun onNothingPlaced() {
        rows = SongRows()
        isLaidOut = true
    }

    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        val start = scrollState.value.toFloat()
        val decayTarget = start + decay.calculateTargetValue(0f, initialVelocity)
        val currentRows = rows
        val cappedTarget = if (!isCapped) decayTarget else oneStepCappedTarget(
            start = start,
            target = decayTarget,
            rows = currentRows,
            viewportHeight = scrollState.viewportSize,
            window = readingWindow,
            maxValue = scrollState.maxValue,
        )
        val target = if (currentRows.restingOffsets.isEmpty()) cappedTarget else snappedScrollTarget(
            start = start,
            target = cappedTarget,
            rows = currentRows,
            viewportHeight = scrollState.viewportSize,
            window = readingWindow,
            maxValue = scrollState.maxValue,
        )
        return flungTo(target.roundToInt()) { performFlingTo(start, target, decayTarget, initialVelocity) }
    }

    /** Has [move] take the song to [target], known to everything that follows the reader ([flingTarget]) from the start. */
    suspend fun <T> flungTo(target: Int, move: suspend () -> T): T {
        flingTarget = target
        try {
            return move()
        } finally {
            flingTarget = null
        }
    }

    private suspend fun ScrollScope.performFlingTo(start: Float, target: Float, decayTarget: Float, initialVelocity: Float): Float {
        if (target == decayTarget) return with(defaultFling) { performFling(initialVelocity) }
        val distance = target - start
        if (distance == 0f) return 0f
        // A critically damped spring that sets off at exactly its angular frequency times the distance comes to rest
        // along a plain exponential curve, which is what a decaying fling looks like. So the stiffness is picked from
        // the velocity the finger left with, within bounds: a slow release still settles in a moment, and a fast one
        // towards a divider close by does not overshoot it.
        val isTowardsTarget = initialVelocity.sign == distance.sign
        val angularFrequency = if (isTowardsTarget) (abs(initialVelocity) / abs(distance)).coerceIn(MIN_ANGULAR_FREQUENCY, MAX_ANGULAR_FREQUENCY) else MIN_ANGULAR_FREQUENCY
        val velocity = if (isTowardsTarget) initialVelocity.coerceIn(-angularFrequency * abs(distance), angularFrequency * abs(distance)) else initialVelocity
        var scrolled = 0f
        AnimationState(initialValue = 0f, initialVelocity = velocity).animateTo(
            targetValue = distance,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = angularFrequency * angularFrequency),
            sequentialAnimation = true,
        ) {
            val delta = value - scrolled
            val consumed = scrollBy(delta)
            scrolled += consumed
            // The end of the song was reached before the divider was, so there is nothing left to move.
            if (abs(delta - consumed) > 0.5f) cancelAnimation()
        }
        // The scroll keeps the fraction of a pixel a drag left it at, so the animation above, which is counted from the
        // whole pixel, can end a pixel away from the target - and a pixel of the divider the song was to rest under
        // shows. The scroll rounds its position to the pixel nearest the one asked for, so asking for the whole
        // pixels still missing lands exactly on it.
        val remainder = target - scrollState.value
        if (remainder != 0f) scrollBy(remainder)
        return 0f
    }

    /**
     * Brings the reader back to where they were in the song once it has been laid out again - a window resized, the
     * text pinched or stepped to another size, a section folded, the song rewritten by a transposition - since the
     * scroll keeps its position in pixels, which is somewhere else entirely in the new layout: on the row, or the
     * section, they were reading. Where the reader is ([ReaderPlace.Line]) is taken whenever the scroll comes to rest,
     * and, while the song scrolls by itself, after each frame it moves ([noteReaderMoved]), never while a new layout
     * waits to be followed ([isFollowingLayout]), from the stops it came to rest among, never from a position a new layout has already clamped, and never from
     * where a move of this function's own left it, so a pinch through a hundred layouts returns to the row it started
     * in rather than to one it passed on the way.
     *
     * Most new layouts have put them there already ([placeReflowed]), and leave this nothing to move: it is for a pinch, and for
     * what that pass could not do. The move waits until the layout has held still for [LAYOUT_SETTLE_MILLIS]: a pinch lays the
     * song out on every frame while its sections glide to their new places, and a scroll following each of those layouts
     * under them flickers. It is animated, like a fling coming to rest, and waits for the end of the
     * scroll to have caught up with the new layout where that is still growing. A scroll of the reader's own, begun
     * before or during the move, is left alone, and is where the reader is once it comes to rest.
     */
    suspend fun keepReaderInPlace(): Nothing = coroutineScope {
        var isMoving = false
        // Where a move of this function's own left the scroll, which is not somewhere the reader chose.
        var movedTo: Int? = null
        launch {
            snapshotFlow { scrollState.isScrollInProgress }.collect { isScrolling ->
                if (isScrolling || isMoving) return@collect
                if (isWhereStepped) keepWhereStepped() else if (scrollState.value != movedTo) takePlace()
                movedTo = null
            }
        }
        launch {
            snapshotFlow { place as? ReaderPlace.End }.collectLatest { end ->
                if (end == null) return@collectLatest
                awaitSongRest()
                if (place === end && scrollState.maxValue == 0) place = ReaderPlace.Start
            }
        }
        snapshotFlow { rows }.collectLatest { currentRows ->
            if (place == null) {
                takePlace()
                isFollowingLayout = false
                return@collectLatest
            }
            // Cleared on every way out, a move cut short by a drag included, but left set where a newer layout has
            // cancelled this one, which is still to be followed.
            try {
                delay(LAYOUT_SETTLE_MILLIS)
                awaitViewportRest()
                // Read after the wait, since a scroll the reader made during it came to rest on this layout.
                val currentPlace = place ?: return@collectLatest
                if (isBeingMoved) return@collectLatest
                val target = offsetOf(currentPlace, currentRows) ?: return@collectLatest
                withTimeoutOrNull(LAYOUT_SETTLE_MILLIS * 4) { snapshotFlow { scrollState.maxValue }.first { it >= target } }
                val (reachableTarget, isPlayed) = readerTarget(currentPlace, currentRows, followsPlayed = true) ?: return@collectLatest
                if (reachableTarget == scrollState.value) return@collectLatest
                isMoving = true
                try {
                    scrollState.animateScrollTo(reachableTarget)
                } finally {
                    isMoving = false
                    movedTo = scrollState.value
                    placedValue = scrollState.value
                    if (isPlayed) takePlace()
                }
            } finally {
                if (rows == currentRows) {
                    isFollowingLayout = false
                    reflow = null
                }
            }
        }
        awaitCancellation()
    }

    /**
     * Returns once the song, moved by nothing, has held still in one layout with the bars around it at rest. Until then the
     * dock of the song the reader came from can still be what leaves it the room it has.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun awaitSongRest() {
        snapshotFlow { (rows to scrollState.maxValue).takeIf { isLaidOut && !isBeingMoved } }.mapLatest { layout ->
            if (layout != null) {
                delay(LAYOUT_SETTLE_MILLIS)
                awaitViewportRest()
            }
            layout
        }.first { it != null }
    }

    /**
     * Puts the reader at [target] at once, a place picked for them (the line the song editor was left at), and anchors them
     * there, so that a new layout following brings them back to it rather than to the place they had before.
     */
    suspend fun landOn(target: Int) {
        scrollState.scrollTo(target)
        takePlace()
    }

    /**
     * Puts a song that is about to come in at its start, or its end ([isAtEnd]), whatever place the reader left it at, and has
     * every layout of it keep them there until they move: the dock of the song that comes in is seldom as tall as the one
     * that goes, which lays the song out anew once it was put there.
     */
    fun enter(isAtEnd: Boolean) {
        place = if (isAtEnd) ReaderPlace.End() else ReaderPlace.Start
        placeAt(if (isAtEnd) scrollState.maxValue else 0)
    }

    /**
     * Has the song moved along by a scroll begun over another one ([SongsScrollState]) left to it, through any new layout,
     * until [release].
     */
    fun hold() {
        isHeld = true
    }

    /** Lets go of a song held, and leaves the reader where it is, or on the stop nearest to it where it was scrolled past ([isPassed]). */
    fun release(isPassed: Boolean) {
        isHeld = false
        if (isWhereStepped) return keepWhereStepped()
        // A new layout placed while it was held has its stops elsewhere, and the scroll only rests the song it ends on.
        if (isPassed && !scrollState.isScrollInProgress) {
            val value = scrollState.value
            scrollState.dispatchRawDelta((settledScrollTarget(value, rows, scrollState.viewportSize, readingWindow, scrollState.maxValue) - value).toFloat())
        }
        takePlace()
    }

    /** Has a reader whom a step brought to the song's end read on from the lines they see: at its end, a section unfolded would push its own header away. */
    fun onFolding() {
        if (isWhereStepped) takePlace()
    }

    /** Takes where the reader is from where the song is scrolled to. */
    private fun takePlace() {
        place = readingAnchorOf(scrollState.value, rows, readingWindow.top)?.let(ReaderPlace::Line)
        placedValue = scrollState.value
    }

    /** Takes where the reader is from where the song was moved to by something that is not a scroll gesture: the song playing by itself. */
    fun noteReaderMoved() {
        if (isFollowingLayout) return
        // Most frames of a slow pace move the song by a fraction of a pixel, which leaves the place where it was.
        if (scrollState.value != placedValue && !isWhereStepped) takePlace()
    }
}

/**
 * A scroll at [value] of [maxValue], sideways where it [isAcross], that a new layout came to, for the viewport's height alone
 * or not ([isHeightAlone]), and whether its sections glide there.
 */
private class Reflow(val value: Int, val maxValue: Int, val isAcross: Boolean, var isHeightAlone: Boolean) {
    var isGliding = false
}

/** Where a scroll at [value] of [maxValue] has the song's top left corner, from where the screen starts, or for a strip from the right where it ends. */
internal fun songStartOf(value: Int, maxValue: Int, isAcross: Boolean, readsLeftwards: Boolean) = when {
    !isAcross -> IntOffset(0, -value)
    readsLeftwards -> IntOffset(value - maxValue, 0)
    else -> IntOffset(-value, 0)
}

/** The [RowSnapFlingBehavior] of a song page scrolled by [scrollState]. */
@Composable
internal fun rememberRowSnapFlingBehavior(scrollState: ScrollState): RowSnapFlingBehavior {
    val decay = rememberSplineBasedDecay<Float>()
    val defaultFling = ScrollableDefaults.flingBehavior()
    return remember(scrollState, decay, defaultFling) { RowSnapFlingBehavior(scrollState = scrollState, decay = decay, defaultFling = defaultFling) }
}

private const val MIN_ANGULAR_FREQUENCY = 12f
private const val MAX_ANGULAR_FREQUENCY = 40f
private const val LAYOUT_SETTLE_MILLIS = 250L
