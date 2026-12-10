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
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StoredFileInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    fun `a song’s own styles are carried as a groove file holds them and only those a picker could offer`() {
        val text = "{title: A}\n{x_campfire_backing: Folk}\n{X_Campfire_Start_Of_Groove: label=\"Folk\" time=\"3/4\"}\n" +
            "{x_campfire_track: bass: R . 5}\n{x_campfire_end_of_groove}\n{x_campfire_start_of_groove: label=\"Empty\"}\n{x_campfire_end_of_groove}\n[G]La"

        val styles = assertNotNull(song(fileName = "a.cho", text = text).backingStyles)

        assertEquals(listOf("Folk"), ChordProBacking.stylesIn(styles).map { it.name })
        assertEquals(ChordProBacking.stylesIn(text).first(), ChordProBacking.stylesIn(styles).single())
        assertNull(song(fileName = "a.cho", text = "{title: A}\n{x_campfire_backing: rock}\n[G]La").backingStyles)
    }

    @Test
    fun `a song’s chart is carried only from a file holding a grid`() {
        val text = "{title: A}\n{key: G}\n{start_of_grid: Intro}\n| G . . . |\n{end_of_grid}\n[G]La"

        assertEquals("{key: G}\n\n{start_of_grid: Intro}\n| G . . . |\n{end_of_grid}\n", song(fileName = "a.cho", text = text).backingChart)
        assertNull(song(fileName = "a.cho", text = "{title: A}\n[G]La").backingChart)
    }

    private fun song(fileName: String, text: String) = StoredFileInfo(name = fileName, size = 0, lastModified = 0)
        .toSong(ChordProParser.summarize(text), text)
}
