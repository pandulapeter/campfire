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

import com.pandulapeter.campfire.chordpro.grid.ChartChord
import com.pandulapeter.campfire.chordpro.grid.ChordProChartFromChords
import com.pandulapeter.campfire.chordpro.grid.NewGridSection
import com.pandulapeter.campfire.chordpro.grid.SungSection

/**
 * What the Chart from chords sheet has been told: the bars every chord starts at ([barsPerChord]), the sections left out
 * ([leftOut], by their index among the sung ones), and the chords stepped to bars of their own ([bars]).
 */
internal data class ChartFromChordsChoice(
    val barsPerChord: Int = DEFAULT_BARS_PER_CHORD,
    val leftOut: Set<Int> = emptySet(),
    val bars: Map<ChordPlace, Int> = emptyMap(),
) {

    /** Where a chord stands in the sheet: its section's index among the sung ones, its line's, and its own on the line. */
    data class ChordPlace(val section: Int, val line: Int, val chord: Int)

    /** The bars the chord at [place] lasts. */
    fun barsOf(place: ChordPlace) = bars[place] ?: barsPerChord

    /** Every chord at [barsPerChord] bars, each stepper starting there again. */
    fun withBarsPerChord(barsPerChord: Int) = copy(barsPerChord = barsPerChord, bars = emptyMap())

    /** The chord at [place] lasting [bars] bars, held to [BAR_RANGE]. */
    fun withBars(place: ChordPlace, bars: Int) = copy(bars = this.bars + (place to bars.coerceIn(BAR_RANGE)))

    /** The section [index] kept in the chart where [isIncluded], else left out. */
    fun withSection(index: Int, isIncluded: Boolean) = copy(leftOut = if (isIncluded) leftOut - index else leftOut + index)

    /** The chart Create writes of [sections], each one kept labelled by [labelOf] its index, in the order they are sung. */
    fun chartOf(sections: List<SungSection>, labelOf: (index: Int) -> String?): List<NewGridSection> = sections.mapIndexedNotNull { index, section ->
        if (index in leftOut) return@mapIndexedNotNull null
        val lines = section.lines.mapIndexed { line, chords ->
            chords.mapIndexed { chord, name -> ChartChord(name = name, bars = barsOf(ChordPlace(index, line, chord))) }
        }
        ChordProChartFromChords.sectionOf(labelOf(index), lines)
    }

    companion object {

        /** The choices of bars per chord the sheet offers. */
        val BARS_PER_CHORD = listOf(1, 2, 4)

        /** A lyric line is most often two or four bars of one or two chords. */
        const val DEFAULT_BARS_PER_CHORD = 2

        /** The bars a chord's stepper goes between. */
        val BAR_RANGE = 1..8
    }
}
