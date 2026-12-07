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
import kotlin.math.floor

/** The cell the playhead lights: the grid's bar (its page) and the step in it. */
@Immutable
internal data class LitStep(val bar: Int, val step: Int)

/**
 * The step being heard [millisSinceBeat] after the beat [beatIndex] of the loop's bar [loopBar] was heard, at [bpm]: the
 * engine reports beats alone, and the playhead moves between them by the tempo, never past the beat's last step, so a
 * late beat holds it rather than letting it run into the next. The grid's bar is the loop's bar come round the
 * [bars] of the pattern, which the arranger loops from the loop's first bar.
 */
internal fun litStepOf(
    loopBar: Int,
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
    return LitStep(bar = loopBar.mod(maxOf(1, bars)), step = step.coerceIn(0, steps - 1))
}
