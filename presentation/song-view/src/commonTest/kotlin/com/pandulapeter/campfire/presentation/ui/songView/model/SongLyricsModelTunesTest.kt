/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.grid.TuneNote
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SongLyricsModelTunesTest {

    private val labels = DefaultSectionLabels(
        verse = "Verse",
        chorus = "Chorus",
        bridge = "Bridge",
        tab = "Tab",
        grid = "Grid",
        intro = "Intro",
        preChorus = "Pre-chorus",
        solo = "Solo",
        outro = "Outro",
        abc = "ABC",
        lilyPond = "LilyPond",
        svg = "SVG",
    )
    private val text = "{title: Song}\n{start_of_abc}\nX:1\nM:3/4\nL:1/4\nK:G\nG2B|E3|\n{end_of_abc}\n"
    private val tunes = mapOf(
        0 to PlayableTune(
            environment = 0,
            time = "3/4",
            tempo = null,
            bars = List(2) { GridPlayedBar(chords = listOf(GridPlayedChord("G", 3.0)), cells = 3, strokes = null, line = 0, bar = it, beats = null, isPickup = false) },
            notes = listOf(TuneNote(bar = 0, beat = 0.0, beats = 2.0, midiNote = 67, offset = 0)),
        ),
    )

    @Test
    fun `a model given its tunes later plays what one built with them plays and keeps its sections`() {
        val song = ChordProParser.parse(text)
        val before = prepareSongLyrics(song = song, shouldShowChords = true, labels = labels, backingText = text)
        val built = prepareSongLyrics(song = song, shouldShowChords = true, labels = labels, backingText = text, backingTunes = tunes)
        val given = before.withBackingTunes(text, tabs = null, tunes = tunes)

        assertTrue(before.backingPlays?.heard.orEmpty().isEmpty())
        assertEquals(2, built.backingPlays?.heard?.size)
        assertEquals(built.backingPlays?.heard, given.backingPlays?.heard)
        assertEquals(built.backingPlays?.tuneTexts, given.backingPlays?.tuneTexts)
        assertEquals(tunes, given.backingPlays?.tunes)
        assertSame(before.sections, given.sections)
    }
}
