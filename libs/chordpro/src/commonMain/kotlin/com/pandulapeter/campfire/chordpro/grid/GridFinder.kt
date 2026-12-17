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
import com.pandulapeter.campfire.chordpro.model.SungOver

/**
 * The grids of [song] and every way a section finds one, built once per reading: each lookup by name is a map's, keyed as
 * [SungOverDirectives] compares names, so that a song of many sections sung over many grids is still read in linear time.
 */
internal class GridFinder(song: ChordProSong) {

    /** Every grid of the song, in the order [ChordProGrids.gridsOf] gives them. */
    val grids = ChordProGrids.gridsOf(song)

    val byEnvironment = grids.associateBy { it.environment }

    /** The plays of each of [grids], in their order, each read once however many sections are matched against it. */
    val gridPlays = grids.map(::GridPlays)

    private val playsByEnvironment = gridPlays.associateBy { it.grid.environment }

    /**
     * How many passes of [grid], one of [grids], a section sung over it as [sungOver] says plays, its [lines] being every
     * piece's in order: the directive's `times`, else the fewest passes, 1 to [MatchingGrid.MAX_TIMES], whose bars its
     * chords match ([ChordProSungBars.matches]), else 1. What the backing plays and what the section's chords are lit by.
     */
    fun timesOf(sungOver: SungOver, grid: PlayableGrid, lines: List<ChordProLine>): Int =
        sungOver.times ?: playsByEnvironment.getValue(grid.environment).matchingTimes(ChordProSungBars.Written(lines)) ?: 1

    /**
     * The name each grid is found by: its label, else, for an unlabelled one, the label of the section it stands in, else
     * that section's kind (`{start_of_intro}` is `intro`); null for an unlabelled one in an unnamed paragraph, and for one
     * whose name is reserved ([SungOverDirectives.isReserved]), which no directive finds.
     */
    val names: Map<Int, String?> = sectionNamesOf(song).let { sectionNames ->
        grids.associate { grid -> grid.environment to (grid.label ?: sectionNames[grid.environment])?.takeUnless(SungOverDirectives::isReserved) }
    }

    /** The grids of each name ([names]) by [SungOverDirectives.nameKeyOf], in the order the file writes them. */
    private val byName = grids.filter { names[it.environment] != null }.groupBy { SungOverDirectives.nameKeyOf(names.getValue(it.environment)!!) }

    /**
     * The name of each grid that name finds, by its environment, so that a directive naming it plays it: an unnamed grid,
     * and one a grid before it shares a name with, have none.
     */
    val findableNames: Map<Int, String> by lazy {
        names.mapNotNull { (environment, name) -> name?.takeIf { named(it)?.environment == environment }?.let { environment to it } }.toMap()
    }

    /** The hidden grids of each label by [SungOverDirectives.labelKeyOf], reserved and empty keys left out, in order. */
    private val hiddenByLabel = grids
        .filter { it.isHidden && it.label != null && !SungOverDirectives.isReserved(it.label) }
        .groupBy { SungOverDirectives.labelKeyOf(it.label.orEmpty()) }
        .filterKeys { it.isNotEmpty() }

    /**
     * The label of each tab of the song by its environment (`ChordProLine.Tab.environment`), reserved ones left out
     * ([SungOverDirectives.isReserved]): what a directive naming no grid finds a tab by ([tabsNamed]).
     */
    val tabNames: Map<Int, String> = buildMap {
        song.blocks.forEach { block ->
            (block as? ChordProBlock.Section)?.lines?.forEach { line ->
                if (line is ChordProLine.Tab && line.environment !in this) line.label?.takeUnless(SungOverDirectives::isReserved)?.let { put(line.environment, it) }
            }
        }
    }

    /** The tabs of each name ([tabNames]) by [SungOverDirectives.nameKeyOf], in the order the file writes them. */
    private val tabsByName = tabNames.entries.groupBy({ SungOverDirectives.nameKeyOf(it.value) }, { it.key })

    /**
     * The tabs a directive's [name] finds where it finds no grid ([named] first, so a grid of the name always wins), in
     * the order the file writes them: several where one riff is written for several instruments, of which the one shown
     * the reader plays. Never by a label alone ([SungOver.isImplicit]), which binds only a hidden grid.
     */
    fun tabsNamed(name: String): List<Int> = if (named(name) != null) emptyList() else tabsByName[SungOverDirectives.nameKeyOf(name)].orEmpty()

    /** The name of each ABC tune of the song by its environment ([ChordProTunes.namesOf]), reserved ones left out. */
    val tuneNames: Map<Int, String> = ChordProTunes.namesOf(song).filterValues { !SungOverDirectives.isReserved(it) }

    /** The tunes of each name ([tuneNames]) by [SungOverDirectives.nameKeyOf], in the order the file writes them. */
    private val tunesByName = tuneNames.entries.groupBy({ SungOverDirectives.nameKeyOf(it.value) }, { it.key })

    /**
     * The ABC tunes a directive's [name] finds where it finds neither a grid nor a tab ([named], [tabsNamed]: what the
     * file named before tunes could be sung over keeps playing it), in the order the file writes them. Never by a label
     * alone ([SungOver.isImplicit]).
     */
    fun tunesNamed(name: String): List<Int> =
        if (named(name) != null || tabsByName.containsKey(SungOverDirectives.nameKeyOf(name))) emptyList() else tunesByName[SungOverDirectives.nameKeyOf(name)].orEmpty()

    /** The first grid, in the order the file writes them, whose name ([names]) is [name], in any case, trimmed. */
    fun named(name: String): PlayableGrid? = byName[SungOverDirectives.nameKeyOf(name)]?.first()

    /**
     * The grid [sungOver] plays: the one its directive's name answers to ([named]), or, bound by a label with no directive
     * ([SungOver.isImplicit]), the first hidden grid of that label, so a grid shown at its own place is never played again
     * unasked.
     */
    fun of(sungOver: SungOver): PlayableGrid? = playedBy(sungOver).firstOrNull()

    /** Every grid [sungOver] finds as [of] does, the one it plays first: the others are shadowed by it. */
    fun playedBy(sungOver: SungOver): List<PlayableGrid> = if (sungOver.isImplicit) {
        hiddenByLabel[SungOverDirectives.labelKeyOf(sungOver.name)]
    } else {
        byName[SungOverDirectives.nameKeyOf(sungOver.name)]
    }.orEmpty()

    /** The name of the section each grid's first line stands in, by its environment. */
    private fun sectionNamesOf(song: ChordProSong): Map<Int, String?> {
        val names = mutableMapOf<Int, String?>()
        song.blocks.filterIsInstance<ChordProBlock.Section>().forEach { section ->
            section.lines.forEach { line ->
                if (line is ChordProLine.Grid && line.environment !in names) names[line.environment] = section.label ?: ChordProPlays.kindNameOf(section.type)
            }
        }
        return names
    }
}
