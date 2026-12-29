/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.SongPlay
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf
import kotlin.math.roundToInt

/**
 * The [bars] of the loop's play [play] heard in one [timeSignature] without a break: all of them, but for a tune changing
 * its meter. A style is written for one meter, so each stretch is arranged as a section with a style of its own. A change
 * of tempo alone starts none, the pattern going on through it.
 */
internal class BackingStretch(val play: Int, val bars: List<GridPlayedBar>, val timeSignature: TimeSignature)

/**
 * What each bar of [play] is played at, one naming no timing of its own (`GridPlayedBar.timing`) at the play's
 * [opening], whose tempo is as the file has it: one out of the metronome's range is held to it only once every ratio is taken.
 */
internal fun barTimingsOf(play: SongPlay, opening: BackingBarTiming): List<BackingBarTiming> = play.bars.map { bar ->
    bar.timing?.let { timing ->
        BackingBarTiming(
            timeSignature = timeSignatureOf(timing.time) ?: opening.timeSignature,
            bpm = (opening.bpm * timing.tempoRatio).roundToInt(),
        )
    } ?: opening
}.map { it.copy(bpm = MetronomePattern.coerceBpm(it.bpm)) }

/** The stretches of the play [play], whose [bars] are played at [timings]. */
internal fun stretchesOf(play: Int, bars: List<GridPlayedBar>, timings: List<BackingBarTiming>): List<BackingStretch> {
    val starts = bars.indices.filter { it == 0 || timings[it].timeSignature != timings[it - 1].timeSignature }
    return starts.mapIndexed { index, start ->
        BackingStretch(play = play, bars = bars.subList(start, starts.getOrNull(index + 1) ?: bars.size), timeSignature = timings[start].timeSignature)
    }
}
