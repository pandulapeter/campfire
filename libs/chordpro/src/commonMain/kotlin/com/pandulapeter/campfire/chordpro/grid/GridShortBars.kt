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

/** Which heard bars last fewer beats than their meter's: what the backing's engine and a song's length both count by. */
public object GridShortBars {

    /**
     * The bars of [heard] (a loop's bars, in order) that last fewer than their own signature's beats ([beats], each bar's),
     * by their index in the loop, each with its beats (`Accompaniment.shortBars`).
     *
     * A grid's cells divide its bar evenly (`grid/CLAUDE.md`), so `| C G |` in 4/4 is two beats of each. A chart counted a
     * cell to the beat is the exception: where most of a song's bars hold as many cells as their meter has beats
     * (`| C . . . |` in 4/4), a bar holding fewer cells, one of them a beat held on (`| G . |`, a chord lasting more than one
     * cell), is that many beats, the way such a chart writes a bar of 2/4 in a song of 4/4 without a `{time}`. A bar of fewer
     * cells that holds nothing on (`| C G |`, `| G |`) still lasts a whole bar, so a chart that halves its bars that way plays
     * as it always has. A tab's bar ([GridPlayedBar.isTab]) counts its columns' steps, never beats: it neither votes nor is
     * ever short. A bar naming its beats (a tune's pickup or last bar, [GridPlayedBar.beats]) is that short, and does not vote.
     */
    public fun of(heard: List<GridPlayedBar>, beats: List<Int>): Map<Int, Int> {
        val named = heard.indices.mapNotNull { index -> heard[index].beats?.takeIf { it in 1 until beats[index] }?.let { index to it } }.toMap()
        val counted = heard.indices.filter { !heard[it].isTab && heard[it].beats == null }
        // How many cells a bar holds past its meter's beats, most often: none in a chart counted a cell to the beat.
        val commonExcess = counted.groupingBy { heard[it].cells - beats[it] }.eachCount().maxByOrNull { it.value }?.key
        if (commonExcess != 0) return named
        return named + counted.map { IndexedValue(it, heard[it]) }
            .filter { (index, bar) -> bar.cells in 1 until beats[index] && bar.chords.any { it.cells > 1.0 + EPSILON } }
            .associate { (index, bar) -> index to bar.cells }
    }

    private const val EPSILON = 1e-9
}
