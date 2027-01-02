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

import com.pandulapeter.campfire.midi.api.MidiPort
import com.pandulapeter.campfire.midi.api.MidiPorts
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput

/**
 * The outputs of the system, through [NativeMidi]. Each call blocks the thread it is made on.
 *
 * @param hasOneNameForAlike Whether the system gives two devices alike the same name with nothing to tell them apart, so that they
 *   are numbered here. macOS has an identity for each, and Windows numbers them itself.
 */
internal class NativeMidiPorts(private val hasOneNameForAlike: Boolean) : MidiPorts {

    override val isSupported = true

    override suspend fun requestAccess() = true

    override suspend fun outputs(): MidiListing {
        val error = IntArray(1)
        val listed = try {
            listed(error)
        } catch (error: LinkageError) {
            println("MIDI: the helper could not be loaded (${error.message})")
            return MidiListing.Unavailable(code = NOT_LOADED)
        }
        return if (error[0] == 0) MidiListing.Found(listed.map { (_, output) -> output }) else MidiListing.Unavailable(code = error[0])
    }

    override suspend fun open(output: MidiOutput): MidiOpening {
        val systemName = if (hasOneNameForAlike) {
            listed(IntArray(1)).firstOrNull { (_, listed) -> listed == output }?.first ?: return MidiOpening.Failed(MidiFailure.Missing)
        } else {
            output.name
        }
        val error = IntArray(1)
        val port = NativeMidi.loaded.open(handle = output.handle, name = systemName, error = error)
        return midiFailureOf(error[0])?.let(MidiOpening::Failed) ?: MidiOpening.Opened(Port(port))
    }

    /** The outputs there are, each with the system's own name for it. */
    private fun listed(error: IntArray): List<Pair<String, MidiOutput>> {
        val handles = IntArray(MOST_OUTPUTS)
        val uniqueIds = IntArray(MOST_OUTPUTS)
        val names = arrayOfNulls<String>(MOST_OUTPUTS)
        val count = NativeMidi.loaded.list(handles = handles, uniqueIds = uniqueIds, names = names, error = error)
        val systemNames = List(count) { names[it].orEmpty() }
        val shownNames = if (hasOneNameForAlike) systemNames.numberedWhereAlike() else systemNames
        return List(count) {
            systemNames[it] to MidiOutput(name = shownNames[it], handle = handles[it], uniqueId = uniqueIds[it].takeIf { id -> id != 0 }?.toString())
        }
    }

    private class Port(private val port: Long) : MidiPort {

        override suspend fun send(message: MidiMessage): MidiFailure? =
            midiFailureOf(NativeMidi.send(port = port, message = ByteArray(message.bytes.size) { message.bytes[it].toByte() }))

        override suspend fun close() = NativeMidi.close(port)
    }

    private companion object {
        /** More than anybody has connected. */
        private const val MOST_OUTPUTS = 128

        /** No error of any system's. */
        private const val NOT_LOADED = Int.MIN_VALUE
    }
}
