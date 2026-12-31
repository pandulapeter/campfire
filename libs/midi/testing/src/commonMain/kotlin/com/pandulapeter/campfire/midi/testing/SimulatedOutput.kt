/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.testing

import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.testing.device.SimulatedDevice

/** The output a [device] hangs on, and everything that can go wrong with one. */
class SimulatedOutput(
    /** What the system calls it, which Windows may change as the device is plugged in again. */
    var name: String,
    val device: SimulatedDevice,
    /** What the system knows it by for good, null as on Windows. */
    val uniqueId: String? = null,
) {
    /** Whether the device is connected. A port opened before it was unplugged stays dead once it is back. */
    var isPluggedIn = true
        set(value) {
            if (field && !value) unpluggedCount++
            field = value
        }

    /** What opening the output, and sending to it, fails with, or null: another program's, or a driver's error. */
    var failure: MidiFailure? = null

    /** What opening the output, sending to it, and closing it throw, once past [hang], or null: a driver breaking the rules. */
    var thrown: Throwable? = null

    /** A driver of this output's that does not answer: opening, sending, and closing wait for it. */
    val hang = Hang()

    /** Runs before each message reaches the device, which is where a test unplugs it part way through a sound. */
    var beforeMessage: suspend (MidiMessage) -> Unit = {}

    internal var unpluggedCount = 0
        private set
}
