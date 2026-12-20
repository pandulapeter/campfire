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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingEdit
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/**
 * The backing given to the lyric sections of [text], planned on one reading of it and written at once ([applied]): what
 * [ChordProAddedBacking] works on. A section is tried against the grids planned for those before it as against the song's
 * own, so nothing is read anew but for a fold ([foldedFor]), which rewrites bars the other sections may play.
 */
internal class BackingPlan(private val text: String) {

    /** A grid to be written as [block] before the line [line], and what [GridPlays] reads of it. */
    private class NewGrid(val name: String, val line: Int, val block: List<String>, val plays: GridPlays)

    /** A grid matching a section as it is written: its [name], the [times] it goes round, and the line it is or will be at. */
    private class Match(val name: String, val times: Int, val line: Int)

    private val newGrids = mutableListOf<NewGrid>()

    /** The name of the grid each section given backing is sung over, by its place. */
    private val sungOver = linkedMapOf<Int, String>()

    private val reading = ChordProTextReading(text)
    private val scanned = ChordProLineScanner.read(text).associateBy { it.index }

    /** The lyric sections, recalls aside; a section keeps its place among them whatever is written, as a grid is none. */
    val sections = ChordProSungSections.sectionsOf(reading, SectionMatches.SUGGESTIONS).filterNot { it.isRecall }
    private val places = GridSectionPlaces.before(text, sections.map { groupOf(it).firstLine })
    private val gridLines = reading.gridSpans.map { it.start }
    private val sharing = sections.indices.filter(::isWaiting).groupBy { sections[it].lines.flatten() }

    /** The sections a grid's name would reach: by a directive naming it, or with no directive by their own name. */
    private val placesByName = sections.indices.filter { sections[it].sungOver?.isImplicit == false }
        .groupBy { SungOverDirectives.nameKeyOf(sections[it].sungOver?.name.orEmpty()) }
    private val placesByLabel = sections.indices.filter { groupOf(sections[it]).directiveLines.isEmpty() }
        .groupBy { place -> sections[place].let { it.label ?: ChordProPlays.kindNameOf(it.type) }?.let(SungOverDirectives::labelKeyOf).orEmpty() }
        .filterKeys { it.isNotEmpty() }

    /** The names already answered to; a tab's and a tune's too, which a grid of that name would be played in place of. */
    private val taken = reading.finder.run { names.values.filterNotNull() + tabNames.values + tuneNames.values }
        .mapTo(mutableSetOf(), SungOverDirectives::nameKeyOf)
    /** How many grids [applied] writes, and how many sections it has sung over one. */
    val newGridCount get() = newGrids.size
    val partCount get() = sungOver.size

    /** Whether the section at [place] plays something, or will once this is [applied]. */
    fun isBacked(place: Int) = sections[place].isBacked || place in sungOver

    /** Whether the section at [place] holds chords, plays nothing, and does not say so itself. */
    fun isWaiting(place: Int) = sections[place].let { it.lines.isNotEmpty() && !it.isNone } && !isBacked(place)

    /** Whether the section at [place] matches a grid only once the run it writes out is a repeat ([MatchingGrid.folds]). */
    fun isFoldNeeded(place: Int): Boolean {
        if (matchOf(place) != null) return false
        return sections[place].matchingGrids.any { it.environment in reading.finder.findableNames } || writtenOf(place).let { written -> newGrids.any { it.plays.matchingRuns(written) != null } }
    }

    /** This plan written and read anew, the grid the section at [place] needs folded so, unless it cannot be. */
    fun foldedFor(place: Int): BackingPlan {
        val applied = BackingPlan(applied())
        val lyric = applied.sections[place]
        val grid = lyric.matchingGrids.firstOrNull { it.environment in applied.reading.finder.findableNames } ?: return applied
        return BackingPlan(ChordProGridFolds.withFoldFor(applied.text, lyric.section, grid.environment))
    }

    /**
     * Has the section at [place] sung over the grid matching it as it is written, else over a new hidden one of its chords
     * in bars of [beatsPerBar] beats, which every section of the same chords waiting for one is then sung over too. False
     * where nothing is left of [label] to name that grid by.
     */
    fun give(place: Int, label: String, beatsPerBar: Int): Boolean {
        matchOf(place)?.let { match ->
            sungOver[place] = match.name
            return true
        }
        val sung = (sharing[sections[place].lines.flatten()].orEmpty().filter(::isWaiting) + place).toSet()
        return giveGrid(place, label, sung, beatsPerBar)
    }

