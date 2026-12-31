/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalForeignApi::class)

package com.pandulapeter.campfire.midi.implementation

import com.pandulapeter.campfire.midi.api.MidiPort
import com.pandulapeter.campfire.midi.api.MidiPorts
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import org.koin.core.annotation.Single
import platform.CoreFoundation.CFStringRefVar
import platform.CoreMIDI.MIDIEndpointGetEntity
import platform.CoreMIDI.MIDIEndpointRef
import platform.CoreMIDI.MIDIEntityRefVar
import platform.CoreMIDI.MIDIGetDestination
import platform.CoreMIDI.MIDIGetNumberOfDestinations
import platform.CoreMIDI.MIDIObjectGetIntegerProperty
import platform.CoreMIDI.MIDIObjectGetStringProperty
import platform.CoreMIDI.kMIDIPropertyDisplayName
import platform.CoreMIDI.kMIDIPropertyOffline
import platform.CoreMIDI.kMIDIPropertyUniqueID
import platform.Foundation.CFBridgingRelease
import platform.darwin.SInt32Var

/** The outputs of iOS, over CoreMIDI, as the desktop's helper has those of macOS (`CampfireMidi.c`). */
@Single
internal class IosMidiPorts : MidiPorts {

    override val isSupported = true

    private val client = CoreMidiClient()

    override suspend fun requestAccess() = true

    override suspend fun outputs(): MidiListing {
        val status = client.connect().status
        if (status != 0) return MidiListing.Unavailable(status)
        return MidiListing.Found(
            (0uL until MIDIGetNumberOfDestinations()).mapNotNull { index ->
                val endpoint = MIDIGetDestination(index)
                val name = if (endpoint == 0u || statusOf(endpoint) != 0) null else nameOf(endpoint)
                name?.let { MidiOutput(name = it, handle = endpoint.toInt(), uniqueId = uniqueIdOf(endpoint)?.toString()) }
            },
        )
    }

    /** One port sends to every endpoint, so opening one only checks that it is there. */
    override suspend fun open(output: MidiOutput): MidiOpening {
        val connection = client.connect()
        val endpoint = output.handle.toUInt()
        val failure = midiFailureOf(connection.status)
            ?: midiFailureOf(statusOf(endpoint))
            ?: MidiFailure.Missing.takeIf { nameOf(endpoint) != output.name }
        return failure?.let(MidiOpening::Failed) ?: MidiOpening.Opened(Port(connection, endpoint))
    }

    private class Port(private val connection: CoreMidiClient.Connection, private val endpoint: MIDIEndpointRef) : MidiPort {

        override suspend fun send(message: MidiMessage): MidiFailure? =
            midiFailureOf(statusOf(endpoint)) ?: midiFailureOf(connection.send(endpoint, message))

        override suspend fun close() = Unit
    }

    private companion object {
        /** What CoreMIDI says of an endpoint that is gone, its reference being good for nothing any more. */
        private const val PARAMETER_ERROR = -50

        /** Whether [endpoint] can be sent to: MIDISend itself accepts one whose device is gone, and says nothing. */
        private fun statusOf(endpoint: MIDIEndpointRef): Int = memScoped {
            val value = alloc<SInt32Var>()
            val status = MIDIObjectGetIntegerProperty(endpoint, kMIDIPropertyUniqueID, value.ptr)
            when {
                status == PARAMETER_ERROR -> CORE_MIDI_OBJECT_NOT_FOUND
                status != 0 -> status
                // A device its driver remembers keeps its endpoints while it is unplugged. Virtual ones have no such property.
                MIDIObjectGetIntegerProperty(endpoint, kMIDIPropertyOffline, value.ptr) == 0 && value.value != 0 -> CORE_MIDI_OBJECT_NOT_FOUND
                else -> 0
            }
        }

        private fun nameOf(endpoint: MIDIEndpointRef): String? = memScoped {
            val name = alloc<CFStringRefVar>()
            if (MIDIObjectGetStringProperty(endpoint, kMIDIPropertyDisplayName, name.ptr) != 0) null else CFBridgingRelease(name.value) as? String
        }

        /** None for another program's endpoint, which belongs to no device: it gets a new ID each time that program starts. */
        private fun uniqueIdOf(endpoint: MIDIEndpointRef): Int? = memScoped {
            val entity = alloc<MIDIEntityRefVar>()
            val uniqueId = alloc<SInt32Var>()
            if (MIDIEndpointGetEntity(endpoint, entity.ptr) != 0 || entity.value == 0u) return null
            if (MIDIObjectGetIntegerProperty(endpoint, kMIDIPropertyUniqueID, uniqueId.ptr) != 0) return null
            uniqueId.value.takeIf { it != 0 }
        }
    }
}
