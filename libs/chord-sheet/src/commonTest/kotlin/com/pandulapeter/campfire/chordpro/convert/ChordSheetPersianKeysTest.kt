/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertEquals

class ChordSheetPersianKeysTest {

    @Test
    fun `a key named by its Persian syllable sharp or flat and mode is the standard chord`() {
        assertEquals(
            listOf("Am", "C", "F#m", "Bb", "Eb", "G", "Dm"),
            listOf("لا مینور", "دو ماژور", "فا دیز مینور", "سی بمل ماژور", "می بمل ماژور", "سل ماژور", "ر مینور").map(ChordSheetPersianKeys::standard),
        )
    }

    @Test
    fun `a letter with its mode in Persian is the standard chord`() {
        assertEquals(listOf("Am", "C#", "Bbm"), listOf("A مینور", "C# ماژور", "Bb مینور").map(ChordSheetPersianKeys::standard))
    }

    @Test
    fun `a syllable without a mode or any other words name no key`() {
        assertEquals(listOf(null, null, null), listOf("لا", "می خوانم", "Am").map(ChordSheetPersianKeys::standard))
    }

    @Test
    fun `a key typed with the Arabic yeh or with the other spelling of re is the standard chord`() {
        assertEquals(listOf("Am", "Bb", "D"), listOf("لا م\u064aنور", "س\u064a بمل ماژور", "ری ماژور").map(ChordSheetPersianKeys::standard))
    }
}
