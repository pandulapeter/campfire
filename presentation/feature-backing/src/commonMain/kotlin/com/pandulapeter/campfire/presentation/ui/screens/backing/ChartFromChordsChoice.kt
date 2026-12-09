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
 * ([leftOut], by their index among the sung ones), the chords stepped to bars of their own ([bars]), and whether the chart
 * is written above the song ([isShown]) or as hidden grids the sections are sung over.
 */
internal data class ChartFromChordsChoice(
    val barsPerChord: Int = DEFAULT_BARS_PER_CHORD,
    val leftOut: Set<Int> = emptySet(),
    val bars: Map<ChordPlace, Int> = emptyMap(),
    val isShown: Boolean = false,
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
    fun chartOf(sections: List<SungSection>, labelOf: (index: Int) -> String?): List<NewGridSection> = sections.indices.mapNotNull { index ->
        if (index in leftOut) null else sectionOf(sections, index, labelOf)
    }

    /**
     * The kept [sections] by their chord sequence (their chords in order, line breaks aside), each sequence the indices of
     * its sections in the order they are sung: the sections a hidden chart sings over one grid.
     */
    fun sequencesOf(sections: List<SungSection>): List<List<Int>> =
        sections.indices.filter { it !in leftOut }.groupBy { sections[it].lines.flatten() }.values.toList()

    /**
     * For each kept section of [sections] that shares the chords of one sung before it, the index of that first one: whose
     * bars it is sung over in a hidden chart, its own steppers then counting for nothing.
     */
    fun sharedWithOf(sections: List<SungSection>): Map<Int, Int> =
        sequencesOf(sections).flatMap { sequence -> sequence.drop(1).map { it to sequence.first() } }.toMap()

    /**
     * The hidden chart Create writes of [sections]: a grid for each chord sequence ([sequencesOf]), charted from its first
     * section with that section's bars and labelled by [labelOf] its index, with the indices of the sections sung over it.
     */
    fun hiddenChartOf(sections: List<SungSection>, labelOf: (index: Int) -> String?): List<Pair<NewGridSection, List<Int>>> =
        sequencesOf(sections).map { sequence -> sectionOf(sections, sequence.first(), labelOf) to sequence }

    private fun sectionOf(sections: List<SungSection>, index: Int, labelOf: (index: Int) -> String?): NewGridSection {
        val lines = sections[index].lines.mapIndexed { line, chords ->
            chords.mapIndexed { chord, name -> ChartChord(name = name, bars = barsOf(ChordPlace(index, line, chord))) }
        }
        return ChordProChartFromChords.sectionOf(labelOf(index), lines)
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
