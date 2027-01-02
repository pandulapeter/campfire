/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.implementation

import com.pandulapeter.campfire.midi.api.model.MidiFailure

/**
 * What an error of CoreMIDI's, WinMM's, or ALSA's means, null for none. WinMM's are positive, CoreMIDI's are negative, and
 * ALSA's are Linux's own error numbers negated, far from those of CoreMIDI read here: so one reading serves all three.
 */
internal fun midiFailureOf(code: Int): MidiFailure? = when (code) {
    0 -> null
    CORE_MIDI_UNKNOWN_ENDPOINT, CORE_MIDI_OBJECT_NOT_FOUND, WINDOWS_BAD_DEVICE_ID, WINDOWS_NO_DRIVER, WINDOWS_NO_DEVICE,
    LINUX_NO_ENTRY, LINUX_NO_ADDRESS, LINUX_NO_DEVICE -> MidiFailure.Missing
    WINDOWS_ALLOCATED, WINDOWS_NO_MEMORY, LINUX_BUSY -> MidiFailure.InUse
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
private const val LINUX_NO_ENTRY = -2
private const val LINUX_NO_ADDRESS = -6
private const val LINUX_BUSY = -16
private const val LINUX_NO_DEVICE = -19
