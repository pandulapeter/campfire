/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.runtime.saveable.SaverScope
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.data.model.preferences.ChordNames
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentTuning
import com.pandulapeter.campfire.presentation.ui.instrument.model.tunings
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import com.pandulapeter.campfire.presentation.ui.print.PrintSong
import com.pandulapeter.campfire.presentation.ui.print.PrintSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PrintPlayerTest {

    private val guitar = UserPreferences.Instrument.GUITAR
    private val ukulele = UserPreferences.Instrument.UKULELE
    private val reader = testPreferences().copy(instrument = guitar, tunings = mapOf(guitar.id to guitar.tunings[1].id))

    @Test
    fun `a player nothing was picked for is the reader`() = assertEquals(reader, reader.of(PrintPlayer()))

    @Test
    fun `what is picked for the player stands over the reader’s own and the rest stays theirs`() {
        val played = reader.of(PrintPlayer(instrument = ukulele, notation = UserPreferences.Notation.GERMAN))
        assertEquals(ukulele to UserPreferences.Notation.GERMAN, played.instrument to played.chordSpelling.notation)
        assertEquals(reader.chordSpelling.accidentals to reader.chordNames, played.chordSpelling.accidentals to played.chordNames)
        assertEquals(ukulele.tunings.first(), played.instrumentTuning)
    }

    @Test
    fun `the standard tuning can be picked over another one of the reader’s`() =
        assertEquals(guitar.tunings.first(), reader.of(PrintPlayer(tunings = mapOf(guitar.id to guitar.tunings.first().id))).instrumentTuning)

    @Test
    fun `every pick outlives a rotation`() = listOf(
        PrintPlayer(),
        PrintPlayer(
            instrument = ukulele,
            tunings = mapOf(guitar.id to guitar.tunings.first().id, ukulele.id to ukulele.tunings[1].id),
            notation = UserPreferences.Notation.ROMAN,
            accidentals = UserPreferences.Accidentals.FLATS,
            chordNames = ChordNames.SOUNDING,
        ),
    ).forEach { player -> assertEquals(player, with(PLAYER_SAVER) { SaverScope { true }.save(player) }?.let(PLAYER_SAVER::restore)) }

    @Test
    fun `how a capo names the chords is asked only where a song has one and the instrument takes it`() {
        fun source(capo: Int?) = PrintSource(title = "", songs = listOf(PrintSong("a.cho", "A", null, song = ChordProSong(ChordProMetadata(capo = capo), emptyList()))))
        assertTrue(areCapoNamesOffered(source(capo = 2), reader))
        assertFalse(areCapoNamesOffered(source(capo = null), reader) || areCapoNamesOffered(source(capo = 0), reader))
        assertFalse(areCapoNamesOffered(source(capo = 2), reader.copy(instrument = UserPreferences.Instrument.KEYBOARD)))
    }
}
