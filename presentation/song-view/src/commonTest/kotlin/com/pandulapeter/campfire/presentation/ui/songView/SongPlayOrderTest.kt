/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPlays
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongPlayOrderTest {

    private val labels = DefaultSectionLabels(
        verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus",
        solo = "Solo", outro = "Outro", abc = "ABC", lilyPond = "LilyPond", svg = "SVG",
    )

    // Laid out as the Intro grid (0), the chorus sung over it (1), a verse sung over nothing (2), and the chorus recalled (3).
    private val text = listOf(
        "{start_of_grid: label=\"Intro\"}", "| C | G | C |", "{end_of_grid}", "",
        "{start_of_chorus}", "{x_campfire_over: Intro}", "[C]One", "[G]Two", "[C]Three", "{end_of_chorus}", "",
        "{start_of_verse}", "Not sung over anything", "{end_of_verse}", "",
        "{chorus}",
    ).joinToString("\n")
    private val song = ChordProParser.parse(text)
    private val heard = songGridBackingOf(song, text, builtIns = null, tabs = null)!!.heard
    private val order = SongPlayOrder(prepareSongLyrics(song, shouldShowChords = true, labels = labels).sections, heard)
    private val intro = GridLineKey(heard.first().environment, heard.first().line)
    private val chorusStart = heard.indexOfFirst { it.sung == 0 && it.occurrence == 0 }
    private val recallStart = heard.indexOfFirst { it.sung == 0 && it.occurrence == 1 }

    @Test
    fun `the bars are heard as the grid then each play of the chorus`() {
        assertEquals(3, chorusStart)
        assertEquals(6, recallStart)
        assertEquals(9, heard.size)
    }

    @Test
    fun `a grid line is played only once the loop is past its last bar`() {
        assertFalse(order.isGridLinePlayed(section = 0, key = intro, at = chorusStart - 1))
        assertTrue(order.isGridLinePlayed(section = 0, key = intro, at = chorusStart))
        assertTrue(order.isSectionPlayed(section = 0, at = chorusStart, sung = null))
    }

    @Test
    fun `a line of a repeated grid is played in each pass once a later line is heard`() {
        val repeatedText = listOf("{start_of_grid}", "|: A | E |", "| D | A :|", "{end_of_grid}").joinToString("\n")
        val repeatedSong = ChordProParser.parse(repeatedText)
        val repeatedHeard = songGridBackingOf(repeatedSong, repeatedText, builtIns = null, tabs = null)!!.heard
        val repeated = SongPlayOrder(prepareSongLyrics(repeatedSong, shouldShowChords = true, labels = labels).sections, repeatedHeard)
        val (first, second) = repeatedHeard.map { GridLineKey(it.environment, it.line) }.distinct()
        val bars = repeatedHeard.indices
        assertEquals(listOf(false, false, true, true, false, false, true, true), bars.map { repeated.isGridLinePlayed(section = 0, key = first, at = it) })
        assertTrue(bars.none { repeated.isGridLinePlayed(section = 0, key = second, at = it) })
        assertTrue(bars.none { repeated.isSectionPlayed(section = 0, at = it, sung = null) })
    }

    @Test
    fun `an ending the last pass skips is played while the ending after it is heard`() {
        val endingsText = listOf("{start_of_grid}", "|: A | E |", "|1 D | A :|", "|2 D | E |", "{end_of_grid}").joinToString("\n")
        val endingsSong = ChordProParser.parse(endingsText)
        val endingsHeard = songGridBackingOf(endingsSong, endingsText, builtIns = null, tabs = null)!!.heard
        val endings = SongPlayOrder(prepareSongLyrics(endingsSong, shouldShowChords = true, labels = labels).sections, endingsHeard)
        val lines = endingsHeard.map { GridLineKey(it.environment, it.line) }.distinct()
        assertEquals(listOf(0, 0, 1, 1, 0, 0, 2, 2), endingsHeard.map { bar -> lines.indexOfFirst { it.line == bar.line } })
        assertEquals(listOf(true, true, false), lines.map { endings.isGridLinePlayed(section = 0, key = it, at = endingsHeard.lastIndex) })
    }

    @Test
    fun `a sung line is played once the line followed is past it`() {
        val heardOnTwo = SungHeard(sung = 0, occurrence = 0, line = 1, chord = 0)
        assertTrue(order.isSungLinePlayed(section = 1, line = SungLine(0, 0), at = chorusStart + 1, sung = heardOnTwo))
        assertFalse(order.isSungLinePlayed(section = 1, line = SungLine(0, 1), at = chorusStart + 1, sung = heardOnTwo))
        assertFalse(order.isSectionPlayed(section = 1, at = chorusStart + 1, sung = heardOnTwo))
    }

    @Test
    fun `a recalled chorus is played at its own play and the first one stays played`() {
        val recalled = SungHeard(sung = 0, occurrence = 1, line = 1, chord = 0)
        assertTrue(order.isSectionPlayed(section = 1, at = recallStart + 1, sung = recalled))
        assertTrue(order.isSungLinePlayed(section = 3, line = SungLine(0, 0), at = recallStart + 1, sung = recalled))
        assertFalse(order.isSungLinePlayed(section = 3, line = SungLine(0, 2), at = recallStart + 1, sung = recalled))
        assertFalse(order.isSectionPlayed(section = 3, at = recallStart + 1, sung = recalled))
    }

    @Test
    fun `a line played again later is not played while its next play is still ahead`() {
        // The first chorus's lines are its own; the recall's are still ahead while the first is sung.
        val first = SungHeard(sung = 0, occurrence = 0, line = 2, chord = 0)
        assertFalse(order.isSungLinePlayed(section = 3, line = SungLine(0, 0), at = chorusStart + 2, sung = first))
    }

    @Test
    fun `every line of a play stays played while the next play is sung over its last bar`() {
        val nextPlay = SungHeard(sung = 0, occurrence = 1, line = 0, chord = null)
        assertTrue(order.isSungLinePlayed(section = 1, line = SungLine(0, 2), at = recallStart - 1, sung = nextPlay))
        assertTrue(order.isSectionPlayed(section = 1, at = recallStart - 1, sung = nextPlay))
        assertFalse(order.isSungLinePlayed(section = 3, line = SungLine(0, 0), at = recallStart - 1, sung = nextPlay))
    }

    @Test
    fun `each play of a recalled chorus is found where it is drawn`() {
        assertEquals(1, order.sectionOfSungLine(SungLine(0, 1), occurrence = 0))
        assertEquals(3, order.sectionOfSungLine(SungLine(0, 1), occurrence = 1))
        assertEquals(null, order.sectionOfSungLine(SungLine(1, 0), occurrence = 0))
    }

    @Test
    fun `a recall drawn nowhere is found where the chorus is written`() {
        val drawnOnce = SongPlayOrder(gridLineSections = emptyMap(), sungLineSections = mapOf(SungLine(0, 0) to listOf(1)), heard = heard, tabSections = emptyMap(), tuneSections = emptyMap())
        assertEquals(1, drawnOnce.sectionOfSungLine(SungLine(0, 0), occurrence = 1))
    }

    @Test
    fun `a section the backing skips is played once the section before it is`() {
        val lastOfFirstChorus = SungHeard(sung = 0, occurrence = 0, line = 2, chord = 0)
        assertFalse(order.isSectionPlayed(section = 2, at = recallStart - 1, sung = lastOfFirstChorus))
        val recalled = SungHeard(sung = 0, occurrence = 1, line = 0, chord = 0)
        assertTrue(order.isSectionPlayed(section = 2, at = recallStart, sung = recalled))
    }

    @Test
    fun `a skipped section before everything played is played from the first bar`() {
        val leadingText = listOf(
            "{start_of_verse}", "Not sung over anything", "{end_of_verse}", "",
            "{start_of_grid: label=\"Intro\"}", "| C | G | C |", "{end_of_grid}",
        ).joinToString("\n")
        val leadingSong = ChordProParser.parse(leadingText)
        val leadingHeard = songGridBackingOf(leadingSong, leadingText, builtIns = null, tabs = null)!!.heard
        val leading = SongPlayOrder(prepareSongLyrics(leadingSong, shouldShowChords = true, labels = labels).sections, leadingHeard)
        assertTrue(leading.isSectionPlayed(section = 0, at = 0, sung = null))
        assertFalse(leading.isSectionPlayed(section = 1, at = 0, sung = null))
    }

    @Test
    fun `a change of time is played only once the last section played by it is`() {
        // Laid out as the change to 5/4 (0), the Intro grid (1), the change to 4/4 (2), and the Outro grid (3).
        val changingText = listOf(
            "{time: 4/4}", "",
            "{time: 5/4}", "{start_of_grid: label=\"Intro\"}", "| C . . . . | G . . . . |", "{end_of_grid}", "",
            "{time: 4/4}", "{start_of_grid: label=\"Outro\"}", "| C . . . | G . . . |", "{end_of_grid}",
        ).joinToString("\n")
        val changingSong = ChordProParser.parse(changingText)
        val changingHeard = songGridBackingOf(changingSong, changingText, builtIns = null, tabs = null)!!.heard
        val changing = SongPlayOrder(prepareSongLyrics(changingSong, shouldShowChords = true, labels = labels).sections, changingHeard)
        assertEquals(4, changingHeard.size)
        assertFalse(changing.isSectionPlayed(section = 0, at = 0, sung = null))
        assertFalse(changing.isSectionPlayed(section = 0, at = 1, sung = null))
        assertTrue(changing.isSectionPlayed(section = 0, at = 2, sung = null))
        assertFalse(changing.isSectionPlayed(section = 2, at = 2, sung = null))
        assertFalse(changing.isSectionPlayed(section = 2, at = 3, sung = null))
    }

    @Test
    fun `the bar heard is counted round the loop`() {
        assertEquals(0, order.indexOf(heard.size))
        assertEquals(null, order.indexOf(null))
    }

    @Test
    fun `a tab looping alone dims nothing whatever bar its loop is at - a tab in the song dims as heard`() {
        val alone = TabHeard(environment = 0, system = 0, bar = 0, index = 0, moments = emptyList(), isAlone = true)
        assertEquals(null, order.playedTo(3, alone))
        assertEquals(order.indexOf(3), order.playedTo(3, alone.copy(isAlone = false)))
        assertEquals(order.indexOf(3), order.playedTo(3, heardTab = null))
    }

    @Test
    fun `a tab or a tune at its place is not dimmed while its bars are heard and is once the loop is past them`() {
        // A grid (section 0) of two bars, then a tab (section 1) of three, then a tune (section 2) of two.
        val bars = List(2) { SongHeardBar(environment = 0, line = 0, bar = it) } +
            List(3) { SongHeardBar(environment = 0, line = 0, bar = it, isTab = true) } +
            List(2) { SongHeardBar(environment = 0, line = 0, bar = it, isTune = true) }
        val played = SongPlayOrder(
            gridLineSections = mapOf(GridLineKey(0, 0) to 0),
            sungLineSections = emptyMap(),
            heard = bars,
            tabSections = mapOf(0 to 1),
            tuneSections = mapOf(0 to 2),
        )
        assertTrue(played.isSectionPlayed(section = 0, at = 2, sung = null))
        assertFalse(played.isSectionPlayed(section = 1, at = 2, sung = null))
        assertFalse(played.isSectionPlayed(section = 1, at = 4, sung = null))
        assertTrue(played.isSectionPlayed(section = 1, at = 5, sung = null))
        assertFalse(played.isSectionPlayed(section = 2, at = 6, sung = null))
    }

    @Test
    fun `a tune is found in the section drawing it by its text`() {
        val tuneText = listOf("{start_of_verse}", "[C]Words", "{end_of_verse}", "", "{start_of_abc}", "X:1", "T:Theme", "M:4/4", "K:C", "C4|]", "{end_of_abc}").joinToString("\n")
        val sections = prepareSongLyrics(ChordProParser.parse(tuneText), shouldShowChords = true, labels = labels).sections
        val drawn = sections.indexOfFirst { section -> (section as? RenderSection.Lines)?.sectionItems?.any { (it as? SectionItem.RunSlot)?.tune != null } == true }
        val tune = (sections[drawn] as RenderSection.Lines).sectionItems.firstNotNullOf { (it as? SectionItem.RunSlot)?.tune }
        val bars = listOf(SongHeardBar(environment = 0, line = 0, bar = 0, isTune = true), SongHeardBar(environment = 0, line = 0, bar = 1, isTune = true))
        val played = SongPlayOrder(sections, bars, tuneTexts = mapOf(tune.text.trim() to SongBackingPlays.TuneText(environment = 0, at = 0)))
        assertFalse(played.isSectionPlayed(section = drawn, at = 1, sung = null))
        assertTrue(played.isSectionPlayed(section = drawn, at = 2, sung = null))
    }

    @Test
    fun `the second tune of a block of two is followed in the section that draws it`() {
        val text = listOf("{start_of_verse}", "[C]Words", "{end_of_verse}", "", "{start_of_abc}", "X:1", "K:C", "C4|]", "", "X:2", "K:G", "G4|]", "{end_of_abc}")
            .joinToString("\n")
        val song = ChordProParser.parse(text)
        val sections = prepareSongLyrics(song, shouldShowChords = true, labels = labels).sections
        val drawn = sections.indexOfFirst { section -> (section as? RenderSection.Lines)?.sectionItems?.any { (it as? SectionItem.RunSlot)?.tune != null } == true }
        val second = ChordProTunes.piecesOf(song).single().last()
        val bars = listOf(SongHeardBar(environment = 0, line = 0, bar = 0, isTune = true), SongHeardBar(environment = 0, line = 0, bar = 1, isTune = true))
        val played = SongPlayOrder(sections, bars, tuneTexts = mapOf(second.text to SongBackingPlays.TuneText(environment = 0, at = second.at)))
        assertFalse(played.isSectionPlayed(section = drawn, at = 1, sung = null))
        assertTrue(played.isSectionPlayed(section = drawn, at = 2, sung = null))
    }
}
