/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.GridStroke

/**
 * One bar of a grid as it is heard, see [ChordProGridPlayback]: its [chords] in order, whose cells add up to [cells],
 * and the [strokes] of the strum row written under it, or null where none is.
 *
 * A bar always lasts one bar of the song's time signature, however many cells it is written with, and its cells divide
 * it evenly: `| C G |` in 4/4 is two beats of each, `| C . . G |` three and one, and two cells in 6/8 are two dotted
 * quarters. This module knows no meter, so a cell's length is the caller's: one bar's length over [cells]. [chordSpans]
 * and [strokeSpans] give the same answer as fractions of the bar, which is all a caller needs to place them.
 */
public data class GridPlayedBar(
    val chords: List<GridPlayedChord>,
    val cells: Int,
    val strokes: List<GridPlayedStroke>?,
    /**
     * Where the bar is written, for lighting it while it is heard: the index of its line among the lines the playback
     * was read from (strum rows counted), and of the bar in that line. A bar a `%` or a `%%` plays again is the sign's.
     */
    val line: Int,
    val bar: Int,
    /**
     * Whether it is a tab's ([com.pandulapeter.campfire.chordpro.tabs.TabPlayedBar.chords]): its cells are the steps its
     * columns are read in, never a count of beats, so it always lasts a whole bar.
     */
    val isTab: Boolean = false,
    /**
     * The beats it lasts where it is heard shorter than its meter whatever its cells (a tune's pickup or short last bar,
     * [PlayableTune]), its [cells] then being those beats; null where its cells and its meter decide.
     */
    val beats: Int? = null,
    /** Whether it is a pickup: its beats are the end of a bar, not its start ([beats]). */
    val isPickup: Boolean = false,
    /** Its own meter and tempo where a tune changes either inside it, null where it is heard in its play's. */
    val timing: GridBarTiming? = null,
) {

    /** Where each of [chords] starts and how long it lasts, as fractions of the bar, in the same order. */
    val chordSpans: List<GridBarSpan>
        get() {
            var start = 0.0
            return chords.map { chord -> GridBarSpan(start = start / cells, length = chord.cells / cells).also { start += chord.cells } }
        }

    /** Where each of [strokes] is struck and how long its part of its cell is, as fractions of the bar, in the same order. */
    val strokeSpans: List<GridBarSpan>?
        get() = strokes?.map { GridBarSpan(start = it.cell / cells, length = it.cells / cells) }

    /** This bar with its chords moved by [semitones], their names only: a chord is heard for as long as it was. */
    internal fun withChordsMovedBy(semitones: Int): GridPlayedBar = if (semitones == 0) {
        this
    } else {
        copy(chords = chords.map { chord -> chord.copy(name = chord.name?.let { ChordProTransposer.transposeChord(it, semitones, preferFlats = false) }) })
    }
}

/**
 * A chord heard for [cells] of its bar, which a cell of several chords (`C~G`) splits evenly, so it need not be whole.
 * [name] is as the song the grid was read from writes it, or null where nothing sounds: before the grid's first chord,
 * and for a no chord (`N.C.`).
 */
public data class GridPlayedChord(val name: String?, val cells: Double)

/**
 * A stroke of a strum row, [cell] cells into its bar, lasting [cells]: its share of the cell it is written in, which
 * several strokes (`d~u`) split evenly.
 */
public data class GridPlayedStroke(val cell: Double, val stroke: GridStroke, val cells: Double)

/** A part of a bar: where it [start]s and how long it lasts ([length]), both as fractions of the bar, from 0 to 1. */
public data class GridBarSpan(val start: Double, val length: Double)
