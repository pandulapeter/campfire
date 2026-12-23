/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll

import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.RowSnapFlingBehavior
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.ui.metronome.SongTiming
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import kotlin.time.Duration

/**
 * Plays one page's song by scrolling it, laid out in one column (`SongLayout.CONTINUOUS`): the line at the reading line,
 * a third of the way down what can be read at once, moves on at the pace [AutoScrollTrack] times it to. The pace is
 * read from where the song is rather than from a clock, so a drag, a fling, or a nudge only moves the reader, and the
 * scroll goes on from wherever they let go.
 */
internal class SongAutoScroller(
    private val scrollState: ScrollState,
    private val flingBehavior: RowSnapFlingBehavior,
) {
    private val track by derivedStateOf {
        AutoScrollTrack.of(
            rows = flingBehavior.rows,
            stretchWeights = timings.map { (section, timing) -> section to pace.weightOf(timing) },
            screenHeight = { scrollState.viewportSize },
        )
    }

    /** What the song's own pace is worked out from, which its page writes whenever any of it changes. */
    var pace by mutableStateOf(OwnPace())

    /**
     * The stretches the song's changes of tempo and time signature start, each with the section it is in force from, in
     * order, which its page writes once it is laid out: a line under one takes two of its bars rather than two of the
     * opening's. The changes a song laid out with the metronome off draws no line for are among them.
     */
    var timings by mutableStateOf(emptyList<Pair<Int, SongTiming>>())

    /**
     * How long playing at [speedPercent] of the song's own pace takes from where the song is to where it can scroll no
     * further, which is where playing stops: null before it has been laid out. It reads the scroll, so it is to be read
     * through a derived state that rounds it.
     */
    fun remainingSeconds(speedPercent: Int): Double? {
        val currentTrack = track ?: return null
        val secondsPerLine = secondsPerLineAt(pace.secondsPerLine(currentTrack.lineCount), speedPercent)
        val scrolling = currentTrack.secondsBetween(
            from = readingLineAt(scrollState.value).toFloat(),
            to = readingLineAt(scrollState.maxValue).toFloat(),
            secondsPerLine = secondsPerLine,
        )
        return (leadInRemainingSeconds(speedPercent) ?: 0.0) + scrolling
    }

    /**
     * How long the lead-in being played at [speedPercent] holds the song still before it starts moving: null where none
     * is being played. It reads the lead-in every frame, so it is to be read through a derived state that rounds it.
     */
    fun leadInRemainingSeconds(speedPercent: Int): Double? {
        val currentTrack = track ?: return null
        val played = leadInPlayed?.takeIf { scrollState.value == 0 } ?: return null
        val secondsPerLine = secondsPerLineAt(pace.secondsPerLine(currentTrack.lineCount), speedPercent)
        return (currentTrack.leadInSeconds(readingLineAt(0).toFloat(), secondsPerLine) - secondsAt(played, speedPercent)).coerceAtLeast(0.0)
    }

    /** Whether [stepper] steps the song this one plays, rather than the one beside it in the pager. */
    fun playsSongOf(stepper: SongStepper) = flingBehavior === stepper.flingBehavior

    /**
     * Where the line being played is, in the coordinates of the song's rows: at the reading line, or on its way down to it
     * while the song holds still for its lead-in, which with [hasLeadIn] it is about to at its top before [play] has begun.
     */
    fun playedPosition(hasLeadIn: Boolean): Float {
        val currentTrack = track
        val played = (leadInPlayed ?: 0.0.takeIf { hasLeadIn && !isPlayed })?.takeIf { scrollState.value == 0 }
        if (currentTrack == null || played == null) return readingLineAt(scrollState.value).toFloat()
        return currentTrack.leadInPosition(seconds = played, secondsPerLine = pace.secondsPerLine(currentTrack.lineCount))
    }

    /**
     * How much of the lead-in has been played, in seconds of the song's own pace, while the song holds still at its top
     * ([AutoScrollTrack.leadInSeconds]); null when none is being played. Kept in the song's own time rather than in
     * pixels or seconds, so that a speed changed or a song laid out again while it holds goes on from the same moment of
     * it, and kept here rather than in [play], so that a sheet that pauses playing does not start it over. State, since
     * the countdown reads it.
     */
    private var leadInPlayed by mutableStateOf<Double?>(null)

    /** Whether [play] has begun, by when a lead-in that is not being played is over rather than still to come. */
    private var isPlayed by mutableStateOf(false)

    /**
     * Where the nudge being animated is headed, which the next one is counted from: two quick presses of a pedal are two
     * nudges from where the song was, not one and a bit from wherever the first had got to. State, since whether there
     * is anything left to nudge to is read from it.
     */
    private var nudgeTarget by mutableStateOf<Int?>(null)

    /** Whether a nudge is still moving the song, so that what it brings on screen has not been read yet. */
    val isNudging get() = nudgeTarget != null

    private val nudgeOrigin get() = nudgeTarget ?: scrollState.value

    /**
     * Derived, since the screen reads them while composing: read from the scroll itself, every frame of a song playing
     * would compose the whole screen again for an answer that changes only at the song's two ends.
     */
    private val canNudgeBack by derivedStateOf { nudgeOrigin > 0 }
    private val canNudgeForward by derivedStateOf { nudgeOrigin < scrollState.maxValue }

    /** Whether there is anything left to scroll to in [direction] (-1 up, 1 down), counted from where a nudge still moving is headed. */
    fun canNudge(direction: Int) = if (direction < 0) canNudgeBack else canNudgeForward

    /**
     * Moves the song [NUDGE_LINES] lines in [direction], the way a pedal does: whatever is playing goes on from there. A
     * line is a chorded one, a line of chords over a line of lyrics, which is what the reading window's overlap is. Never
     * more than a page, which at a large text size on a small screen is fewer lines than that, so that a pedal passes over
     * none. A press while a nudge moves counts from where it is headed.
     */
    suspend fun nudge(direction: Int) {
        val window = flingBehavior.readingWindow
        val distance = (window.overlap.coerceAtLeast(MIN_NUDGE_PX) * NUDGE_LINES).coerceAtMost(window.pageHeight(scrollState.viewportSize))
        val target = (nudgeOrigin + distance * direction).coerceIn(0, scrollState.maxValue)
        // Set before the animation below cancels the one still moving, so that its finally leaves this target alone.
        nudgeTarget = target
        try {
            scrollState.animateScrollTo(target, tween(durationMillis = NUDGE_DURATION, easing = FastOutSlowInEasing))
        } finally {
            if (nudgeTarget == target) nudgeTarget = null
        }
    }

    /** Whether there is anything left to play: the song laid out, with more of it to scroll to. */
    val canPlay get() = track != null && scrollState.canScrollForward

    /**
     * Scrolls the song at [speedPercent] of its own pace, frame by frame, for as long as it is not cancelled, returning
     * once it has reached the end, unless [holdsAtEnd]: then it waits there, still playing, for a setlist to move on to
     * the next song, and plays on from wherever the reader scrolls back up to meanwhile. A frame in which anything else moves the song - a finger, a fling, a nudge - is left
     * to that, and so is one longer than [MAX_FRAME_SECONDS], so that a stall is never made up for with a jump. A frame
     * in which a new layout is still to be followed is skipped too, since the reader is put back on their place in it
     * first ([RowSnapFlingBehavior.isFollowingLayout]). Started at the song's top with [hasLeadIn], it first holds still
     * for the lead-in ([holdsForLeadIn]).
     */
    suspend fun play(speedPercent: () -> Int, holdsAtEnd: () -> Boolean, hasLeadIn: () -> Boolean) {
        // Set before the first frame, so that the countdown counts the hold from the moment the button shows playing.
        if (hasLeadIn() && scrollState.value == 0 && leadInPlayed == null) {
            leadInPlayed = 0.0
            println("Auto scroll: held for the lead-in")
        }
        isPlayed = true
        try {
            playFrames(speedPercent = speedPercent, holdsAtEnd = holdsAtEnd, hasLeadIn = hasLeadIn)
        } finally {
            isPlayed = false
        }
    }

    private suspend fun playFrames(speedPercent: () -> Int, holdsAtEnd: () -> Boolean, hasLeadIn: () -> Boolean) {
        var lastFrame = withFrameNanos { it }
        while (true) {
            val frame = withFrameNanos { it }
            val seconds = ((frame - lastFrame) / NANOS_PER_SECOND).coerceAtMost(MAX_FRAME_SECONDS)
            lastFrame = frame
            when (autoScrollFrameOf(track != null, flingBehavior.isLaidOut, scrollState.canScrollForward, holdsAtEnd())) {
                AutoScrollFrame.WAIT -> continue
                AutoScrollFrame.END -> return
                AutoScrollFrame.PLAY -> Unit
            }
            val currentTrack = track ?: continue
            if (scrollState.isScrollInProgress || flingBehavior.isFollowingLayout) continue
            val secondsPerLine = secondsPerLineAt(pace.secondsPerLine(currentTrack.lineCount), speedPercent())
            if (holdsForLeadIn(currentTrack, secondsPerLine, seconds, speedPercent(), hasLeadIn())) continue
            val speed = currentTrack.speedAt(readingLineAt(scrollState.value).toFloat(), secondsPerLine)
            scrollState.dispatchRawDelta(speed * seconds)
            flingBehavior.noteReaderMoved()
        }
    }

    /**
     * Plays [seconds] more of the lead-in at [speedPercent], answering whether the song is to hold still for it this frame.
     * Moving the song by any other means than playing (a drag, a fling, a nudge) ends the lead-in: the reader has chosen
     * where to read from. So does the lead-in being switched off ([hasLeadIn]) while it holds.
     */
    private fun holdsForLeadIn(track: AutoScrollTrack, secondsPerLine: Double, seconds: Float, speedPercent: Int, hasLeadIn: Boolean): Boolean {
        val played = leadInPlayed ?: return false
        val leadInSeconds = track.leadInSeconds(readingLineAt(0).toFloat(), secondsPerLine)
        if (!hasLeadIn || scrollState.value != 0 || secondsAt(played, speedPercent) >= leadInSeconds) {
            leadInPlayed = null
            return false
        }
        leadInPlayed = played + seconds.toDouble() * speedPercent / SongLayout.DEFAULT_AUTO_SCROLL_SPEED
        return true
    }

    /** How long [ownSeconds] of the song's own pace take at [speedPercent] of it. */
    private fun secondsAt(ownSeconds: Double, speedPercent: Int) = secondsPerLineAt(ownSeconds, speedPercent)

    /** Where the line being played is with the song scrolled to [scroll]. */
    private fun readingLineAt(scroll: Int) = flingBehavior.readingWindow.readingLine(scroll, scrollState.viewportSize)

    /** The song's own pace, see [ownSecondsPerLine]. */
    data class OwnPace(
        val duration: Duration? = null,
        val bpm: Int = DEFAULT_BPM,
        val beatsPerBar: Int = DEFAULT_BEATS_PER_BAR,
    ) {
        fun secondsPerLine(lineCount: Double) = ownSecondsPerLine(duration = duration, lineCount = lineCount, bpm = bpm, beatsPerBar = beatsPerBar)

        /**
         * How long a bar of [timing] is against one of the song's opening, which is how much longer a line under it
         * takes: a stretch at half the tempo, or of twice the beats, plays its lines twice as long. A stretch of a song
         * that names no tempo keeps this one's.
         */
        fun weightOf(timing: SongTiming) =
            (timing.timeSignature.beats.coerceAtLeast(1).toDouble() / (timing.bpm ?: bpm).coerceAtLeast(1)) / (beatsPerBar.coerceAtLeast(1).toDouble() / bpm.coerceAtLeast(1))
    }
}

private const val NUDGE_LINES = 4
private const val MIN_NUDGE_PX = 32
private const val NUDGE_DURATION = 250
private const val NANOS_PER_SECOND = 1_000_000_000f
private const val MAX_FRAME_SECONDS = 0.1f
private const val DEFAULT_BPM = 120
private const val DEFAULT_BEATS_PER_BAR = 4
