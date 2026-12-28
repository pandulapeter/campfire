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

/** The messages are the manual's, written out: the app's own are not used here, or neither would prove the other. */
class KorgPaTest {

    private val korg = KorgPa()

    @Test
    fun `the manual’s example opens entry 2563`() {
        korg.receive("BF 63 02", "BF 62 40", "BF 06 19", "BF 26 3F")
        assertEquals(2563, korg.songBookEntry)
        assertEquals(emptyList(), korg.unexpected)
    }

    @Test
    fun `an entry can follow another without naming the SongBook again`() {
        korg.receive("BF 63 02", "BF 62 40", "BF 06 19", "BF 26 3F", "BF 06 05", "BF 26 0B")
        assertEquals(511, korg.songBookEntry)
    }

    @Test
    fun `an entry is not opened by half of its messages`() {
        korg.receive("BF 63 02", "BF 62 40", "BF 06 05")
        assertNull(korg.songBookEntry)
    }

    @Test
    fun `another parameter named in between takes the SongBook’s place`() {
        korg.receive("BF 63 02", "BF 62 40", "BF 63 01", "BF 06 05", "BF 26 0B")
        assertNull(korg.songBookEntry)
        assertEquals(listOf("BF 06 05", "BF 26 0B"), korg.unexpected)
    }

    @Test
    fun `an entry’s halves in the wrong order open nothing`() {
        korg.receive("BF 63 02", "BF 62 40", "BF 26 0B", "BF 06 05")
        assertNull(korg.songBookEntry)
        assertEquals(listOf("BF 26 0B"), korg.unexpected)
    }

    @Test
    fun `a half past 99 is no entry`() {
        korg.receive("BF 63 02", "BF 62 40", "BF 06 64")
        assertEquals(listOf("BF 06 64"), korg.unexpected)
    }

    @Test
    fun `only the Control channel is heard`() {
        korg.receive("B0 63 02", "B0 62 40", "B0 06 05", "B0 26 0B")
        assertNull(korg.songBookEntry)
        assertEquals(4, korg.ignored.size)
    }

    @Test
    fun `the SongBook is there only in its two modes`() {
        korg.isInPlayMode = false
        korg.receive("BF 63 02", "BF 62 40", "BF 06 05", "BF 26 0B")
        assertNull(korg.songBookEntry)
        assertEquals(emptyList(), korg.unexpected)
    }
}
