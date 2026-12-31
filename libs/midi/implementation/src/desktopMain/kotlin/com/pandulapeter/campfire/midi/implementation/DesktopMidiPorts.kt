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

import com.pandulapeter.campfire.midi.api.MidiPort
import com.pandulapeter.campfire.midi.api.MidiPorts
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput

/** The outputs of macOS or Windows, through [NativeMidi], in a build that has it. Each call blocks the thread it is made on. */
internal class DesktopMidiPorts : MidiPorts {

    override val isSupported = true

    override suspend fun requestAccess() = true

    override suspend fun outputs(): MidiListing {
        val native = try {
            NativeMidi.loaded
        } catch (error: LinkageError) {
            println("MIDI: the helper could not be loaded (${error.message})")
            return MidiListing.Unavailable(code = NOT_LOADED)
        }
        val handles = IntArray(MOST_OUTPUTS)
        val uniqueIds = IntArray(MOST_OUTPUTS)
        val names = arrayOfNulls<String>(MOST_OUTPUTS)
        val error = IntArray(1)
        val count = native.list(handles = handles, uniqueIds = uniqueIds, names = names, error = error)
        if (error[0] != 0) return MidiListing.Unavailable(code = error[0])
        return MidiListing.Found(
            List(count) {
                MidiOutput(name = names[it].orEmpty(), handle = handles[it], uniqueId = uniqueIds[it].takeIf { id -> id != 0 }?.toString())
            },
        )
    }

    override suspend fun open(output: MidiOutput): MidiOpening {
        val error = IntArray(1)
        val port = NativeMidi.loaded.open(handle = output.handle, name = output.name, error = error)
        return midiFailureOf(error[0])?.let(MidiOpening::Failed) ?: MidiOpening.Opened(Port(port))
    }

    private class Port(private val port: Long) : MidiPort {

        override suspend fun send(message: MidiMessage): MidiFailure? =
            midiFailureOf(NativeMidi.send(port = port, message = ByteArray(message.bytes.size) { message.bytes[it].toByte() }))

        override suspend fun close() = NativeMidi.close(port)
    }

    private companion object {
        /** More than anybody has connected. */
        private const val MOST_OUTPUTS = 128

        /** No error of either system's. */
        private const val NOT_LOADED = Int.MIN_VALUE
    }
}
