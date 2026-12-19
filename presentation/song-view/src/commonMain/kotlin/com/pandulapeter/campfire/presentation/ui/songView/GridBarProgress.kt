/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.songLayout.PlacedGridBar
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The bar of one grid line that the song's backing plays (or of one section of the chord lane, `ui/chart`'s `LaneBar`),
 * lit ([light]) and filled from its start like a progress bar as its beats are heard ([fillOf]). Both are read only by
 * the drawing, so a frame of the fill redraws the bar and recomposes nothing.
 */
@Stable
internal class GridBarProgress {
    val light = GridBarLight<Int>()
    private var bar by mutableStateOf<Int?>(null)
    private var fraction by mutableFloatStateOf(0f)

    /**
     * How much of [bar] is filled, from 0 to 1: the bar played as far as it is heard, and any other one, a bar heard to its
     * end and fading out, whole.
     */
    fun fillOf(bar: Int): Float = if (bar == this.bar) fraction else 1f

    /**
     * How much of [bar] has been heard, from 0 to 1: the bar played as far as it is filled, and any other one nothing, so
     * that a section's progress (`ui/chart`'s `ChordLane.progressOf`) never counts a bar whole in the frame before its
     * first beat fills it.
     */
    fun heardOf(bar: Int): Float = if (bar == this.bar) fraction else 0f

    /** Lights [bar], empty until its first beat fills it; a bar left keeps its fill while it fades out. */
    suspend fun moveTo(bar: Int?) {
        if (bar != null && bar != this.bar) fillTo(bar, 0f)
        light.moveTo(bar)
    }

    /**
     * Fills [bar] to [fraction]. The bar is written with its fill, so that whichever of the light and the beat is heard
     * first, no bar is drawn with another bar's fill for a frame.
     */
    fun fillTo(bar: Int, fraction: Float) {
        this.bar = bar
        this.fraction = fraction
    }

    /**
     * Follows the backing for as long as it runs: lights the bar [litBar] names (null while none of these bars is heard)
     * and fills it by the beat [heardBeat] names.
     *
     * The engine reports beats alone, so the fill glides through each beat by its tempo, one frame at a time, and stops at
     * the beat's end until the next is heard: a late beat holds it, and a tempo change mid-bar is never glided past, the
     * next beat setting it right. Nothing waits on a frame between a beat's end and the next beat.
     */
    suspend fun follow(litBar: () -> Int?, heardBeat: () -> MetronomeBeat?) = coroutineScope {
        launch { snapshotFlow { litBar() }.collect { moveTo(it) } }
        snapshotFlow { litBar()?.let { bar -> heardBeat()?.let { bar to it } } }.collectLatest { heard ->
            val (bar, beat) = heard ?: return@collectLatest
            glideThrough(beat) { fillTo(bar, it) }
        }
    }
}

/**
 * Hands [fill] how far into its bar the backing is, at once as [beat] is heard and then one frame at a time to the beat's
 * end by its tempo ([barFractionOf]), where it stops until the next beat is heard: a late beat holds it, and a tempo
 * change mid-bar is never glided past.
 */
internal suspend fun glideThrough(beat: MetronomeBeat, fill: (fraction: Float) -> Unit) {
    val beatMillis = beatMillisOf(beat.bpm)
    // The beat's start is handed over before any frame is waited for, so that what sounds on the beat is drawn on the
    // frame the beat is heard in rather than on the one after it.
    fill(barFractionOf(beat.beatIndex, beat.timeSignature.beats, millisSinceBeat = 0, beat.bpm))
    val heardAt = withFrameMillis { it }
    var millisSinceBeat = 0L
    while (millisSinceBeat < beatMillis) {
        millisSinceBeat = withFrameMillis { it } - heardAt
        fill(barFractionOf(beat.beatIndex, beat.timeSignature.beats, millisSinceBeat, beat.bpm))
    }
}

/**
 * Hands [fill] how far into its bar the backing is as [glideThrough] does, or where what is heard [isHeld] (a pause,
 * which comes back in at the bar's start) glides it from [from] back to the bar's start over a moment, then holds it
 * there: a bar part filled as the backing was paused empties rather than jumping back.
 */
internal suspend fun glideThroughOrHold(beat: MetronomeBeat, isHeld: Boolean, from: Float, fill: (fraction: Float) -> Unit) {
    if (!isHeld) return glideThrough(beat, fill)
    if (from <= 0f) return fill(0f)
    val heldAt = withFrameMillis { it }
    var millis = 0L
    while (millis < HOLD_MILLIS) {
        millis = withFrameMillis { it } - heldAt
        fill(from * (1f - (millis.toFloat() / HOLD_MILLIS).coerceIn(0f, 1f)))
    }
}

private const val HOLD_MILLIS = 250

/**
 * The [GridBarProgress] of the grid line [line] of the grid [environment], which the page follows the song's backing into
 * ([BackingFollower.gridBarOf]); null where nothing plays this song's grids, so the line draws no light.
 */
@Composable
internal fun rememberGridBarProgress(environment: Int?, line: Int?): GridBarProgress? {
    val follower = LocalBackingFollower.current
    if (follower == null || environment == null || line == null) return null
    return remember(follower, environment, line) { follower.gridBarOf(GridLineKey(environment, line)) }
}

/**
 * How far into its bar of [beats] the backing is [millisSinceBeat] after the beat [beatIndex] was heard at [bpm], from 0
 * to 1: the beats before it whole, and the beat itself by the time since it, never past its end.
 */
internal fun barFractionOf(beatIndex: Int, beats: Int, millisSinceBeat: Long, bpm: Int): Float {
    val bar = beats.coerceAtLeast(1)
    val intoBeat = (millisSinceBeat.coerceAtLeast(0) / beatMillisOf(bpm)).coerceAtMost(1.0)
    return ((beatIndex.coerceIn(0, bar - 1) + intoBeat) / bar).toFloat()
}

/**
 * Where the fill of [placed] ends, [fraction] of the way through the bar: through its chords by their beats rather than
 * its width, since a chord with a long name is wider than its beats, so the fill crosses each chord while it is heard.
 * The first chord's part starts at the box's edge and the last one's ends at the other, the edges' signs included.
 */
internal fun gridBarFillEndOf(placed: PlacedGridBar, fraction: Float): Float {
    val heard = fraction.coerceIn(0f, 1f)
    val end = placed.x + placed.width
    val segments = placed.segments
    val totalBeats = segments.sumOf { it.segment.beats }
    if (totalBeats <= 0) return placed.x + placed.width * heard
    val beat = heard * totalBeats
    var start = placed.x
    var startBeat = 0
    segments.forEachIndexed { index, segment ->
        val beats = segment.segment.beats
        val endBeat = startBeat + beats
        val segmentEnd = segments.getOrNull(index + 1)?.x ?: end
        if (beat <= endBeat && beats > 0) return start + (segmentEnd - start) * (beat - startBeat) / beats
        start = segmentEnd
        startBeat = endBeat
    }
    return end
}

internal fun beatMillisOf(bpm: Int) = 60_000.0 / bpm.coerceAtLeast(1)
