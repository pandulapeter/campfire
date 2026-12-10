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
import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.SectionGroup

/**
 * A text's lyric sections and the `{x_campfire_over}` each is sung over, read and edited. A directive belongs to the
 * section it stands in, else to the next one opened, so a section's own is written as its first line (after its
 * `{start_of_…}`), or as the line heading an unnamed paragraph. Every edit keeps every line it does not touch.
 */
public object ChordProSungSections {

    /**
     * Every lyric section of [text] in the order it is sung ([LyricSection]): each section holding lyrics and no grid
     * line, and each recall of such a chorus where the recall stands.
     */
    public fun sectionsOf(text: String): List<LyricSection> = sectionsOf(Reading(text))

    /** What is wrong with the grids the sections of [text] are sung over ([SungProblems]), from one parse of it. */
    internal fun problemsOf(text: String): SungProblems {
        val reading = Reading(text)
        val song = reading.song
        val unmatched = sectionsOf(reading).filter { it.grid != null && !it.isMatched && !it.isRecall && it.lines.isNotEmpty() }
            .map { section -> reading.groups[section.section].let { it.directiveLine ?: it.startLine } }
        val grids = ChordProGrids.gridsOf(song)
        val names = ChordProPlays.gridNamesOf(song)
        val shadowed = mutableSetOf<Int>()
        song.blocks.filterIsInstance<ChordProBlock.Section>().mapNotNull { it.sungOver }.distinctBy { it.ordinal }.forEach { sungOver ->
            val played = ChordProPlays.environmentOf(song, sungOver) ?: return@forEach
            grids.filter { grid ->
                grid.environment != played && if (sungOver.isImplicit) {
                    grid.isHidden && SungOverDirectives.bindsByLabel(sungOver.name, grid.label)
                } else {
                    SungOverDirectives.matches(sungOver.name, names[grid.environment])
                }
            }.mapTo(shadowed) { it.environment }
        }
        return SungProblems(unmatchedLines = unmatched.toSet(), shadowedGrids = shadowed, findsGrid = { ChordProPlays.environmentNamed(song, it) != null })
    }

    private fun sectionsOf(reading: Reading): List<LyricSection> {
        val song = reading.song
        val grids = ChordProGrids.gridsOf(song)
        val groupAt = reading.groups.withIndex().associate { (index, group) -> group.blocks.first() to index }
        val seenGrids = mutableSetOf<Int>()
        val sections = mutableListOf<LyricSection>()
        fun add(index: Int, block: Int, pieces: List<ChordProBlock.Section>, label: String?, isRecall: Boolean) {
            val lines = pieces.flatMap { it.lines }
            if (lines.none { it is ChordProLine.Lyrics } || lines.any { it is ChordProLine.Grid }) return
            val sungOver = pieces.first().sungOver
            val grid = sungOver?.let { ChordProPlays.environmentOf(song, it) }
            val matchingGrids = grids.mapNotNull { grid -> ChordProPlays.matchingTimesOf(grid, lines)?.let { MatchingGrid(grid.environment, it) } }
            val times = sungOver?.times ?: matchingGrids.firstOrNull { it.environment == grid }?.times ?: 1
            val played = grids.firstOrNull { it.environment == grid }
            sections += LyricSection(
                section = index,
                type = if (isRecall) SectionType.Chorus else pieces.first().type,
                label = label,
                isRecall = isRecall,
                lines = ChordProChartFromChords.chordLinesOf(lines),
                sungOver = sungOver,
                grid = grid,
                times = times,
                isMatched = played != null && ChordProSungBars.matches(lines, played.passesPlayed(times)),
                matchingGrids = matchingGrids,
                gridsBefore = seenGrids.size,
                block = block,
            )
        }
        song.blocks.forEachIndexed { blockIndex, block ->
            when (block) {
                is ChordProBlock.Section -> {
                    groupAt[blockIndex]?.let { index ->
                        add(index, blockIndex, reading.groups[index].blocks.map { song.blocks[it] as ChordProBlock.Section }, block.label, isRecall = false)
                    }
                    block.lines.forEach { if (it is ChordProLine.Grid) seenGrids += it.environment }
                }
                is ChordProBlock.ChorusRecall -> {
                    val pieces = block.blocks.filterIsInstance<ChordProBlock.Section>()
                    val chorus = pieces.firstOrNull() ?: return@forEachIndexed
                    val index = reading.groups.indexOfLast { it.blocks.first() < blockIndex && song.blocks[it.blocks.first()] == chorus }
                    if (index >= 0) add(index, blockIndex, pieces, block.label ?: chorus.label, isRecall = true)
                }
                else -> Unit
            }
        }
        return sections
    }

