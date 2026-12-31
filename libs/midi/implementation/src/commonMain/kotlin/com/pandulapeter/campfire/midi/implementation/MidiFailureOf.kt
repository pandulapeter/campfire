/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.implementation

import com.pandulapeter.campfire.midi.api.model.MidiFailure

/**
 * What an error of CoreMIDI's or WinMM's means, null for none. CoreMIDI's are negative and WinMM's positive, so one reading
 * serves both.
 */
internal fun midiFailureOf(code: Int): MidiFailure? = when (code) {
    0 -> null
    CORE_MIDI_UNKNOWN_ENDPOINT, CORE_MIDI_OBJECT_NOT_FOUND, WINDOWS_BAD_DEVICE_ID, WINDOWS_NO_DRIVER, WINDOWS_NO_DEVICE -> MidiFailure.Missing
    WINDOWS_ALLOCATED, WINDOWS_NO_MEMORY -> MidiFailure.InUse
    else -> MidiFailure.Refused(code)
}

private const val CORE_MIDI_UNKNOWN_ENDPOINT = -10834
internal const val CORE_MIDI_OBJECT_NOT_FOUND = -10842
private const val WINDOWS_BAD_DEVICE_ID = 2
private const val WINDOWS_ALLOCATED = 4
private const val WINDOWS_NO_DRIVER = 6

/** What many drivers answer for an output another program holds, rather than [WINDOWS_ALLOCATED]. */
private const val WINDOWS_NO_MEMORY = 7
private const val WINDOWS_NO_DEVICE = 68
