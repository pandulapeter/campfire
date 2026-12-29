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
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.BackingTrackLevel

/**
 * The sheet of the track at [index] of [grid], the style named [styleName]'s: its mix is the [session]'s, kept
 * per style, its instrument and its removal
 * are written into the draft's style. A track removed takes its place in the mix with it, so the tracks after it keep
 * their own. Once Remove is pressed the sheet shows the track and its level as they were until it has slid out, every
 * control inert: [index] then names the next track, whose title and mix the sheet would show, or none, which would take
 * the sheet away at once. Its Steps section writes the value strip's current value for the track ([stamps]) on every
 * step or beat, or clears it, each one undo step. A track's fill ([withFill]) is a track of its own in the mix: the places after it move with it.
 * Moving the track up or down among the others ([trackOrderMoving]) is written too, its mix going along, the sheet staying on it
 * ([onMoved], its new index) so that it can be moved again.
 */
@Composable
internal fun BackingTrackSheetHost(
    index: Int,
    style: BackingStyle,
    grid: StepGrid,
    canRemove: Boolean,
    styleName: String,
    session: BackingSession,
    stamps: StepStamps,
    isLocked: Boolean,
    onMoved: (index: Int) -> Unit,
    onStyleChanged: (edit: (BackingStyle, StepGrid) -> BackingStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    var removed by remember { mutableStateOf<RemovedTrack?>(null) }
    val trackMix by session.player.trackMix.collectAsStateWithLifecycle()
    val track = removed?.track ?: grid.tracks.getOrNull(index) ?: return
    val level = removed?.level ?: trackMix.of(styleName).of(track.index)
    val moves = removed?.moves ?: TrackMoves(up = style.trackOrderMoving(track.index, -1), down = style.trackOrderMoving(track.index, 1))
    val isRemoved = removed != null
    val stamp = track.takeIf { it.bars != null }?.let(stamps::stampOf)
    BackingTrackSheet(
        title = trackNameOf(track),
        level = level,
        instrument = track.instrument,
        isFill = track.isFill,
        isFillOn = if (track.isFill || track.bars == null) null else style.fillsOf(track.index).isNotEmpty(),
        canRemove = isRemoved || canRemove,
        canMoveUp = moves.up != null,
        canMoveDown = moves.down != null,
        stamp = stamp,
        isLocked = isLocked,
        canStampEveryBeat = canStampEveryBeat(grid),
        onTrackMoved = onTrackMoved@{ isUp ->
            val order = (if (isUp) moves.up else moves.down) ?: return@onTrackMoved
            if (isRemoved) return@onTrackMoved
            println(if (isUp) "Backing track moved up" else "Backing track moved down")
            val index = order.indexOf(track.index)
            session.updateTrackMix { with(styleName) { withTrackOrder(order) } }
            onStyleChanged { current, _ -> current.withTrackOrder(order) }
            // Its key counts the tracks of its instrument before it, so passing one of them would leave the strip on the other.
            if (stamp != null) stamps.touch(stepGridOf(style.withTrackOrder(order)).tracks[index].key)
            onMoved(index)
        },
        onLevelChanged = onLevelChanged@{ changed ->
            if (isRemoved) return@onLevelChanged
            when {
                changed.isMuted != level.isMuted -> println(if (changed.isMuted) "Backing track muted" else "Backing track unmuted")
                changed.isSoloed != level.isSoloed -> println(if (changed.isSoloed) "Backing track soloed" else "Backing track unsoloed")
            }
            session.updateTrackMix { with(styleName) { withTrack(track.index) { changed } } }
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
            session.updateTrackMix {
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
            removed = RemovedTrack(track, level, moves)
            println("Backing track removed")
            val gone = (style.fillsOf(track.index) + track.index).sortedDescending()
            session.updateTrackMix { with(styleName) { gone.fold(this) { mix, removedTrack -> mix.withoutTrack(removedTrack) } } }
            onStyleChanged { current, _ -> current.withTrackRemoved(track.index) }
        },
        onDismiss = onDismiss,
    )
}

/** The style's tracks with the sheet's moved [up] or [down] a place ([trackOrderMoving]), null where it cannot go that way. */
private class TrackMoves(val up: List<Int>?, val down: List<Int>?)

/** The track as its sheet showed it when Remove was pressed, which it shows until it has slid out. */
private class RemovedTrack(val track: StepGridTrack, val level: BackingTrackLevel, val moves: TrackMoves)
