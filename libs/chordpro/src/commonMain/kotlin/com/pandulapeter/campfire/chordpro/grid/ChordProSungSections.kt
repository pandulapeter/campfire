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
import com.pandulapeter.campfire.chordpro.backing.StyleLines
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.SectionGroup
import com.pandulapeter.campfire.chordpro.syntax.SongReading
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.chordpro.tabs.UNTUNED_TAB_READER

/**
 * A text's lyric sections, the `{x_campfire_over}` each is sung over, and the `{x_campfire_style}` each plays it in,
 * read and edited. A directive belongs to the section it stands in, else to the next one opened, so a section's own is
 * written as its first line (after its `{start_of_…}`), or as the line heading an unnamed paragraph; a style line goes
 * directly after the section's `{x_campfire_over}`, where a style line still heads a paragraph, else as its first line.
 * Every edit keeps every line it does not touch.
 */
public object ChordProSungSections {

    /**
     * Every lyric section of [text] in the order it is sung ([LyricSection]): each section holding lyrics and no grid
     * line, and each recall of such a chorus where the recall stands.
     */
    public fun sectionsOf(text: String): List<LyricSection> = sectionsOf(Reading(text), SectionMatches.ALL)

    /**
     * [sectionsOf], with only the [matches] asked for worked out: trying every grid against every section is the costly
     * part of the reading, wanted only by the sheets offering a choice and by the one-press suggestions.
     */
    public fun sectionsOf(text: String, matches: SectionMatches): List<LyricSection> = sectionsOf(Reading(text), matches)

    /** What is wrong with the grids the sections of [text] are sung over ([SungProblems]), from one parse of it. */
    internal fun problemsOf(text: String): SungProblems {
        val reading = Reading(text)
        val finder = reading.finder
        val unmatched = sectionsOf(reading, SectionMatches.NONE).filter { (it.grid != null || it.tab != null) && !it.isMatched && !it.isRecall && it.lines.isNotEmpty() }
            .map { section -> reading.groups[section.section].let { it.directiveLine ?: it.startLine } }
        val shadowed = mutableSetOf<Int>()
        reading.song.blocks.filterIsInstance<ChordProBlock.Section>().mapNotNull { it.sungOver }.distinctBy { it.ordinal }.forEach { sungOver ->
            finder.playedBy(sungOver).drop(1).mapTo(shadowed) { it.environment }
        }
        return SungProblems(unmatchedLines = unmatched.toSet(), shadowedGrids = shadowed, findsGrid = { finder.named(it) != null || finder.tabsNamed(it).isNotEmpty() || finder.tunesNamed(it).isNotEmpty() })
    }

