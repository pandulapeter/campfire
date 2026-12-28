/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.api

import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiMessage

/** An output opened by [MidiPorts.open], whose warning about calls that never return is this one's too. */
public interface MidiPort {

    /**
     * Hands [message] to the driver, or says why it could not be. Null means it was handed over, never that the device
     * received it: MIDI has no answer. Once a device is unplugged its port may stay dead, plugged in again or not.
     */
    public suspend fun send(message: MidiMessage): MidiFailure?

    /** Lets go of the output without sending anything: no reset, which would silence the notes held on the device. */
    public suspend fun close()
}
