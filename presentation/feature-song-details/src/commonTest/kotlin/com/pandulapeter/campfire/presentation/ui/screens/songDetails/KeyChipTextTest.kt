/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.presentation.ui.components.controls.key.KeyChipLine
import com.pandulapeter.campfire.presentation.ui.components.controls.key.KeyChipText
import com.pandulapeter.campfire.data.model.preferences.ChordNames
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverridesSnapshot
import com.pandulapeter.campfire.presentation.ui.playing.SongOverrides
import com.pandulapeter.campfire.presentation.ui.playing.SongPlace
import com.pandulapeter.campfire.presentation.ui.playing.Transpositions
import com.pandulapeter.campfire.presentation.ui.playing.songPlaybackOf
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertNull

internal class KeyChipTextTest {

    private val renderer = testSongRenderer()
    private val shapes = testPreferences().copy(instrument = UserPreferences.Instrument.GUITAR, chordNames = ChordNames.SHAPES)
    private val sounding = shapes.copy(chordNames = ChordNames.SOUNDING)

    @Test
    fun `the chip names the key the transposition stepper names and a capo other than zero and opens the sheet`() =
        assertEquals(KeyChipText(key = "Bm", capo = 2, opensSheet = true), chip(song(key = "Am", capo = 2), sounding, transposition = 0))

    @Test
    fun `a capo of zero is not named`() = assertNull(chip(song(key = "Am"))?.capo)

    @Test
    fun `a song naming no key is named by its semitones`() = assertEquals("+2", chip(song(key = null), transposition = 2)?.key)

    @Test
    fun `read only the chip reads the song as the page shows it and opens nothing`() {
        assertEquals(KeyChipText(key = "Cm", capo = 3, opensSheet = false), chip(song(key = "Am", capo = 3), sounding, isReadOnly = true))
        assertEquals(
            KeyChipText(key = "Am", capo = 3, opensSheet = false, namesShapes = true),
            chip(song(key = "Am", capo = 3), shapes, isReadOnly = true),
        )
    }

    @Test
    fun `read only a song with neither a key nor a capo has no chip`() = assertNull(chip(song(key = null), isReadOnly = true))

    @Test
    fun `read only a song with a key and no chords still names its key`() =
        assertEquals("G", chip(song(key = "G", hasChords = false), isReadOnly = true)?.key)

    @Test
    fun `a song with nothing to transpose names only its capo`() =
        assertEquals(KeyChipText(key = null, capo = 2, opensSheet = true), chip(song(key = "G", capo = 2, hasChords = false)))

    @Test
    fun `a tune without chords is named by its key or else by its semitones`() {
        val keyed = song(key = "G", hasChords = false).copy(hasSheetMusic = true)
        val unkeyed = song(key = null, hasChords = false).copy(hasSheetMusic = true)
        assertEquals(KeyChipText(key = "A", capo = null, opensSheet = true, transposition = "+2"), chip(keyed, transposition = 2))
        assertEquals("+2", chip(unkeyed, transposition = 2)?.key)
        assertEquals("?" to 2, chip(unkeyed.copy(capo = 2))?.let { it.key to it.capo })
        assertNull(chip(unkeyed, isReadOnly = true))
    }

    @Test
    fun `a moved song names its semitones beside the key`() = assertEquals("+2", chip(song(key = "Am"), transposition = 2)?.transposition)

    @Test
    fun `a song in its own key and one named by its semitones name no transposition beside the key`() {
        assertNull(chip(song(key = "Am"))?.transposition)
        assertNull(chip(song(key = null), transposition = -3)?.transposition)
    }

    @Test
    fun `a named key is led by the Key label`() = assertEquals(KeyChipLine.LABELLED_KEY, chip(song(key = "F#"), transposition = 1)?.keyLine)

    @Test
    fun `a song named by its semitones is led by the bare Key label rather than named as a key`() =
        assertEquals(KeyChipLine.LABELLED_SEMITONES, chip(song(key = null), transposition = 2)?.keyLine)

    @Test
    fun `a song whose key is not known names it as unknown until it is transposed`() {
        assertEquals("?", chip(song(key = null))?.key)
        assertEquals("+2", chip(song(key = null), transposition = 2)?.key)
    }

    @Test
    fun `a song whose key is not written is named by the key its chords were found in`() =
        assertEquals("D", chip(song(key = null), inferredKey = "D")?.key)

    @Test
    fun `a song with no key whose chip opens the sheet reads the Key label alone`() =
        assertEquals(KeyChipLine.LABEL_ALONE, KeyChipText(key = null, capo = null, opensSheet = true).keyLine)

