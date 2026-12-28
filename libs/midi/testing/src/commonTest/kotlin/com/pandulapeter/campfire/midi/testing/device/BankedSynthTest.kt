/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.testing.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class BankedSynthTest {

    @Test
    fun `a bank waits for the program and stays for the next`() {
        val synth = BankedSynth()
        synth.receive("B0 00 3F", "B0 20 02")
        assertNull(synth.sound)
        synth.receive("C0 11")
        assertEquals(BankedSynth.Sound(bankCoarse = 63, bankFine = 2, program = 17), synth.sound)
        synth.receive("C0 12")
        assertEquals(BankedSynth.Sound(bankCoarse = 63, bankFine = 2, program = 18), synth.sound)
    }

    @Test
    fun `an older synth misses a program sent too soon after its bank`() {
        val clock = TestTimeSource()
        val synth = BankedSynth(bankSettling = 100.milliseconds)
        synth.receive("B0 00 01", clock = clock)
        clock += 99.milliseconds
        synth.receive("C0 11", clock = clock)
        assertNull(synth.sound)
        clock += 1.milliseconds
        synth.receive("C0 11", clock = clock)
        assertEquals(BankedSynth.Sound(bankCoarse = 1, bankFine = 0, program = 17), synth.sound)
    }

    @Test
    fun `a synth hears its own channel or all of them`() {
        val onOne = BankedSynth(channel = 2)
        val onAll = BankedSynth(channel = null)
        listOf(onOne, onAll).forEach { it.receive("C5 11") }
        assertNull(onOne.sound)
        assertEquals(17, onAll.sound?.program)
    }
}
