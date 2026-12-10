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
import com.pandulapeter.campfire.chordpro.grid.ChordProChartFromChords
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.NewGridSection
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
        val song = text("{title: Song}", "{x_campfire_groove: folk}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}", "", "Words")
        val opened = SongBackingText.openedTextOf(song, builtIns, chart)
        assertEquals(folk.normalized(), BackingDraftText.styleOf(opened))
        assertEquals(song, SongBackingText.savedTextOf(opened, builtIns, SongBackingText.builtInCopiesOf(song, builtIns)))
    }

    @Test
    fun `an edited copy of a built in is saved as a style of the song’s own`() {
        val song = text("{title: Song}", "{x_campfire_groove: folk}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}")
        val opened = SongBackingText.openedTextOf(song, builtIns, chart)
        val edited = BackingDraftText.withEditedStyle(opened, folk.copy(tracks = folk.tracks.take(1)))
        val saved = SongBackingText.savedTextOf(edited, builtIns, SongBackingText.builtInCopiesOf(song, builtIns))
        assertEquals(edited, saved)
        assertTrue("x_campfire_start_of_groove" in saved)
    }

    @Test
    fun `a section naming a built in by id opens on a copy of it and is saved by the id alone when unchanged`() {
        val song = text(
            "{title: Song}", "",
            "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}", "",
            "{start_of_grid: label=\"Chorus\"}", "{x_campfire_groove: folk}", "| C . . . |", "{end_of_grid}",
        )
        val opened = SongBackingText.openedTextOf(song, builtIns, chart)
        assertEquals(listOf(null, "Folk"), ChordProGridSections.groovesOf(opened))
        assertEquals(folk.normalized(), BackingDraftReading(opened).grooveNamed("Folk"))
        assertEquals(song, SongBackingText.savedTextOf(opened, builtIns, SongBackingText.builtInCopiesOf(song, builtIns)))
    }

    @Test
    fun `a copy of a built in holding what this version cannot read is never saved by the id alone`() {
        val song = text("{title: Song}", "{x_campfire_groove: folk}", "", "{start_of_grid}", "| G . . . |", "{end_of_grid}")
        val opened = SongBackingText.openedTextOf(song, builtIns, chart)
        val later = opened.replace("time=\"4/4\"", "time=\"4/4\" humanize=\"0.2\"")
        assertEquals(later, SongBackingText.savedTextOf(later, builtIns, SongBackingText.builtInCopiesOf(song, builtIns)))
    }

    @Test
    fun `a groove made from a built in is saved in full and never by the id`() {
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
    fun `a section given a groove the file holds names it and copies nothing`() {
        val song = withFolk("{title: Song}", "", "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}", "", "{start_of_grid: Chorus}", "| C . . . |", "{end_of_grid}")
        val picked = SongBackingText.withSectionGroove(song, environment = 1, groove = "Folk")
        assertEquals(listOf(null, "Folk"), ChordProGridSections.groovesOf(picked))
        assertEquals(1, Regex("x_campfire_start_of_groove").findAll(picked).count())
        assertEquals(folk.normalized(), BackingDraftReading(picked).grooveNamed("Folk"))
    }

    @Test
    fun `a section given a built in the song names by id is named by that id alone`() {
        val song = text("{title: Song}", "{x_campfire_groove: folk}", "", "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}")
        val picked = SongBackingText.withSectionGroove(song, environment = 0, groove = "folk")
        assertEquals(listOf("folk"), ChordProGridSections.groovesOf(picked))
        assertFalse("x_campfire_start_of_groove" in picked)
    }

    @Test
    fun `the song’s groove picked for a section takes its own away and keeps the block nothing plays any more`() {
        val song = withFolk("{title: Song}", "", "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}")
        val picked = SongBackingText.withSectionGroove(song, environment = 0, groove = "Folk")
        val cleared = SongBackingText.withSectionGroove(picked, environment = 0, groove = null)
        assertEquals(listOf(null), ChordProGridSections.groovesOf(cleared))
        assertEquals(folk.normalized(), BackingDraftReading(cleared).grooveNamed("Folk"))
    }

    @Test
    fun `a groove removed is gone from the file and every section naming it plays the song’s groove`() {
        val song = withFolk("{title: Song}", "{x_campfire_groove: Folk}", "", "{start_of_grid: label=\"Verse\"}", "{x_campfire_groove: Folk}", "| G . . . |", "{end_of_grid}", "", "{x_campfire_over: label=\"Verse\"}", "{x_campfire_groove: Folk}", "[G]Words")
        val removed = BackingDraftText.withGrooveRemoved(song, "Folk")
        assertEquals(null, ChordProBacking.styleIn(removed, "Folk"))
        assertEquals(listOf(null), ChordProGridSections.groovesOf(removed))
        assertEquals(emptyList(), ChordProSungSections.groovesOf(removed))
        // The song's own groove removed leaves the song on the automatic style.
        assertEquals(null, BackingDraftReading(removed).style)
    }

    @Test
    fun `a groove the song or another section still plays keeps its block`() {
        val song = withFolk("{title: Song}", "", "{start_of_grid: Verse}", "| G . . . |", "{end_of_grid}", "", "{start_of_grid: Chorus}", "| C . . . |", "{end_of_grid}")
        val both = listOf(0, 1).fold(song) { text, environment -> SongBackingText.withSectionGroove(text, environment, "Folk") }
        val cleared = SongBackingText.withSectionGroove(both, environment = 0, groove = null)
        assertEquals(listOf(null, "Folk"), ChordProGridSections.groovesOf(cleared))
        assertEquals(folk.normalized(), BackingDraftReading(cleared).grooveNamed("Folk"))
    }

    @Test
    fun `a sung section’s groove is written after its directive and its block stays when nothing plays it`() {
        val song = withFolk("{title: Song}", "", "{start_of_grid: Intro}", "| G . . . |", "{end_of_grid}", "", "{x_campfire_over: Intro}", "[G]Words")
        val picked = SongBackingText.withSungGroove(song, sung = 0, groove = "Folk")
        assertEquals(listOf("Folk"), ChordProSungSections.groovesOf(picked))
        assertEquals(folk.normalized(), BackingDraftReading(picked).grooveNamed("Folk"))
        val builtIn = SongBackingText.withSungGroove(song, sung = 0, groove = "folk")
        assertTrue("{x_campfire_over: Intro}\n{x_campfire_groove: folk}" in builtIn, builtIn)
        val cleared = SongBackingText.withSungGroove(picked, sung = 0, groove = null)
        assertEquals(folk.normalized(), BackingDraftReading(cleared).grooveNamed("Folk"))
    }

    @Test
    fun `a groove only a sung section plays is still played`() {
        val song = withFolk("{title: Song}", "", "{start_of_grid: Intro}", "| G . . . |", "{end_of_grid}", "", "{x_campfire_over: Intro}", "[G]Words")
        val sung = SongBackingText.withSungGroove(song, sung = 0, groove = "Folk")
        val both = SongBackingText.withSectionGroove(sung, environment = 0, groove = "Folk")
        val cleared = SongBackingText.withSectionGroove(both, environment = 0, groove = null)
        assertEquals(folk.normalized(), BackingDraftReading(cleared).grooveNamed("Folk"))
        assertEquals(cleared, BackingDraftText.withoutUnusedGroove(cleared, "Folk"))
    }

    /** A song of [lines] holding a block of the Folk groove, which no line names yet. */
    private fun withFolk(vararg lines: String) = ChordProBacking.withStyle(text(*lines), folk.normalized())

    @Test
    fun `a hidden chart is written as grids before the first section of each and sung over by its sections`() {
        val song = text("{title: Song}", "", "{start_of_verse}", "[G]One [C]two", "{end_of_verse}", "", "{start_of_chorus}", "[D]Three", "{end_of_chorus}", "", "[G]Four [C]five")
        val sung = ChordProChartFromChords.sungSectionsOf(BackingDraftReading(song).song)
        val grid = { label: String, chord: String -> NewGridSection(label = label, bars = listOf(listOf(listOf(chord)))) }
        val written = SongBackingText.openedTextWithHiddenChart(song, builtIns, sung, listOf(grid("Verse", "G"), grid("Chorus", "D")), listOf(listOf(0, 2), listOf(1)))!!
        assertEquals(listOf(true, true), ChordProGridSections.sectionsOf(written).map { it.isHidden })
        assertEquals(listOf(0, 1, 0), ChordProSungSections.sectionsOf(written).map { it.grid })
        assertTrue(written.indexOf("{start_of_grid") < written.indexOf("{start_of_verse}"), written)
    }

    @Test
    fun `a built in named by id beside a block of its title is opened as a copy named apart and saved by its id again`() {
        val own = folk.copy(swing = 30)
        val song = ChordProBacking.withStyle(
            text("{title: Song}", "{x_campfire_groove: Folk}", "", "{start_of_grid: label=\"Verse\"}", "{x_campfire_groove: folk}", "| G . . . |", "{end_of_grid}"),
            own.normalized(),
        )
        val copies = SongBackingText.builtInCopiesOf(song, builtIns)
        assertEquals(mapOf("folk" to "Folk 2"), copies)
        val opened = SongBackingText.openedTextOf(song, builtIns, startingChart = emptyList())
        val reading = BackingDraftReading(opened)
        assertEquals(own.normalized(), reading.grooveNamed("Folk"))
        assertEquals(listOf("Folk 2"), ChordProGridSections.groovesOf(opened))
        assertEquals(song, SongBackingText.savedTextOf(opened, builtIns, copies))
    }
}
