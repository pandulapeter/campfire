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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A lyric section sung over a tab its directive names where no grid answers to the name: the riff under a verse. */
class ChordProSungOverTabTest {

    @Test
    fun `a verse sung over a riff plays the riff as many times as its chords take - in the riff’s own style`() {
        val plays = ChordProPlays.playsOf(ChordProParser.parse(RIFF_SONG), GUITAR)
        // The riff plays once at its own place too, as a grid not hidden does, before the verse sung over it.
        assertEquals(listOf(null, 0), plays.map { it.sung })
        val play = plays.last()
        assertEquals(0, (play.source as PlayedTab).tab.environment)
        assertEquals(0, play.sung)
        assertEquals(2, play.times)
        assertEquals(listOf("E5", "A5", "E5", "A5"), play.bars.map { bar -> bar.chords.single().name })
        assertEquals("rock", play.styleName)
    }

    @Test
    fun `the verse’s own style line wins over the riff’s`() {
        val text = RIFF_SONG.replace("{x_campfire_over: Riff}\n", "{x_campfire_over: Riff}\n{x_campfire_style: folk}\n")
        assertEquals("folk", ChordProPlays.playsOf(ChordProParser.parse(text), GUITAR).single { it.sung != null }.styleName)
    }

    @Test
    fun `no tab is sung over without a reader`() {
        assertTrue(ChordProPlays.playsOf(ChordProParser.parse(RIFF_SONG), player = null).isEmpty())
    }

    @Test
    fun `a grid of the name wins over the tab`() {
        val text = "{start_of_grid: Riff}\n| E5 | A5 |\n{end_of_grid}\n\n$RIFF_SONG"
        val sung = ChordProPlays.playsOf(ChordProParser.parse(text), GUITAR).single { it.sung != null }
        assertTrue(sung.source is PlayedGrid)
    }

    @Test
    fun `a section labelled as the tab with no directive is not bound to it`() {
        val text = RIFF_SONG.replace("{start_of_verse}\n{x_campfire_over: Riff}\n", "{start_of_verse: Riff}\n")
        assertTrue(ChordProPlays.playsOf(ChordProParser.parse(text), GUITAR).none { it.sung != null })
    }

    @Test
    fun `a tab labelled none is never sung over`() {
        val text = RIFF_SONG.replace("{start_of_tab: Riff}", "{start_of_tab: None}").replace("{x_campfire_over: Riff}", "{x_campfire_over: none}")
        assertTrue(ChordProPlays.playsOf(ChordProParser.parse(text), GUITAR).none { it.sung != null })
        assertEquals(emptyMap(), ChordProSungSections.tabNamesOf(text))
    }

    @Test
    fun `the lyric section names the tab - matched to its chords - and the sheet finds it by its label`() {
        val section = ChordProSungSections.sectionsOf(RIFF_SONG).single()
        assertNull(section.grid)
        assertEquals(0, section.tab)
        assertEquals(2, section.times)
        assertTrue(section.isMatched)
        assertEquals(listOf(MatchingGrid(0, 2)), section.matchingTabs)
        assertEquals(mapOf(0 to "Riff"), ChordProSungSections.tabNamesOf(RIFF_SONG))
    }

    @Test
    fun `a name that finds a tab is no problem - and a verse its chords do not match is one`() {
        assertTrue(ChordProSungSections.problemsOf(RIFF_SONG).findsGrid("riff"))
        assertFalse(ChordProSungSections.problemsOf(RIFF_SONG).findsGrid("Bridge"))
        val off = RIFF_SONG.replace("never coming [A5]home", "never coming [D5]home")
        assertEquals(1, ChordProSungSections.problemsOf(off).unmatchedLines.size)
    }

    private companion object {
        val GUITAR = TabPlayer(
            selectors = listOf("guitar"),
            tuning = null,
            hidesTabs = false,
            assumedTuning = { notes, _ -> TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64)).takeIf { it.strings.size == notes.size } },
            stringName = { it.toString() },
            notation = ChordNotation.STANDARD,
        )

        /** A stand-in riff of two bars, its chords named over the staff, and a verse sung over it twice. */
        val RIFF_SONG = """
            {title: Riff song}

            {start_of_tab: Riff}
            {x_campfire_style: rock}
              E5       A5
            e|--------|--------|
            B|--------|--------|
            G|--------|--------|
            D|--------|--------|
            A|--------|-0-0-0-0|
            E|-0-0-0-0|--------|
            {end_of_tab}

            {start_of_verse}
            {x_campfire_over: Riff}
            [E5]Down the road [A5]I go, [E5]never coming [A5]home
            {end_of_verse}
        """.trimIndent()
    }
}
