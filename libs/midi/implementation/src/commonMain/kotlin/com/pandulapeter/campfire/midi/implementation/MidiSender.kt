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

import com.pandulapeter.campfire.midi.api.Midi
import com.pandulapeter.campfire.midi.api.MidiPorts
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.midi.api.model.MidiStep
import com.pandulapeter.campfire.midi.api.model.MidiTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

/**
 * [Midi] over any [ports], with a queue for each output.
 *
 * @param scope Outlives every caller, so that a sound under way is finished whoever stops waiting for it.
 * @param dispatcher Where everything is decided. Nothing blocks on it.
 * @param driver Where the calls to [ports] block, some for good: it needs a thread to spare for each of them, or one hung
 *   device would silence the rest, and the threads have to be daemons, or it would keep the app from quitting.
 */
internal class MidiSender(
    private val ports: MidiPorts,
    private val scope: CoroutineScope,
    dispatcher: CoroutineDispatcher,
    private val driver: CoroutineDispatcher,
) : Midi {

    override val isSupported get() = ports.isSupported

    private val confined = dispatcher.limitedParallelism(1)
    private val listing = DriverCalls(scope = scope, confined = confined, driver = driver)
    private val queues = mutableMapOf<MidiTarget, OutputQueue>()

    /** The listing being waited for, which callers at once share: each of their own would keep a thread if the system hung. */
    private var listingUnderWay: Deferred<MidiListing?>? = null

    /** Not one of [DriverCalls], which would give up on the user after two seconds. */
    override suspend fun requestAccess(): Boolean = try {
        withContext(driver) { ports.requestAccess() }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Throwable) {
        println("MIDI: asking for access failed (${error.message})")
        false
    }.also { println("MIDI: access ${if (it) "allowed" else "not allowed"}") }

    override suspend fun outputs(): MidiListing? = withContext(confined) {
        listingUnderWay?.takeIf { it.isActive } ?: scope.async(confined) {
            if (listing.isStuck) null else listing.ask(failed = MidiListing.Unavailable(DriverCalls.THREW)) { ports.outputs() }
        }.also { listingUnderWay = it }
    }.await()

    override suspend fun send(sender: String, target: MidiTarget, steps: List<MidiStep>): MidiSending = scope.async(confined) {
        val sending = queueOf(target).send(sender = sender, target = target, steps = steps)
        println("MIDI: ${target.name}, ${steps.joinToString { it.message.toString() }}: $sending")
        sending
    }.await()

    /** By what stays the same as a device is plugged in again. Two alike with no identity of their own share one, and take turns. */
    private fun queueOf(target: MidiTarget) = queues.getOrPut(
        MidiTarget(name = if (target.uniqueId == null) target.plainName else "", uniqueId = target.uniqueId),
    ) {
        OutputQueue(ports = ports, scope = scope, confined = confined, driver = driver)
    }
}
