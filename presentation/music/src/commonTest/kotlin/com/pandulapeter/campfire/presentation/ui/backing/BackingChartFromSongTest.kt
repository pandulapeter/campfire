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
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackingChartFromSongTest {

    private val folk = BackingStyle(name = "Folk", tracks = listOf(BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false)))))))
    private val pad = BackingStyle(name = "Pad", tracks = listOf(BackingTrack(name = null, instrument = "pad", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Sustain))))))
    private val chart = "{key: D}\n{tempo: 90}\n{time: 4/4}\n\n{start_of_grid: Verse}\n| D . . . | A . . . |\n{end_of_grid}\n"

    @Test
    fun `a song’s chart replaces the draft’s and the song’s groove stays while a replaced section’s goes`() {
        val draft = BackingDraftText.withSectionGroove(BackingDraftText.of(bpm = 120, style = folk), environment = 0, style = pad)
        val taken = BackingDraftText.withChart(draft, chart)
        val reading = BackingDraftReading(taken)
        assertEquals("Folk", reading.style?.name)
        assertEquals(listOf("Folk"), reading.grooves.map { it.name })
        assertEquals("D", reading.namedKey)
        assertEquals(90, reading.tempo)
        assertEquals(listOf("Verse"), ChordProGridSections.sectionsOf(taken).map { it.label })
        assertEquals(BackingDraftAreas.split(draft).groove.lines().take(3), BackingDraftAreas.split(taken).groove.lines())
    }

    @Test
    fun `a chart naming no key is given the key its chords are in`() {
        val taken = BackingDraftText.withChart(BackingDraftText.of(bpm = 120, style = folk), "{start_of_grid}\n| Em . . . | C . . . |\n{end_of_grid}\n")
        assertEquals("Em", BackingDraftReading(taken).namedKey)
    }

    @Test
    fun `the songs offered are those holding a chart by title each with the meters of its grids`() {
        val waltz = "{time: 3/4}\n\n{start_of_grid}\n| G . . |\n{end_of_grid}\n"
        val songs = chartSongsOf(listOf(song("b.cho", "Beta", chart), song("a.cho", "Alpha", waltz), song("c.cho", "Gamma", null)), String::lowercase)
        assertEquals(listOf("Alpha", "Beta"), songs.map { it.title })
        assertTrue(songs[1].fits(TimeSignature.COMMON_TIME))
        assertFalse(songs[0].fits(TimeSignature.COMMON_TIME))
        assertTrue(songs[0].fits(TimeSignature(3, 4)))
        assertEquals(listOf("Beta"), chartSongsMatching(songs, "BET", String::lowercase).map { it.title })
        assertEquals(songs, chartSongsMatching(songs, " ", String::trim))
    }

    @Test
    fun `the songs of one other meter follow the fitting ones and a song of mixed meters is in neither`() {
        val jig = "{time: 6/8}\n\n{start_of_grid}\n| G . . . . . |\n{end_of_grid}\n"
        val mixed = "$chart\n{time: 6/8}\n\n{start_of_grid: Bridge}\n| G . . . . . |\n{end_of_grid}\n"
        val songs = chartSongsOf(listOf(song("j.cho", "Jig", jig), song("f.cho", "Four", chart), song("m.cho", "Mixed", mixed)), String::lowercase)
        val rows = chartSongRowsOf(songs, TimeSignature.COMMON_TIME, "", String::lowercase)
        assertEquals(listOf("Four"), rows.fitting.map { it.title })
        assertEquals(listOf("Jig"), rows.others.map { it.title })
        assertTrue(rows.hasFitting)
        val searched = chartSongRowsOf(songs, TimeSignature.COMMON_TIME, "ji", String::lowercase)
        assertEquals(emptyList(), searched.fitting)
        assertEquals(listOf("Jig"), searched.others.map { it.title })
        assertTrue(searched.hasFitting)
        val inSixEight = chartSongRowsOf(songs, TimeSignature(6, 8), "fo", String::lowercase)
        assertEquals(emptyList(), inSixEight.fitting)
        assertEquals(listOf("Four"), inSixEight.others.map { it.title })
    }

    private fun song(fileName: String, title: String, chart: String?) = Song(
        fileName = fileName, title = title, artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0, size = 0, backingChart = chart,
    )
}
