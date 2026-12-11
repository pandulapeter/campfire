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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingTrackLevel

/**
 * The sheet of the track at [index] of [grid], the style named [styleName]'s: its mix is the player's for the session, kept
 * per style, its instrument and its removal
 * are written into the draft's style. A track removed takes its place in the mix with it, so the tracks after it keep
 * their own. Once Remove is pressed the sheet shows the track and its level as they were until it has slid out, every
 * control inert: [index] then names the next track, whose title and mix the sheet would show, or none, which would take
 * the sheet away at once. Its Steps section writes the value strip's current value for the track ([stamps]) on every
 * step or beat, or clears it, each one undo step. A track's fill ([withFill]) is a track of its own in the mix: the places after it move with it.
 */
@Composable
internal fun BackingTrackSheetHost(
    index: Int,
    style: BackingStyle,
    grid: StepGrid,
    canRemove: Boolean,
    styleName: String,
    player: BackingPlayer,
    stamps: StepStamps,
    onStyleChanged: (edit: (BackingStyle, StepGrid) -> BackingStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    var removed by remember { mutableStateOf<Pair<StepGridTrack, BackingTrackLevel>?>(null) }
    val trackMix by player.trackMix.collectAsStateWithLifecycle()
    val track = removed?.first ?: grid.tracks.getOrNull(index) ?: return
    val level = removed?.second ?: trackMix.of(styleName).of(track.index)
    val isRemoved = removed != null
    val stamp = track.takeIf { it.bars != null }?.let(stamps::stampOf)
    BackingTrackSheet(
        title = trackNameOf(track),
        level = level,
        instrument = track.instrument,
        isFill = track.isFill,
        isFillOn = if (track.isFill || track.bars == null) null else style.fillsOf(track.index).isNotEmpty(),
        canRemove = isRemoved || canRemove,
        stamp = stamp,
        canStampEveryBeat = canStampEveryBeat(grid),
        onLevelChanged = onLevelChanged@{ changed ->
            if (isRemoved) return@onLevelChanged
            when {
                changed.isMuted != level.isMuted -> println(if (changed.isMuted) "Backing track muted" else "Backing track unmuted")
                changed.isSoloed != level.isSoloed -> println(if (changed.isSoloed) "Backing track soloed" else "Backing track unsoloed")
            }
            player.updateTrackMix { with(styleName) { withTrack(track.index) { changed } } }
        },
        onInstrumentPicked = onInstrumentPicked@{ instrument ->
            if (isRemoved) return@onInstrumentPicked
            println("Backing track instrument changed: ${instrument.id}")
            onStyleChanged { current, _ -> current.withTrackInstrument(track.index, instrument) }
        },
        onFillChanged = onFillChanged@{ isOn ->
            if (isRemoved) return@onFillChanged
            println(if (isOn) "Backing track fill added" else "Backing track fill removed")
            val fills = style.fillsOf(track.index)
            player.updateTrackMix {
                with(styleName) { if (isOn) withTrackInserted(track.index + 1) else fills.asReversed().fold(this) { mix, fill -> mix.withoutTrack(fill) } }
            }
            onStyleChanged { current, currentGrid -> current.withFill(currentGrid, track.index, isOn) }
        },
        onStepsFilled = onStepsFilled@{ isEveryBeat ->
            if (isRemoved || stamp == null) return@onStepsFilled
            println(if (isEveryBeat) "Backing track steps filled: every beat" else "Backing track steps filled: every step")
            onStyleChanged { current, currentGrid -> current.withEveryStep(currentGrid, track.index, stamp, isEveryBeat) }
        },
        onStepsCleared = onStepsCleared@{
            if (isRemoved) return@onStepsCleared
            println("Backing track steps cleared")
            onStyleChanged { current, currentGrid -> current.withEveryStep(currentGrid, track.index, BackingStep.Rest, isEveryBeat = false) }
        },
        onRemove = onRemove@{
            if (isRemoved) return@onRemove
            removed = track to level
            println("Backing track removed")
            val gone = (style.fillsOf(track.index) + track.index).sortedDescending()
            player.updateTrackMix { with(styleName) { gone.fold(this) { mix, removedTrack -> mix.withoutTrack(removedTrack) } } }
            onStyleChanged { current, _ -> current.withTrackRemoved(track.index) }
        },
        onDismiss = onDismiss,
    )
}
