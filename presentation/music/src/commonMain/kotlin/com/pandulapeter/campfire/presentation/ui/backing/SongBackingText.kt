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
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin

/**
 * The song editor's Backing pane's text, a song's whole file, as it is read and as it is written back. Both keep every line of the song
 * they have no reason to touch: the groovebox writes nothing but grids, the style, and `{time}` into a song.
 */
object SongBackingText {

    /** The bars of a section added to a song with no grid: four, empty. */
    const val STARTING_BARS = 4

    /**
     * What the Backing pane reads a song holding [text] as: a built-in the song or a section names by id alone
     * ([builtIns]) as a copy of its own, which the step grid edits as any style, and, where the song has no grid,
     * [startingChart] ([startingChartOf]) above its first section ([ChordProGridSections.chartLineOf]).
     */
    fun openedTextOf(text: String, builtIns: List<Pair<String, BackingStyle>>, startingChart: List<NewGridSection>): String {
        val reading = BackingDraftReading(text)
        val namedBuiltIn = ChordProBacking.styleNameOf(reading.song.metadata)
            ?.takeIf { reading.style == null }
            ?.let { name -> builtIns.firstOrNull { it.first == name }?.second }
        val songStyled = namedBuiltIn?.let { BackingDraftText.withStyle(text, it) } ?: text
        val ownNames = ChordProBacking.stylesIn(songStyled).map { it.name }.toSet()
        // A section naming a built-in by id is given the copy, named as the copy is, unless the text has a style of that name.
        val styled = reading.playedSectionGrooves.filter { it !in ownNames }.fold(songStyled) { written, id ->
            builtIns.firstOrNull { it.first == id }?.second?.let { ChordProBacking.withStyleReplaced(written, id, it) } ?: written
        }
        return if (ChordProGridSections.sectionsOf(styled).isNotEmpty()) {
            styled
        } else {
            ChordProGridSections.withChartInserted(styled, ChordProGridSections.chartLineOf(styled), startingChart)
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
     * The chart a song with no grid opens on: one section labelled [label] of [STARTING_BARS] empty bars, which Chart
     * from chords' Create replaces with the song's own progression where the song has chords (`SongBacking.createChart`).
     */
    fun startingChartOf(label: String?) = listOf(NewGridSection(label = label, bars = List(STARTING_BARS) { emptyList() }))

    /**
     * What Save writes of [text], the working text: each groove (the song's and its sections') equal to a built-in
     * ([builtIns], compared as read) named alone by the built-in's id (`{x_campfire_backing: <id>}`, or the start line's
     * attribute), as a built-in picked in a song is named, its copy taken out; every other line as it is
     * ([BackingDraftText.withBuiltInsNamed]).
     */
    fun savedTextOf(text: String, builtIns: List<Pair<String, BackingStyle>>) = BackingDraftText.withBuiltInsNamed(text) { style ->
        val normalized = style.normalized()
        builtIns.firstOrNull { (_, builtIn) -> builtIn.normalized() == normalized }?.first
    }

    /**
     * A song's [text] with the section of the grid [environment] playing [choice], picked on song details, or the song's
     * groove where that is null: a built-in picked as it ships named by its id alone, as Save names one
     * ([savedTextOf]), anything else a copy written as a block of the song's own, over one of its name. The groove the
     * section played before goes with it where nothing else plays it and the song defines it; a built-in named by id has
     * no block to take, and the song's own `{x_campfire_backing}` line is never touched. Every other line is kept.
     */
    fun withSectionGroove(text: String, environment: Int, choice: GrooveChoice?): String =
        withGroovePicked(text, ChordProGridSections.groovesOf(text).getOrNull(environment), choice) { written, groove ->
            ChordProGridSections.withGroove(written, environment, groove)
        }

    /**
     * A song's [text] with the lyric section whose `{x_campfire_bars}` is [sung] (its ordinal) playing [choice], or its
     * grid's groove where that is null, written into the directive's `backing` as [withSectionGroove] writes a grid's.
     */
    fun withSungGroove(text: String, sung: Int, choice: GrooveChoice?): String {
        val before = ChordProSungSections.sectionsOf(text).firstOrNull { it.sungOver?.ordinal == sung }?.sungOver?.groove
        return withGroovePicked(text, before, choice) { written, groove -> ChordProSungSections.withSungGroove(written, sung, groove) }
    }

    /**
     * [text] with [choice] named by [write] (null for none): a built-in by its id, anything else a copy written as a block
     * of the song's own; the groove [before] played then taken out where nothing plays it any longer and the song defines it.
     */
    private fun withGroovePicked(text: String, before: String?, choice: GrooveChoice?, write: (String, String?) -> String): String {
        val builtInId = (choice?.origin as? GrooveOrigin.BuiltIn)?.id
        val written = when {
            choice == null -> write(text, null)
            builtInId != null -> write(text, builtInId)
            else -> choice.style.normalized().let { style -> write(ChordProBacking.withStyle(text, style), style.name) }
        }
        val reading = BackingDraftReading(written)
        val isStillPlayed = before == null ||
            ChordProBacking.styleNameOf(reading.song.metadata) == before ||
            before in reading.playedSectionGrooves ||
            ChordProBacking.styleIn(written, before) == null
        return if (isStillPlayed) written else ChordProBacking.withoutStyle(written, before)
    }
}
