/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * The names a song file may call the instrument by in a selector (`{capo-guitar: 5}`, `{start_of_tab-ukulele}`), the
 * best match first: its own id, then the instrument it is a kind of, whose music a guitar with more strings or a bass
 * with five plays all the same, and `piano` for the keyboard, which ChordPro's examples use. [UserPreferences.Instrument.OTHER]
 * has none: nothing is known about it, so nothing is written for it.
 */
val UserPreferences.Instrument.selectors: List<String>
    get() = when (this) {
        UserPreferences.Instrument.GUITAR_SEVEN_STRING,
        UserPreferences.Instrument.GUITAR_EIGHT_STRING,
        UserPreferences.Instrument.GUITAR_TWELVE_STRING -> listOf(id, UserPreferences.Instrument.GUITAR.id)
        UserPreferences.Instrument.BASS_FIVE_STRING -> listOf(id, UserPreferences.Instrument.BASS.id)
        UserPreferences.Instrument.KEYBOARD -> listOf(id, PIANO_SELECTOR)
        UserPreferences.Instrument.OTHER -> emptyList()
        else -> listOf(id)
    }

/** What ChordPro's examples call the keyboard in a selector. */
const val PIANO_SELECTOR = "piano"
