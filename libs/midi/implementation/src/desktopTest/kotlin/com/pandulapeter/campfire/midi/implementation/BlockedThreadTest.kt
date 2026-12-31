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
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.midi.api.model.MidiStep
import com.pandulapeter.campfire.midi.api.model.MidiTarget
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** What virtual time cannot show: a call that blocks its thread, as one into a driver does, holds up nothing else. */
class BlockedThreadTest {

    @Test
    fun `a thread blocked by one device leaves the others and the list alone`() = runBlocking {
        val release = CountDownLatch(1)
        val midi = MidiImpl(BlockingPorts(release))
        val steps = listOf(MidiStep(MidiMessage.programChange(channel = 0, program = 5)))
        try {
            val stuck = async { midi.send(sender = "stuck", target = MidiTarget("Stuck"), steps = steps) }
            repeat(20) { assertEquals(MidiSending.Sent, midi.send(sender = "fine", target = MidiTarget("Fine"), steps = steps)) }
            assertEquals(MidiListing.Found(OUTPUTS), midi.outputs())
            assertFalse(stuck.isCompleted)
            assertEquals(MidiSending.NotAnswering, stuck.await())
        } finally {
            release.countDown()
        }
    }

    private class BlockingPorts(private val release: CountDownLatch) : MidiPorts {

        override val isSupported = true

        override suspend fun requestAccess() = true

        override suspend fun outputs() = MidiListing.Found(OUTPUTS)

        override suspend fun open(output: MidiOutput) = MidiOpening.Opened(
            object : MidiPort {
                override suspend fun send(message: MidiMessage) = null.also { if (output.name == "Stuck") release.await() }

                override suspend fun close() = Unit
            },
        )
    }

    private companion object {
        private val OUTPUTS = listOf(MidiOutput("Stuck", handle = 0), MidiOutput("Fine", handle = 1))
    }
}
