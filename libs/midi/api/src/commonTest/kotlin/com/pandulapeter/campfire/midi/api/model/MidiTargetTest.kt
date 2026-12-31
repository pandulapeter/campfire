/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.api.model

import kotlin.test.Test
import kotlin.test.assertEquals

class MidiTargetTest {

    @Test
    fun `an output is found whatever number is before its name`() {
        assertEquals(listOf("2- Pa1000"), MidiTarget("Pa1000").namesIn("HX Stomp XL", "2- Pa1000"))
        assertEquals(listOf("Pa1000"), MidiTarget("2- Pa1000").namesIn("HX Stomp XL", "Pa1000"))
        assertEquals(listOf("12- Pa1000"), MidiTarget("3- Pa1000").namesIn("12- Pa1000"))
        assertEquals(listOf("2 - Pa1000"), MidiTarget("Pa1000").namesIn("2 - Pa1000"))
    }

    @Test
    fun `an output of a device with several is found whatever number is in its brackets`() {
        val names = arrayOf("3- Synth", "MIDIOUT2 (3- Synth)", "MIDIOUT3 (3- Synth)")
        assertEquals(listOf("MIDIOUT2 (3- Synth)"), MidiTarget("MIDIOUT2 (Synth)").namesIn(*names))
        assertEquals(listOf("MIDIOUT2 (Synth)"), MidiTarget("MIDIOUT2 (2- Synth)").namesIn("Synth", "MIDIOUT2 (Synth)"))
    }

    @Test
    fun `a number that is part of the name is kept`() {
        assertEquals(emptyList(), MidiTarget("88 Keys").namesIn("Keys", "61 Keys"))
        assertEquals(emptyList(), MidiTarget("Synth (88 Keys)").namesIn("Synth (61 Keys)", "Synth (Keys)"))
    }

    @Test
    fun `the very name picked is told from another like it`() {
        assertEquals(listOf("2- Synth"), MidiTarget("2- Synth").namesIn("Synth", "2- Synth"))
    }

    @Test
    fun `two that may be the one picked are both given`() {
        assertEquals(listOf("Synth", "3- Synth"), MidiTarget("2- Synth").namesIn("Synth", "3- Synth"))
        assertEquals(listOf("Synth", "Synth"), MidiTarget("Synth").namesIn("Synth", "Synth"))
    }

    @Test
    fun `an output with an identity is found by it alone`() {
        val outputs = listOf(MidiOutput("Synth", handle = 0, uniqueId = "7"), MidiOutput("Renamed", handle = 1, uniqueId = "8"))
        assertEquals(listOf(outputs[1]), MidiTarget("Synth", uniqueId = "8").findIn(outputs))
        assertEquals(emptyList(), MidiTarget("Synth", uniqueId = "9").findIn(outputs))
        assertEquals(emptyList(), MidiTarget("Synth").findIn(outputs))
    }

    private fun MidiTarget.namesIn(vararg names: String) =
        findIn(names.mapIndexed { index, name -> MidiOutput(name, handle = index) }).map(MidiOutput::name)

    @Test
    fun `the code Android gives a device at each plugging in is no part of its name`() {
        val target = MidiTarget("KORG Pa1000#417 MIDI 1.0 Port 1")
        val outputs = listOf(MidiOutput("KORG Pa1000#902 MIDI 1.0 Port 1", handle = 0), MidiOutput("KORG Pa1000#902 MIDI 1.0 Port 2", handle = 1))
        assertEquals(listOf(outputs[0]), target.findIn(outputs))
        assertEquals("KORG Pa1000 MIDI 1.0", MidiTarget("KORG Pa1000#417 MIDI 1.0").plainName)
        assertEquals("Synth #123", MidiTarget("Synth #123").plainName)
    }
}
