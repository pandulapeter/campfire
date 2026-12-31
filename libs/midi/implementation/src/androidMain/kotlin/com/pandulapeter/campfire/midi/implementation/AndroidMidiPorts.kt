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

import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.pandulapeter.campfire.midi.api.MidiPort
import com.pandulapeter.campfire.midi.api.MidiPorts
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import kotlinx.coroutines.CompletableDeferred
import org.koin.core.annotation.Provided
import org.koin.core.annotation.Single
import java.io.IOException

/**
 * The outputs of Android's MIDI service, which are what it calls a device's *input* ports. It knows no device for good, so
 * an output has only its name.
 */
@Single
internal class AndroidMidiPorts(
    @Provided context: Context,
) : MidiPorts {

    private val context = context.applicationContext ?: context
    private val manager by lazy { this.context.getSystemService(MidiManager::class.java) }

    override val isSupported = this.context.packageManager.hasSystemFeature(PackageManager.FEATURE_MIDI)

    override suspend fun requestAccess() = true

    override suspend fun outputs(): MidiListing = MidiListing.Found(devices().flatMap { it.outputs() })

    override suspend fun open(output: MidiOutput): MidiOpening {
        val info = devices().firstOrNull { output in it.outputs() } ?: return MidiOpening.Failed(MidiFailure.Missing)
        val opened = CompletableDeferred<MidiDevice?>()
        manager.openDevice(info, opened::complete, Handler(Looper.getMainLooper()))
        val device = opened.await() ?: return MidiOpening.Failed(
            if (devices().any { it.id == info.id }) MidiFailure.Refused(NOT_OPENED) else MidiFailure.Missing,
        )
        val port = device.openInputPort(output.handle % MOST_PORTS)
        if (port == null) {
            device.close()
            return MidiOpening.Failed(MidiFailure.InUse)
        }
        return MidiOpening.Opened(Port(device, port))
    }

    private fun devices(): Collection<MidiDeviceInfo> = when {
        !isSupported -> emptyList()
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> manager.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM)
        else -> @Suppress("DEPRECATION") manager.devices.asList()
    }

    private fun MidiDeviceInfo.outputs(): List<MidiOutput> {
        val name = properties.getString(MidiDeviceInfo.PROPERTY_NAME).orEmpty()
        val inputPorts = ports.filter { it.type == MidiDeviceInfo.PortInfo.TYPE_INPUT }
        return inputPorts.map { port ->
            MidiOutput(
                name = if (inputPorts.size == 1) name else "$name ${port.name.orEmpty().ifEmpty { (port.portNumber + 1).toString() }}",
                handle = id * MOST_PORTS + port.portNumber,
            )
        }
    }

    private class Port(private val device: MidiDevice, private val port: MidiInputPort) : MidiPort {

        override suspend fun send(message: MidiMessage): MidiFailure? = try {
            port.send(ByteArray(message.bytes.size) { message.bytes[it].toByte() }, 0, message.bytes.size)
            null
        } catch (_: IOException) {
            // All it ever says of a device that is gone.
            MidiFailure.Missing
        }

        override suspend fun close() {
            port.close()
            device.close()
        }
    }

    private companion object {
        /** More than a device has, so that its ID and a port's number fit one handle. */
        private const val MOST_PORTS = 256

        /** Android says only that a device could not be opened. */
        private const val NOT_OPENED = Int.MIN_VALUE
    }
}
