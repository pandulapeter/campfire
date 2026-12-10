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

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.model.SungOver

/**
 * One grid played at one place of a song ([ChordProPlays.playsOf]): a grid at its own place, or the grid a lyric section is
 * sung over, at the section's.
 *
 * @param sung The [com.pandulapeter.campfire.chordpro.model.SungOver.ordinal] of the section sung over [grid], or null for
 *   a grid played where it is written. With [PlayableGrid.environment] it names the play, so a grid played twice lights
 *   only where it is heard.
 * @param groove The groove the section's directive names (`backing`), or null where it names none or [sung] is null.
 * @param times How many passes of [grid] ([PlayableGrid.pass]) play here in a row ([ChordProPlays.timesOf]), 1 for a grid
 *   at its place, which plays as written, every pass of it.
 * @param tempo The `{tempo}` in force where the play is heard, as the file writes it, null where the song names none: the
 *   grid's own ([PlayableGrid.tempo]) at its place, the one in force at a sung section's. Its time signature is always
 *   its grid's ([PlayableGrid.time]), the bars being the grid's.
 */
public data class SongPlay(
    val grid: PlayableGrid,
    val sung: Int?,
    val groove: String?,
    val times: Int = 1,
    val tempo: String? = grid.tempo,
) {

    /**
     * The bars the play holds, in the order they are heard: at its place [grid]'s heard bars [times] times, sung over it
     * [times] of its passes, at most a grid's most heard bars. What every consumer reads, so that a bar's index here is
     * the one a section's chords are matched by.
     */
    public val bars: List<GridPlayedBar> = if (sung == null) grid.barsPlayed(times) else grid.passesPlayed(times)
}

/** The one order a song's grids are heard in, which the backing's loop, the song's screen, and the chord lane all read. */
public object ChordProPlays {

    /**
     * Every play of [song] in the order of its blocks: each grid that is not hidden at the place of its first line (as
     * [ChordProGrids.gridsOf] orders them), and each section sung over a grid ([ChordProBlock.Section.sungOver]) that grid
     * again at the section's place, a recalled chorus sung over one playing it once more. A name no grid answers to
     * ([gridOf]) plays nothing. Each grid keeps the tempo and the time in force at its own first line; a sung section
     * plays at the tempo in force at its own place ([SongPlay.tempo]).
     */
    public fun playsOf(song: ChordProSong): List<SongPlay> {
        val grids = ChordProGrids.gridsOf(song)
        if (grids.isEmpty()) return emptyList()
        val byEnvironment = grids.associateBy { it.environment }
        val names = sectionNamesOf(song)
        val sungLines = sungLinesOf(song)
        val plays = mutableListOf<SongPlay>()
        val seen = mutableSetOf<Int>()
        var tempo = song.metadata.tempo
        fun sung(section: ChordProBlock.Section?) {
            val sungOver = section?.sungOver ?: return
            gridOf(grids, names, sungOver)?.let {
                val times = timesOf(sungOver, it, sungLines[sungOver.ordinal].orEmpty())
                plays += SongPlay(grid = it, sung = sungOver.ordinal, groove = sungOver.groove, times = times, tempo = tempo)
            }
        }
        // A recalled chorus draws the grids it holds again, but they are heard once, where they are written.
        song.blocks.forEach { block ->
            when (block) {
                is ChordProBlock.Section -> {
                    if (!block.isContinuation) sung(block)
                    block.lines.forEach { line ->
                        if (line is ChordProLine.Grid && seen.add(line.environment)) {
                            byEnvironment[line.environment]?.takeUnless { it.isHidden }?.let { plays += SongPlay(grid = it, sung = null, groove = null) }
                        }
                    }
                }
                is ChordProBlock.ChorusRecall -> sung(block.blocks.firstOrNull { it is ChordProBlock.Section } as ChordProBlock.Section?)
                is ChordProBlock.Timing -> tempo = block.tempo
                else -> Unit
            }
        }
        return plays
    }

    /**
     * How many passes of [grid] a section sung over it as [sungOver] says plays, its [lines] being every piece's in order:
     * the directive's `times`, else the fewest passes, 1 to [MatchingGrid.MAX_TIMES], whose bars its chords match
     * ([ChordProSungBars.matches]), else 1. What the backing plays and what the section's chords are lit by.
     */
    public fun timesOf(sungOver: SungOver, grid: PlayableGrid, lines: List<ChordProLine>): Int = sungOver.times ?: matchingTimesOf(grid, lines) ?: 1

