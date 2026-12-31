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
import com.pandulapeter.campfire.presentation.ui.playing.soundingTransposition
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import kotlin.test.Test
import kotlin.test.assertEquals

class SongKeyChoicesTest {

    private val renderer = testSongRenderer()

    @Test
    fun `every key picked is the one the song then sounds in - and is a step of the stepper - whatever the file and the capo say`() {
        val keys = listOf("C", "F#", "Bb", "Am", "Ebm", "C#m", "A minor", "D dorian", "G - capo 2", "B flat major")
        for (key in keys) for (isWritten in listOf(true, false)) for (transpose in listOf(-3, 0, 5)) for (capo in 0..11) {
            val song = song(key = key.takeIf { isWritten }, transpose = transpose)
            val choices = choicesOf(song, capo = capo, inferredKey = key.takeUnless { isWritten })
            val case = "$key, written $isWritten, transpose $transpose, capo $capo"
            assertEquals((-5..6).toList(), choices.map { it.transposition }.sorted(), case)
            assertEquals((0..11).toList(), choices.map { rootOf(it.key) }, case)
            // What the song's own header names once the choice is the transposition, which is worked out apart from it.
            choices.forEach { choice ->
                val heard = renderer.renderKey(
                    song = song,
                    transposition = soundingTransposition(choice.transposition, capo),
                    spelling = UserPreferences.ChordSpelling.Default,
                    inferredKey = key.takeUnless { isWritten },
                )
                assertEquals(heard, choice.key, case)
            }
        }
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
