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

import android.media.midi.MidiDeviceService
import android.media.midi.MidiReceiver
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import kotlinx.coroutines.channels.Channel

/** A device of the test program's own, which the system lists as it does one connected (AndroidManifest.xml). */
class LoopbackMidiDeviceService : MidiDeviceService() {

    override fun onGetInputPortReceivers(): Array<MidiReceiver> = arrayOf(
        object : MidiReceiver() {
            override fun onSend(message: ByteArray, offset: Int, count: Int, timestamp: Long) {
                received.trySend(MidiMessage(List(count) { message[offset + it].toInt() and 0xFF }).toString())
            }
        },
    )

    companion object {
        /** What the device got, message by message. */
        val received = Channel<String>(Channel.UNLIMITED)
    }
}
