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

import com.pandulapeter.campfire.midi.api.MidiPort
import com.pandulapeter.campfire.midi.api.MidiPorts
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource

/**
 * A system with [outputs] of simulated devices, listed in their order. As on Windows, an output's handle is its place among
 * those plugged in, so it is another's once one before it is unplugged.
 *
 * @param clock When messages arrive: a test's virtual time (`testScheduler.timeSource`), or a device that needs a pause
 *   would never see one.
 */
class SimulatedMidiPorts(
    private val clock: TimeSource.WithComparableMarks,
    vararg outputs: SimulatedOutput,
) : MidiPorts {

    override var isSupported = true

    /** Every output there has been, plugged in or not. */
    val outputs = outputs.toMutableList()

    /** What the system answers when asked for its outputs, in place of them, or null. */
    var unavailable: MidiListing.Unavailable? = null

    /** Whether the user has let the app use MIDI, which a browser starts without. */
    var isAllowed = true

    /** What the user answers once asked. */
    var isAllowedWhenAsked = true

    /** A system that does not answer when asked for its outputs. */
    val listingHang = Hang()

    private val _calls = mutableListOf<MidiCall>()

    /** Everything asked of the system so far. */
    val calls: List<MidiCall> get() = _calls

    private val pluggedIn get() = outputs.filter { it.isPluggedIn }

    override suspend fun requestAccess(): Boolean = uncancellable {
        _calls += MidiCall.AccessRequested
        isAllowed = isAllowed || isAllowedWhenAsked
        isAllowed
    }

    override suspend fun outputs(): MidiListing = uncancellable {
        _calls += MidiCall.Listed
        listingHang.pass()
        when {
            !isAllowed -> MidiListing.NotAllowed
            else -> unavailable ?: MidiListing.Found(
                pluggedIn.mapIndexed { index, output -> MidiOutput(name = output.name, handle = index, uniqueId = output.uniqueId) },
            )
        }
    }

    override suspend fun open(output: MidiOutput): MidiOpening = uncancellable {
        _calls += MidiCall.Opened(output.name)
        val found = pluggedIn.getOrNull(output.handle)?.takeIf { it.name == output.name }
        found?.hang?.pass()
        found?.thrown?.let { throw it }
        when {
            !isAllowed -> MidiOpening.Failed(MidiFailure.NotAllowed)
            found == null || !found.isPluggedIn -> MidiOpening.Failed(MidiFailure.Missing)
            else -> found.failure?.let(MidiOpening::Failed) ?: MidiOpening.Opened(Port(found))
        }
    }

    /**
     * Fails if a device got a message its model does not know, or a port was left open. For the end of every test: a real
     * device would say nothing of the first, and Windows would keep the second from every other program.
     */
    fun verify() {
        outputs.forEach { output ->
            check(output.device.unexpected.isEmpty()) { "${output.name} got what its model does not know: ${output.device.unexpected}" }
        }
        check(openPorts == 0) { "$openPorts port(s) left open: $calls" }
    }

    private var openPorts = 0

    private suspend fun <T> uncancellable(call: suspend () -> T): T = withContext(NonCancellable) { call() }

    private inner class Port(private val output: SimulatedOutput) : MidiPort {

        private val unpluggedCount = output.unpluggedCount
        private var isOpen = true

        init {
            openPorts++
        }

        override suspend fun send(message: MidiMessage): MidiFailure? = uncancellable {
            check(isOpen) { "Sent to ${output.name} after closing it: $message" }
            _calls += MidiCall.Sent(output = output.name, message = message.toString())
            output.hang.pass()
            output.thrown?.let { throw it }
            output.beforeMessage(message)
            when {
                output.unpluggedCount != unpluggedCount -> MidiFailure.Missing
                output.failure != null -> output.failure
                else -> {
                    output.device.receive(message.bytes, clock.markNow())
                    null
                }
            }
        }

        override suspend fun close(): Unit = uncancellable {
            check(isOpen) { "Closed ${output.name} twice" }
            _calls += MidiCall.Closed(output.name)
            isOpen = false
            output.hang.pass()
            openPorts -= 1
            output.thrown?.let { throw it }
        }
    }
}
