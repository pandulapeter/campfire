/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.midi.implementation

import com.pandulapeter.campfire.midi.api.MidiPort
import com.pandulapeter.campfire.midi.api.MidiPorts
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import kotlinx.coroutines.await
import org.koin.core.annotation.Single
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsBoolean
import kotlin.js.JsString
import kotlin.js.toBoolean
import kotlin.js.toJsArray
import kotlin.js.toJsNumber
import kotlin.js.toList

/**
 * The outputs of a browser that has Web MIDI, which asks the user before it gives any. Known by their names alone: the ID a
 * browser gives one is no identity, being its place in a list in Chrome on Windows and Android.
 */
@Single
internal class WebMidiPorts : MidiPorts {

    override val isSupported = hasWebMidi()

    /** Kept once given, and up to date from then on: the browser puts a device connected later into it. */
    private var access: WebMidiAccess? = null

    override suspend fun requestAccess() = access != null || (isSupported && request().isEmpty())

    override suspend fun outputs(): MidiListing {
        if (!isSupported) return MidiListing.Found(emptyList())
        // Without the user's leave the request would ask for it, which only their own press may do.
        if (access == null && !isWebMidiGranted().await<JsBoolean>().toBoolean()) return MidiListing.NotAllowed
        if (access == null) {
            when (request()) {
                "" -> Unit
                "NotAllowedError", "SecurityError" -> return MidiListing.NotAllowed
                else -> return MidiListing.Unavailable(NO_CODE)
            }
        }
        return MidiListing.Found(
            connectedOutputs().mapIndexed { index, (name, _) -> MidiOutput(name = name, handle = index) },
        )
    }

    override suspend fun open(output: MidiOutput): MidiOpening {
        if (access == null) return MidiOpening.Failed(MidiFailure.NotAllowed)
        val (_, found) = connectedOutputs().getOrNull(output.handle)?.takeIf { (name, _) -> name == output.name }
            ?: return MidiOpening.Failed(MidiFailure.Missing)
        return webMidiFailureOf(openOutput(found).await())?.let(MidiOpening::Failed) ?: MidiOpening.Opened(Port(found))
    }

    /** The name of the browser's error, empty once there is an [access]. */
    private suspend fun request(): String = requestWebMidiAccess().await<WebMidiAnswer>().also { access = it.access }.error

    /** Each with its name, numbered since Chrome on Android gives every port of a device the same. */
    private fun connectedOutputs(): List<Pair<String, WebMidiOutput>> {
        val outputs = access?.let(::connectedOutputsOf)?.toList().orEmpty()
        return outputs.map { it.name.orEmpty() }.numberedWhereAlike().zip(outputs)
    }

    private class Port(private val output: WebMidiOutput) : MidiPort {

        override suspend fun send(message: MidiMessage): MidiFailure? =
            webMidiFailureOf(sendTo(output, message.bytes.map { it.toJsNumber() }.toJsArray()))

        override suspend fun close() {
            closeOutput(output).await<JsString>()
        }
    }

    private companion object {
        /** Browsers name their errors and number none. */
        private const val NO_CODE = Int.MIN_VALUE

        /** What the name of a browser's error means, an empty one being none. */
        private fun webMidiFailureOf(error: JsString): MidiFailure? = when (error.toString()) {
            "" -> null
            "InvalidStateError" -> MidiFailure.Missing
            "InvalidAccessError" -> MidiFailure.InUse
            else -> MidiFailure.Refused(NO_CODE)
        }
    }
}
