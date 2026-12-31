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

import com.pandulapeter.campfire.midi.api.model.MidiMessage
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alignOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toCValues
import kotlinx.cinterop.value
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import platform.CoreFoundation.CFRunLoopAddSource
import platform.CoreFoundation.CFRunLoopGetCurrent
import platform.CoreFoundation.CFRunLoopRun
import platform.CoreFoundation.CFRunLoopSourceContext
import platform.CoreFoundation.CFRunLoopSourceCreate
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.kCFRunLoopDefaultMode
import platform.CoreMIDI.MIDIClientCreate
import platform.CoreMIDI.MIDIClientDispose
import platform.CoreMIDI.MIDIClientRefVar
import platform.CoreMIDI.MIDIEndpointRef
import platform.CoreMIDI.MIDIOutputPortCreate
import platform.CoreMIDI.MIDIPacketList
import platform.CoreMIDI.MIDIPacketListAdd
import platform.CoreMIDI.MIDIPacketListInit
import platform.CoreMIDI.MIDIPortRef
import platform.CoreMIDI.MIDIPortRefVar
import platform.CoreMIDI.MIDISend
import platform.CoreMIDI.kMIDIMessageSendErr
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSThread

/**
 * The app's one client of CoreMIDI, made on the first [connect]. CoreMIDI tells a client of a device connected later through
 * the run loop of the thread that made it, and lists it only once it has: so it is made on a thread of its own, whose loop
 * runs for as long as the app does.
 */
internal class CoreMidiClient {

    private val lock = Mutex()
    private var connection: Connection? = null

    /** Waits for the client, for good where the system's MIDI server does not answer. One that could not be made is tried again. */
    suspend fun connect(): Connection = lock.withLock {
        connection ?: CompletableDeferred<Connection>().also { answer -> NSThread { run(answer) }.start() }.await().also { made ->
            if (made.status == 0) connection = made
        }
    }

    private fun run(answer: CompletableDeferred<Connection>) {
        val made = create()
        answer.complete(made)
        if (made.status != 0) return
        memScoped {
            // A loop with nothing in it returns at once.
            CFRunLoopAddSource(CFRunLoopGetCurrent(), CFRunLoopSourceCreate(null, 0, alloc<CFRunLoopSourceContext>().ptr), kCFRunLoopDefaultMode)
        }
        while (true) CFRunLoopRun()
    }

    private fun create(): Connection = memScoped {
        val client = alloc<MIDIClientRefVar>()
        val port = alloc<MIDIPortRefVar>()

        @Suppress("UNCHECKED_CAST")
        val name = CFBridgingRetain("Campfire") as CFStringRef
        var status = MIDIClientCreate(name, null, null, client.ptr)
        if (status == 0) {
            status = MIDIOutputPortCreate(client.value, name, port.ptr)
            if (status != 0) MIDIClientDispose(client.value)
        }
        CFBridgingRelease(name)
        Connection(status = status, port = port.value)
    }

    /** @param status CoreMIDI's own error, 0 being none, and [port] then one that sends to every endpoint. */
    class Connection(val status: Int, private val port: MIDIPortRef) {

        /** CoreMIDI's error, 0 being none. */
        fun send(endpoint: MIDIEndpointRef, message: MidiMessage): Int = memScoped {
            val size = sizeOf<MIDIPacketList>() + message.bytes.size
            val packets = alloc(size, alignOf<MIDIPacketList>()).reinterpret<MIDIPacketList>().ptr
            val bytes = UByteArray(message.bytes.size) { message.bytes[it].toUByte() }
            val packet = MIDIPacketListAdd(packets, size.toULong(), MIDIPacketListInit(packets), 0uL, bytes.size.toULong(), bytes.toCValues())
            if (packet == null) kMIDIMessageSendErr else MIDISend(port, endpoint, packets)
        }
    }
}
