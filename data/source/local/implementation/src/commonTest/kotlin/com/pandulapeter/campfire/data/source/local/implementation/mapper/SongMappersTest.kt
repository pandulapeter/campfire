/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.mapper

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.selectors
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StoredFileInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class SongMappersTest {

    @Test
    fun `the tags of a song are composed and merged`() {
        val text = "{title: A}\n{tag: Café}\n{tag: café}"
        val song = StoredFileInfo(name = "a.cho", size = 0, lastModified = 0).toSong(ChordProParser.summarize(text), text)

        assertEquals(listOf("Café"), song.tags)
    }

    @Test
    fun `a song without a title is titled by its file name and has nothing better to be renamed to`() {
        val song = song(fileName = "My Song.cho", text = "{artist: Somebody}\n[Am]La")

        assertEquals("My Song", song.title)
        assertFalse(song.canUpdateFileName)
    }

    @Test
    fun `a song whose header names it differently from its file can be renamed`() {
        assertTrue(song(fileName = "old.cho", text = "{title: New}").canUpdateFileName)
        assertFalse(song(fileName = "new.cho", text = "{title: New}").canUpdateFileName)
    }

    @Test
    fun `the subtitle is part of the name a song can be renamed to`() {
        assertTrue(song(fileName = "bar.cho", text = "{title: Bar}\n{subtitle: Live}").canUpdateFileName)
        assertFalse(song(fileName = "bar_live.cho", text = "{title: Bar}\n{subtitle: Live}").canUpdateFileName)
    }

    @Test
    fun `a second artist is shown but changes neither the file name nor where the song is filed`() {
        val song = song(fileName = "simon-bar.cho", text = "{title: Bar}\n{artist: Simon}\n{artist: Garfunkel}")
        assertEquals("Simon, Garfunkel", song.artist)
        assertEquals("Simon", song.filedArtist)
        assertFalse(song.canUpdateFileName)
    }

    @Test
    fun `a blank artist leaves the name to the title alone`() {
        val song = song(fileName = "bar.cho", text = "{title: Bar}\n{artist:  }")

        assertEquals("", song.artist)
        assertFalse(song.canUpdateFileName)
    }

    @Test
    fun `a capo chart’s key is read as the key its chords are written in`() {
        assertEquals("D", song(fileName = "a.cho", text = "{key: G}\n{capo: 5}\n[D]a [G]b [A]c [Bm]d [D]e [G]f [A]g [D]h").chordsKey)
        assertEquals("D", song(fileName = "a.cho", text = "{key: D}\n{capo: 5}\n[D]a [G]b [A]c [Bm]d [D]e [G]f [A]g [D]h").chordsKey)
        assertEquals("G", song(fileName = "a.cho", text = "{key: G}\n[D]a [G]b [A]c [Bm]d").chordsKey)
        assertEquals(null, song(fileName = "a.cho", text = "{capo: 5}\n[D]a [G]b").chordsKey)
    }

    @Test
    fun `a song with an abc block carries that it holds sheet music`() {
        assertTrue(song(fileName = "a.cho", text = "{title: A}\n{start_of_abc}\nX:1\nK:C\nCDEF|\n{end_of_abc}").hasSheetMusic)
        assertFalse(song(fileName = "a.cho", text = "{title: A}\n[C]La").hasSheetMusic)
    }

    @Test
    fun `a song’s own styles are carried as a style file holds them and only those a picker could offer`() {
        val text = "{title: A}\n{x_campfire_style: Folk}\n{X_Campfire_Start_Of_Style: label=\"Folk\" time=\"3/4\"}\n" +
            "{x_campfire_track: bass: R . 5}\n{x_campfire_end_of_style}\n{x_campfire_start_of_style: label=\"Empty\"}\n{x_campfire_end_of_style}\n[G]La"

        val styles = assertNotNull(song(fileName = "a.cho", text = text).backingStyles)

        assertEquals(listOf("Folk"), ChordProBacking.stylesIn(styles).map { it.name })
        assertEquals(ChordProBacking.stylesIn(text).first(), ChordProBacking.stylesIn(styles).single())
        assertNull(song(fileName = "a.cho", text = "{title: A}\n{x_campfire_style: rock}\n[G]La").backingStyles)
    }

    @Test
    fun `a song’s chart is carried only from a file holding a grid`() {
        val text = "{title: A}\n{key: G}\n{start_of_grid: Intro}\n| G . . . |\n{end_of_grid}\n[G]La"

        assertEquals("{key: G}\n\n{start_of_grid: Intro}\n| G . . . |\n{end_of_grid}\n", song(fileName = "a.cho", text = text).backingChart)
        assertNull(song(fileName = "a.cho", text = "{title: A}\n[G]La").backingChart)
    }

    @Test
    fun `a capo written for an instrument is the capo of the song its players read`() {
        val song = song(fileName = "a.cho", text = "{title: A}\n{capo-guitar: 5}\n{capo-ukulele: 0}\n{image-ukulele: uke.png}\n[C]La")

        assertNull(song.capo)
        assertEquals(5, song.readBy(UserPreferences.Instrument.GUITAR).capo)
        assertEquals(5, song.readBy(UserPreferences.Instrument.GUITAR_TWELVE_STRING).capo)
        assertEquals(0, song.readBy(UserPreferences.Instrument.UKULELE).capo)
        assertNull(song.readBy(UserPreferences.Instrument.VIOLIN).capo)
        assertEquals(setOf("uke.png"), song.readBy(UserPreferences.Instrument.GUITAR).imageNames)
    }

    @Test
    fun `a German song is read in its notation by the players its H is not written for`() {
        val song = song(fileName = "a.cho", text = "{title: A}\n{key: B}\n{capo-guitar: 5}\n{start_of_verse-guitar}\n[H]La\n{end_of_verse}\n{start_of_grid}\n| B . |\n{end_of_grid}\n[B]La")

        assertEquals("Bb", song.key)
        assertEquals("Bb", song.readBy(UserPreferences.Instrument.GUITAR).key)
        assertEquals("Bb", song.readBy(UserPreferences.Instrument.UKULELE).key)
        assertEquals(song.backingChart, song.readBy(UserPreferences.Instrument.UKULELE).backingChart)
    }

    @Test
    fun `a song whose conditions change nothing it is played with is one song to every instrument`() {
        assertTrue(song(fileName = "a.cho", text = "{title: A}\n{comment-guitar: Fingerpicked}\n[C]La").instrumentReadings.isEmpty())
        assertTrue(song(fileName = "a.cho", text = "{title: A-B}\n{capo: 2}").instrumentReadings.isEmpty())
    }

    @Test
    fun `a song is read for each instrument as the instrument’s players read it whatever its conditions`() {
        val tabs = "{start_of_tab-guitar}\ne|--|\n{end_of_tab}\n{start_of_tab-ukulele}\na|--|\n{end_of_tab}\n"
        val grid = "{start_of_grid}\n| G . . . | C . . . |\n{end_of_grid}\n"
        listOf(
            "{title: A}\n{key: G}\n{tempo: 90}\n$tabs$grid[G]La",
            "{title: A}\n{key: G}\n{tempo: 90}\n$tabs{tempo: 120}\n$grid",
            "{title: A}\n{key: G}\n{start_of_tab-bass}\n{tempo: 60}\nE|--|\n{end_of_tab}\n$grid",
            "{title: A}\n{key: G}\n{capo: 2}\n{start_of_verse-guitar}\n[D]a [G]b [A]c [Bm]d\n{end_of_verse}\n[G]e [C]f",
            "{title: A}\n{start_of_grid}\n| G . |\n{start_of_tab-guitar}\ne|--|\n{end_of_tab}\n[G]La\n$grid",
            "{title: A}\r\n{key-guitar!: E}\r\n{time-piano: 3/4}\r\n{sog-ukulele}\r\n| C . |\r\n",
        ).forEach { text ->
            val song = song(fileName = "a.cho", text = text)
            UserPreferences.Instrument.entries.forEach { instrument ->
                val resolved = ChordProConditionals.resolved(text, instrument.selectors)
                val read = song(fileName = "a.cho", text = resolved)
                val reading = song.readBy(instrument)
                assertEquals(
                    listOf(read.key, read.transpose, read.duration, read.tempo, read.time, read.capo, read.capoChartKey, read.backingChart),
                    listOf(reading.key, reading.transpose, reading.duration, reading.tempo, reading.time, reading.capo, reading.capoChartKey, reading.backingChart),
                    "$instrument: $text",
                )
            }
        }
    }

    @Test
    fun `a song writing no duration lasts as long as a backing that plays all of it`() {
        val text = "{title: A}\n{tempo: 120}\n{start_of_grid: Verse}\n{x_campfire_hidden}\n| C | G |\n{end_of_grid}\n" +
            "{start_of_verse}\n[C]One [G]two\n{end_of_verse}\n"
        val song = song("a.cho", text)
        assertNull(song.duration)
        assertEquals(4.seconds, song.backingDuration)
        assertEquals(4.seconds, song.shownDuration)
    }

    @Test
    fun `a duration the song writes wins over its backing’s even where it is not a duration`() {
        val text = "{title: A}\n{start_of_grid}\n| C | G |\n{end_of_grid}\n"
        assertEquals(3.minutes, song("a.cho", "{duration: 3:00}\n$text").shownDuration)
        assertNull(song("a.cho", "{duration: about four minutes}\n$text").backingDuration)
    }

    @Test
    fun `a part written for one instrument neither counts nor stands unplayed in a song’s length`() {
        val text = "{title: A}\n{start_of_grid}\n| C | G |\n{end_of_grid}\n{start_of_verse-ukulele}\n[C]Only for ukulele\n{end_of_verse}\n"
        val song = song("a.cho", text)
        assertEquals(4.seconds, song.backingDuration)
        assertTrue(song.instrumentReadings.values.all { it.backingDuration == 4.seconds })
    }

    private fun song(fileName: String, text: String) = StoredFileInfo(name = fileName, size = 0, lastModified = 0)
        .toSong(ChordProParser.summarize(text), text)
}
