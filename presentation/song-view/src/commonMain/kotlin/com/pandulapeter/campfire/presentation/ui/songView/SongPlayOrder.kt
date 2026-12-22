/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPlays
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * Which lines of a page's sections (by their index: [gridLineSections] where each grid line is drawn, [sungLineSections]
 * where each line sung over a grid is) the song's backing has played, so the page can dim them: a line is played once
 * the loop is past its last bar ([heard], in the order the loop hears them), so a part played again later (a chorus
 * recalled and sung again) is not played while it is still ahead. A line of a grid that repeats is played in each pass
 * too, while a later line of its grid is heard, until the repeat jumps back to it ([isGridLinePlayed]). A grid line is
 * heard only at its first place (on song details [gridLinePlacesOf]; the song editor's Visual pane names its parts' own), and a line
 * sung over a grid at the place of its play ([sungLinePlacesOf], the n-th place its n-th play). A tab or an ABC tune
 * played at its place ([tabSections], [tuneSections], by their environments: the section first drawing it) is played
 * once the loop is past its last bar there, as a grid line is, so its section is not dimmed while it is still heard;
 * what the backing plays nowhere (plain lyrics, a tab its file leaves out, a recalled grid) is never played by itself,
 * but a section of nothing else is skipped, and so played with the section before it ([isSectionPlayed]). A change of
 * tempo or time signature is played with the last section it is in force for instead ([timingStretchEnds], each change's
 * section to that one), so its line is not dimmed while the song is played by it.
 */
