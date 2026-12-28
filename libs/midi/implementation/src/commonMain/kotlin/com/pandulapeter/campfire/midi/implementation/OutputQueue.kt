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
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.midi.api.model.MidiStep
import com.pandulapeter.campfire.midi.api.model.MidiTarget
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The sounds for one output, sent one at a time. Used from [confined] alone. */
internal class OutputQueue(
    private val ports: MidiPorts,
    private val scope: CoroutineScope,
    private val confined: CoroutineDispatcher,
    driver: CoroutineDispatcher,
) {
    private val calls = DriverCalls(scope = scope, confined = confined, driver = driver)
    private val turn = Mutex()
    private val newest = mutableMapOf<String, Any>()
    private var closing: Job? = null

    suspend fun send(sender: String, target: MidiTarget, steps: List<MidiStep>): MidiSending {
        val request = Any()
        newest[sender] = request
        return turn.withLock {
            if (newest[sender] === request) sendNow(target, steps) else MidiSending.Superseded
        }
    }

    private suspend fun sendNow(target: MidiTarget, steps: List<MidiStep>): MidiSending {
        // Where one program holds an output at a time, opening it before it is let go would fail on ourselves.
        closing?.join()
        if (calls.isStuck) return MidiSending.NotAnswering
        val outputs = when (val listing = calls.ask(failed = MidiListing.Unavailable(DriverCalls.THREW)) { ports.outputs() }) {
            null -> return MidiSending.NotAnswering
            is MidiListing.Unavailable -> return MidiSending.Failed(MidiFailure.Refused(listing.code))
            is MidiListing.Found -> target.findIn(listing.outputs)
        }
        if (outputs.size > 1) return MidiSending.Ambiguous
        val output = outputs.firstOrNull() ?: return MidiSending.Failed(MidiFailure.Missing)
        val opening = calls.ask(
            failed = MidiOpening.Failed(MidiFailure.Refused(DriverCalls.THREW)),
            onLateAnswer = { if (it is MidiOpening.Opened) it.port.close() },
            call = { ports.open(output) },
        )
        return when (opening) {
            null -> MidiSending.NotAnswering
            is MidiOpening.Opened -> opening.port.sendAll(steps)
            // The program holding the output is Campfire itself, in a call that never returned.
            is MidiOpening.Failed if opening.failure == MidiFailure.InUse && calls.isAnyLeftBehind -> MidiSending.NotAnswering
            is MidiOpening.Failed -> MidiSending.Failed(opening.failure)
        }
    }

    /** Sends [steps] and closes the port, which nobody waits for but the next sound. */
    private suspend fun MidiPort.sendAll(steps: List<MidiStep>): MidiSending {
        val failure = steps.firstNotNullOfOrNull { step ->
            delay(step.pauseBefore)
            // A port is not to be closed while a call to it is under way, so the one left behind does it as it returns.
            val answer = calls.ask(
                failed = Answer(MidiFailure.Refused(DriverCalls.THREW)),
                onLateAnswer = { close() },
                call = { Answer(send(step.message)) },
            ) ?: return MidiSending.NotAnswering
            answer.failure
        }
        closing = scope.launch(confined) { calls.ask(failed = Unit) { close() } }
        return failure?.let(MidiSending::Failed) ?: MidiSending.Sent
    }

    /** A port's own answer to a message, [failure] being null for a message handed over. */
    private class Answer(val failure: MidiFailure?)
}
