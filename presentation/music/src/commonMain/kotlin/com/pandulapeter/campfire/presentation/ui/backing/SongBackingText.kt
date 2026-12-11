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
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.NewGridSection

/**
 * The song editor's Backing pane's text, a song's whole file, as it is read and as it is written back. Both keep every line of the song
 * they have no reason to touch: the groovebox writes nothing but grids, the style, and `{time}` into a song.
 */
object SongBackingText {

    /** The bars of a section added to a song with no grid: four, empty. */
    const val STARTING_BARS = 4

    /**
     * What the Backing pane reads a song holding [text] as: a built-in the song or a section names by id alone
     * ([builtIns]) as a copy of its own ([builtInCopiesOf]), which the step grid edits as any style.
     */
    fun openedTextOf(text: String, builtIns: List<Pair<String, BackingStyle>>): String =
        builtInCopiesOf(text, builtIns).entries.fold(text) { written, (id, name) ->
            val builtIn = builtIns.first { it.first == id }.second
            ChordProBacking.withStyleReplaced(written, id, builtIn.copy(name = name))
        }

    /**
     * The copies [openedTextOf] makes of the built-ins the song [text] names by id alone ([builtIns]: the song's
     * own groove line where it defines no block of that name, and each section's), by id: one copy per built-in,
     * named as the built-in is shown unless a groove of the song is named so already, then apart from every name of the
     * song ([numberedGrooveName]), so that a block of the song's own is never written over by a built-in's copy, nor two
     * rows of one name open one groove. What [savedTextOf] names by the id again while unchanged.
     */
    fun builtInCopiesOf(text: String, builtIns: List<Pair<String, BackingStyle>>): Map<String, String> {
        val reading = BackingDraftReading(text)
        val own = ChordProBacking.stylesIn(text).map { it.normalized().name }.toSet()
        val songs = ChordProBacking.styleNameOf(reading.song)?.takeIf { reading.style == null }
        val ids = (listOfNotNull(songs) + reading.playedSectionGrooves).distinct().filter { id -> id !in own && builtIns.any { it.first == id } }
        val taken = (own + reading.referencedGrooves).toMutableSet()
        return ids.associateWith { id ->
            numberedGrooveName(builtIns.first { it.first == id }.second.normalized().name, taken - id).also { taken += it }
        }
    }

    /**
     * The first section of a song with no grid, as the editor's Visual pane's Add bars writes it: one section
     * labelled [label] of [STARTING_BARS] empty bars.
     */
    fun startingChartOf(label: String?) = listOf(NewGridSection(label = label, bars = List(STARTING_BARS) { emptyList() }))

    /**
     * What Save writes of [text], the working text: every groove as its full definition, a groove made in a song from a
     * starting point included, so a song's file names no built-in by its id for a groove of its own. Only the built-ins
     * the file already named by id, opened as copies ([copies], [builtInCopiesOf]), go back to their id while each is
     * still the built-in under the name it was opened with (a `{x_campfire_groove: <id>}` line),
     * so that a file is not rewritten until its grooves are edited; every other line as it is.
     */
    fun savedTextOf(text: String, builtIns: List<Pair<String, BackingStyle>>, copies: Map<String, String>) =
        copies.entries.fold(text) { written, (id, name) ->
            val style = ChordProBacking.styleIn(written, name)?.normalized()
            val builtIn = builtIns.firstOrNull { it.first == id }?.second?.copy(name = name)?.normalized()
            if (style != null && style.isFullyRead && style == builtIn) ChordProBacking.withStyleReferenced(written, name, id) else written
        }

    /**
     * A song's [text] with the section of the grid [environment] playing the groove the text names [groove] (a block of
     * its own, or a built-in by its id), picked on the editor's Visual pane, or the song's groove where that is null: one name is one
     * groove, so nothing is copied, and the groove the section played before stays in the file, which keeps every groove
     * it holds until one is removed. Every other line is kept.
     */
    fun withSectionGroove(text: String, environment: Int, groove: String?): String = ChordProGridSections.withGroove(text, environment, groove)

    /**
     * A song's [text] with the lyric section whose `{x_campfire_over}` is [sung] (its ordinal) playing [groove], or its
     * grid's groove where that is null, written as its own groove line as [withSectionGroove] writes a grid's.
     */
    fun withSungGroove(text: String, sung: Int, groove: String?): String = ChordProSungSections.withSungGroove(text, sung, groove)
}
