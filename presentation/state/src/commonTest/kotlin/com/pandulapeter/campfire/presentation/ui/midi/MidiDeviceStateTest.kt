/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.midi

import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import com.pandulapeter.campfire.data.model.preferences.MidiDeviceOutput
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import com.pandulapeter.campfire.midi.api.model.MidiSending
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MidiDeviceStateTest {

    private val korg = MidiDeviceOutput(name = "Korg")
    private fun found(vararg names: String) = MidiListing.Found(names.mapIndexed { index, name -> MidiOutput(name = name, handle = index, uniqueId = null) })

    @Test
    fun `a device is connected or not by the outputs there are now whatever its last sound met`() {
        assertEquals(MidiDeviceState.CONNECTED, midiDeviceStateOf(korg, found("Korg"), lastSending = null))
        assertEquals(MidiDeviceState.CONNECTED, midiDeviceStateOf(korg, found("Korg"), MidiSending.Failed(MidiFailure.Missing)))
        assertEquals(MidiDeviceState.NOT_CONNECTED, midiDeviceStateOf(korg, found("Nord"), MidiSending.Sent))
        assertEquals(MidiDeviceState.AMBIGUOUS, midiDeviceStateOf(korg, found("Korg", "Korg"), MidiSending.Sent))
        assertEquals(MidiDeviceState.NOT_ALLOWED, midiDeviceStateOf(korg, MidiListing.NotAllowed, lastSending = null))
        assertEquals(MidiDeviceState.NOT_ANSWERING, midiDeviceStateOf(korg, MidiListing.Unavailable(1), lastSending = null))
    }

    @Test
    fun `what came of the last sound is said of a device that is there`() {
        assertEquals(MidiDeviceState.SENT, midiDeviceStateOf(korg, found("Korg"), MidiSending.Sent))
        assertEquals(MidiDeviceState.IN_USE, midiDeviceStateOf(korg, found("Korg"), MidiSending.Failed(MidiFailure.InUse)))
        assertEquals(MidiDeviceState.REFUSED, midiDeviceStateOf(korg, found("Korg"), MidiSending.Failed(MidiFailure.Refused(5))))
        assertEquals(MidiDeviceState.NOT_ANSWERING, midiDeviceStateOf(korg, found("Korg"), MidiSending.NotAnswering))
        assertNull(midiDeviceStateOf(korg, listing = null, lastSending = null))
    }

    @Test
    fun `typed numbers keep what lies past them and an emptied song has no entry`() {
        val preferences = testPreferences().copy(midiNumbers = mapOf("a.cho" to mapOf("helix" to listOf(17, null, 3), "korg" to listOf(5))))
        assertEquals(listOf(18, null, 3), preferences.withMidiNumbers("a.cho", "helix", listOf(18)).midiNumbers["a.cho"]?.get("helix"))
        assertEquals(listOf(null, null, 3), preferences.withMidiNumbers("a.cho", "helix", listOf(null)).midiNumbers["a.cho"]?.get("helix"))
        val withoutKorg = preferences.withMidiNumbers("a.cho", "korg", listOf(null))
        assertEquals(setOf("helix"), withoutKorg.midiNumbers["a.cho"]?.keys)
        val single = testPreferences().withMidiNumbers("a.cho", "korg", listOf(1))
        assertEquals(1, single.midiSongCount("korg"))
        assertTrue(single.withMidiNumbers("a.cho", "korg", listOf(null)).midiNumbers.isEmpty())
    }

    @Test
    fun `numbers are a whole sound once every one is there and one the device has`() {
        val banked = MidiDevice(name = "Nord", kindId = MidiDevice.Kind.BANK_AND_PROGRAM.id, firstProgram = 1)
        assertTrue(listOf(128, 0).areWholeSoundOf(banked))
        assertFalse(listOf(0, 0).areWholeSoundOf(banked))
        assertFalse(listOf(5).areWholeSoundOf(banked))
        assertFalse(listOf(5, null).areWholeSoundOf(banked))
        assertFalse(listOf(5).areWholeSoundOf(MidiDevice(name = "Newer", kindId = "scene")))
    }
}