    /** The fewest passes of [grid], 1 to [MatchingGrid.MAX_TIMES], whose bars the chords of [lines] match, or null. */
    internal fun matchingTimesOf(grid: PlayableGrid, lines: List<ChordProLine>): Int? =
        (1..MatchingGrid.MAX_TIMES).firstOrNull { ChordProSungBars.matches(lines, grid.passesPlayed(it)) }

    /** The lines of every section of [song] sung over a grid, every piece in order, by its [SungOver.ordinal]. */
    private fun sungLinesOf(song: ChordProSong): Map<Int, List<ChordProLine>> = song.blocks.filterIsInstance<ChordProBlock.Section>()
        .mapNotNull { section -> section.sungOver?.let { it.ordinal to section.lines } }
        .groupBy({ it.first }, { it.second })
        .mapValues { it.value.flatten() }

    /**
     * The environment of the grid of [song] the name [name] answers to ([gridNamed]), or null where none does: what the
     * text edits of a section's directive follow a grid by.
     */
    internal fun environmentNamed(song: ChordProSong, name: String): Int? =
        gridNamed(ChordProGrids.gridsOf(song), sectionNamesOf(song), name)?.environment

    /** The environment of the grid of [song] a section sung over as [sungOver] plays ([gridOf]), or null. */
    internal fun environmentOf(song: ChordProSong, sungOver: SungOver): Int? = gridOf(ChordProGrids.gridsOf(song), sectionNamesOf(song), sungOver)?.environment

    /**
     * The grid [sungOver] plays: the one its directive's name answers to ([gridNamed]), or, bound by a label with no
     * directive ([SungOver.isImplicit]), the first hidden grid of that label, so a grid shown at its own place is never
     * played again unasked.
     */
    private fun gridOf(grids: List<PlayableGrid>, sectionNames: Map<Int, String?>, sungOver: SungOver) = if (sungOver.isImplicit) {
        grids.firstOrNull { it.isHidden && SungOverDirectives.bindsByLabel(sungOver.name, it.label) }
    } else {
        gridNamed(grids, sectionNames, sungOver.name)
    }

    /**
     * The name each grid of [song] is found by: its label, else, for an unlabelled one, the label of the section it stands
     * in, else that section's kind (`{start_of_intro}` is `intro`); null for an unlabelled one in an unnamed paragraph, and
     * for one whose name is reserved ([SungOverDirectives.isReserved]), which no directive finds.
     */
    internal fun gridNamesOf(song: ChordProSong): Map<Int, String?> {
        val sectionNames = sectionNamesOf(song)
        return ChordProGrids.gridsOf(song).associate { grid ->
            grid.environment to (grid.label ?: sectionNames[grid.environment])?.takeUnless(SungOverDirectives::isReserved)
        }
    }

    /** The first grid, in the order the file writes them, whose name ([gridNamesOf]) is [name], in any case, trimmed. */
    private fun gridNamed(grids: List<PlayableGrid>, sectionNames: Map<Int, String?>, name: String) =
        grids.firstOrNull { SungOverDirectives.matches(name, it.label ?: sectionNames[it.environment]) }

    /** The name of the section each grid's first line stands in, by its environment. */
    private fun sectionNamesOf(song: ChordProSong): Map<Int, String?> {
        val names = mutableMapOf<Int, String?>()
        song.blocks.filterIsInstance<ChordProBlock.Section>().forEach { section ->
            section.lines.forEach { line ->
                if (line is ChordProLine.Grid && line.environment !in names) names[line.environment] = section.label ?: kindNameOf(section.type)
            }
        }
        return names
    }

    /** The name of a section of [type] by its kind (`{start_of_intro}` is `intro`), or null for an unnamed paragraph. */
    internal fun kindNameOf(type: SectionType) = when (type) {
        SectionType.Verse -> "verse"
        SectionType.Chorus -> "chorus"
        SectionType.Bridge -> "bridge"
        is SectionType.Custom -> type.name
        SectionType.Paragraph -> null
    }
}
