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

class HxStompXlTest {

    private val stomp = HxStompXl()

    @Test
    fun `the manual’s example opens preset 16B`() {
        stomp.receive("C0 3D")
        assertEquals("16B", stomp.display)
    }

    @Test
    fun `the first and last programs are its first and last presets`() {
        assertEquals("01A", stomp.display)
        stomp.receive("C0 7F")
        assertEquals("32D", stomp.display)
    }

    @Test
    fun `a bank select changes nothing`() {
        stomp.receive("B0 00 01", "B0 20 02", "C0 05")
        assertEquals(5, stomp.preset)
        assertEquals(listOf("B0 00 01", "B0 20 02"), stomp.ignored)
        assertEquals(emptyList(), stomp.unexpected)
    }

    @Test
    fun `a snapshot lasts until the next preset`() {
        stomp.receive("C0 05", "B0 45 03")
        assertEquals(3, stomp.snapshot)
        stomp.receive("C0 06")
        assertEquals(0, stomp.snapshot)
    }

    @Test
    fun `only its own channel is heard`() {
        stomp.receive("C1 05", "B1 45 03")
        assertEquals("01A", stomp.display)
        assertEquals(0, stomp.snapshot)
        assertEquals(emptyList(), stomp.unexpected)
    }

    @Test
    fun `a message that is not in the model is reported`() {
        stomp.receive("B0 45 04", "90 3C 7F", "C0", "C0 80")
        assertEquals(listOf("B0 45 04", "90 3C 7F", "C0", "C0 80"), stomp.unexpected)
    }
}
