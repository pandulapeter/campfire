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
import kotlin.test.assertFailsWith

class MidiMessageTest {

    @Test
    fun `a program change carries its channel in the status byte`() {
        assertEquals(listOf(0xC0, 0), MidiMessage.programChange(channel = 0, program = 0).bytes)
        assertEquals(listOf(0xCF, 127), MidiMessage.programChange(channel = 15, program = 127).bytes)
    }

    @Test
    fun `a control change carries its controller and then its value`() {
        assertEquals(listOf(0xB9, 69, 3), MidiMessage.controlChange(channel = 9, controller = 69, value = 3).bytes)
    }

    @Test
    fun `a message is written as MIDI monitors write it`() {
        assertEquals("BF 63 02", MidiMessage.controlChange(channel = 15, controller = 99, value = 2).toString())
    }

    @Test
    fun `a number that does not fit is refused rather than cut`() {
        assertFailsWith<IllegalArgumentException> { MidiMessage.programChange(channel = 0, program = 128) }
        assertFailsWith<IllegalArgumentException> { MidiMessage.programChange(channel = 16, program = 0) }
        assertFailsWith<IllegalArgumentException> { MidiMessage.controlChange(channel = 0, controller = 0, value = -1) }
        assertFailsWith<IllegalArgumentException> { MidiMessage(listOf(0x40)) }
        assertFailsWith<IllegalArgumentException> { MidiMessage(emptyList()) }
    }
}
