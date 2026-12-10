/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProOwnGrids
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.NewGridSection
import com.pandulapeter.campfire.chordpro.grid.OwnGrid
import com.pandulapeter.campfire.chordpro.grid.SungSection

/**
 * The song editor's Backing pane's text, a song's whole file, as it is read and as it is written back. Both keep every line of the song
 * they have no reason to touch: the groovebox writes nothing but grids, the style, and `{time}` into a song.
 */
object SongBackingText {

    /** The bars of a section added to a song with no grid: four, empty. */
    const val STARTING_BARS = 4

    /**
     * What the Backing pane reads a song holding [text] as: a built-in the song or a section names by id alone
     * ([builtIns]) as a copy of its own ([builtInCopiesOf]), which the step grid edits as any style, and, where the song
     * has no grid, [startingChart] ([startingChartOf]) above its first section ([ChordProGridSections.chartLineOf]).
     */
    fun openedTextOf(text: String, builtIns: List<Pair<String, BackingStyle>>, startingChart: List<NewGridSection>): String {
        val styled = builtInCopiesOf(text, builtIns).entries.fold(text) { written, (id, name) ->
            val builtIn = builtIns.first { it.first == id }.second
            ChordProBacking.withStyleReplaced(written, id, builtIn.copy(name = name))
        }
        return if (ChordProGridSections.sectionsOf(styled).isNotEmpty()) {
            styled
        } else {
            ChordProGridSections.withChartInserted(styled, ChordProGridSections.chartLineOf(styled), startingChart)
        }
    }

    /**
     * The copies [openedTextOf] makes of the built-ins the song [text] names by id alone ([builtIns]: the song's
     * `{x_campfire_backing}` where it defines no block of that name, and each section's), by id: one copy per built-in,
     * named as the built-in is shown unless a groove of the song is named so already, then apart from every name of the
     * song ([numberedGrooveName]), so that a block of the song's own is never written over by a built-in's copy, nor two
     * rows of one name open one groove. What [savedTextOf] names by the id again while unchanged.
     */
    fun builtInCopiesOf(text: String, builtIns: List<Pair<String, BackingStyle>>): Map<String, String> {
        val reading = BackingDraftReading(text)
        val own = ChordProBacking.stylesIn(text).map { it.normalized().name }.toSet()
        val songs = ChordProBacking.styleNameOf(reading.song.metadata)?.takeIf { reading.style == null }
        val ids = (listOfNotNull(songs) + reading.playedSectionGrooves).distinct().filter { id -> id !in own && builtIns.any { it.first == id } }
        val taken = (own + reading.referencedGrooves).toMutableSet()
        return ids.associateWith { id ->
            numberedGrooveName(builtIns.first { it.first == id }.second.normalized().name, taken - id).also { taken += it }
        }
    }

    /**
     * What the Backing pane reads a song holding [text] as ([openedTextOf], its style), with [chart] written as hidden grids,
     * each sung over by the sections of [sung] (Chart from chords' sections, as `ChordProChartFromChords.sungSectionsOf`
     * reads them) [sungBy] names by their index there, and written before the first of them ([ChordProOwnGrids]). Null
     * where the song's lyric sections cannot be told apart as the sheet listed them, for its caller to write the chart
     * above the song instead.
     */
    fun openedTextWithHiddenChart(
        text: String,
        builtIns: List<Pair<String, BackingStyle>>,
        sung: List<SungSection>,
        chart: List<NewGridSection>,
        sungBy: List<List<Int>>,
    ): String? {
        val styled = openedTextOf(text, builtIns, startingChart = emptyList())
        val lyrics = ChordProSungSections.sectionsOf(styled).filter { it.lines.isNotEmpty() }
        if (lyrics.size != sung.size || lyrics.zip(sung).any { (lyric, section) -> lyric.lines != section.lines }) return null
        return ChordProOwnGrids.withOwnGrids(styled, chart.zip(sungBy) { grid, indices -> OwnGrid(grid, indices.map { lyrics[it].section }) })
    }

    /**
     * The first section of a song with no grid, as the editor's Backing pane's Add section writes it: one section
     * labelled [label] of [STARTING_BARS] empty bars.
     */
    fun startingChartOf(label: String?) = listOf(NewGridSection(label = label, bars = List(STARTING_BARS) { emptyList() }))

    /**
     * What Save writes of [text], the working text: each groove (the song's and its sections') equal to a built-in
     * ([builtIns], compared as read) named alone by the built-in's id (`{x_campfire_backing: <id>}`, or the start line's
     * attribute), as a built-in picked in a song is named, its copy taken out, a copy named apart as it was opened
     * ([copies], [builtInCopiesOf]) too while its content is the built-in's; every other line as it is
     * ([BackingDraftText.withBuiltInsNamed]).
     */
    fun savedTextOf(text: String, builtIns: List<Pair<String, BackingStyle>>, copies: Map<String, String> = emptyMap()) =
        BackingDraftText.withBuiltInsNamed(text) { style ->
            val normalized = style.normalized()
            builtIns.firstOrNull { (_, builtIn) -> builtIn.normalized() == normalized }?.first
                ?: copies.entries.firstOrNull { (id, name) ->
                    name == normalized.name && builtIns.firstOrNull { it.first == id }?.second?.copy(name = name)?.normalized() == normalized
                }?.key
        }

    /**
     * A song's [text] with the section of the grid [environment] playing the groove the text names [groove] (a block of
     * its own, or a built-in by its id), picked on song details, or the song's groove where that is null: one name is one
     * groove, so nothing is copied. The groove the section played before goes with it where nothing else plays it and the
     * song defines it; a built-in named by id has no block to take, and the song's own `{x_campfire_backing}` line is
     * never touched. Every other line is kept.
     */
    fun withSectionGroove(text: String, environment: Int, groove: String?): String =
        withGrooveNamed(text, ChordProGridSections.groovesOf(text).getOrNull(environment), groove) { written, name ->
            ChordProGridSections.withGroove(written, environment, name)
        }

    /**
     * A song's [text] with the lyric section whose `{x_campfire_over}` is [sung] (its ordinal) playing [groove], or its
     * grid's groove where that is null, written into the directive's `backing` as [withSectionGroove] writes a grid's.
     */
    fun withSungGroove(text: String, sung: Int, groove: String?): String {
        val before = ChordProSungSections.sectionsOf(text).firstOrNull { it.sungOver?.ordinal == sung }?.sungOver?.groove
        return withGrooveNamed(text, before, groove) { written, name -> ChordProSungSections.withSungGroove(written, sung, name) }
    }

    /**
     * [text] with [groove] named by [write] (null for none), the groove [before] played then taken out where nothing plays
     * it any longer and the song defines it.
     */
    private fun withGrooveNamed(text: String, before: String?, groove: String?, write: (String, String?) -> String): String {
        val written = write(text, groove)
        val isStillPlayed = before == null ||
            before in BackingDraftReading(written).referencedGrooves ||
            ChordProBacking.styleIn(written, before) == null
        return if (isStillPlayed) written else ChordProBacking.withoutStyle(written, before)
    }
}
