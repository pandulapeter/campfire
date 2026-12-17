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

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack

/** The most tracks Add track makes a style hold, all of them still on screen as rows; the format itself has no limit. */
internal const val MAX_ADDED_TRACKS = 8

/** Whether Add track is offered on [grid]: below [MAX_ADDED_TRACKS], a style written by hand with more still played. */
internal fun canAddTrack(grid: StepGrid) = grid.tracks.size < MAX_ADDED_TRACKS

/**
 * [style] with a track of [instrument] added after the others, silent until its cells are tapped: [grid]'s bars of
 * rests at its resolution, so that it is drawn and edited like every other row.
 */
internal fun BackingStyle.withTrackAdded(grid: StepGrid, instrument: BackingInstrument) = copy(
    tracks = tracks + BackingTrack(
        name = null,
        instrument = instrument.id,
        pattern = BackingPattern.Steps(List(grid.bars) { List(grid.steps) { BackingStep.Rest } }),
    ),
)

/** [style] without the track at [index] and its fills ([fillsOf]); unchanged where there is none. */
internal fun BackingStyle.withTrackRemoved(index: Int): BackingStyle {
    val removed = fillsOf(index) + index
    return copy(tracks = tracks.filterIndexed { trackIndex, _ -> trackIndex !in removed })
}

/** The indices of the fills of the track at [index] ([BackingTrack.fills]), in order. */
internal fun BackingStyle.fillsOf(index: Int): List<Int> {
    val track = tracks.getOrNull(index) ?: return emptyList()
    return tracks.indices.filter { tracks[it].fills(track) }
}

/**
 * The style's tracks, by their indices, once the one at [index] changes places with the one before ([offset] -1) or after
 * it (1), or null where there is none, and for a fill, which stands with its track: a track's fills move with it, and are
 * passed over with the track it changes places with. A fill no track has stands as a track of its own.
 */
internal fun BackingStyle.trackOrderMoving(index: Int, offset: Int): List<Int>? {
    val groups = tracks.indices
        .groupBy { at ->
            val heads = tracks.indices.filter { tracks[at].fills(tracks[it]) }
            heads.lastOrNull { it < at } ?: heads.firstOrNull() ?: at
        }
        .toList()
        .sortedBy { (head, _) -> head }
        .map { (head, members) -> listOf(head) + (members - head) }
    val from = groups.indexOfFirst { it.first() == index }
    val to = from + offset
    if (from < 0 || to !in groups.indices) return null
    return groups.toMutableList().apply { add(to, removeAt(from)) }.flatten()
}

/** [style] with its tracks in [order], their indices as they stand ([trackOrderMoving]). */
internal fun BackingStyle.withTrackOrder(order: List<Int>) = copy(tracks = order.map(tracks::get))

/**
 * [style] with a fill of the track at [index] (its switch on the track's sheet), right after it: the track's first bar
 * of [grid] to start from, as the fill plays it in place of the track's bar, so that an edit is heard as a change from
 * the style. Off takes every fill of the track away. Unchanged for a fill, and for a track the grid cannot edit.
 */
internal fun BackingStyle.withFill(grid: StepGrid, index: Int, isOn: Boolean): BackingStyle {
    val track = tracks.getOrNull(index)?.takeUnless { it.isFill } ?: return this
    val fills = fillsOf(index)
    if (!isOn) return copy(tracks = tracks.filterIndexed { trackIndex, _ -> trackIndex !in fills })
    if (fills.isNotEmpty()) return this
    val bar = grid.tracks.getOrNull(index)?.bars?.firstOrNull() ?: return this
    val fill = BackingTrack.fillOf(track, BackingPattern.Steps(listOf(bar)))
    return copy(tracks = tracks.take(index + 1) + fill + tracks.drop(index + 1))
}

/**
 * [style] with the track at [index] played on [instrument], its name and steps kept where the new instrument reads
 * them the same: a drum taking a melodic track's steps strikes where a note, a chord, or a held chord was struck and
 * rests where one was held on, since a drum has no note to play and nothing to hold; a melodic track takes a drum's hits
 * as the whole chord struck, as it reads them anyway. Its fills move with it; a fill itself plays its track's instrument,
 * so it is left as it is.
 */