    /**
     * The lyric sections of [reading], each with the lists of grids and tabs [matches] asks for, the others left empty.
     */
    private fun sectionsOf(reading: Reading, matches: SectionMatches): List<LyricSection> {
        val song = reading.song
        val finder = reading.finder
        val groupAt = reading.groups.withIndex().associate { (index, group) -> group.blocks.first() to index }
        val seenGrids = mutableSetOf<Int>()
        val sections = mutableListOf<LyricSection>()
        // Each play of each grid is read once for all the sections, not once for each.
        val gridPlays by lazy { finder.grids.map(::GridPlays) }
        // Bars are offered as similar only where a directive can name them.
        val namedGrids by lazy { gridPlays.filter { plays -> finder.names[plays.grid.environment]?.let(finder::named)?.environment == plays.grid.environment } }
        // A tab's chords are read as written, whoever reads them: no reader is needed for its names, only for its notes.
        val tabs by lazy { reading.tabsByEnvironment }
        fun add(index: Int, block: Int, pieces: List<ChordProBlock.Section>, label: String?, isRecall: Boolean) {
            val lines = pieces.flatMap { it.lines }
            if (lines.none { it is ChordProLine.Lyrics } || lines.any { it is ChordProLine.Grid }) return
            val sungOver = pieces.first().sungOver
            val played = sungOver?.let(finder::of)
            val grid = played?.environment
            val playedTab = sungOver?.takeIf { played == null && !it.isImplicit }?.let { finder.tabsNamed(it.name).firstOrNull() }?.let(tabs::get)
            val isMatchedToAll = matches == SectionMatches.ALL
            val matchingGrids = if (isMatchedToAll || matches == SectionMatches.SUGGESTIONS && !isRecall && grid == null) {
                // Fewest passes first: a grid playing the section through once is its own part, one going round is a fragment of it.
                // A grid matched as written comes before one that must be folded first, which rewrites it.
                val written = ChordProSungBars.Written(lines)
                gridPlays.mapNotNull { plays ->
                    plays.matchingTimes(written)?.let { MatchingGrid(plays.grid.environment, it) }
                        ?: plays.matchingRuns(written)?.let { MatchingGrid(plays.grid.environment, it, plays.grid.folds) }
                }.sortedWith(compareBy({ it.folds > 1 }, { it.times }))
            } else {
                emptyList()
            }
            val chordLines = ChordProChartFromChords.chordLinesOf(lines)
            val similarGrids = if (isMatchedToAll) {
                SimilarGrids.of(namedGrids, chordLines, matching = matchingGrids.mapTo(mutableSetOf()) { it.environment })
            } else {
                emptyList()
            }
            val matchingTabs = if (isMatchedToAll) {
                finder.tabNames.mapNotNull { (environment, name) ->
                    tabs[environment]?.takeIf { finder.tabsNamed(name).firstOrNull() == environment }
                        ?.let { ChordProPlays.tabTimesOf(it, lines) }?.let { MatchingGrid(environment, it) }
                }.sortedBy { it.times }
            } else {
                emptyList()
            }
            val times = sungOver?.times ?: played?.let { ChordProPlays.matchingTimesOf(it, lines) } ?: playedTab?.let { ChordProPlays.tabTimesOf(it, lines) } ?: 1
            sections += LyricSection(
                section = index,
                type = if (isRecall) SectionType.Chorus else pieces.first().type,
                label = label,
                isRecall = isRecall,
                lines = chordLines,
                sungOver = sungOver,
                isNone = reading.groups[index].directive?.isNone == true,
                grid = grid,
                times = times,
                isMatched = played != null && ChordProSungBars.matches(lines, played.passesPlayed(times)) ||
                    playedTab != null && ChordProSungBars.matches(lines, ChordProPlays.tabBarsPlayed(playedTab, times)),
                matchingGrids = matchingGrids,
                similarGrids = similarGrids,
                gridsBefore = seenGrids.size,
                block = block,
                tab = playedTab?.environment,
                matchingTabs = matchingTabs,
                isSungOverTune = sungOver != null && played == null && playedTab == null && !sungOver.isImplicit && finder.tunesNamed(sungOver.name).isNotEmpty(),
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
                    val index = reading.recalledFrom[blockIndex]?.let(groupAt::get) ?: return@forEachIndexed
                    add(index, blockIndex, pieces, block.label ?: chorus.label, isRecall = true)
                }
                else -> Unit
            }
        }
        return sections
    }

    /**
     * [text] with the section [section] ([LyricSection.section]) sung over the grid named [name] in [styleName] (none where
     * null or blank), played [times] passes (1 to 16; none written where null, as many as its chords take): its directive
     * rewritten where it stands, every other attribute kept, else written as its first line or heading its paragraph, and
     * its style line written as [withSectionStyle] writes one; or with no directive and no style line where [name] is
     * null or blank, which a hidden grid's label may then bind ([withoutBacking] keeps it from that). A second directive of
     * the section goes.
     */
    public fun withSungOver(text: String, section: Int, name: String?, styleName: String?, times: Int?): String {
        val group = Reading(text).groups.getOrNull(section) ?: return text
        val edit = BackingEdit()
        writeSungOver(edit, group, ChordProLineScanner.read(text).associateBy { it.index }, name, styleName, times)
        return edit.applyTo(text)
    }

    /** Writes into [edit] what [withSungOver] makes of the section [group] (its text's [lines] by index). */
    internal fun writeSungOver(edit: BackingEdit, group: SectionGroup, lines: Map<Int, ChordProLineScanner.ScannedLine>, name: String?, styleName: String?, times: Int?) {
        val wanted = ChordProDirectiveValues.name(name)
        val kept = group.directiveLine.takeIf { wanted != null }
        group.directiveLines.filter { it != kept }.forEach { index -> lines[index]?.let { edit.replace(it, newLine = null) } }
        if (wanted == null) {
            group.styleLines.forEach { index -> lines[index]?.let { edit.replace(it, newLine = null) } }
            return
        }
        val line = kept?.let(lines::get)
        val over = if (line == null) {
            SungOverDirectives.lineOf(wanted, times)
        } else {
            SungOverDirectives.lineOf(wanted, times, line.directive?.value).takeIf { it != line.raw.trim() }?.also { edit.replace(line, it) }
        }
        val newStyle = writeStyle(edit, group, lines, styleName, overLine = line)
        if (line == null) edit.insert(group.insertAt, listOfNotNull(over, newStyle))
    }

    /**
     * Writes into [edit] the section [group] (its [lines] by index) playing [styleName], or its grid's where that is null or
     * blank: its first style line naming something (else its first) rewritten where it stands and every other one taken
     * out, or a new one written directly after [overLine]. Where the section has neither, the new line is given back for
     * the caller to place.
     */
    private fun writeStyle(
        edit: BackingEdit,
        group: SectionGroup,
        lines: Map<Int, ChordProLineScanner.ScannedLine>,
        styleName: String?,
        overLine: ChordProLineScanner.ScannedLine?,
    ): String? {
        val wanted = styleName?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        val written = group.styleLines.mapNotNull(lines::get)
        val kept = wanted?.let { written.firstOrNull { StyleLines.nameOn(it) != null } ?: written.firstOrNull() }
        written.filter { it != kept }.forEach { edit.replace(it, newLine = null) }
        val newLine = wanted?.let(StyleLines::lineOf) ?: return null
        when {
            kept != null -> if (StyleLines.nameOn(kept) != wanted) edit.replace(kept, kept.raw.takeWhile { it.isWhitespace() } + newLine)
            overLine != null -> edit.insert(overLine.index + overLine.writtenLines.size, listOf(newLine))
            else -> return newLine
        }
        return null
    }

    /**
     * [text] with the section [section] ([LyricSection.section]) playing [styleName] over its grid, or its grid's where that is
     * null or blank ([writeStyle]), its `{x_campfire_over}` as it was: a section a hidden grid's label binds stays bound,
     * as a style line is no directive of it. A section with no `{x_campfire_over}` gets a new style line as its first
     * line; a paragraph, which has no line of its own to write it after, after its first line, since a style line
     * heading it with no `{x_campfire_over}` would be the song's.
     */
    private fun withSectionStyle(text: String, section: Int, styleName: String?): String {
        val group = Reading(text).groups.getOrNull(section) ?: return text
        val lines = ChordProLineScanner.read(text).associateBy { it.index }
        val edit = BackingEdit()
        val overLine = (group.directiveLine ?: group.directiveLines.firstOrNull())?.let(lines::get)
        writeStyle(edit, group, lines, styleName, overLine)?.let { newLine ->
            val at = if (group.isParagraph) lines[group.startLine]?.let { it.index + it.writtenLines.size } else null
            edit.insert(at ?: group.insertAt, listOf(newLine))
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
        val removed = withSungOver(text, section, name = null, styleName = null, times = null)
        val isBound = Reading(removed).groups.getOrNull(section)?.sungOver?.isImplicit == true
        return if (isBound) withSungOver(text, section, SungOverDirectives.NONE, styleName = null, times = null) else removed
    }

    /**
     * [text] with the section whose directive is [ordinal] ([com.pandulapeter.campfire.chordpro.model.SungOver.ordinal])
     * sung in [styleName], or in its grid's where that is null or blank: its style line written or taken out
     * ([withSectionStyle]), its `{x_campfire_over}` as it was. Unchanged where no section has that ordinal.
     */
    public fun withSungStyle(text: String, ordinal: Int, styleName: String?): String {
        val reading = Reading(text)
        val index = reading.groups.indexOfFirst { it.sungOver?.ordinal == ordinal }.takeIf { it >= 0 } ?: return text
        val sungOver = reading.groups[index].sungOver ?: return text
        val wanted = styleName?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        if (sungOver.styleName == wanted) return text
        return withSectionStyle(text, index, wanted)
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
        return withSungOver(text, index, sungOver.name, sungOver.styleName, times)
    }

    /**
     * The name each grid of [text] is found by ([GridFinder.names]), by its environment: only a grid that name
     * finds, so that a directive naming it plays it; an unnamed grid, and one a grid before it shares a name with, have none.
     */
    public fun gridNamesOf(text: String): Map<Int, String> {
        val finder = Reading(text).finder
        return finder.names.mapNotNull { (environment, name) ->
            name?.takeIf { finder.named(it)?.environment == environment }?.let { environment to it }
        }.toMap()
    }

    /**
     * The label each tab of [text] is found by where no grid answers to it ([GridFinder.tabsNamed]), by its environment:
     * only a tab that name finds first, so that a directive naming it plays it (where it is written for the reader);
     * a tab labelled `none`, an unlabelled one, and one a grid's name shadows have none.
     */
    public fun tabNamesOf(text: String): Map<Int, String> {
        val finder = Reading(text).finder
        return finder.tabNames.filter { (environment, name) -> finder.tabsNamed(name).firstOrNull() == environment }
    }

    /**
     * The name each ABC tune of [text] is found by where neither a grid nor a tab answers to it ([GridFinder.tunesNamed]),
     * by its environment ([ChordProTunes.tunesOf]): its section's label, else its first `T:`, only for a tune that name
     * finds first, so that a directive naming it plays it; a tune named `none`, an unnamed one, and one a grid's or a
     * tab's name shadows have none.
     */
    public fun tuneNamesOf(text: String): Map<Int, String> {
        val finder = Reading(text).finder
        return finder.tuneNames.filter { (environment, name) -> finder.tunesNamed(name).firstOrNull() == environment }
    }

    /**
     * Whether [name] is reserved (`none`, in any case, spaces, hyphens, and underscores ignored): what
     * `{x_campfire_over: none}` sings a section over nothing by, so no grid is found or bound by it, and the app gives no
     * section such a name.
     */

    public fun isReservedName(name: String?): Boolean = SungOverDirectives.isReserved(name)

    /**
     * The style every lyric section of [text] names in its own style line, in order, each once: styles a section plays,
     * which a style nothing plays any longer is not.
     */
    public fun stylesOf(text: String): List<String> = ChordProParser.readAsWritten(text).groups.mapNotNull { it.styleName }.distinct()

    /**
     * [text] with every section that was sung over the grid [environment] sung over nothing, its directives taken out: what
     * removing that grid leaves of them. A section bound by a label writes no directive to take out.
     */
    internal fun withoutDirectivesFollowing(text: String, environment: Int): String {
        val reading = Reading(text)
        val following = reading.groups.indices.filter { index ->
            reading.groups[index].sungOver?.takeUnless { it.isImplicit }?.let { reading.finder.named(it.name)?.environment } == environment
        }
        return following.sortedDescending().fold(text) { written, index -> withSungOver(written, index, name = null, styleName = null, times = null) }
    }

    /**
     * [renamed], what renaming a grid or a section made of [text] (the same sections, only names changed), with every
     * section playing the grid it played before: a name changed finds another grid, or none, and a label changed binds
     * another section or lets one go ([com.pandulapeter.campfire.chordpro.model.SungOver.isImplicit]). A section that
     * played a grid names it as it is found now, in a directive of its own (one bound by a label gets one, since the
     * label no longer binds it), its style and times kept; one a new label would bind that played nothing says so
     * ([SungOverDirectives.NONE]), and one whose `none` only its old name needed has it taken out again, so that a name
     * typed letter by letter leaves no more behind than one written at once. A directive naming a grid the text does not
     * hold is left alone, and so is a section whose grid no name finds any longer (a name an earlier grid answers to).
     */
    internal fun withPlaysKept(text: String, renamed: String): String {
        val before = Reading(text)
        val after = Reading(renamed)
        if (before.groups.size != after.groups.size) return renamed
        val lines by lazy { ChordProLineScanner.read(text).associateBy { it.index } }
        fun isBoundWithoutDirective(text: String, index: Int) =
            Reading(withSungOver(text, index, name = null, styleName = null, times = null)).played(index) != null
        // Only the line written below: one saying more, or a style beside it, is the user's own.
        fun isNoneNoLongerNeeded(index: Int): Boolean {
            val group = before.groups[index]
            if (group.directive?.isNone != true || group.directiveLines.size > 1 || group.styleLines.isNotEmpty()) return false
            return lines[group.directiveLine]?.raw?.trim() == SungOverDirectives.lineOf(SungOverDirectives.NONE, times = null) &&
                isBoundWithoutDirective(text, index) && !isBoundWithoutDirective(renamed, index)
        }
        return before.groups.indices.fold(renamed) { written, index ->
            val was = before.played(index)
            val sungOver = after.groups[index].sungOver
            when {
                was == after.played(index) ->
                    if (was == null && isNoneNoLongerNeeded(index)) withSungOver(written, index, name = null, styleName = null, times = null) else written
                was == null -> if (sungOver?.isImplicit == true) withSungOver(written, index, SungOverDirectives.NONE, styleName = null, times = null) else written
                else -> {
                    val name = after.finder.names[was]?.takeIf { after.finder.named(it)?.environment == was } ?: return@fold written
                    val old = before.groups[index].sungOver
                    withSungOver(written, index, name, old?.styleName, old?.times)
                }
            }
        }
    }

    /** [text] parsed once, in the app's chord notation, with its sections as the file writes each once. */
    private class Reading(text: String) {
        val song: ChordProSong
        val groups: List<SectionGroup>

        /** The first section of the chorus each recall repeats, by block index ([SongReading.recalledFrom]). */
        val recalledFrom: Map<Int, Int>
        val finder by lazy { GridFinder(song) }

        /** The grid the section [index] of [groups] plays, by its environment, or null where it plays none. */
        fun played(index: Int) = groups[index].sungOver?.let { finder.of(it) }?.environment

        /** Every tab of the song, its bars and named chords read with no tuning (never its notes), by its environment. */
        val tabsByEnvironment by lazy {
            if (finder.tabNames.isEmpty()) emptyMap() else ChordProTabPlayback.tabsOf(song, UNTUNED_TAB_READER).associateBy { it.environment }
        }

        init {
            val reading = ChordProParser.readAsWritten(text)
            song = ChordProNotation.normalized(reading.song, ChordNotation.STANDARD)
            groups = reading.groups
            recalledFrom = reading.recalledFrom
        }
    }
}
