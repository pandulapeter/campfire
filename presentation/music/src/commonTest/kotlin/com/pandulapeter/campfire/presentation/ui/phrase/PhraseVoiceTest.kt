/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.phrase

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import kotlin.test.Test
import kotlin.test.assertEquals

class PhraseVoiceTest {

    @Test
    fun `every guitar plays in the guitar’s voice`() = listOf(
        UserPreferences.Instrument.GUITAR,
        UserPreferences.Instrument.GUITAR_SEVEN_STRING,
        UserPreferences.Instrument.GUITAR_EIGHT_STRING,
        UserPreferences.Instrument.GUITAR_TWELVE_STRING,
    ).forEach { assertEquals(InstrumentVoice.GUITAR, it.phraseVoice) }

    @Test
    fun `both basses play in the bass voice`() = listOf(UserPreferences.Instrument.BASS, UserPreferences.Instrument.BASS_FIVE_STRING)
        .forEach { assertEquals(InstrumentVoice.BASS, it.phraseVoice) }

    @Test
    fun `the other instruments each play in a voice of their own`() = assertEquals(
        listOf(InstrumentVoice.UKULELE, InstrumentVoice.MANDOLIN, InstrumentVoice.BANJO, InstrumentVoice.PIZZICATO, InstrumentVoice.ELECTRIC_PIANO),
        listOf(
            UserPreferences.Instrument.UKULELE,
            UserPreferences.Instrument.MANDOLIN,
            UserPreferences.Instrument.BANJO,
            UserPreferences.Instrument.VIOLIN,
            UserPreferences.Instrument.KEYBOARD,
        ).map { it.phraseVoice },
    )

    @Test
    fun `an instrument the app knows no sound of plays the tuner’s held tone`() =
        assertEquals(InstrumentVoice.TONE, UserPreferences.Instrument.OTHER.phraseVoice)
}
