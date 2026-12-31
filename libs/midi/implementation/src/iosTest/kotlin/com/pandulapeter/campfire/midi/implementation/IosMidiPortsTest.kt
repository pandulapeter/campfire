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

import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.midi.api.model.MidiTarget
import com.pandulapeter.campfire.midi.api.selection.SoundSelection
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import platform.CoreFoundation.CFStringRef
import platform.CoreMIDI.MIDIClientCreate
import platform.CoreMIDI.MIDIClientDispose
import platform.CoreMIDI.MIDIClientRefVar
import platform.CoreMIDI.MIDIDestinationCreateWithBlock
import platform.CoreMIDI.MIDIEndpointDispose
import platform.CoreMIDI.MIDIEndpointRefVar
import platform.Foundation.CFBridgingRetain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The simulator's own CoreMIDI, with a virtual output the test stands behind. */
class IosMidiPortsTest {

    private val ports = IosMidiPorts()
    private val midi = MidiImpl(ports)

    @Test
    fun `an output that is not there is missing`() = runBlocking {
        assertEquals(MidiOpening.Failed(MidiFailure.Missing), ports.open(MidiOutput(name = "Nothing", handle = 9_999)))
    }

    @Test
    fun `a device connected later is found and gets its sound and is gone once it is`() = runBlocking {
        // The client is made before the device is there, which is what a listing that went stale would not survive.
        assertTrue(outputs().none { it.name == NAME })
        memScoped {
            val received = Channel<String>(Channel.UNLIMITED)
            val client = alloc<MIDIClientRefVar>()
            val endpoint = alloc<MIDIEndpointRefVar>()
            assertEquals(0, MIDIClientCreate(cfString("Campfire test"), null, null, client.ptr))
            val status = MIDIDestinationCreateWithBlock(client.value, cfString(NAME), endpoint.ptr) { packets, _ ->
                val packet = assertNotNull(packets).pointed.packet[0]
                received.trySend(MidiMessage(List(packet.length.toInt()) { packet.data[it].toInt() }).toString())
            }
            assertEquals(0, status)
            try {
                val output = waitFor { outputs().firstOrNull { it.name == NAME } }
                assertNull(output.uniqueId)
                assertEquals(MidiOpening.Failed(MidiFailure.Missing), ports.open(output.copy(name = "Not $NAME")))
                val steps = assertNotNull(SoundSelection.Parameter.KORG_PA_SONG_BOOK.stepsFor(channel = 15, values = listOf(511)))
                assertEquals(MidiSending.Sent, midi.send(sender = "korg", target = MidiTarget(NAME), steps = steps))
                assertEquals(listOf("BF 63 02", "BF 62 40", "BF 06 05", "BF 26 0B"), withTimeout(10.seconds) { List(4) { received.receive() } })
                val port = assertIs<MidiOpening.Opened>(ports.open(output)).port
                MIDIEndpointDispose(endpoint.value)
                waitFor { true.takeIf { outputs().none { it.name == NAME } } }
                assertEquals(MidiFailure.Missing, port.send(steps.first().message))
                assertEquals(MidiSending.Failed(MidiFailure.Missing), midi.send(sender = "korg", target = MidiTarget(NAME), steps = steps))
            } finally {
                MIDIClientDispose(client.value)
            }
        }
    }

    private suspend fun outputs() = assertIs<MidiListing.Found>(ports.outputs()).outputs

    /** The system tells of a device a moment after it is there or gone. */
    private suspend fun <T : Any> waitFor(find: suspend () -> T?): T = withTimeout(10.seconds) {
        generateSequence { }.firstNotNullOf { find() ?: null.also { delay(50.milliseconds) } }
    }

    /** Never released, which a test's few can be. */
    @Suppress("UNCHECKED_CAST")
    private fun cfString(text: String) = CFBridgingRetain(text) as CFStringRef

    private companion object {
        private const val NAME = "Campfire test ♯"
    }
}
