/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.songDefaults

import kotlin.test.Test
import kotlin.test.assertEquals

class SongPlayingDraftTest {

    @Test
    fun `a value the file does not declare is shown as the default`() {
        assertEquals(0, capoOf(""))
        assertEquals(0, capoOf(null))
        assertEquals(120, tempoOf(""))
        assertEquals(120, tempoOf(null))
    }

    @Test
    fun `a key typed that names none is refused while the file’s own stays`() {
        listOf("", " ", "G", "g major", "a", "Sol mayor", "D dorian").forEach { assertEquals(false, isKeyRefused(typed = it, offered = ""), it) }
        assertEquals(true, isKeyRefused(typed = "some key", offered = ""))
        assertEquals(false, isKeyRefused(typed = "some key ", offered = "some key"))
    }

    @Test
    fun `a value outside its range is shown as the nearest end`() {
        assertEquals(12, capoOf("${Int.MAX_VALUE}"))
        assertEquals(0, capoOf("${Int.MIN_VALUE}"))
        assertEquals(300, tempoOf("${Int.MAX_VALUE}"))
        assertEquals(30, tempoOf("-1"))
    }

    @Test
    fun `a value that is no number is shown as the default`() {
        assertEquals(0, capoOf("99999999999999999999"))
        assertEquals(0, capoOf("third"))
        assertEquals(120, tempoOf("fast"))
    }

    @Test
    fun `a capo stepped down to none declares nothing`() = assertEquals("", capoValueOf(fret = 0, offeredValue = "2"))

    @Test
    fun `a capo stepped back to the zero the file declares is the file’s value`() = assertEquals("0", capoValueOf(fret = 0, offeredValue = "0"))

    @Test
    fun `a capo is never written outside its range`() {
        assertEquals("12", capoValueOf(fret = 13, offeredValue = ""))
        assertEquals("", capoValueOf(fret = -1, offeredValue = "14"))
    }

    @Test
    fun `a tempo stepped back to the default of a song declaring none declares nothing`() {
        assertEquals("", tempoValueOf(bpm = 120, offeredValue = ""))
        assertEquals("121", tempoValueOf(bpm = 121, offeredValue = ""))
        assertEquals("120", tempoValueOf(bpm = 120, offeredValue = "100"))
    }
}
