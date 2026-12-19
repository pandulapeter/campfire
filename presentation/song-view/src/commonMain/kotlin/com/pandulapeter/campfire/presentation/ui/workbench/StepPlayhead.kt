/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Immutable
import kotlin.math.ceil
import kotlin.math.floor

/**
 * The cell the playhead lights: the grid's bar and the step in it, whether the bar heard plays the fills ([isFillBar]),
 * and the bar into its section ([barIntoSection]), which a row the grid's length does not fit lights by.
 */
@Immutable
internal data class LitStep(val bar: Int, val step: Int, val isFillBar: Boolean = false, val barIntoSection: Int = bar)

/**
 * Whether [track]'s cell [step] of its row's bar [bar] is lit: a fill only in a bar that plays the fills, the track a
 * fill replaces not there, as the arranger plays them; a track the grid does not fit ([StepGridTrack.fitsGrid]) at the
 * bar of its own pattern it plays, as the arranger loops each track by its own length.
 */
internal fun LitStep.lights(track: StepGridTrack, bar: Int, step: Int) = step == this.step && when {
    track.isFill -> isFillBar && bar == this.bar
    isFillBar && track.isFilled -> false
    track.fitsGrid -> bar == this.bar
    else -> bar == barIntoSection.mod(track.bars?.size ?: 1)
}

/**
 * The step being heard: the loop's bar [loopBar], the bar into its section the pattern plays ([barIntoSection], not yet
 * taken round the pattern's length, which each track may have its own of), the [step] in it at the grid's resolution, and
 * whether the bar plays its style's fills ([isFillBar]).
 */
@Immutable
internal data class HeardStep(val loopBar: Int, val barIntoSection: Int, val step: Int, val isFillBar: Boolean = false) {

    /** The cell of a grid whose pattern is [bars] long, the arranger restarting the pattern where each section starts. */
    fun litIn(bars: Int) = LitStep(bar = barIntoSection.mod(maxOf(1, bars)), step = step, isFillBar = isFillBar, barIntoSection = barIntoSection)
}

/**
 * The step being heard [millisSinceBeat] after the beat [beatIndex] was heard in the loop's bar [loopBar], the bar
 * [barIntoSection] into its section (a bar playing the fills where [isFillBar]), at [bpm]: the engine reports beats alone, and the playhead moves between them by the
 * tempo, never past the beat's last step, so a late beat holds it rather than letting it run into the next.
 */
internal fun heardStepOf(
    loopBar: Int,
    barIntoSection: Int,
    beatIndex: Int,
    millisSinceBeat: Long,
    bpm: Int,
    beats: Int,
    steps: Int,
    isFillBar: Boolean = false,
): HeardStep {
    val stepsPerBeat = steps.toDouble() / beats
    val beatMillis = 60_000.0 / bpm
    val stepInBeat = floor(millisSinceBeat.coerceAtLeast(0) / beatMillis * stepsPerBeat).toInt().coerceAtMost(maxOf(0, stepsPerBeat.toInt() - 1))
    val step = floor(beatIndex * stepsPerBeat).toInt() + stepInBeat
    return HeardStep(loopBar = loopBar, barIntoSection = barIntoSection, step = step.coerceIn(0, steps - 1), isFillBar = isFillBar)
}

/**
 * How long after [millisSinceBeat] the playhead moves to the beat's next step at [bpm], [steps] to a bar of [beats], or
 * null where it is on the beat's last step already: it waits there for the next beat heard, so the playhead's timing
 * asks for nothing once a beat's steps are lit, rather than a frame forever.
 */
internal fun millisToNextStepOf(millisSinceBeat: Long, bpm: Int, beats: Int, steps: Int): Long? {
    val stepsPerBeat = steps.toDouble() / beats
    val stepMillis = 60_000.0 / bpm / stepsPerBeat
    val elapsed = millisSinceBeat.coerceAtLeast(0)
    val stepInBeat = floor(elapsed / stepMillis).toInt()
    if (stepInBeat >= stepsPerBeat.toInt() - 1) return null
    return maxOf(1L, ceil((stepInBeat + 1) * stepMillis - elapsed).toLong())
}
