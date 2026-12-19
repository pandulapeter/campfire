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
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack

/**
 * A style as the step grid draws it: every track at one resolution, [steps] cells a bar, its [bars] one after another in
 * one row, as many as every track's pattern comes round whole in ([gridBarsOf]).
 *
 * @param beats The beats of a bar, which the cells are grouped by.
 * @param resolutions What the steps per beat offers ([stepResolutionsOf]), empty where the meter allows one only.
 *
 * Immutable: its lists are never changed once [stepGridOf] built them, so a row whose track an edit left equal skips.
 */
@Immutable
internal data class StepGrid(
    val steps: Int,
    val bars: Int,
    val beats: Int,
    val tracks: List<StepGridTrack>,
    val resolutions: List<StepResolution>,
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
 *   into the grid's resolution, one holding a step this version cannot read or plays only in part ([BackingStep.isEditable]), or any of a style
 *   this version cannot read ([BackingStyle.needsNewerVersion]). It is played as written all the same, but for such a
 *   style, which plays as the automatic one. A fill's is its one bar, drawn under every bar.
 * @param isFill Whether the track is a fill ([BackingTrack.isFill]): [instrument] and [written] are then the instrument it
 *   plays, and [name] the name of the track it fills in for, which its head names.
 * @param isFilled Whether one of the style's fills plays in place of the track in a bar that plays the fills, where its
 *   row is then not lit.
 * @param fitsGrid Whether the grid's length holds the track's pattern a whole number of times, so that every column of
 *   its row is the bar the track plays there: false only in a grid cut short ([gridBarsOf]), where the row lights and
 *   edits its pattern's own bar rather than the column's.
 *
 * Immutable: its bars are never changed once [stepGridOf] built them, so an edit that left it equal skips its row.
 */
@Immutable
internal data class StepGridTrack(
    val index: Int,
    val instrument: BackingInstrument?,
    val written: String,
    val name: String?,
    val sameInstrumentBefore: Int,
    val bars: List<List<BackingStep>>?,
    val isFill: Boolean = false,
    val isFilled: Boolean = false,
    val fitsGrid: Boolean = true,
) {
    /** The cells of the grid's bar [bar], the track's own pattern coming round as often as it fits. */
    fun cellsOf(bar: Int) = bars?.let { it[bar % it.size] }

    /**
     * The cells of each of the grid's [gridBars] bars, the row the track is drawn as, or null where it is not editable.
     * Every row is as long as the grid: they scroll together, and a shorter one would cut the others short. A fill's one
     * bar is in each, since any bar of the pattern may be the one playing it.
     */
    fun rowOf(gridBars: Int) = bars?.let { own -> List(gridBars) { bar -> own[bar % own.size] } }
}

/** [style] as the step grid draws it, see [StepGrid]. */
internal fun stepGridOf(style: BackingStyle): StepGrid {
    val steps = style.resolution()
    val tracks = style.tracks.mapIndexed { index, track ->
        val instrument = track.kind
        val pattern = track.pattern as? BackingPattern.Steps
        StepGridTrack(
            index = index,
            instrument = instrument,
            written = track.instrument,
            name = track.name?.takeIf { it.isNotBlank() },
            sameInstrumentBefore = if (track.isFill) 0 else sameInstrumentIndexOf(style.tracks, index),
            bars = if (style.needsNewerVersion || instrument == null || pattern == null || pattern.bars.any { bar -> bar.any { !it.isEditable } }) {
                null
            } else {
                spreadBars(if (track.isFill) pattern.bars.take(1) else pattern.bars, steps, instrument.isDrum)
            },
            isFill = track.isFill,
            isFilled = !track.isFill && style.tracks.any { it.fills(track) },
        )
    }
    val bars = gridBarsOf(tracks.map { it.bars?.size ?: 1 })
    return StepGrid(
        steps = steps,
        bars = bars,
        beats = style.beats,
        tracks = tracks.map { track -> if (bars % (track.bars?.size ?: 1) == 0) track else track.copy(fitsGrid = false) },
        resolutions = stepResolutionsOf(style),
    )
}

/**
 * How many bars the grid spans for tracks whose patterns are [lengths] bars long: their least common multiple, as the
 * arranger loops each track by its own length (`A B` beside `A B C` plays six bars before both start again), so that the
 * column lit is the bar every row plays and an edit of a repeated bar writes the track out without changing how it
 * loops. Past [MAX_GRID_BARS], whose cells would all be drawn, it is the longest pattern's length, the rows that do not
 * fit it lighting and editing their own bars ([StepGridTrack.fitsGrid]).
 */
internal fun gridBarsOf(lengths: List<Int>): Int {
    val longest = lengths.maxOrNull() ?: return 1
    return lengths.fold(1) { multiple, length ->
        (multiple / greatestCommonDivisorOf(multiple, length) * length).also { if (it > MAX_GRID_BARS) return longest }
    }
}

private tailrec fun greatestCommonDivisorOf(a: Int, b: Int): Int = if (b == 0) a else greatestCommonDivisorOf(b, a % b)

/**
 * The most bars a grid spans to make its tracks' patterns come round whole: a pattern of three or six bars beside one
 * of sixteen still fits, at three times the cells the pattern length stepper alone makes.
 */
internal const val MAX_GRID_BARS = 3 * MAX_STEPPED_PATTERN_BARS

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
 * What a cell's dropdown and the value strip offer on [instrument]: on a drum a rest, a hit, and an accent; on another
 * instrument a rest, the chord's roles from the root to the octave in a scale's order (`R 2 3 4 5 6 7 8`), the whole chord struck, the chord held, and the sound before held on, a
 * strummed one ([STRUMMED]) with an upstroke and a muted stroke after the chord struck, so that a strum's direction is
 * written in steps (D-DU-UDU).
 */
fun stepChoicesOf(instrument: BackingInstrument?) = when {
    instrument?.isDrum == true -> DRUM_CHOICES
    instrument.isStrummed -> STRUMMED_CHOICES
    else -> MELODIC_CHOICES
}

/**
 * Which of [stepChoicesOf] [step] is, marked in its dropdown: an accent on a melodic track is the whole chord, which a
 * melodic step cannot accent; null for a step none of them is (a hold on a drum).
 */
internal fun stepChoiceOf(step: BackingStep, instrument: BackingInstrument?): BackingStep? {
    val choice = if (instrument?.isDrum != true && step is BackingStep.Hit) BackingStep.Hit(isAccent = false) else step
    return choice.takeIf { it in stepChoicesOf(instrument) }
}

private val DRUM_CHOICES = listOf(BackingStep.Rest, BackingStep.Hit(isAccent = false), BackingStep.Hit(isAccent = true))

private val MELODIC_CHOICES = listOf(BackingStep.Rest) + BackingRole.entries.map { BackingStep.Note(it) } +
    listOf(BackingStep.Hit(isAccent = false), BackingStep.Sustain, BackingStep.Hold)

private val STRUMMED_CHOICES = MELODIC_CHOICES.flatMap { choice ->
    if (choice is BackingStep.Hit) listOf(choice, BackingStep.Upstroke, BackingStep.MutedStroke) else listOf(choice)
}

/** Whether a player strums the instrument, so that its cells offer an upstroke and a muted stroke and draw strokes as arrows. */
internal val BackingInstrument?.isStrummed get() = this in STRUMMED

private val STRUMMED = setOf(BackingInstrument.GUITAR, BackingInstrument.UKULELE, BackingInstrument.MANDOLIN, BackingInstrument.BANJO)

/**
 * [style] with the cell [step] of the grid's bar [bar] of track [track] made what [change] makes of the step it holds
 * (a tap stamping the track's current value, a list's choice whatever it held), so that two quick taps on one cell read
 * each other's edit: that track written again at [grid]'s resolution, every other track as it was, so that its line is
 * kept as written. A bar the track has keeps its own number of bars; a bar past them, drawn as its pattern coming round,
 * first writes the track out as long as the grid, so that only the bar touched differs, the track looping as before
 * since the grid holds its pattern whole. Where it does not ([StepGridTrack.fitsGrid]), a repeated bar edits the
 * pattern's own bar, as written out the track would loop differently. Unchanged where the track is not editable.
 */
internal fun BackingStyle.withCell(grid: StepGrid, track: Int, bar: Int, step: Int, change: (BackingStep) -> BackingStep): BackingStyle {
    val bars = grid.tracks.getOrNull(track)?.bars ?: return this
    // A fill is one bar, whatever the grid's length.
    val isRepeat = bar >= bars.size && !grid.tracks[track].isFill && grid.tracks[track].fitsGrid
    val written = if (isRepeat) List(grid.bars) { bars[it % bars.size] } else bars
    val barIndex = bar % written.size
    val edited = written.mapIndexed { index, cells ->
        if (index != barIndex) cells else cells.mapIndexed { cell, old -> if (cell == step) change(old) else old }
    }
    return copy(tracks = tracks.mapIndexed { index, original -> if (index == track) original.copy(pattern = BackingPattern.Steps(edited)) else original })
}