    /**
     * [text] with the section [section] ([LyricSection.section]) sung over the grid named [name] in [groove] (none where
     * null or blank), played [times] passes (1 to 16; none written where null, as many as its chords take): its directive
     * rewritten where it
     * stands, every other attribute kept, else written as its first line or heading its paragraph; or with no directive
     * where [name] is null or blank, which a hidden grid's label may then bind ([withoutBacking] keeps it from that). A
     * second directive of the section goes.
     */
    public fun withSungOver(text: String, section: Int, name: String?, groove: String?, times: Int?): String {
        val group = Reading(text).groups.getOrNull(section) ?: return text
        val wanted = ChordProDirectiveValues.name(name)
        val lines = ChordProLineScanner.read(text).associateBy { it.index }
        val edit = BackingEdit()
        val kept = group.directiveLine.takeIf { wanted != null }
        group.directiveLines.filter { it != kept }.forEach { index -> lines[index]?.let { edit.replace(it, newLine = null) } }
        if (wanted != null) {
            val line = kept?.let(lines::get)
            if (line == null) {
                edit.insert(group.insertAt, listOf(SungOverDirectives.lineOf(wanted, groove, times)))
            } else {
                val written = SungOverDirectives.lineOf(wanted, groove, times, line.directive?.value)
                if (written != line.raw.trim()) edit.replace(line, written)
            }
        }
        return edit.applyTo(text)
    }

    /**
     * [text] with the section [section] ([LyricSection.section]) sung over nothing: its directives taken out, unless a
     * hidden grid's label would then bind it
     * ([com.pandulapeter.campfire.chordpro.model.SungOver.isImplicit]), when it says so in one of its own instead
     * (`{x_campfire_over: none}`, [SungOverDirectives.NONE]), its first readable one rewritten where it stands.
     */
    public fun withoutBacking(text: String, section: Int): String {
        val removed = withSungOver(text, section, name = null, groove = null, times = null)
        val isBound = Reading(removed).groups.getOrNull(section)?.sungOver?.isImplicit == true
        return if (isBound) withSungOver(text, section, SungOverDirectives.NONE, groove = null, times = null) else removed
    }

    /**
     * [text] with the section whose directive is [ordinal] ([com.pandulapeter.campfire.chordpro.model.SungOver.ordinal])
     * sung in [groove], or in its grid's where that is null or blank: its `backing` written, the name and every other
     * attribute kept. Unchanged where no directive has that ordinal.
     */
    public fun withSungGroove(text: String, ordinal: Int, groove: String?): String {
        val reading = Reading(text)
        val index = reading.groups.indexOfFirst { it.sungOver?.ordinal == ordinal }.takeIf { it >= 0 } ?: return text
        val sungOver = reading.groups[index].sungOver ?: return text
        val wanted = groove?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        if (sungOver.groove == wanted) return text
        return withSungOver(text, index, sungOver.name, wanted, sungOver.times)
    }

    /**
     * [text] with the grid of the section whose directive is [ordinal] played [times] passes (1 to 16): its `times`
     * written, or taken off where null (as many as its chords take), the name and every other attribute kept. Unchanged
     * where no directive has that ordinal.
     */
    public fun withSungTimes(text: String, ordinal: Int, times: Int?): String {
        val reading = Reading(text)
        val index = reading.groups.indexOfFirst { it.sungOver?.ordinal == ordinal }.takeIf { it >= 0 } ?: return text
        val sungOver = reading.groups[index].sungOver ?: return text
        if (sungOver.times == SungOverDirectives.timesOf(times)) return text
        return withSungOver(text, index, sungOver.name, sungOver.groove, times)
    }

