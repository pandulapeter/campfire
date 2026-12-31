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

import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.test.platform.app.InstrumentationRegistry
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.midi.api.model.MidiStep
import com.pandulapeter.campfire.midi.api.model.MidiTarget
import com.pandulapeter.campfire.midi.api.selection.SoundSelection
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Android's own MIDI service, with a device this program stands behind ([LoopbackMidiDeviceService]). */
class AndroidMidiPortsTest {

    private val context = InstrumentationRegistry.getInstrumentation().context
    private val ports = AndroidMidiPorts(context)
    private val midi = MidiImpl(ports)

    @Test
    fun `a device gets its sound and is gone once it is and found when it is back`() = runBlocking {
        assumeTrue(ports.isSupported)
        val steps = assertNotNull(SoundSelection.Parameter.KORG_PA_SONG_BOOK.stepsFor(channel = 15, values = listOf(511)))
        val output = waitFor { outputs().firstOrNull { it.name == NAME } }
        assertEquals(MidiOpening.Failed(MidiFailure.Missing), ports.open(output.copy(name = "Not $NAME")))
        assertSoundArrives(steps)
        // The sound's own port is let go a moment after it is sent, which only the sender waits for.
        val port = waitFor { ports.open(output) as? MidiOpening.Opened }.port
        try {
            setDeviceEnabled(false)
            waitFor { true.takeIf { outputs().none { it.name == NAME } } }
            assertEquals(MidiSending.Failed(MidiFailure.Missing), midi.send(sender = "korg", target = MidiTarget(NAME), steps = steps))
            assertEquals(MidiOpening.Failed(MidiFailure.Missing), ports.open(output))
        } finally {
            port.close()
            setDeviceEnabled(true)
        }
        waitFor { outputs().firstOrNull { it.name == NAME } }
        assertSoundArrives(steps)
    }

    private suspend fun assertSoundArrives(steps: List<MidiStep>) {
        assertEquals(MidiSending.Sent, midi.send(sender = "korg", target = MidiTarget(NAME), steps = steps))
        val received = withTimeout(10.seconds) { List(4) { LoopbackMidiDeviceService.received.receive() } }
        assertEquals(listOf("BF 63 02", "BF 62 40", "BF 06 05", "BF 26 0B"), received)
    }

    private fun setDeviceEnabled(isEnabled: Boolean) = context.packageManager.setComponentEnabledSetting(
        ComponentName(context, LoopbackMidiDeviceService::class.java),
        if (isEnabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP,
    )

    private suspend fun outputs(): List<MidiOutput> = assertIs<MidiListing.Found>(ports.outputs()).outputs

    /** The system tells of a device a moment after it is there or gone. */
    private suspend fun <T : Any> waitFor(find: suspend () -> T?): T = withTimeout(10.seconds) {
        generateSequence { }.firstNotNullOf { find() ?: null.also { delay(50.milliseconds) } }
    }

    private companion object {
        /** As the test program's res/xml/loopback_midi_device.xml has it. */
        private const val NAME = "Campfire test"
    }
}
