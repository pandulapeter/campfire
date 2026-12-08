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

import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SongBackingTextTest {

    private val folk = BackingStyle(
        name = "Folk",
        tracks = listOf(
            BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false), BackingStep.Rest)))),
            BackingTrack(name = null, instrument = "bass", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hold)))),
        ),
    )
    private val builtIns = listOf("folk" to folk)
    private val chart = SongBackingText.startingChartOf("Verse")

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    @Test
    fun `a song with no grid opens on one empty section of four bars above its first section`() {
        val song = text("{title: Song}", "{key: G}", "", "{start_of_verse}", "[G]Words", "{end_of_verse}")
        val opened = SongBackingText.openedTextOf(song, builtIns, chart)
        assertEquals(
            text(
                "{title: Song}", "{key: G}", "",
                "{start_of_grid: Verse}", "| . | . | . | . |", "{end_of_grid}", "",
                "{start_of_verse}", "[G]Words", "{end_of_verse}",
            ),
            opened,
        )
        assertEquals(listOf("Verse"), ChordProGridSections.sectionsOf(opened).map { it.label })
    }

    @Test
    fun `a song with a grid opens as it is`() {
        val song = text("{title: Song}", "", "{start_of_grid}", "| G . . . | C . . . |", "{end_of_grid}", "", "Words")
        assertEquals(song, SongBackingText.openedTextOf(song, builtIns, chart))
    }

    @Test
    fun `a built in named by id opens as a copy and is saved by its id alone when unchanged`() {
        val song = text("{title: Song}", "{x_campfire_backing: folk}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}", "", "Words")
        val opened = SongBackingText.openedTextOf(song, builtIns, chart)
        assertEquals(folk.normalized(), BackingDraftText.styleOf(opened))
        assertEquals(song, SongBackingText.savedTextOf(opened, builtIns))
    }

    @Test
    fun `an edited copy of a built in is saved as a style of the song’s own`() {
        val song = text("{title: Song}", "{x_campfire_backing: folk}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}")
        val opened = SongBackingText.openedTextOf(song, builtIns, chart)
        val edited = BackingDraftText.withEditedStyle(opened, folk.copy(tracks = folk.tracks.take(1)))
        val saved = SongBackingText.savedTextOf(edited, builtIns)
        assertEquals(edited, saved)
        assertTrue("x_campfire_style" in saved)
    }

    @Test
    fun `a section naming a built in by id opens on a copy of it and is saved by the id alone when unchanged`() {
        val song = text(
            "{title: Song}", "",
            "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}", "",
            "{start_of_grid: label=\"Chorus\" x_campfire_backing=\"folk\"}", "| C . . . |", "{end_of_grid}",
        )
        val opened = SongBackingText.openedTextOf(song, builtIns, chart)
        assertEquals(listOf(null, "Folk"), ChordProGridSections.groovesOf(opened))
        assertEquals(folk.normalized(), BackingDraftReading(opened).grooveNamed("Folk"))
        assertEquals(song, SongBackingText.savedTextOf(opened, builtIns))
    }

    @Test
    fun `a song with no style is saved as it is`() {
        val song = text("{title: Song}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}")
        assertEquals(song, SongBackingText.savedTextOf(song, builtIns))
    }
}
