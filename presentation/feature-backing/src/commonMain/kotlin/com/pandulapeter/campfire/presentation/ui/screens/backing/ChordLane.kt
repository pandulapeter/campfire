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

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProGridWriter
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.grid.GridLaneBar
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading

/**
 * The draft's chord lane, a chart of its sections (its grids, as `ChordProGridSections` reads and edits them), and the
 * bars in the order they are heard, every section after the one before, by which the bar the loop plays is found among
 * the written ones. A bar is named by its index among [bars], every section's bars one after another.
 */
@Immutable
internal data class ChordLane(
    val sections: List<GridSection>,
    private val heard: List<HeardBar>,
) {

    /** Every section's written bars, one after another. */
    val bars: List<GridLaneBar> = sections.flatMap { it.bars }

    private val sectionOfBar: List<Int> = sections.flatMapIndexed { index, section -> List(section.bars.size) { index } }

    /** The index among [sections] of the section the bar at [index] is in. */
    fun sectionOf(index: Int): Int? = sectionOfBar.getOrNull(index)

    /** The index among [bars] of the first bar of the section at [section]. */
    fun firstBarOf(section: Int): Int = sections.take(section).sumOf { it.bars.size }

    /**
     * The index among [bars] of the bar heard at the loop's bar [loopBar]: the arranger plays the heard bars round from
     * the loop's first, and a bar a `%` or a `%%` plays again is the sign's, so the sign's bar is lit. Null where nothing
     * is heard.
     */
    fun litBarOf(loopBar: Int): Int? {
        if (heard.isEmpty()) return null
        val played = heard[loopBar.mod(heard.size)]
        val section = sections.indexOfFirst { it.environment == played.environment }.takeIf { it >= 0 } ?: return null
        val index = sections[section].bars.indexOfFirst { it.line == played.line && it.bar == played.bar }.takeIf { it >= 0 } ?: return null
        return firstBarOf(section) + index
    }

    /**
     * The pass of its section the loop's bar [loopBar] is heard on (1 for the first), where that section plays more than
     * once by its passes ([GridSection.passes]); null otherwise, a section writing repeats of its own included.
     */
    fun litPassOf(loopBar: Int): Int? {
        if (heard.isEmpty()) return null
        val at = loopBar.mod(heard.size)
        val environment = heard[at].environment
        val section = sections.firstOrNull { it.environment == environment }?.takeIf { (it.passes ?: 1) > 1 } ?: return null
        var start = at
        while (start > 0 && heard[start - 1].environment == environment) start--
        return (at - start) / section.bars.size.coerceAtLeast(1) + 1
    }

    /** The text with the bar at [index] holding [cells], an edit of the bar's own. */
    fun withBar(text: String, index: Int, cells: List<List<String>>) =
        edit(index, text) { environment, bar -> ChordProGridWriter.withBar(text, environment, bar.line, bar.bar, cells) }

    /** The text with a copy of the bar at [index] after it, its cells as they are written. */
    fun withBarRepeated(text: String, index: Int) =
        edit(index, text) { environment, bar -> ChordProGridWriter.withBarAdded(text, environment, bar.line, bar.bar + 1, bar.cells) }

    /**
     * The text with a bar added after the last of the section at [section], holding the chord the section ends on (or the
     * one sounding before it): a new bar goes on with what was playing, rather than as a silence nobody asked for.
     */
    fun withBarAdded(text: String, section: Int = sections.lastIndex): String {
        val environment = sections.getOrNull(section)?.environment ?: return text
        val end = firstBarOf(section) + sections[section].bars.size
        val cells = listOf(listOfNotNull(chordBefore(bars, end, 0)))
        return ChordProGridSections.withBarAppended(text, environment, cells)
    }

    /**
     * The text without the bar at [index], and without its section where it was the section's last bar: a section is its
     * bars. The lane's last bar stays.
     */
    fun withBarRemoved(text: String, index: Int): String {
        val section = sectionOf(index) ?: return text
        if (sections[section].bars.size == 1) return withSectionRemoved(text, section)
        return edit(index, text) { environment, bar -> ChordProGridWriter.withBarRemoved(text, environment, bar.line, bar.bar) }
    }

    /** The text with the section at [section] named [label], or named nothing where that is null. */
    fun withLabel(text: String, section: Int, label: String?) =
        sections.getOrNull(section)?.let { ChordProGridSections.withLabel(text, it.environment, label) } ?: text

    /** The text with the section at [section] played [passes] times, where its repeats are not its own. */
    fun withPasses(text: String, section: Int, passes: Int) =
        sections.getOrNull(section)?.let { ChordProGridSections.withPasses(text, it.environment, passes) } ?: text

    /**
     * The text with a section named [label] after the last, of [NEW_SECTION_BARS] bars each holding the chord the lane
     * ends on, so it starts from what was playing and every bar is there to be picked for.
     */
    fun withSectionAdded(text: String, label: String?): String {
        val chord = chordBefore(bars, bars.size, 0)
        return ChordProGridSections.withSectionAdded(text, after = null, label = label, bars = List(NEW_SECTION_BARS) { listOf(listOfNotNull(chord)) })
    }

    /** The text with a copy of the section at [section] right after it. */
    fun withSectionDuplicated(text: String, section: Int) =
        sections.getOrNull(section)?.let { ChordProGridSections.withSectionDuplicated(text, it.environment) } ?: text

    /**
     * The text with the section at [section] moved [offset] places on the lane, the ones it passes each one place back. A
     * grid the lane does not show (a strum row alone) is passed over with them, so a move always lands on the lane's place.
     */
    fun withSectionMoved(text: String, section: Int, offset: Int): String {
        val from = sections.getOrNull(section) ?: return text
        val to = sections.getOrNull(section + offset) ?: return text
        return ChordProGridSections.withSectionMoved(text, from.environment, to.environment - from.environment)
    }

    /** The text without the section at [section]; the writer keeps the last one. */
    fun withSectionRemoved(text: String, section: Int) =
        sections.getOrNull(section)?.let { ChordProGridSections.withSectionRemoved(text, it.environment) } ?: text

    private fun edit(index: Int, text: String, write: (environment: Int, bar: GridLaneBar) -> String): String {
        val bar = bars.getOrNull(index) ?: return text
        val section = sectionOf(index) ?: return text
        return write(sections[section].environment, bar)
    }
}

/** A bar as it is heard, named by its grid, its line, and its index there, as the written bars name theirs. */
@Immutable
internal data class HeardBar(val environment: Int, val line: Int, val bar: Int)

/** How many bars a section added on the lane starts with: a row of a chart. */
private const val NEW_SECTION_BARS = ChordProGridSections.ROW_BARS

/**
 * The chord lane of [text]'s grids, or null where it has none. A grid where no chord sounds is a section of the lane like
 * any other, played with its drums and lit as it plays.
 */
internal fun chordLaneOf(text: String): ChordLane? = chordLaneOf(BackingDraftReading(text))

/** [chordLaneOf] the text [reading] has read, its grids taken from the reading's one parse. */
internal fun chordLaneOf(reading: BackingDraftReading): ChordLane? {
    val sections = ChordProGridSections.sectionsOf(reading.text).filter { it.bars.isNotEmpty() }.takeIf { it.isNotEmpty() } ?: return null
    val heard = ChordProGrids.gridsOf(reading.song).flatMap { grid -> grid.bars.map { HeardBar(grid.environment, it.line, it.bar) } }
    return ChordLane(sections = sections, heard = heard)
}
