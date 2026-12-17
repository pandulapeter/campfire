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
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/**
 * The sections of [text] waiting for backing given theirs in one write, from one reading of it:
 * [ChordProAddedBacking.withBackingAdded] for each in turn, a later one tried against the grids written for those before
 * it as it is against the song's own, and the same text written. The round ends before a section whose writing would
 * change what the reading says of the others (a grid folded for it, or written after a section left open) or is not
 * simply foretold (a label that reads back as another, several directives of one section, a song in another notation),
 * which is written alone and the song read anew.
 */
internal class AddedBackingRound(private val text: String) {

    /** What was written: [newGrids] and [parts] as in [BackingAddition.Written], [next] the place of the section the round ended before. */
    class Written(val text: String, val newGrids: Int, val parts: Int, val next: Int?)

    /** A grid a section can be sung over: what [GridPlays] reads of it, its name, and the line it is or will be written at. */
    private class WrittenGrid(val plays: GridPlays, val name: String, val line: Int, val block: List<String>)

    /** A grid the section's chords match, as [LyricSection.matchingGrids] orders them: [line] parts ties, a new grid going before a line. */
    private class Match(val name: String, val match: MatchingGrid, val line: Int, val isNew: Boolean)

    private val reading = ChordProParser.readAsWritten(text)
    private val scanned = ChordProLineScanner.read(text).associateBy { it.index }
    private val sections = ChordProSungSections.sectionsOf(text, SectionMatches.SUGGESTIONS).filterNot { it.isRecall }
    private val names = ChordProSungSections.gridNamesOf(text)
    private val gridLines = GridEnvironmentSpan.spansOf(text).map { it.start }

    /** The line a grid written for each of [sections] goes before ([GridSectionPlaces.before]). */
    private val places = GridSectionPlaces.before(text, sections.map { groupOf(it).firstLine })

    private val backed = sections.filter { it.isBacked }.mapTo(mutableSetOf()) { it.section }
    private val sharing = sections.filter(::isWaiting).groupBy { it.lines.flatten() }

    /** The sections playing nothing that a new grid's name would find: by a directive naming it, or by their own name. */
    private val named = sections.filter { it.section !in backed && it.sungOver != null }.groupBy { SungOverDirectives.nameKeyOf(it.sungOver!!.name) }
    private val labelled = sections.filter { it.section !in backed && groupOf(it).directiveLines.isEmpty() }
        .groupBy { section -> (section.label ?: ChordProPlays.kindNameOf(section.type))?.let(SungOverDirectives::labelKeyOf).orEmpty() }
        .filterKeys { it.isNotEmpty() }

    private val taken = names.values.mapTo(mutableSetOf(), SungOverDirectives::nameKeyOf)
    private val newGrids = mutableListOf<WrittenGrid>()
    private val sungOver = linkedMapOf<Int, String>()

    /** The round written, each section labelled by [labelOf] its place, in bars of [beatsPerBar] beats. */
    fun written(labelOf: (place: Int) -> String, beatsPerBar: Int): Written {
        // Another notation's names are read by what else the song holds, the grids written into it included.
        val isStandard = ChordProNotation.normalized(reading.song, ChordNotation.STANDARD) === reading.song
        val next = sections.indices.firstOrNull { place -> isWaiting(sections[place]) && !(isStandard && isSung(place, labelOf(place), beatsPerBar)) }
        return Written(applied(), newGrids = newGrids.size, parts = sungOver.size, next = next)
    }

    /** Whether the section at [place] was given its backing, rather than ending the round. */
    private fun isSung(place: Int, label: String, beatsPerBar: Int): Boolean {
        val lyric = sections[place]
        val match = matchOf(lyric)
        if (match != null) return match.match.folds == 1 && sing(listOf(lyric), match.name)
        // Written after a section left open, the grid would be read as that one's.
        if (scanned[places[place]]?.environment != null) return false
        val sung = sharing.getValue(lyric.lines.flatten()).filter(::isWaiting)
        val name = ChordProAddedBacking.labelsOf(label.trim()).map { ChordProOwnGrids.uniqueNameOf(it, taken) }
            .firstOrNull { !capturesOthers(it, sung) }?.takeIf { it.isNotEmpty() && it == ChordProDirectiveValues.name(it) } ?: return false
        val block = ChordProGridSections.linesOf(ChordProChartFromChords.sectionOf(name, lyric.lines, beatsPerBar).copy(isHidden = true))
        val grid = ChordProGrids.gridsOf(ChordProParser.parse(block.joinToString("\n"))).singleOrNull()?.takeIf { it.label == name } ?: return false
        if (!sing(sung, name)) return false
        newGrids += WrittenGrid(GridPlays(grid), name, places[place], block)
        taken += SungOverDirectives.nameKeyOf(name)
        return true
    }

    private fun isWaiting(section: LyricSection) = section.lines.isNotEmpty() && !section.isNone && section.section !in backed

    private fun groupOf(section: LyricSection) = reading.groups[section.section]

    /** [waiting] played over the grid [name], or none of them where one holds more than one directive or style line, which the write takes out. */
    private fun sing(waiting: List<LyricSection>, name: String): Boolean {
        if (waiting.any { section -> groupOf(section).let { it.directiveLines.size > 1 || it.styleLines.size > 1 } }) return false
        waiting.forEach { sungOver[it.section] = name }
        backed += waiting.map { it.section }
        return true
    }

    /** The grid [lyric] is played over where one matches its chords, the first of them all as [LyricSection.matchingGrids] orders them. */
    private fun matchOf(lyric: LyricSection): Match? {
        val own = lyric.matchingGrids.firstOrNull { it.environment in names }?.let { Match(names.getValue(it.environment), it, gridLines[it.environment], isNew = false) }
        val written = ChordProSungBars.Written(groupOf(lyric).blocks.flatMap { (reading.song.blocks[it] as ChordProBlock.Section).lines })
        val new = newGrids.mapNotNull { grid ->
            val match = grid.plays.matchingTimes(written)?.let { MatchingGrid(NEW, it) } ?: grid.plays.matchingRuns(written)?.let { MatchingGrid(NEW, it, grid.plays.grid.folds) }
            match?.let { Match(grid.name, it, grid.line, isNew = true) }
        }
        return (new + listOfNotNull(own)).minWithOrNull(compareBy({ it.match.folds > 1 }, { it.match.times }, { it.line }, { !it.isNew }))
    }

    /** Whether a grid called [name] would be played by a section other than [sung] that plays nothing, which nobody asked for. */
    private fun capturesOthers(name: String, sung: List<LyricSection>) =
        (named[SungOverDirectives.nameKeyOf(name)].orEmpty() + labelled[SungOverDirectives.labelKeyOf(name)].orEmpty()).any { it.section !in backed && it !in sung }

    private fun applied(): String {
        if (sungOver.isEmpty()) return text
        val lines = ChordProLines.splitLines(text)
        val edit = BackingEdit()
        newGrids.groupBy { it.line }.forEach { (line, grids) ->
            if (line > 0 && lines[line - 1].isNotBlank()) edit.insert(line, listOf(""))
            grids.forEach { edit.insert(line, it.block + "") }
        }
        sungOver.forEach { (section, name) ->
            val group = reading.groups[section]
            ChordProSungSections.writeSungOver(edit, group, scanned, name, group.styleName, times = null)
        }
        return edit.applyTo(text)
    }

    private companion object {

        /** The environment of a grid the text does not hold yet. */
        const val NEW = -1
    }
}