    /**
     * Has the section at [place] sung over a new hidden grid of its own chords in bars of [beatsPerBar] beats, named by
     * [label], whatever it plays now and whichever grid already matches it: New bars, for that section alone, the grid it
     * played kept. False where nothing is left of [label] to name the grid by.
     */
    fun giveNew(place: Int, label: String, beatsPerBar: Int) = giveGrid(place, label, setOf(place), beatsPerBar)

    /** Has the sections [sung] sung over a new hidden grid of the chords of the one at [place], written above the first. */
    private fun giveGrid(place: Int, label: String, sung: Set<Int>, beatsPerBar: Int): Boolean {
        val lyric = sections[place]
        val name = nameOf(label, sung) ?: return false
        fun blockOf(lines: List<List<String>>) = ChordProGridSections.linesOf(ChordProChartFromChords.sectionOf(name, lines, beatsPerBar).copy(isHidden = true))
        val grid = ChordProGrids.gridsOf(ChordProParser.parse(blockOf(lyric.lines).joinToString("\n"))).single()
        newGrids += NewGrid(
            name = name,
            line = places[sung.min()],
            block = blockOf(ChordProChartFromChords.chordLinesOf(linesOf(lyric, reading.songAsWritten))),
            plays = GridPlays(grid),
        )
        taken += SungOverDirectives.nameKeyOf(name)
        sung.forEach { sungOver[it] = name }
        return true
    }

    /** [text] with the planned grids written, each above the first section sung over it, and every section given backing sung over its own. */
    fun applied(): String {
        if (sungOver.isEmpty()) return text
        val lines = ChordProLines.splitLines(text)
        val edit = BackingEdit()
        newGrids.groupBy { it.line }.forEach { (line, grids) ->
            if (line > 0 && lines[line - 1].isNotBlank()) edit.insert(line, listOf(""))
            grids.forEach { edit.insert(line, it.block + "") }
        }
        sungOver.forEach { (place, name) ->
            val group = groupOf(sections[place])
            ChordProSungSections.writeSungOver(edit, group, scanned, name, group.styleName, times = null)
        }
        return edit.applyTo(text)
    }

    /** The grid the section at [place] matches as it is written, in the order of [LyricSection.matchingGrids]. */
    private fun matchOf(place: Int): Match? {
        val names = reading.finder.findableNames
        val own = sections[place].matchingGrids.filter { it.folds == 1 }.firstNotNullOfOrNull { match ->
            names[match.environment]?.let { Match(it, match.times, gridLines[match.environment]) }
        }
        val written = writtenOf(place)
        val new = newGrids.mapNotNull { grid -> grid.plays.matchingTimes(written)?.let { Match(grid.name, it, grid.line) } }
        // A new grid is written above the one standing at its line, so it comes first of the two.
        return (new + listOfNotNull(own)).minWithOrNull(compareBy({ it.times }, { it.line }))
    }

    /** [label], numbered until no grid, tab, or tune answers to it and no section but those of [sung] would be bound by it. */
    private fun nameOf(label: String, sung: Set<Int>): String? {
        val wanted = ChordProDirectiveValues.name(label) ?: return null
        return (sequenceOf(wanted) + generateSequence(2) { it + 1 }.map { "$wanted $it" }).first { name ->
            val key = SungOverDirectives.nameKeyOf(name)
            !SungOverDirectives.isReserved(name) && key !in taken &&
                (placesByName[key].orEmpty() + placesByLabel[SungOverDirectives.labelKeyOf(name)].orEmpty()).all { it in sung || it in sungOver }
        }
    }

    private fun writtenOf(place: Int) = ChordProSungBars.Written(linesOf(sections[place], reading.song))

    private fun linesOf(section: LyricSection, song: ChordProSong) = groupOf(section).blocks.flatMap { (song.blocks[it] as ChordProBlock.Section).lines }

    private fun groupOf(section: LyricSection) = reading.groups[section.section]
}
