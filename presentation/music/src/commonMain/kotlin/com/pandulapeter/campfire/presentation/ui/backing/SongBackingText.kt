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
import com.pandulapeter.campfire.chordpro.grid.NewGridSection

/**
 * Edit backing's working text, a song's whole file, as it opens and as Save writes it. Both keep every line of the song
 * they have no reason to touch: the groovebox writes nothing but grids, the style, and `{time}` into a song.
 */
object SongBackingText {

    /** The bars of the section a song with no grid opens on: four, empty. */
    const val STARTING_BARS = 4

    /**
     * What Edit backing opens on for a song holding [text]: a built-in the song names by id alone ([builtIns]) as a copy
     * of its own, which the step grid edits as any style, and, where the song has no grid, [startingChart] ([startingChartOf])
     * above its first section ([ChordProGridSections.chartLineOf]).
     */
    fun openedTextOf(text: String, builtIns: List<Pair<String, BackingStyle>>, startingChart: List<NewGridSection>): String {
        val reading = BackingDraftReading(text)
        val namedBuiltIn = ChordProBacking.styleNameOf(reading.song.metadata)
            ?.takeIf { reading.style == null }
            ?.let { name -> builtIns.firstOrNull { it.first == name }?.second }
        val styled = namedBuiltIn?.let { BackingDraftText.withStyle(text, it) } ?: text
        return if (ChordProGridSections.sectionsOf(styled).isNotEmpty()) {
            styled
        } else {
            ChordProGridSections.withChartInserted(styled, ChordProGridSections.chartLineOf(styled), startingChart)
        }
    }

    /**
     * The chart a song with no grid opens on: one section labelled [label] of [STARTING_BARS] empty bars, which Chart
     * from chords' Create replaces with the song's own progression where the song has chords (`SongBacking.createChart`).
     */
    fun startingChartOf(label: String?) = listOf(NewGridSection(label = label, bars = List(STARTING_BARS) { emptyList() }))

    /**
     * What Save writes of [text], the working text: a style equal to a built-in ([builtIns], compared as read) named
     * alone by the built-in's id (`{x_campfire_backing: <id>}`), as a built-in picked in a song is named, its copy taken
     * out; every other line as it is.
     */
    fun savedTextOf(text: String, builtIns: List<Pair<String, BackingStyle>>): String {
        val style = BackingDraftText.styleOf(text) ?: return text
        val normalized = style.normalized()
        val id = builtIns.firstOrNull { (_, builtIn) -> builtIn.normalized() == normalized }?.first ?: return text
        return ChordProBacking.withStyleName(ChordProBacking.withoutStyle(text, style.name), id)
    }
}
