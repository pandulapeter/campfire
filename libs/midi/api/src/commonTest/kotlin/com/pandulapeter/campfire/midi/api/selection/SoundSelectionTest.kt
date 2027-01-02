/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.api.selection

import com.pandulapeter.campfire.midi.api.model.MidiStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** The expected bytes are written out from the manuals, never built with the app's own messages. */
class SoundSelectionTest {

    @Test
    fun `a Korg Pa gets the messages of its manual’s example`() {
        assertEquals("BF 63 02, BF 62 40, BF 06 19, BF 26 3F", SoundSelection.Parameter.KORG_PA_SONG_BOOK.sent(15, 2563))
        assertEquals("BF 63 02, BF 62 40, BF 06 05, BF 26 0B", SoundSelection.Parameter.KORG_PA_SONG_BOOK.sent(15, 511))
    }

    @Test
    fun `a parameter’s messages leave the device time between them`() {
        val steps = assertNotNull(SoundSelection.Parameter.KORG_PA_SONG_BOOK.stepsFor(15, listOf(511)))
        assertEquals(listOf(Duration.ZERO, 45.milliseconds, 45.milliseconds, 45.milliseconds), steps.map(MidiStep::pauseBefore))
    }

    @Test
    fun `a parameter takes every number its two halves can hold`() {
        val songBook = SoundSelection.Parameter.KORG_PA_SONG_BOOK
        assertEquals("B0 63 02, B0 62 40, B0 06 00, B0 26 00", songBook.sent(0, 0))
        assertEquals("B0 63 02, B0 62 40, B0 06 63, B0 26 63", songBook.sent(0, 9999))
        assertNull(songBook.stepsFor(0, listOf(10000)))
        assertNull(songBook.stepsFor(0, listOf(-1)))
        assertEquals("B0 63 01, B0 62 02, B0 06 7F, B0 26 7F", SoundSelection.Parameter(coarse = 1, fine = 2, splitBy = 128).sent(0, 16383))
    }

    @Test
    fun `a program is counted from the number the device gives its first one`() {
        assertEquals("C0 00", SoundSelection.Program(firstProgram = 0).sent(0, 0))
        assertEquals("C0 7F", SoundSelection.Program(firstProgram = 0).sent(0, 127))
        assertNull(SoundSelection.Program(firstProgram = 0).stepsFor(0, listOf(128)))
        assertEquals("C0 00", SoundSelection.Program(firstProgram = 1).sent(0, 1))
        assertEquals("C0 7F", SoundSelection.Program(firstProgram = 1).sent(0, 128))
        assertNull(SoundSelection.Program(firstProgram = 1).stepsFor(0, listOf(0)))
    }

    @Test
    fun `a bank goes before its program on the controllers the device reads`() {
        assertEquals("B0 00 02, C0 11", program(SoundSelection.Bank(isCoarse = true)).sent(0, 17, 2))
        assertEquals("B0 20 02, C0 11", program(SoundSelection.Bank(isCoarse = false)).sent(0, 17, 2))
        assertEquals("B0 00 3F, B0 20 02, C0 11", program(SoundSelection.Bank(isCoarse = false, other = 63)).sent(0, 17, 2))
        assertEquals("B0 00 02, B0 20 00, C0 11", program(SoundSelection.Bank(isCoarse = true, other = 0)).sent(0, 17, 2))
        assertEquals("B0 00 00, C0 11", program(SoundSelection.Bank(isCoarse = true, firstBank = 1)).sent(0, 17, 1))
    }

    @Test
    fun `only a program after a bank waits`() {
        val afterBank = assertNotNull(program(SoundSelection.Bank(isCoarse = false, other = 0)).stepsFor(0, listOf(17, 2)))
        assertEquals(listOf(Duration.ZERO, Duration.ZERO, 100.milliseconds), afterBank.map(MidiStep::pauseBefore))
        val alone = assertNotNull(SoundSelection.Program().stepsFor(0, listOf(17)))
        assertEquals(listOf(Duration.ZERO), alone.map(MidiStep::pauseBefore))
    }

    @Test
    fun `nothing is sent for a sound with a number missing`() {
        val selection = program(SoundSelection.Bank(isCoarse = true))
        assertNull(selection.stepsFor(0, emptyList()))
        assertNull(selection.stepsFor(0, listOf(17)))
        assertNull(selection.stepsFor(0, listOf(17, null)))
        assertNull(selection.stepsFor(0, listOf(null, 2)))
    }

    @Test
    fun `numbers of a later version are left alone`() {
        assertEquals("C0 11", SoundSelection.Program().sent(0, 17, null, 3))
    }

    private fun program(bank: SoundSelection.Bank) = SoundSelection.Program(bank = bank)

    private fun SoundSelection.sent(channel: Int, vararg values: Int?) =
        assertNotNull(stepsFor(channel, values.toList())).joinToString { it.message.toString() }
}
