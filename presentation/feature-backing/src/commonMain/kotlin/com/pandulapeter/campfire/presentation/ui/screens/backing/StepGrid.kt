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

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack

/**
 * A style as the step grid draws it: every track at one resolution, [steps] cells a bar, its [bars] one after another in
 * one row.
 *
 * @param beats The beats of a bar, which the cells are grouped by.
 */
internal data class StepGrid(
    val steps: Int,
    val bars: Int,
    val beats: Int,
    val tracks: List<StepGridTrack>,
)

/**
 * One track of a [StepGrid], by its [index] among the style's tracks.
 *
 * @param written The instrument as the file writes it, which names a track of one Campfire does not play.
 * @param name The track's own name as the file writes it (`rhythm` of `rhythm guitar:`), or null for none.
 * @param sameInstrumentBefore How many tracks before it play the same instrument ([sameInstrumentIndexOf]), which numbers
 *   a second one with no name of its own.
 * @param bars Each bar of the track's own pattern spread over the grid's resolution, or null for a track the grid cannot
 *   edit: one following the strum row, one of an instrument Campfire does not play, one whose steps do not divide
 *   into the grid's resolution, or one holding a step this version cannot read ([BackingStep.Unknown]). It is played as
 *   written all the same.
 */
internal data class StepGridTrack(
    val index: Int,
    val instrument: BackingInstrument?,
    val written: String,
    val name: String?,
    val sameInstrumentBefore: Int,
    val bars: List<List<BackingStep>>?,
) {
    /** The cells of the grid's bar [bar], the track's own pattern coming round as often as it fits. */
    fun cellsOf(bar: Int) = bars?.let { it[bar % it.size] }

    /** The cells of each of the grid's [gridBars] bars, the row the track is drawn as, or null where it is not editable. */
    fun rowOf(gridBars: Int) = bars?.let { own -> List(gridBars) { bar -> own[bar % own.size] } }
}

/**
 * The step counts a bar of [beats] beats of a [unit] note may be cut into, coarsest first: eighths, triplets, and
 * sixteenths of a quarter-note beat (in 6/8, eighths and sixteenths, nine being its triplet), those a whole number.
 */
internal fun gridResolutionsOf(beats: Int, unit: Int) = listOf(2, 3, 4).mapNotNull { perQuarter ->
    (beats * perQuarter * 4).takeIf { it % unit == 0 }?.div(unit)
}.ifEmpty { listOf(beats) }

/**
 * The one resolution [style] is drawn at: the coarsest of [gridResolutionsOf] that the most tracks divide into, so that
 * a finer track is never squeezed, and the grid is no finer than its tracks need.
 */
internal fun gridResolutionOf(style: BackingStyle): Int {
    val stepCounts = style.tracks.mapNotNull { (it.pattern as? BackingPattern.Steps)?.bars?.map { bar -> bar.size } }
    return gridResolutionsOf(style.beats, style.unit).maxWith(
        compareBy<Int> { steps -> stepCounts.count { counts -> counts.all { steps % it == 0 } } }.thenByDescending { it },
    )
}

/** [style] as the step grid draws it, see [StepGrid]. */
internal fun stepGridOf(style: BackingStyle): StepGrid {
    val steps = gridResolutionOf(style)
    val tracks = style.tracks.mapIndexed { index, track ->
        val instrument = track.kind
        val pattern = track.pattern as? BackingPattern.Steps
        StepGridTrack(
            index = index,
            instrument = instrument,
            written = track.instrument,
            name = track.name?.takeIf { it.isNotBlank() },
            sameInstrumentBefore = sameInstrumentIndexOf(style.tracks, index),
            bars = if (instrument == null || pattern == null || pattern.bars.any { bar -> bar.any { it is BackingStep.Unknown } }) {
                null
            } else {
                spreadBars(pattern.bars, steps, instrument.isDrum)
            },
        )
    }
    return StepGrid(
        steps = steps,
        bars = tracks.maxOfOrNull { it.bars?.size ?: 1 } ?: 1,
        beats = style.beats,
        tracks = tracks,
    )
}

