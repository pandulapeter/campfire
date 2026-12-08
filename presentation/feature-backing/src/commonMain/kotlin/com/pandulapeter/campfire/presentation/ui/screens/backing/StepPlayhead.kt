/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.runtime.Immutable
import kotlin.math.ceil
import kotlin.math.floor

/** The cell the playhead lights: the grid's bar and the step in it. */
@Immutable
internal data class LitStep(val bar: Int, val step: Int)

/**
 * The step being heard [millisSinceBeat] after the beat [beatIndex] was heard in the bar [patternBar] into its section,
 * at [bpm]: the engine reports beats alone, and the playhead moves between them by the tempo, never past the beat's last
 * step, so a late beat holds it rather than letting it run into the next. The grid's bar is the bar into the section come
 * round the [bars] of the pattern, which the arranger restarts where each section starts.
 */
internal fun litStepOf(
    patternBar: Int,
    beatIndex: Int,
    millisSinceBeat: Long,
    bpm: Int,
    beats: Int,
    steps: Int,
    bars: Int,
): LitStep {
    val stepsPerBeat = steps.toDouble() / beats
    val beatMillis = 60_000.0 / bpm
    val stepInBeat = floor(millisSinceBeat.coerceAtLeast(0) / beatMillis * stepsPerBeat).toInt().coerceAtMost(maxOf(0, stepsPerBeat.toInt() - 1))
    val step = floor(beatIndex * stepsPerBeat).toInt() + stepInBeat
    return LitStep(bar = patternBar.mod(maxOf(1, bars)), step = step.coerceIn(0, steps - 1))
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