internal class SongPlayOrder(
    private val gridLineSections: Map<GridLineKey, Int>,
    private val sungLineSections: Map<SungLine, List<Int>>,
    private val heard: List<SongHeardBar>,
    tabSections: Map<Int, Int>,
    tuneSections: Map<Int, Int>,
    private val timingStretchEnds: Map<Int, Int> = emptyMap(),
) {
    /**
     * The order of the song as a page lays it out, its sections by their index: each grid line in the section it is first
     * drawn in, each sung line in every section that draws it, in order, and each tab and tune in the section it is first
     * drawn in, a tune found by its text among [tuneTexts] (`SongBackingPlays.tuneTexts`).
     */
    constructor(sections: List<RenderSection>, heard: List<SongHeardBar>, tuneTexts: Map<String, SongBackingPlays.TuneText> = emptyMap()) : this(
        gridLineSections = gridLinePlacesOf(sections).mapValues { it.value.section },
        sungLineSections = sungLinePlacesOf(sections).mapValues { (_, places) -> places.map { it.section } },
        heard = heard,
        tabSections = tabRunPlacesOf(sections).systems.entries.groupBy({ it.key.environment }, { it.value.section }).mapValues { it.value.min() },
        tuneSections = tuneSectionsOf(sections, tuneTexts),
        timingStretchEnds = timingStretchEndsOf(sections),
    )

    private val lastOfGridLine = heard.withIndex().filter { it.value.isGridAtPlace }
        .associate { (index, bar) -> GridLineKey(bar.environment, bar.line) to index }
    private val sungPlays: Map<Pair<Int, Int>, IntRange> = heard.withIndex()
        .mapNotNull { (index, bar) -> bar.sung?.let { (it to bar.occurrence) to index } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, indices) -> indices.min()..indices.max() }
    private val lastOfTab = heard.withIndex().filter { it.value.isTab && it.value.sung == null }.associate { (index, bar) -> bar.environment to index }
    private val lastOfTune = heard.withIndex().filter { it.value.isTune && it.value.sung == null }.associate { (index, bar) -> bar.environment to index }
    private val sectionLines: Map<Int, List<PlayedLine>> = buildMap<Int, MutableList<PlayedLine>> {
        gridLineSections.forEach { (key, section) -> if (key in lastOfGridLine) getOrPut(section) { mutableListOf() } += PlayedLine.Grid(key) }
        tabSections.forEach { (environment, section) -> lastOfTab[environment]?.let { getOrPut(section) { mutableListOf() } += PlayedLine.Run(it) } }
        tuneSections.forEach { (environment, section) -> lastOfTune[environment]?.let { getOrPut(section) { mutableListOf() } += PlayedLine.Run(it) } }
        sungLineSections.forEach { (line, places) ->
            places.forEach { section -> if (playOf(line, section) != null) getOrPut(section) { mutableListOf() } += PlayedLine.Sung(line) }
        }
    }

    /**
     * Where the page has played to while the loop's bar [accompanimentBar] is heard ([indexOf]), or null while the tab
     * [heardTab] loops alone ([TabHeard.isAlone]): its loop counts bars of its own, none of the song's order, so nothing
     * is dimmed by them.
     */
    fun playedTo(accompanimentBar: Int?, heardTab: TabHeard?): Int? = if (heardTab?.isAlone == true) null else indexOf(accompanimentBar)

    /** The loop's bar [accompanimentBar] (`MetronomeBeat.accompanimentBar`) as an index of the bars heard, or null for none. */
    fun indexOf(accompanimentBar: Int?): Int? = accompanimentBar?.takeIf { heard.isNotEmpty() }?.mod(heard.size)

    /**
     * Whether the grid line [key] drawn in [section] has been played when the bar of index [at] is heard: its last bar
     * over, or, with a pass of a repeat still to play it again, a later line of its grid heard in this one. The repeat
     * jumping back brings it back, with the lines after it, as it does the bars within a line ([playedDimmingOf]).
     */
    fun isGridLinePlayed(section: Int, key: GridLineKey, at: Int): Boolean {
        val last = lastOfGridLine[key]?.takeIf { gridLineSections[key] == section } ?: return false
        return last < at || heard[at].let { it.isGridAtPlace && it.environment == key.environment && it.line > key.line }
    }

    /**
     * Whether [line] drawn in [section] has been sung when the bar of index [at] is heard, with [sung] what is heard in it:
     * its play over, or, while its play is heard, a line before the one followed, and every line of it once another play is
     * sung over its last bars (the next section's pickups, or the words it opens with), so that none comes back then.
     */
    fun isSungLinePlayed(section: Int, line: SungLine, at: Int, sung: SungHeard?): Boolean {
        val play = playOf(line, section) ?: return false
        return when {
            play.second.last < at -> true
            at in play.second -> sung != null && (sung.sung != line.ordinal || sung.occurrence != play.first || line.line < sung.line)
            else -> false
        }
    }

    /**
     * Whether every line of [section] the backing plays has been played. A section of none is skipped by the backing, so
     * it is played the moment the loop passes it: once the nearest section before it that the backing plays is, and from
     * the first bar heard where there is none; a change of tempo or time signature only once the last section played by
     * it is.
     */
    fun isSectionPlayed(section: Int, at: Int, sung: SungHeard?): Boolean {
        val lines = sectionLines[section]
            ?: return timingStretchEnds[section]?.let { isSectionPlayed(it, at, sung) }
            ?: return (section - 1 downTo 0).firstOrNull { it in sectionLines }?.let { isSectionPlayed(it, at, sung) } != false
        return lines.all { line ->
            when (line) {
                is PlayedLine.Grid -> isGridLinePlayed(section, line.key, at)
                is PlayedLine.Sung -> isSungLinePlayed(section, line.line, at, sung)
                is PlayedLine.Run -> line.lastBar < at
            }
        }
    }

    /**
     * The section drawing [line] in the [occurrence]-th play of its lyric section, the only one its light is on: a recalled
     * chorus's own, or, where the page draws no such recall (the Visual pane draws a section once), the first drawing it.
     * Null where none draws it.
     */
    fun sectionOfSungLine(line: SungLine, occurrence: Int): Int? = sungLineSections[line]?.let { it.getOrNull(occurrence) ?: it.firstOrNull() }

    /** The occurrence of [line]'s section the place in [section] draws, and the bars that play of it heard over. */
    private fun playOf(line: SungLine, section: Int): Pair<Int, IntRange>? {
        val occurrence = sungLineSections[line]?.indexOf(section)?.takeIf { it >= 0 } ?: return null
        return sungPlays[line.ordinal to occurrence]?.let { occurrence to it }
    }

    private sealed interface PlayedLine {
        data class Grid(val key: GridLineKey) : PlayedLine
        data class Sung(val line: SungLine) : PlayedLine

        /** A tab or a tune played at its place, whose last bar there is the loop's bar of index [lastBar]. */
        data class Run(val lastBar: Int) : PlayedLine
    }
}

/**
 * The last section each change of tempo or time signature in [sections] is in force for, by the change's own section: the
 * one before the next change, or the song's last. A change with no section after it has none.
 */
private fun timingStretchEndsOf(sections: List<RenderSection>): Map<Int, Int> {
    val changes = sections.indices.filter { sections[it] is RenderSection.Timing }
    return changes.mapIndexedNotNull { index, section ->
        val end = (changes.getOrNull(index + 1) ?: sections.size) - 1
        if (end > section) section to end else null
    }.toMap()
}

/** The section each tune of [sections] is first drawn in, by its environment, found by its text among [tuneTexts]. */
private fun tuneSectionsOf(sections: List<RenderSection>, tuneTexts: Map<String, SongBackingPlays.TuneText>): Map<Int, Int> {
    if (tuneTexts.isEmpty()) return emptyMap()
    val found = mutableMapOf<Int, Int>()
    sections.forEachIndexed { index, section ->
        (section as? RenderSection.Lines)?.sectionItems?.forEach { item ->
            val environment = (item as? SectionItem.RunSlot)?.tune?.text?.trim()?.let(tuneTexts::get)?.environment ?: return@forEach
            if (environment !in found) found[environment] = index
        }
    }
    return found
}