internal fun BackingStyle.withTrackInstrument(index: Int, instrument: BackingInstrument): BackingStyle {
    val played = tracks.getOrNull(index)?.takeUnless { it.isFill } ?: return this
    return copy(tracks = tracks.mapIndexed { trackIndex, track ->
        if (trackIndex != index && !track.fills(played)) return@mapIndexed track
        val pattern = track.pattern
        val steps = if (instrument.isDrum && pattern is BackingPattern.Steps) {
            BackingPattern.Steps(pattern.bars.map { bar -> bar.map { step -> step.onDrum() } })
        } else {
            pattern
        }
        // A fill goes with its track, its header naming the track's new instrument.
        track.copy(instrument = instrument.id, pattern = steps)
    })
}

private fun BackingStep.onDrum() = when (this) {
    BackingStep.Rest, BackingStep.Hold -> BackingStep.Rest
    is BackingStep.Hit -> this
    is BackingStep.Note, BackingStep.Sustain, BackingStep.Upstroke, BackingStep.MutedStroke -> BackingStep.Hit(isAccent = false)
    is BackingStep.Unknown, is BackingStep.Modified -> this
}

/**
 * [style] with every pattern of steps [bars] bars long: a longer one cut after its first [bars], a shorter one going on
 * as it plays, so a pattern made longer sounds as it did until its new bars are edited. What it plays is its shortest run
 * of bars that, coming round, makes the whole pattern, rather than the pattern itself: two bars lengthened a bar at a
 * time are `A B A`, then `A B A B`, as they are when made four bars long at once. A track [grid] cannot edit (the
 * strum row's, an unknown instrument's, or one holding a step this version cannot read), a fill, which is one bar, and
 * one of no bar are kept as they are, so a locked track is written back as it was, and so is a pattern already that
 * long, so its line stays as written.
 */
internal fun BackingStyle.withPatternBars(grid: StepGrid, bars: Int) = copy(
    tracks = tracks.mapIndexed { index, track ->
        if (grid.tracks.getOrNull(index)?.bars == null || track.isFill) return@mapIndexed track
        val own = (track.pattern as? BackingPattern.Steps)?.bars ?: return@mapIndexed track
        if (own.isEmpty() || own.size == bars) return@mapIndexed track
        val run = (1..own.size).first { length -> own.indices.all { own[it] == own[it % length] } }
        track.copy(pattern = BackingPattern.Steps(List(bars) { bar -> own[bar % run] }))
    },
)

/**
 * [style] with the track at [index] holding [stamp] on every step of each of its bars, or only on each beat's first
 * step with rests between ([isEveryBeat]: the beats the grid shades, `grid.steps / grid.beats` steps each), written at
 * [grid]'s resolution, its own number of bars kept (a fill's one), every other track as it was. Between the beats a
 * melodic track rests too, a struck value rather than a held one, so that what is written reads as the cells show it.
 * [stamp] a rest clears it. Unchanged where the grid cannot edit the track.
 */
internal fun BackingStyle.withEveryStep(grid: StepGrid, index: Int, stamp: BackingStep, isEveryBeat: Boolean): BackingStyle {
    val bars = grid.tracks.getOrNull(index)?.bars ?: return this
    val stepsPerBeat = maxOf(1, grid.steps / maxOf(1, grid.beats))
    val written = bars.map { cells -> List(cells.size) { step -> if (!isEveryBeat || step % stepsPerBeat == 0) stamp else BackingStep.Rest } }
    return copy(tracks = tracks.mapIndexed { trackIndex, track -> if (trackIndex == index) track.copy(pattern = BackingPattern.Steps(written)) else track })
}

/**
 * Whether "on every beat" differs from "on every step" on [grid]: a beat (the bar's [StepGrid.beats], the meter's counted
 * beat, as the cells are shaded and the click counts) holds a whole number of steps, more than one. Not at quarters in
 * 4/4, nor at eighths in 6/8 (a step a beat), nor at 6/8's triplets, nine steps for six beats.
 */
internal fun canStampEveryBeat(grid: StepGrid) = grid.beats > 0 && grid.steps % grid.beats == 0 && grid.steps / grid.beats > 1
