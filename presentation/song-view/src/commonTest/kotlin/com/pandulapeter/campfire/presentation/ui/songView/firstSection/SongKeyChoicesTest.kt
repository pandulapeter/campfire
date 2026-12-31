/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.firstSection

import com.pandulapeter.campfire.chordpro.scales.SongKeys
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Notation
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.chart.rootIndexIn
import com.pandulapeter.campfire.presentation.ui.chords.libraryKeys
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverridesSnapshot
import com.pandulapeter.campfire.presentation.ui.playing.SongOverrides
import com.pandulapeter.campfire.presentation.ui.playing.SongPlace
import com.pandulapeter.campfire.presentation.ui.playing.pitchCapo
import com.pandulapeter.campfire.presentation.ui.playing.songPlaybackOf
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import kotlin.test.Test
import kotlin.test.assertEquals

class SongKeyChoicesTest {

    private val renderer = testSongRenderer()

    @Test
    fun `the twelve keys start at C and take the stepper’s twelve steps however the key is written`() {
        val keys = listOf("C", "F#", "Bb", "Am", "Ebm", "C#m", "A minor", "D dorian", "G - capo 2", "B flat major", "B♭", "E♭m", "F♯")
        for (key in keys) for (isWritten in listOf(true, false)) for (transpose in listOf(-3, 0, 5)) for (capo in 0..11) {
            val song = song(key = key.takeIf { isWritten }, transpose = transpose)
            val choices = choicesOf(song, capo = capo, inferredKey = key.takeUnless { isWritten })
            val case = "$key, written $isWritten, transpose $transpose, capo $capo"
            assertEquals((-5..6).toList(), choices.map { it.transposition }.sorted(), case)
            assertEquals((0..11).toList(), choices.map { rootOf(it.key) }, case)
        }
    }

    @Test
    fun `a key is as many semitones away as the capo and Capo keeps the key leave it`() {
        // Am with a capo of the file's on 2 sounds in Bm, and Em is reached by Dm shapes: five up.
        val capoed = song(key = "Am").copy(capo = 2)
        assertEquals(5, transpositionTo("Em", capoed))
        assertEquals(0, transpositionTo("Bm", capoed))
        // The same whoever keeps the key: the file's own capo says what its shapes sound like.
        assertEquals(5, transpositionTo("Em", capoed, capoKeepsKey = true))
        // A capo the reader puts on 2 raises Am to Bm, or keeps it Am.
        assertEquals(5, transpositionTo("Em", song(key = "Am"), readersCapo = 2))
        assertEquals(-5, transpositionTo("Em", song(key = "Am"), readersCapo = 2, capoKeepsKey = true))
        // A capo chart: D shapes that sound in the G its header names, so that A is two up.
        val chart = song(key = "G").copy(capo = 5, capoChartKey = "D")
        assertEquals(0, transpositionTo("G", chart))
        assertEquals(2, transpositionTo("A", chart))
        // A {transpose} opening the file plays its C in D.
        assertEquals(0, transpositionTo("D", song(key = "C", transpose = 2)))
        assertEquals(-2, transpositionTo("C", song(key = "C", transpose = 2)))
    }

    private fun transpositionTo(key: String, song: Song, readersCapo: Int? = null, capoKeepsKey: Boolean = false): Int {
        val capos = SongOverrides<Int>().with(SongPlace(song.fileName, null), readersCapo)
        val playback = songPlaybackOf(song, null, PlayingOverridesSnapshot(capos = capos, capoKeepsKey = capoKeepsKey))
        return choicesOf(song, capo = playback.pitchCapo).single { it.key == key }.transposition
    }

    @Test
    fun `what only starts like a key is offered none`() = listOf("G/Em", "C/Am", "F#/Gb", "Db/C#", "Drop D", "Am, C", "Capo 2", "Bright", "Bes").forEach { key ->
        assertEquals(emptyList(), choicesOf(song(key = key)), key)
    }

    @Test
    fun `a minor song is offered minor keys in the reader’s notation`() {
        val keys = choicesOf(song(key = "Am"), spelling = GERMAN).map { it.key }
        assertEquals(12, keys.distinct().size)
        assertEquals(renderer.renderKey(key = "Am", transpose = 0, transposition = 2, spelling = GERMAN), keys.last())
    }

    @Test
    fun `a song in no known key is offered none`() {
        assertEquals(emptyList(), choicesOf(song(key = null)))
        assertEquals(emptyList(), choicesOf(song(key = "low")))
        assertEquals(emptyList(), choicesOf(song(key = "low"), inferredKey = "G"))
    }

    private fun choicesOf(
        song: Song,
        capo: Int = 0,
        spelling: UserPreferences.ChordSpelling = UserPreferences.ChordSpelling.Default,
        inferredKey: String? = null,
    ) = songKeyChoicesOf(songRenderer = renderer, song = song, pitchCapo = capo, spelling = spelling, inferredKey = inferredKey)

    /** The semitones from C of the note [key] starts with, as it is drawn. */
    private fun rootOf(key: String) =
        rootIndexIn(libraryKeys(UserPreferences.Accidentals.ORIGINAL), SongKeys.standardNameOf(key.replace('♯', '#').replace('♭', 'b')))

    private fun song(key: String?, transpose: Int = 0) = Song(
        fileName = "song.cho",
        title = "Song",
        artist = "",
        key = key,
        transpose = transpose,
        tags = emptyList(),
        languages = emptyList(),
        coverArtUrl = null,
        hasChords = true,
        canUpdateFileName = false,
        lastModified = 0,
        size = 0,
    )
}

private val GERMAN = UserPreferences.ChordSpelling(accidentals = UserPreferences.Accidentals.ORIGINAL, notation = Notation.GERMAN)
