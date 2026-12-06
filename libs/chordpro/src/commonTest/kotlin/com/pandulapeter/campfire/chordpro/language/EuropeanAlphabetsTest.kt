/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.language

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EuropeanAlphabetsTest {

    @Test
    fun `the letters of latin and greek and cyrillic and armenian and georgian and their punctuation are european`() {
        listOf('A'.code, 0x00E9, 'ő'.code, 'ß'.code, 'Ж'.code, 'Ω'.code, 0x1EBF, 0x0531, 0x10D0, ' '.code, 0x2014).forEach {
            assertTrue(isEuropeanAlphabet(it), it.toString(16))
        }
    }

    @Test
    fun `scripts written in syllables or from the right and emoji are not european`() {
        listOf(0x2640, 0x0928, 0x0E01, '我'.code, '한'.code, 0x05D0, 'م'.code, 0x1F600).forEach {
            assertFalse(isEuropeanAlphabet(it), it.toString(16))
        }
    }
}
