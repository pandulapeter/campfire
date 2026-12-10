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

import com.pandulapeter.campfire.chordpro.grid.ChartChord
import com.pandulapeter.campfire.chordpro.grid.ChordProChartFromChords
import com.pandulapeter.campfire.chordpro.grid.NewGridSection
import com.pandulapeter.campfire.chordpro.grid.SungSection
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * What the Chart from chords sheet has been told: the beats every chord starts at ([beatsPerChord]), the sections left out
 * ([leftOut], by their index among the sung ones), the chords stepped to lengths of their own ([beats]), and whether the
 * chart is written above the song ([isShown]) or as hidden grids the sections are sung over. Lengths are counted in the
 * beats of a bar of [beatsPerBar] ([beatsPerBarOf]), so that a chord may last less than a bar: a beat, half a bar, or
 * any beats short of one, then whole bars ([lengths]).
 */
internal data class ChartFromChordsChoice(
    val beatsPerBar: Int,
    val beatsPerChord: Int = DEFAULT_BARS_PER_CHORD * beatsPerBar,
    val leftOut: Set<Int> = emptySet(),
    val beats: Map<ChordPlace, Int> = emptyMap(),
    val isShown: Boolean = false,
) {

    /** Where a chord stands in the sheet: its section's index among the sung ones, its line's, and its own on the line. */
    data class ChordPlace(val section: Int, val line: Int, val chord: Int)

    /** The lengths a chord's stepper goes through, in beats: each beat short of a bar, then each bar up to [MAX_BARS]. */
    val lengths: List<Int> = (1 until beatsPerBar) + (1..MAX_BARS).map { it * beatsPerBar }

    /**
     * The lengths every chord can start at, in beats: a beat where a bar holds more than one, half a bar where that is
     * longer than a beat, then 1, 2, and 4 bars. A bar of three beats has no half, so 3/4 offers a beat; 6/8, felt in two, offers half a bar.
     */
    val beatsPerChordChoices: List<Int> =
        listOfNotNull(1.takeIf { beatsPerBar > 1 }, (beatsPerBar / 2).takeIf { beatsPerBar > 2 && beatsPerBar % 2 == 0 }) +
            STARTING_BARS.map { it * beatsPerBar }

    /** The beats the chord at [place] lasts. */
    fun beatsOf(place: ChordPlace) = beats[place] ?: beatsPerChord

    /** Every chord at [beatsPerChord] beats, each stepper starting there again. */
    fun withBeatsPerChord(beatsPerChord: Int) = copy(beatsPerChord = beatsPerChord, beats = emptyMap())

    /** The chord at [place] lasting [steps] of [lengths] more (fewer, where negative) than it does, held to them. */
    fun withStepped(place: ChordPlace, steps: Int): ChartFromChordsChoice {
        val index = lengths.indexOfFirst { it >= beatsOf(place) }.takeIf { it >= 0 } ?: lengths.lastIndex
        return copy(beats = beats + (place to lengths[(index + steps).coerceIn(lengths.indices)]))
    }

    /** Whether the chord at [place] can be stepped shorter. */
    fun canShorten(place: ChordPlace) = beatsOf(place) > lengths.first()

    /** Whether the chord at [place] can be stepped longer. */
    fun canLengthen(place: ChordPlace) = beatsOf(place) < lengths.last()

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
            chords.mapIndexed { chord, name -> ChartChord(name = name, beats = beatsOf(ChordPlace(index, line, chord))) }
        }
        return ChordProChartFromChords.sectionOf(labelOf(index), lines, beatsPerBar)
    }

    companion object {

        /** The bars every chord can start at, besides those shorter than a bar. */
        private val STARTING_BARS = listOf(1, 2, 4)

        /** A lyric line is most often two or four bars of one or two chords. */
        const val DEFAULT_BARS_PER_CHORD = 2

        /** The most bars a chord's stepper goes to. */
        const val MAX_BARS = 8

        /**
         * The beats a chord's length is counted in for a bar of [timeSignature]: its beats, but a compound meter's groups of
         * three (6/8 is two beats, 12/8 four), so that half a bar of 6/8 is a dotted quarter, never three eighths of
         * the six counted alone.
         */
        fun beatsPerBarOf(timeSignature: TimeSignature) = if (timeSignature.isCompound) timeSignature.beats / 3 else timeSignature.beats
    }
}
