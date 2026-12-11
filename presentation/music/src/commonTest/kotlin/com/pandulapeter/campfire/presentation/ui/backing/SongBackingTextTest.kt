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
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    @Test
    fun `a song with a grid opens as it is`() {
        val song = text("{title: Song}", "", "{start_of_grid}", "| G . . . | C . . . |", "{end_of_grid}", "", "Words")
        assertEquals(song, SongBackingText.openedTextOf(song, builtIns))
    }

    @Test
    fun `a built in named by id opens as a copy and is saved by its id alone when unchanged`() {
        val song = text("{title: Song}", "{x_campfire_style: folk}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}", "", "Words")
        val opened = SongBackingText.openedTextOf(song, builtIns)
        assertEquals(folk.normalized(), BackingDraftText.styleOf(opened))
        assertEquals(song, SongBackingText.savedTextOf(opened, builtIns, SongBackingText.builtInCopiesOf(song, builtIns)))
    }

    @Test
    fun `an edited copy of a built in is saved as a style of the song’s own`() {
        val song = text("{title: Song}", "{x_campfire_style: folk}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}")
        val opened = SongBackingText.openedTextOf(song, builtIns)
        val edited = BackingDraftText.withEditedStyle(opened, folk.copy(tracks = folk.tracks.take(1)))
        val saved = SongBackingText.savedTextOf(edited, builtIns, SongBackingText.builtInCopiesOf(song, builtIns))
        assertEquals(edited, saved)
        assertTrue("x_campfire_start_of_style" in saved)
    }

    @Test
    fun `a section naming a built in by id opens on a copy of it and is saved by the id alone when unchanged`() {
        val song = text(
            "{title: Song}", "",
            "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}", "",
            "{start_of_grid: label=\"Chorus\"}", "{x_campfire_style: folk}", "| C . . . |", "{end_of_grid}",
        )
        val opened = SongBackingText.openedTextOf(song, builtIns)
        assertEquals(listOf(null, "Folk"), ChordProGridSections.stylesOf(opened))
        assertEquals(folk.normalized(), BackingDraftReading(opened).styleNamed("Folk"))
        assertEquals(song, SongBackingText.savedTextOf(opened, builtIns, SongBackingText.builtInCopiesOf(song, builtIns)))
    }

    @Test
    fun `a copy of a built in holding what this version cannot read is never saved by the id alone`() {
        val song = text("{title: Song}", "{x_campfire_style: folk}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}")
        val opened = SongBackingText.openedTextOf(song, builtIns)
        val later = opened.replace("time=\"4/4\"", "time=\"4/4\" humanize=\"0.2\"")
        assertEquals(later, SongBackingText.savedTextOf(later, builtIns, SongBackingText.builtInCopiesOf(song, builtIns)))
    }

    @Test
    fun `a style made from a built in is saved in full and never by the id`() {
        val song = text("{title: Song}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}")
        val made = BackingDraftText.withStyle(song, folk)
        val saved = SongBackingText.savedTextOf(made, builtIns, SongBackingText.builtInCopiesOf(song, builtIns))
        assertEquals(made, saved)
        assertEquals(folk.normalized(), BackingDraftText.styleOf(saved))
    }

    @Test
    fun `a song with no style is saved as it is`() {
        val song = text("{title: Song}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}")
        assertEquals(song, SongBackingText.savedTextOf(song, builtIns, SongBackingText.builtInCopiesOf(song, builtIns)))
    }

    @Test
    fun `a section given a style the file holds names it and copies nothing`() {
        val song = withFolk("{title: Song}", "", "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}", "", "{start_of_grid: Chorus}", "| C . . . |", "{end_of_grid}")
        val picked = SongBackingText.withSectionStyle(song, environment = 1, styleName = "Folk")
        assertEquals(listOf(null, "Folk"), ChordProGridSections.stylesOf(picked))
        assertEquals(1, Regex("x_campfire_start_of_style").findAll(picked).count())
        assertEquals(folk.normalized(), BackingDraftReading(picked).styleNamed("Folk"))
    }

    @Test
    fun `a section given a built in the song names by id is named by that id alone`() {
        val song = text("{title: Song}", "{x_campfire_style: folk}", "", "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}")
        val picked = SongBackingText.withSectionStyle(song, environment = 0, styleName = "folk")
        assertEquals(listOf("folk"), ChordProGridSections.stylesOf(picked))
        assertFalse("x_campfire_start_of_style" in picked)
    }

    @Test
    fun `the song’s style picked for a section takes its own away and keeps the block nothing plays any more`() {
        val song = withFolk("{title: Song}", "", "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}")
        val picked = SongBackingText.withSectionStyle(song, environment = 0, styleName = "Folk")
        val cleared = SongBackingText.withSectionStyle(picked, environment = 0, styleName = null)
        assertEquals(listOf(null), ChordProGridSections.stylesOf(cleared))
        assertEquals(folk.normalized(), BackingDraftReading(cleared).styleNamed("Folk"))
    }

    @Test
    fun `a style removed is gone from the file and every section naming it plays the song’s style`() {
        val song = withFolk("{title: Song}", "{x_campfire_style: Folk}", "", "{start_of_grid: label=\"Verse\"}", "{x_campfire_style: Folk}", "| G . . . |", "{end_of_grid}", "", "{x_campfire_over: label=\"Verse\"}", "{x_campfire_style: Folk}", "[G]Words")
        val removed = BackingDraftText.withStyleRemoved(song, "Folk")
        assertEquals(null, ChordProBacking.styleIn(removed, "Folk"))
        assertEquals(listOf(null), ChordProGridSections.stylesOf(removed))
        assertEquals(emptyList(), ChordProSungSections.stylesOf(removed))
        // The song's own style removed leaves the song on the automatic style.
        assertEquals(null, BackingDraftReading(removed).style)
    }

    @Test
    fun `a style the song or another section still plays keeps its block`() {
        val song = withFolk("{title: Song}", "", "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}", "", "{start_of_grid: Chorus}", "| C . . . |", "{end_of_grid}")
        val both = listOf(0, 1).fold(song) { text, environment -> SongBackingText.withSectionStyle(text, environment, "Folk") }
        val cleared = SongBackingText.withSectionStyle(both, environment = 0, styleName = null)
        assertEquals(listOf(null, "Folk"), ChordProGridSections.stylesOf(cleared))
        assertEquals(folk.normalized(), BackingDraftReading(cleared).styleNamed("Folk"))
    }

    @Test
    fun `a sung section’s style is written after its directive and its block stays when nothing plays it`() {
        val song = withFolk("{title: Song}", "", "{start_of_grid: Intro}", "| G . . . |", "{end_of_grid}", "", "{x_campfire_over: Intro}", "[G]Words")
        val picked = SongBackingText.withSungStyle(song, sung = 0, styleName = "Folk")
        assertEquals(listOf("Folk"), ChordProSungSections.stylesOf(picked))
        assertEquals(folk.normalized(), BackingDraftReading(picked).styleNamed("Folk"))
        val builtIn = SongBackingText.withSungStyle(song, sung = 0, styleName = "folk")
        assertTrue("{x_campfire_over: Intro}\n{x_campfire_style: folk}" in builtIn, builtIn)
        val cleared = SongBackingText.withSungStyle(picked, sung = 0, styleName = null)
        assertEquals(folk.normalized(), BackingDraftReading(cleared).styleNamed("Folk"))
    }

    @Test
    fun `a style only a sung section plays is still played`() {
        val song = withFolk("{title: Song}", "", "{start_of_grid: Intro}", "| G . . . |", "{end_of_grid}", "", "{x_campfire_over: Intro}", "[G]Words")
        val sung = SongBackingText.withSungStyle(song, sung = 0, styleName = "Folk")
        val both = SongBackingText.withSectionStyle(sung, environment = 0, styleName = "Folk")
        val cleared = SongBackingText.withSectionStyle(both, environment = 0, styleName = null)
        assertEquals(folk.normalized(), BackingDraftReading(cleared).styleNamed("Folk"))
        assertEquals(cleared, BackingDraftText.withoutUnusedStyle(cleared, "Folk"))
    }

    /** A song of [lines] holding a block of the Folk style, which no line names yet. */
    private fun withFolk(vararg lines: String) = ChordProBacking.withStyle(text(*lines), folk.normalized())

    @Test
    fun `a built in named by id beside a block of its title is opened as a copy named apart and saved by its id again`() {
        val own = folk.copy(swing = 30)
        val song = ChordProBacking.withStyle(
            text("{title: Song}", "{x_campfire_style: Folk}", "", "{start_of_grid: label=\"Verse\"}", "{x_campfire_style: folk}", "| G . . . |", "{end_of_grid}"),
            own.normalized(),
        )
        val copies = SongBackingText.builtInCopiesOf(song, builtIns)
        assertEquals(mapOf("folk" to "Folk 2"), copies)
        val opened = SongBackingText.openedTextOf(song, builtIns)
        val reading = BackingDraftReading(opened)
        assertEquals(own.normalized(), reading.styleNamed("Folk"))
        assertEquals(listOf("Folk 2"), ChordProGridSections.stylesOf(opened))
        assertEquals(song, SongBackingText.savedTextOf(opened, builtIns, copies))
    }
}
