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
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.midi.api.model.MidiTarget
import com.pandulapeter.campfire.midi.api.selection.SoundSelection
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The native helper over the system's own MIDI, on the systems that have one. */
class DesktopMidiPortsTest {

    private val system = System.getProperty("os.name")
    private val ports = DesktopMidiPorts()
    private val midi = MidiImpl(ports)

    @Test
    fun `a system can send only with the helper`() {
        val hasHelper = File(System.getProperty("compose.application.resources.dir")).list().orEmpty().isNotEmpty()
        assertEquals(hasHelper, ports.isSupported)
    }

    @Test
    fun `a build without the helper has no outputs`() = runBlocking {
        if (!ports.isSupported) assertEquals(MidiListing.Found(emptyList()), ports.outputs())
    }

    @Test
    fun `every output listed can be asked to open`() = onSupported {
        // Whether one opens is its driver's to say (a hosted runner's synth has no sound card): that none ends the process
        // or is taken for gone is ours.
        outputs().forEach { output ->
            when (val opening = ports.open(output)) {
                is MidiOpening.Opened -> opening.port.close()
                is MidiOpening.Failed -> assertNotEquals(MidiFailure.Missing, opening.failure, output.name)
            }
        }
    }

    @Test
    fun `an output that is not there is missing`() = onSupported {
        assertEquals(MidiOpening.Failed(MidiFailure.Missing), ports.open(MidiOutput(name = "Nothing", handle = 9_999)))
        outputs().firstOrNull()?.let { output ->
            assertEquals(MidiOpening.Failed(MidiFailure.Missing), ports.open(output.copy(name = "Not ${output.name}")))
        }
    }

    @Test
    fun `a device connected later is found and gets its sound and is gone once it is`() = onSupported {
        // Windows has no outputs of a program's own.
        assumeFalse(system.startsWith("Windows"))
        val name = "Campfire test ♯ ${ProcessHandle.current().pid()}"
        // The client is made before the device is there, which is what a listing that went stale would not survive.
        assertTrue(outputs().none { it.name == name })
        val device = simulatedDevice(name)
        try {
            val lines = device.inputStream.bufferedReader()
            assertEquals("READY $name", lines.readLine())
            val output = waitFor { outputs().firstOrNull { it.name == name } }
            // Its ID is another one each time its program starts, so picked by it, it would never be found again.
            assertNull(output.uniqueId)
            val steps = assertNotNull(SoundSelection.Parameter.KORG_PA_SONG_BOOK.stepsFor(channel = 15, values = listOf(511)))
            assertEquals(MidiSending.Sent, midi.send(sender = "korg", target = MidiTarget(name, output.uniqueId), steps = steps))
            assertEquals(
                listOf("BF 63 02 | SongBook entry null", "BF 62 40 | SongBook entry null", "BF 06 05 | SongBook entry null", "BF 26 0B | SongBook entry 511"),
                List(4) { lines.readLine() },
            )
            val port = assertIs<MidiOpening.Opened>(ports.open(output)).port
            device.destroy()
            assertTrue(device.waitFor(5, TimeUnit.SECONDS))
            waitFor { true.takeIf { outputs().none { it.name == name } } }
            assertEquals(MidiFailure.Missing, port.send(steps.first().message))
            port.close()
            assertEquals(MidiSending.Failed(MidiFailure.Missing), midi.send("korg", MidiTarget(name, output.uniqueId), steps))
        } finally {
            // Waited for, or the next test may list what is about to go.
            device.destroyForcibly().waitFor()
        }
    }

    @Test
    fun `two devices of one name can each be sent to`() = onSupported {
        assumeTrue(system == "Linux")
        val name = "Campfire twin ${ProcessHandle.current().pid()}"
        val devices = List(2) { simulatedDevice(name) }
        try {
            val readers = devices.map { it.inputStream.bufferedReader() }
            readers.forEach { assertEquals("READY $name", it.readLine()) }
            val twins = waitFor { outputs().filter { it.name.startsWith(name) }.takeIf { it.size == 2 } }
            assertEquals(listOf(name, "$name 2"), twins.map { it.name })
            val steps = listOf(7, 8).map { assertNotNull(SoundSelection.Parameter.KORG_PA_SONG_BOOK.stepsFor(channel = 15, values = listOf(it))) }
            twins.zip(steps).forEach { (twin, steps) -> assertEquals(MidiSending.Sent, midi.send("korg", MidiTarget(twin.name), steps)) }
            val entries = readers.map { reader -> List(4) { reader.readLine() }.last().substringAfterLast(' ') }
            assertEquals(setOf("7", "8"), entries.toSet())
        } finally {
            devices.forEach { it.destroyForcibly().waitFor() }
        }
    }

    @Test
    fun `the systems’ errors are read`() {
        assertNull(midiFailureOf(0))
        assertEquals(MidiFailure.InUse, midiFailureOf(4))
        assertEquals(MidiFailure.InUse, midiFailureOf(7))
        assertEquals(MidiFailure.Missing, midiFailureOf(-10842))
        assertEquals(MidiFailure.Refused(-50), midiFailureOf(-50))
        assertEquals(MidiFailure.Missing, midiFailureOf(-19))
        assertEquals(MidiFailure.InUse, midiFailureOf(-16))
        assertEquals(MidiFailure.Refused(-13), midiFailureOf(-13))
    }

    /** A hosted Linux runner's kernel has no sequencer. */
    private fun onSupported(test: suspend () -> Unit) = runBlocking {
        assumeTrue(ports.isSupported)
        assumeTrue(system != "Linux" || ports.outputs() is MidiListing.Found)
        test()
    }

    private fun simulatedDevice(name: String): Process = ProcessBuilder(
        ProcessHandle.current().info().command().get(),
        "-Dcampfire.midiReceiver=${System.getProperty("campfire.midiReceiver")}",
        "-Dstdout.encoding=UTF-8",
        "-Dsun.jnu.encoding=UTF-8",
        "-cp",
        System.getProperty("java.class.path"),
        "com.pandulapeter.campfire.midi.implementation.SimulateMidiDeviceKt",
        "korg",
        name,
    ).redirectError(ProcessBuilder.Redirect.INHERIT).start()

    private suspend fun outputs() = assertIs<MidiListing.Found>(ports.outputs()).outputs

    /** The system tells of a device a moment after it is there or gone. */
    private suspend fun <T : Any> waitFor(find: suspend () -> T?): T = withTimeout(10.seconds) {
        generateSequence { }.firstNotNullOf { find() ?: null.also { delay(50.milliseconds) } }
    }
}