/**
 * How many of [tracks] before the one at [index] play its instrument (the same written token, so that two tracks of one
 * Campfire does not play are told apart too): 0 for the first of its instrument.
 */
internal fun sameInstrumentIndexOf(tracks: List<BackingTrack>, index: Int): Int {
    val instrument = tracks.getOrNull(index)?.instrument ?: return 0
    return tracks.take(index).count { it.instrument == instrument }
}

/**
 * [bars] each spread over [steps] cells, or null where one does not divide into them. A step lasting several cells is
 * followed by holds on a melodic track, so it rings as long as it did, and by rests on the drums, whose hits ignore
 * how long they last. A pattern of no bar, silence, is one bar of rests.
 */
internal fun spreadBars(bars: List<List<BackingStep>>, steps: Int, isDrum: Boolean): List<List<BackingStep>>? {
    if (bars.isEmpty()) return listOf(List(steps) { BackingStep.Rest })
    val filler = if (isDrum) BackingStep.Rest else BackingStep.Hold
    return bars.map { bar ->
        if (steps % bar.size != 0) return null
        val factor = steps / bar.size
        bar.flatMap { step -> listOf(step) + List(factor - 1) { filler } }
    }
}

/**
 * What a cell's dropdown offers: on a drum a rest, a hit, and an accent; on another instrument a rest, the chord's roles
 * from the root to the octave, the whole chord struck, the chord held, and the sound before held on.
 */
internal fun stepChoicesOf(isDrum: Boolean) = if (isDrum) DRUM_CHOICES else MELODIC_CHOICES

/**
 * Which of [stepChoicesOf] [step] is, marked in its dropdown: an accent on a melodic track is the whole chord, which a
 * melodic step cannot accent; null for a step none of them is (a hold on a drum).
 */
internal fun stepChoiceOf(step: BackingStep, isDrum: Boolean): BackingStep? {
    val choice = if (!isDrum && step is BackingStep.Hit) BackingStep.Hit(isAccent = false) else step
    return choice.takeIf { it in stepChoicesOf(isDrum) }
}

/** What a tap makes of a drum's [step]: a rest where it strikes, else a hit, the common edit in one tap. */
internal fun drumStepTapped(step: BackingStep): BackingStep = if (step is BackingStep.Hit) BackingStep.Rest else BackingStep.Hit(isAccent = false)

private val DRUM_CHOICES = listOf(BackingStep.Rest, BackingStep.Hit(isAccent = false), BackingStep.Hit(isAccent = true))

private val MELODIC_CHOICES = listOf(BackingStep.Rest) + BackingRole.entries.map { BackingStep.Note(it) } +
    listOf(BackingStep.Hit(isAccent = false), BackingStep.Sustain, BackingStep.Hold)

/**
 * [style] with the cell [step] of the grid's bar [bar] of track [track] made what [change] makes of the step it holds
 * (a drum's tap toggling it, a dropdown's choice whatever it held), so that two quick taps on one cell read each other's
 * edit: that track written again at
 * [grid]'s resolution, its own number of bars kept, every other track as it was, so that its line is kept as written.
 * Unchanged where the track is not editable.
 */
internal fun BackingStyle.withCell(grid: StepGrid, track: Int, bar: Int, step: Int, change: (BackingStep) -> BackingStep): BackingStyle {
    val bars = grid.tracks.getOrNull(track)?.bars ?: return this
    val barIndex = bar % bars.size
    val edited = bars.mapIndexed { index, cells ->
        if (index != barIndex) cells else cells.mapIndexed { cell, old -> if (cell == step) change(old) else old }
    }
    return copy(tracks = tracks.mapIndexed { index, original -> if (index == track) original.copy(pattern = BackingPattern.Steps(edited)) else original })
}
