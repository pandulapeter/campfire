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

/**
 * The engine's voice the scale and chord sheets play the instrument in: the guitars in the guitar's (a twelve-string's
 * courses are added to its hits, see `PhraseCourses.kt`), the basses in one, the violin plucked, the keyboard an
 * electric piano, and an instrument the app knows no sound of in the tuner's held tone.
 */
internal val UserPreferences.Instrument.phraseVoice: InstrumentVoice
    get() = when (this) {
        UserPreferences.Instrument.GUITAR,
        UserPreferences.Instrument.GUITAR_SEVEN_STRING,
        UserPreferences.Instrument.GUITAR_EIGHT_STRING,
        UserPreferences.Instrument.GUITAR_TWELVE_STRING -> InstrumentVoice.GUITAR
        UserPreferences.Instrument.BASS,
        UserPreferences.Instrument.BASS_FIVE_STRING -> InstrumentVoice.BASS
        UserPreferences.Instrument.UKULELE -> InstrumentVoice.UKULELE
        UserPreferences.Instrument.BANJO -> InstrumentVoice.BANJO
        UserPreferences.Instrument.MANDOLIN -> InstrumentVoice.MANDOLIN
        UserPreferences.Instrument.VIOLIN -> InstrumentVoice.PIZZICATO
        UserPreferences.Instrument.KEYBOARD -> InstrumentVoice.ELECTRIC_PIANO
        UserPreferences.Instrument.OTHER -> InstrumentVoice.TONE
    }

/**
 * How far the scale sheet moves its scale from the octave over middle C on this instrument: an octave down for the
 * basses, whose own register it is, and for the twelve-string, where the octave lands on the courses with an octave
 * string (over middle C a first position scale is played on the unison courses alone, and the instrument would sound
 * like any guitar). The partner an octave up keeps the twelve-string clear on a phone's speaker, and the bass voice's
 * upper partials the bass.
 */
internal val UserPreferences.Instrument.scaleOctaveShift: Int
    get() = when (this) {
        UserPreferences.Instrument.BASS,
        UserPreferences.Instrument.BASS_FIVE_STRING,
        UserPreferences.Instrument.GUITAR_TWELVE_STRING -> -12
        else -> 0
    }