    /**
     * The name each grid of [text] is found by ([ChordProPlays.gridNamesOf]), by its environment: only a grid that name
     * finds, so that a directive naming it plays it; an unnamed grid, and one a grid before it shares a name with, have none.
     */
    public fun gridNamesOf(text: String): Map<Int, String> {
        val song = Reading(text).song
        return ChordProPlays.gridNamesOf(song).mapNotNull { (environment, name) ->
            name?.takeIf { ChordProPlays.environmentNamed(song, it) == environment }?.let { environment to it }
        }.toMap()
    }

    /**
     * Whether [name] is reserved (`none`, in any case, spaces, hyphens, and underscores ignored): what
     * `{x_campfire_over: none}` sings a section over nothing by, so no grid is found or bound by it, and the app gives no
     * section such a name.
     */
    public fun isReservedName(name: String?): Boolean = SungOverDirectives.isReserved(name)

    /**
     * The groove every `{x_campfire_over}` of [text] names, in order, each once: grooves a section plays, which a groove
     * nothing plays any longer is not.
     */
    public fun groovesOf(text: String): List<String> = ChordProLineScanner.read(text)
        .mapNotNull { line -> line.barsDirective()?.let { SungOverDirectives.read(it.value)?.groove } }
        .distinct()
        .toList()

    /** [text] with every directive naming the groove [from] naming [to] instead, or none where that is null. */
    internal fun withGroovesRenamed(text: String, from: String, to: String?): String {
        val edit = BackingEdit()
        ChordProLineScanner.read(text).forEach { line ->
            val directive = line.barsDirective() ?: return@forEach
            val value = SungOverDirectives.read(directive.value) ?: return@forEach
            if (value.groove == from) edit.replace(line, SungOverDirectives.lineOf(value.name, to, value.times, directive.value))
        }
        return edit.applyTo(text)
    }

    /**
     * [edited], what an edit of the grid [environment] made of [text], with every section that was sung over that grid
     * still sung over it under the name it is now found by, or with no directive where [isRemoved] (the grid is gone).
     * The sections are the same in both texts, as only a grid's start line or lines changed.
     */
    internal fun withDirectivesFollowing(text: String, edited: String, environment: Int, isRemoved: Boolean): String {
        val before = Reading(text)
        val following = before.groups.indices.filter { index ->
            // A section bound by a label writes no directive to follow the grid with: its binding ends with the label.
            before.groups[index].sungOver?.takeUnless { it.isImplicit }?.let { ChordProPlays.environmentNamed(before.song, it.name) } == environment
        }
        if (following.isEmpty()) return edited
        if (isRemoved) return following.sortedDescending().fold(edited) { written, index -> withSungOver(written, index, name = null, groove = null, times = null) }
        val name = ChordProPlays.gridNamesOf(Reading(edited).song)[environment] ?: return edited
        val after = Reading(edited)
        return following.fold(edited) { written, index ->
            val sungOver = after.groups.getOrNull(index)?.sungOver ?: return@fold written
            if (SungOverDirectives.matches(sungOver.name, name)) written else withSungOver(written, index, name, sungOver.groove, sungOver.times)
        }
    }

    private fun ChordProLineScanner.ScannedLine.barsDirective() =
        directive?.takeIf { !isSourceComment && !isDelegated && it.name == ChordProVocabulary.OVER }

    /** [text] parsed once, in the app's chord notation, with its sections as the file writes each once. */
    private class Reading(text: String) {
        val song: ChordProSong
        val groups: List<SectionGroup>

        init {
            val (written, groups) = ChordProParser.readAsWritten(text)
            song = ChordProNotation.normalized(written, ChordNotation.STANDARD)
            this.groups = groups
        }
    }
}
