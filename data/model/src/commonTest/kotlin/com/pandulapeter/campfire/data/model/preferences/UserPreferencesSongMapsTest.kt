/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class UserPreferencesSongMapsTest {

    @Test
    fun `a renamed song takes everything kept for it along`() {
        val renamed = preferences(SONG).withSongRenamed(SONG, NEW_SONG)

        assertEquals(mapOf(NEW_SONG to 2), renamed.transpositions)
        assertEquals(mapOf(NEW_SONG to 92), renamed.tempos)
        assertEquals(mapOf(NEW_SONG to 3), renamed.capos)
        assertEquals(mapOf(NEW_SONG to BEAT_LEVELS), renamed.beatLevels)
        assertEquals(mapOf(NEW_SONG to setOf("chorus")), renamed.foldedSections)
        assertEquals(mapOf(NEW_SONG to 150), renamed.autoScrollSpeeds)
        assertEquals(mapOf(NEW_SONG to MIDI_NUMBERS), renamed.midiNumbers)
    }

    @Test
    fun `a deleted song takes everything kept for it away`() {
        val deleted = preferences(SONG).withSongRenamed(SONG, null)

        assertEquals(emptyMap(), deleted.transpositions)
        assertEquals(emptyMap(), deleted.tempos)
        assertEquals(emptyMap(), deleted.capos)
        assertEquals(emptyMap(), deleted.beatLevels)
        assertEquals(emptyMap(), deleted.foldedSections)
        assertEquals(emptyMap(), deleted.autoScrollSpeeds)
        assertEquals(emptyMap(), deleted.midiNumbers)
    }

    @Test
    fun `what a deletion took away is put back whole but never over what is kept since`() {
        val preferences = preferences(SONG)
        val overrides = preferences.songOverridesOf(SONG)
        val deleted = preferences.withSongRenamed(SONG, null)

        assertEquals(preferences, deleted.withSongOverrides(SONG, overrides))
        assertEquals(mapOf(SONG to 5), deleted.copy(transpositions = mapOf(SONG to 5)).withSongOverrides(SONG, overrides).transpositions)
        assertEquals(deleted, deleted.withSongOverrides(SONG, SongOverrides()))
    }

    @Test
    fun `a song with nothing kept changes nothing`() {
        val preferences = preferences(SONG)

        assertEquals(preferences, preferences.withSongRenamed("other.cho", NEW_SONG))
        assertSame(preferences.transpositions, preferences.withSongRenamed("other.cho", NEW_SONG).transpositions)
    }

    @Test
    fun `the moved entry wins over one already under the new name`() {
        val preferences = preferences(SONG).copy(transpositions = mapOf(SONG to 2, NEW_SONG to -1))

        assertEquals(mapOf(NEW_SONG to 2), preferences.withSongRenamed(SONG, NEW_SONG).transpositions)
    }

    @Test
    fun `a respelled song takes everything kept for it along and the others stay as they are`() {
        val preferences = preferences(SONG)

        assertEquals(preferences(NEW_SONG), preferences.withSongsRespelled { if (it == SONG) NEW_SONG else it })
        assertSame(preferences, preferences.withSongsRespelled { it })
    }

    @Test
    fun `an emptied library keeps nothing for any song and everything else`() {
        val preferences = preferences(SONG).copy(
            chordVoicings = mapOf("guitar" to mapOf("F:0.4.7" to "x x 3 2 1 1")),
            demoLibraryContentHashes = mapOf("songs/demo.cho" to "0a1b"),
            midiDevices = mapOf("synth" to MidiDevice(name = "Synth")),
            midiOutputs = mapOf("synth" to MidiDeviceOutput(name = "USB Uno MIDI Interface")),
        )

        assertEquals(
            preferences.copy(transpositions = emptyMap(), tempos = emptyMap(), capos = emptyMap(), beatLevels = emptyMap(), foldedSections = emptyMap(), autoScrollSpeeds = emptyMap(), midiNumbers = emptyMap()),
            preferences.withoutSongOverrides(),
        )
    }

    private fun preferences(fileName: String) = testUserPreferences().copy(
        transpositions = mapOf(fileName to 2),
        tempos = mapOf(fileName to 92),
        capos = mapOf(fileName to 3),
        beatLevels = mapOf(fileName to BEAT_LEVELS),
        foldedSections = mapOf(fileName to setOf("chorus")),
        autoScrollSpeeds = mapOf(fileName to 150),
        midiNumbers = mapOf(fileName to MIDI_NUMBERS),
    )

    private companion object {
        const val SONG = "song.cho"
        const val NEW_SONG = "new_song.cho"
        val MIDI_NUMBERS = mapOf("synth" to listOf(17, null, 3))
        val BEAT_LEVELS = mapOf("3/4" to listOf("accent", "normal", "accent"))
    }
}