    @Test
    fun `a song with a capo and no key whose chip opens the sheet has only its capo line`() =
        assertEquals(KeyChipLine.NONE, KeyChipText(key = null, capo = 2, opensSheet = true).keyLine)

    @Test
    fun `read only a song with a capo and no key has only its capo line`() =
        assertEquals(KeyChipLine.NONE, chip(song(key = null, capo = 3), isReadOnly = true)?.keyLine)

    @Test
    fun `a key naming the shapes above a capo is labelled as the shapes`() {
        assertEquals(KeyChipText(key = "Em", capo = 2, opensSheet = true, namesShapes = true), chip(song(key = "Em", capo = 2), shapes))
        assertEquals(true, chip(song(key = "Em", capo = 2), shapes, isReadOnly = true)?.namesShapes)
    }

    @Test
    fun `a key naming what sounds is labelled as the key`() {
        assertEquals(KeyChipText(key = "F♯m", capo = 2, opensSheet = true), chip(song(key = "Em", capo = 2), sounding))
        assertEquals(false, chip(song(key = "Em", capo = 2), sounding, isReadOnly = true)?.namesShapes)
    }

    @Test
    fun `the keyboard names what sounds whatever the reader names`() =
        assertEquals(false, chip(song(key = "Em", capo = 2), shapes.copy(instrument = UserPreferences.Instrument.KEYBOARD))?.namesShapes)

    @Test
    fun `with no capo on the key is labelled as the key`() = assertEquals(false, chip(song(key = "Em"), shapes)?.namesShapes)

    @Test
    fun `the semitones follow the key on the chip where it names what sounds or else the subtitle’s`() {
        val onChip = chip(song(key = "Am", capo = 2), sounding, transposition = 2)
        assertEquals("+2" to null, onChip?.transpositionOnChip to onChip?.transpositionInSubtitle)
        val inSubtitle = chip(song(key = "Am", capo = 2), shapes, transposition = 2)
        assertEquals(null to "+2", inSubtitle?.transpositionOnChip to inSubtitle?.transpositionInSubtitle)
    }

    @Test
    fun `the chords switched off take the chip`() {
        assertNull(chip(song(key = "Am", capo = 2), shouldShowChords = false))
        assertNull(chip(song(key = "Am", capo = 2), shouldShowChords = false, isReadOnly = true))
    }

    @Test
    fun `without the chords a setlist’s song names the key that sounds and no capo`() {
        fun lyricsOnly(song: Song, isReadOnly: Boolean = false) = chip(song, shapes, shouldShowChords = false, isKeyShown = true, isReadOnly = isReadOnly)

        assertEquals(KeyChipText(key = "F♯m", capo = null, opensSheet = true), lyricsOnly(song(key = "Em", capo = 2)))
        assertEquals(KeyChipText(key = "F♯m", capo = null, opensSheet = false), lyricsOnly(song(key = "Em", capo = 2), isReadOnly = true))
        assertNull(lyricsOnly(song(key = null, hasChords = false)))
        assertTrue(isKeyShown(shouldShowChords = false, setlistFileName = "gig.setlist.json"))
        assertFalse(isKeyShown(shouldShowChords = false, setlistFileName = null))
    }

    private fun song(key: String?, capo: Int? = null, hasChords: Boolean = true) = Song(
        fileName = "song.cho",
        title = "Song",
        artist = "",
        key = key,
        capo = capo,
        transpose = 0,
        tags = emptyList(),
        languages = emptyList(),
        coverArtUrl = null,
        hasChords = hasChords,
        canUpdateFileName = false,
        lastModified = 0,
        size = 0,
    )

    private fun chip(
        song: Song,
        preferences: UserPreferences = sounding,
        transposition: Int = 0,
        inferredKey: String? = null,
        shouldShowChords: Boolean = true,
        isKeyShown: Boolean = shouldShowChords,
        isReadOnly: Boolean = false,
    ) = keyChipTextOf(
        song = song,
        playback = songPlaybackOf(
            song = song,
            setlistFileName = null,
            overrides = PlayingOverridesSnapshot(transpositions = Transpositions(SongOverrides<Int>().with(SongPlace(song.fileName, null), transposition))),
        ),
        preferences = preferences,
        songRenderer = renderer,
        spelling = UserPreferences.ChordSpelling.Default,
        inferredKey = inferredKey,
        shouldShowChords = shouldShowChords,
        isKeyShown = isKeyShown,
        isReadOnly = isReadOnly,
    )
}
