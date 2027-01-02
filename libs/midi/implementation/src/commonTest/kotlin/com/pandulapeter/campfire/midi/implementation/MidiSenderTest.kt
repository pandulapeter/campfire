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

import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.midi.api.model.MidiStep
import com.pandulapeter.campfire.midi.api.model.MidiTarget
import com.pandulapeter.campfire.midi.api.selection.SoundSelection
import com.pandulapeter.campfire.midi.testing.MidiCall
import com.pandulapeter.campfire.midi.testing.SimulatedMidiPorts
import com.pandulapeter.campfire.midi.testing.SimulatedOutput
import com.pandulapeter.campfire.midi.testing.device.BankedSynth
import com.pandulapeter.campfire.midi.testing.device.HxStompXl
import com.pandulapeter.campfire.midi.testing.device.KorgPa
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class MidiSenderTest {

    private val stomp = HxStompXl()
    private val stompOutput = SimulatedOutput("HX Stomp XL", stomp)
    private val korg = KorgPa()
    private val korgOutput = SimulatedOutput("Pa1000", korg)

    @Test
    fun `a sound is sent whole and its port closed`() = midiTest(korgOutput) {
        assertEquals(MidiSending.Sent, sendEntry(511))
        assertEquals(511, korg.songBookEntry)
    }

    @Test
    fun `a driver that throws refuses the sound and its port is closed`() = midiTest(korgOutput) {
        korgOutput.thrown = IllegalStateException("Broken")
        assertIs<MidiFailure.Refused>(assertIs<MidiSending.Failed>(sendEntry(511)).failure)

        korgOutput.thrown = null
        // The port is open by the first message, and the driver breaks from then on, its closing included.
        korgOutput.beforeMessage = { throw IllegalStateException("Broken").also { korgOutput.thrown = it } }
        assertIs<MidiFailure.Refused>(assertIs<MidiSending.Failed>(sendEntry(511)).failure)

        korgOutput.beforeMessage = {}
        korgOutput.thrown = null
        assertEquals(MidiSending.Sent, sendEntry(511))
    }

    @Test
    fun `a driver that throws after hanging can be sent to again`() = midiTest(korgOutput) {
        korgOutput.hang.start()
        assertEquals(MidiSending.NotAnswering, sendEntry(1))
        assertEquals(MidiSending.NotAnswering, sendEntry(2))
        korgOutput.thrown = IllegalStateException("Broken")
        korgOutput.hang.release()
        delay(1.milliseconds)
        korgOutput.thrown = null
        assertEquals(MidiSending.Sent, sendEntry(511))
    }

    @Test
    fun `the pauses a sound asks for are kept`() {
        val synth = BankedSynth(bankSettling = 100.milliseconds)
        midiTest(SimulatedOutput("Synth", synth)) {
            val selection = SoundSelection.Program(bank = SoundSelection.Bank(isCoarse = false, other = 63))
            val steps = assertNotNull(selection.stepsFor(channel = 0, values = listOf(17, 2)))
            assertEquals(MidiSending.Sent, midi.send(sender = "synth", target = MidiTarget("Synth"), steps = steps))
            assertEquals(BankedSynth.Sound(bankCoarse = 63, bankFine = 2, program = 17), synth.sound)
        }
    }

    @Test
    fun `a sound under way is finished and only the newest of those waiting follows`() = midiTest(korgOutput) {
        korgOutput.beforeMessage = { delay(100.milliseconds) }
        val first = async { sendEntry(101) }
        test.testScheduler.advanceTimeBy(150.milliseconds)
        val others = listOf(202, 303, 404).map { entry -> async { sendEntry(entry) } }
        assertEquals(MidiSending.Sent, first.await())
        assertEquals(101, korg.songBookEntry)
        assertEquals(listOf(MidiSending.Superseded, MidiSending.Superseded, MidiSending.Sent), others.awaitAll())
        assertEquals(404, korg.songBookEntry)
        assertEquals(8, sentCount)
    }

    @Test
    fun `a sound whose device answers only once a newer one is asked for is never sent`() = midiTest(stompOutput) {
        stompOutput.hang.start()
        val first = async { sendProgram(5) }
        test.testScheduler.advanceTimeBy(1_000.milliseconds)
        val second = async { sendProgram(6) }
        test.runCurrent()
        stompOutput.hang.release()
        assertEquals(listOf(MidiSending.Superseded, MidiSending.Sent), listOf(first, second).awaitAll())
        assertEquals(6, stomp.preset)
        assertEquals(1, sentCount)
    }

    @Test
    fun `two devices on one output each get their own sound in turn`() {
        val synth = BankedSynth()
        midiTest(SimulatedOutput("Synth", synth)) {
            val sendings = listOf("upper" to 5, "lower" to 6).map { (sender, program) -> async { sendProgram(program, sender, "Synth") } }
            assertEquals(listOf<MidiSending>(MidiSending.Sent, MidiSending.Sent), sendings.awaitAll())
            assertEquals(6, synth.sound?.program)
            assertEquals(2, sentCount)
            assertTrue(ports.calls.indexOf(MidiCall.Closed("Synth")) < ports.calls.indexOfLast { it is MidiCall.Opened })
        }
    }

    @Test
    fun `a caller that stops waiting does not cut its sound`() = midiTest(korgOutput) {
        korgOutput.beforeMessage = { delay(100.milliseconds) }
        val sending = async { sendEntry(511) }
        test.testScheduler.advanceTimeBy(150.milliseconds)
        sending.cancelAndJoin()
        assertNull(korg.songBookEntry)
        test.advanceUntilIdle()
        assertEquals(511, korg.songBookEntry)
    }

    @Test
    fun `an output that is gone fails and is used once it is back under another number`() = midiTest(stompOutput) {
        stompOutput.isPluggedIn = false
        assertEquals(MidiSending.Failed(MidiFailure.Missing), sendProgram(5))
        stompOutput.name = "2- HX Stomp XL"
        stompOutput.isPluggedIn = true
        test.advanceUntilIdle()
        assertEquals(0, stomp.preset)
        assertEquals(MidiSending.Sent, sendProgram(6))
        assertEquals(6, stomp.preset)
    }

    @Test
    fun `an output in use fails with nothing sent`() = midiTest(stompOutput) {
        stompOutput.failure = MidiFailure.InUse
        assertEquals(MidiSending.Failed(MidiFailure.InUse), sendProgram(5))
        assertEquals(0, sentCount)
        stompOutput.failure = null
        assertEquals(MidiSending.Sent, sendProgram(5))
    }

    @Test
    fun `a system without MIDI fails with its error`() = midiTest(stompOutput) {
        ports.unavailable = MidiListing.Unavailable(code = -50)
        assertEquals(MidiSending.Failed(MidiFailure.Refused(-50)), sendProgram(5))
        assertEquals(MidiListing.Unavailable(code = -50), midi.outputs())
    }

    @Test
    fun `a system that wants the user asked is never asked by itself and sends once they allow it`() = midiTest(stompOutput) {
        ports.isAllowed = false
        ports.isAllowedWhenAsked = false
        assertEquals(MidiListing.NotAllowed, midi.outputs())
        assertEquals(MidiSending.Failed(MidiFailure.NotAllowed), sendProgram(5))
        assertFalse(MidiCall.AccessRequested in ports.calls)
        assertFalse(midi.requestAccess())
        assertEquals(MidiSending.Failed(MidiFailure.NotAllowed), sendProgram(5))
        ports.isAllowedWhenAsked = true
        assertTrue(midi.requestAccess())
        assertEquals(MidiSending.Sent, sendProgram(5))
        assertEquals(5, stomp.preset)
    }

    @Test
    fun `an output whose identity reads like the name of a stuck one is still sent to`() {
        val named = SimulatedOutput("7", BankedSynth())
        val identified = SimulatedOutput("Synth", BankedSynth(), uniqueId = "7")
        midiTest(named, identified) {
            named.hang.start()
            repeat(2) { assertEquals(MidiSending.NotAnswering, sendProgram(5, output = "7")) }
            val steps = listOf(MidiStep(MidiMessage.programChange(channel = 0, program = 5)))
            assertEquals(MidiSending.Sent, midi.send(sender = "synth", target = MidiTarget("Synth", uniqueId = "7"), steps = steps))
            named.hang.release()
        }
    }

    @Test
    fun `nothing is sent to either of two that may be the one meant`() = midiTest(
        SimulatedOutput("Synth", BankedSynth()),
        SimulatedOutput("3- Synth", BankedSynth()),
    ) {
        assertEquals(MidiSending.Ambiguous, sendProgram(5, output = "2- Synth"))
        assertEquals(0, sentCount)
    }

    @Test
    fun `a device unplugged part way fails and gets nothing more`() = midiTest(korgOutput) {
        var count = 0
        korgOutput.beforeMessage = { if (++count == 3) korgOutput.isPluggedIn = false }
        assertEquals(MidiSending.Failed(MidiFailure.Missing), sendEntry(511))
        assertNull(korg.songBookEntry)
        assertEquals(3, sentCount)
    }

    @Test
    fun `a device that hangs is given up on after two seconds while another is sent to`() = midiTest(stompOutput, korgOutput) {
        stompOutput.hang.start()
        val stuck = async { sendProgram(5) }
        test.runCurrent()
        assertEquals(MidiSending.Sent, sendEntry(511))
        assertEquals(2, assertIs<MidiListing.Found>(midi.outputs()).outputs.size)
        assertFalse(stuck.isCompleted)
        assertEquals(MidiSending.NotAnswering, stuck.await())
        assertEquals(2_000, test.currentTime)
        stompOutput.hang.release()
        test.advanceUntilIdle()
        assertEquals(0, sentCountTo(stompOutput))
    }

    @Test
    fun `a message that hung and arrives late is followed by nothing of its sound`() = midiTest(korgOutput) {
        var count = 0
        korgOutput.beforeMessage = { if (++count == 1) korgOutput.hang.start() }
        assertEquals(MidiSending.NotAnswering, sendEntry(511))
        korgOutput.hang.release()
        test.advanceUntilIdle()
        assertNull(korg.songBookEntry)
        assertEquals(2, sentCount)
        assertEquals(MidiSending.Sent, sendEntry(512))
        assertEquals(512, korg.songBookEntry)
        assertEquals(6, sentCount)
    }

    @Test
    fun `a stuck device is tried once more and then not until it answers`() = midiTest(stompOutput) {
        stompOutput.hang.start()
        repeat(2) { assertEquals(MidiSending.NotAnswering, sendProgram(5)) }
        val openings = ports.calls.count { it is MidiCall.Opened }
        val triedUntil = test.currentTime
        assertEquals(MidiSending.NotAnswering, sendProgram(5))
        assertEquals(triedUntil, test.currentTime)
        assertEquals(2, openings)
        assertEquals(openings, ports.calls.count { it is MidiCall.Opened })
        stompOutput.hang.release()
        test.advanceUntilIdle()
        assertEquals(MidiSending.Sent, sendProgram(6))
        assertEquals(6, stomp.preset)
    }

    @Test
    fun `an output held by a call left behind is not blamed on another program`() = midiTest(stompOutput) {
        val gate = CompletableDeferred<Unit>()
        stompOutput.beforeMessage = { gate.await() }
        assertEquals(MidiSending.NotAnswering, sendProgram(5))
        stompOutput.failure = MidiFailure.InUse
        assertEquals(MidiSending.NotAnswering, sendProgram(6))
        gate.complete(Unit)
        test.advanceUntilIdle()
        assertEquals(MidiSending.Failed(MidiFailure.InUse), sendProgram(6))
    }

    @Test
    fun `a close that hangs does not keep a sound from being reported`() = midiTest(stompOutput) {
        stompOutput.beforeMessage = { stompOutput.hang.start() }
        assertEquals(MidiSending.Sent, sendProgram(5))
        assertEquals(0, test.currentTime)
        stompOutput.beforeMessage = {}
        val next = async { sendProgram(6) }
        test.testScheduler.advanceTimeBy(2_500.milliseconds)
        assertFalse(next.isCompleted)
        stompOutput.hang.release()
        assertEquals(MidiSending.Sent, next.await())
        assertEquals(6, stomp.preset)
    }

    @Test
    fun `a system that does not list its outputs is given up on and asked again once it can`() = midiTest(stompOutput) {
        ports.listingHang.start()
        repeat(3) { assertNull(midi.outputs()) }
        assertEquals(2, ports.calls.size)
        assertEquals(MidiSending.NotAnswering, sendProgram(5))
        ports.listingHang.release()
        test.advanceUntilIdle()
        assertEquals(0, sentCount)
        assertEquals(1, assertIs<MidiListing.Found>(midi.outputs()).outputs.size)
        assertEquals(MidiSending.Sent, sendProgram(5))
    }

    @Test
    fun `callers asking for the outputs at once share one call to the system`() = midiTest(stompOutput) {
        ports.listingHang.start()
        val listings = List(5) { async { midi.outputs() } }
        test.runCurrent()
        val callCount = ports.calls.size
        ports.listingHang.release()
        assertEquals(1, callCount)
        listings.awaitAll().forEach { assertEquals(1, assertIs<MidiListing.Found>(it).outputs.size) }
        assertIs<MidiListing.Found>(midi.outputs())
        assertEquals(2, ports.calls.size)
    }

    /** Runs [test] over a system with [outputs], then waits for every port to be closed and checks what the devices got. */
    private fun midiTest(vararg outputs: SimulatedOutput, test: suspend Setup.() -> Unit) = runTest {
        val setup = Setup(test = this, ports = SimulatedMidiPorts(testScheduler.timeSource, *outputs))
        try {
            setup.test()
        } catch (error: Throwable) {
            // A hang ignores cancellation, so a test failing during one would never end.
            outputs.forEach { it.hang.release() }
            setup.ports.listingHang.release()
            throw error
        }
        advanceUntilIdle()
        setup.ports.verify()
    }

    private class Setup(val test: TestScope, val ports: SimulatedMidiPorts) {

        private val dispatcher = StandardTestDispatcher(test.testScheduler)

        val midi = MidiSender(ports = ports, scope = test, dispatcher = dispatcher, driver = dispatcher)

        val sentCount get() = ports.calls.count { it is MidiCall.Sent }

        fun sentCountTo(output: SimulatedOutput) = ports.calls.count { it is MidiCall.Sent && it.output == output.name }

        fun <T> async(block: suspend () -> T): Deferred<T> = test.async { block() }

        suspend fun sendEntry(entry: Int) = midi.send(
            sender = "korg",
            target = MidiTarget("Pa1000"),
            steps = assertNotNull(SoundSelection.Parameter.KORG_PA_SONG_BOOK.stepsFor(channel = 15, values = listOf(entry))),
        )

        suspend fun sendProgram(program: Int, sender: String = "stomp", output: String = "HX Stomp XL") = midi.send(
            sender = sender,
            target = MidiTarget(output),
            steps = assertNotNull(SoundSelection.Program().stepsFor(channel = 0, values = listOf(program))),
        )
    }
}
