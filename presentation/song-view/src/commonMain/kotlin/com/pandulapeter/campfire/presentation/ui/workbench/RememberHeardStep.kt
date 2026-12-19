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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameMillis
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest

/**
 * The step being heard, [steps] to a bar of [beats] (as many to a beat in a bar of another meter, counted by the beats
 * of the bar heard: a section in a meter of its own), or none while nothing plays or the count-in does, as a state that
 * only drawing reads (the step grid's cells, the song editor's Text pane's highlights), so a step recomposes nothing: read in a
 * composition, the coroutine's write would recompose every row of the grid once a step. Woken a step at a time, and
 * nothing waits on a frame once the beat's last step is lit: a loop asking for every frame would keep the screen from
 * ever being idle. Only a beat heard, and a loop coming or going, restart the count: every edit makes a new grid and
 * every edit, mute, or fader a new loop, and one that started over would take its own moment for the beat's, the lit
 * step falling back to the beat's first; so both are read as they are when a step is worked out.
 */
@Composable
internal fun rememberHeardStep(heardBeat: StateFlow<MetronomeBeat?>, loop: BackingLoop?, beats: Int, steps: Int): State<HeardStep?> {
    val heardStep = remember { mutableStateOf<HeardStep?>(null) }
    val currentBeats by rememberUpdatedState(beats)
    val currentSteps by rememberUpdatedState(steps)
    val currentLoop by rememberUpdatedState(loop)
    LaunchedEffect(heardBeat, loop != null) {
        if (loop == null) {
            heardStep.value = null
            return@LaunchedEffect
        }
        heardBeat.collectLatest { beat ->
            val loopBar = beat?.accompanimentBar
            if (beat == null || loopBar == null) {
                heardStep.value = null
                return@collectLatest
            }
            val heardAt = withFrameMillis { it }
            var millisSinceBeat = 0L
            while (true) {
                val playing = currentLoop ?: break
                val bpm = beat.bpm
                val beats = beat.timeSignature.beats.coerceAtLeast(1)
                val steps = (currentSteps * beats / currentBeats.coerceAtLeast(1)).coerceAtLeast(1)
                heardStep.value = heardStepOf(
                    loopBar = loopBar,
                    barIntoSection = playing.barsIntoSection.let { it.getOrNull(loopBar.mod(it.size.coerceAtLeast(1))) } ?: loopBar,
                    beatIndex = beat.beatIndex,
                    millisSinceBeat = millisSinceBeat,
                    bpm = bpm,
                    beats = beats,
                    steps = steps,
                    isFillBar = playing.isFillBar(loopBar),
                )
                // Woken for the next step rather than every frame, and not at all once the beat's last step is lit.
                delay(millisToNextStepOf(millisSinceBeat, bpm = bpm, beats = beats, steps = steps) ?: break)
                millisSinceBeat = withFrameMillis { it } - heardAt
            }
        }
    }
    return heardStep
}
