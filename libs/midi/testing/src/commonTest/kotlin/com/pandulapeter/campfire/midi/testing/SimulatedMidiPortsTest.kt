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
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiMessage
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import com.pandulapeter.campfire.midi.api.selection.SoundSelection
import com.pandulapeter.campfire.midi.testing.device.BankedSynth
import com.pandulapeter.campfire.midi.testing.device.HxStompXl
import com.pandulapeter.campfire.midi.testing.device.KorgPa
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SimulatedMidiPortsTest {

    private val stomp = HxStompXl()
    private val stompOutput = SimulatedOutput("HX Stomp XL", stomp)
    private val korg = KorgPa()
    private val korgOutput = SimulatedOutput("Pa1000", korg)

    @Test
    fun `the preset made for the SongBook opens the entry typed`() = runTest {
        val ports = ports(korgOutput)
        ports.select(SoundSelection.Parameter.KORG_PA_SONG_BOOK, channel = 15, 511)
        assertEquals(511, korg.songBookEntry)
        ports.verify()
    }

    @Test
    fun `a program alone opens a preset`() = runTest {
        val ports = ports(stompOutput)
        ports.select(SoundSelection.Program(), channel = 0, 61)
        assertEquals("16B", stomp.display)
        ports.verify()
    }

    @Test
    fun `an older synth gets its bank and then its program in time`() = runTest {
        val synth = BankedSynth(bankSettling = 100.milliseconds)
        val ports = ports(SimulatedOutput("Synth", synth))
        val selection = SoundSelection.Program(firstProgram = 1, bank = SoundSelection.Bank(isCoarse = false, other = 63))
        ports.select(selection, channel = 0, 18, 2)
        assertEquals(BankedSynth.Sound(bankCoarse = 63, bankFine = 2, program = 17), synth.sound)
        ports.verify()
    }

    @Test
    fun `an output listed before another was unplugged is not taken for the one now in its place`() = runTest {
        val ports = ports(stompOutput, korgOutput, SimulatedOutput("Synth", BankedSynth()))
        val listedKorg = ports.list()[1]
        stompOutput.isPluggedIn = false
        assertEquals(MidiOpening.Failed(MidiFailure.Missing), ports.open(listedKorg))
        assertEquals(listOf("Pa1000", "Synth"), ports.list().map(MidiOutput::name))
    }

    @Test
    fun `a port stays dead once its device was unplugged`() = runTest {
        val ports = ports(stompOutput)
        val port = ports.openFirst()
        stompOutput.isPluggedIn = false
        stompOutput.isPluggedIn = true
        assertEquals(MidiFailure.Missing, port.send(PRESET_5))
        port.close()
        assertEquals(0, stomp.preset)
        assertNull(ports.openFirst().run { send(PRESET_5).also { close() } })
        assertEquals(5, stomp.preset)
        ports.verify()
    }

    @Test
    fun `a device can be unplugged part way through a sound`() = runTest {
        val ports = ports(korgOutput)
        var sent = 0
        korgOutput.beforeMessage = { if (++sent == 3) korgOutput.isPluggedIn = false }
        val port = ports.openFirst()
        val steps = assertNotNull(SoundSelection.Parameter.KORG_PA_SONG_BOOK.stepsFor(15, listOf(511)))
        assertEquals(listOf(null, null, MidiFailure.Missing, MidiFailure.Missing), steps.map { port.send(it.message) })
        assertNull(korg.songBookEntry)
        port.close()
    }

    @Test
    fun `a failure is the output’s own`() = runTest {
        val ports = ports(stompOutput, korgOutput)
        stompOutput.failure = MidiFailure.InUse
        val (listedStomp, listedKorg) = ports.list()
        assertEquals(MidiOpening.Failed(MidiFailure.InUse), ports.open(listedStomp))
        assertIs<MidiOpening.Opened>(ports.open(listedKorg)).port.close()
        ports.verify()
    }

    @Test
    fun `a system without MIDI is not one without outputs`() = runTest {
        val ports = ports()
        assertEquals(MidiListing.Found(emptyList()), ports.outputs())
        ports.unavailable = MidiListing.Unavailable(code = -50)
        assertEquals(MidiListing.Unavailable(code = -50), ports.outputs())
    }

    @Test
    fun `a send that hangs outlives its cancellation and still arrives`() = runTest {
        val ports = ports(stompOutput)
        val port = ports.openFirst()
        stompOutput.hang.start()
        val send = launch { port.send(PRESET_5) }
        runCurrent()
        send.cancel()
        runCurrent()
        assertFalse(send.isCompleted)
        assertEquals(0, stomp.preset)
        stompOutput.hang.release()
        send.join()
        assertEquals(5, stomp.preset)
        port.close()
        ports.verify()
    }

    @Test
    fun `a hang can be given up on from outside and holds up no other output`() = runTest {
        val ports = ports(stompOutput, korgOutput)
        val (listedStomp, listedKorg) = ports.list()
        stompOutput.hang.start()
        val opening = async { ports.open(listedStomp) }
        assertNull(withTimeoutOrNull(2.seconds) { opening.await() })
        assertIs<MidiOpening.Opened>(ports.open(listedKorg)).port.close()
        assertEquals(2, ports.list().size)
        stompOutput.hang.release()
        assertIs<MidiOpening.Opened>(opening.await()).port.close()
        ports.verify()
    }

    @Test
    fun `everything asked of the system is kept in order`() = runTest {
        val ports = ports(stompOutput)
        assertTrue(ports.calls.isEmpty())
        ports.openFirst().run {
            send(PRESET_5)
            close()
        }
        val name = stompOutput.name
        assertEquals(listOf(MidiCall.Listed, MidiCall.Opened(name), MidiCall.Sent(name, "C0 05"), MidiCall.Closed(name)), ports.calls)
    }

    @Test
    fun `a port left open or a message no model knows fails the check`() = runTest {
        val leftOpen = ports(korgOutput)
        val port = leftOpen.openFirst()
        assertFailsWith<IllegalStateException> { leftOpen.verify() }
        port.close()
        leftOpen.verify()
        val misunderstood = ports(stompOutput)
        misunderstood.openFirst().run {
            send(MidiMessage.controlChange(channel = 0, controller = 1, value = 0))
            close()
        }
        assertFailsWith<IllegalStateException> { misunderstood.verify() }
    }

    private fun TestScope.ports(vararg outputs: SimulatedOutput) = SimulatedMidiPorts(testScheduler.timeSource, *outputs)

    private suspend fun SimulatedMidiPorts.list() = assertIs<MidiListing.Found>(outputs()).outputs

    private suspend fun SimulatedMidiPorts.openFirst(): MidiPort = assertIs<MidiOpening.Opened>(open(list().first())).port

    /** Sends a whole sound as its messages ask to be sent, to the first output. */
    private suspend fun SimulatedMidiPorts.select(selection: SoundSelection, channel: Int, vararg values: Int) {
        val port = openFirst()
        assertNotNull(selection.stepsFor(channel, values.toList())).forEach { step ->
            delay(step.pauseBefore)
            assertNull(port.send(step.message))
        }
        port.close()
    }

    private companion object {
        private val PRESET_5 = MidiMessage.programChange(channel = 0, program = 5)
    }
}
