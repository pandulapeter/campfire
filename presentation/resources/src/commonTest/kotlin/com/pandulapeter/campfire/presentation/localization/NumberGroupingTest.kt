/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.localization

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NumberGroupingTest {

    @Test
    fun `every language groups a count as it writes one`() {
        AppLocale.entries.forEach { language ->
            val (thousands, millions) = when (language) {
                AppLocale.DEFAULT, AppLocale.HE, AppLocale.FA -> "6,000" to "1,234,567"
                AppLocale.DE, AppLocale.EL, AppLocale.NL, AppLocale.PT, AppLocale.RO -> "6.000" to "1.234.567"
                AppLocale.IT, AppLocale.ES -> "6000" to "1.234.567"
                AppLocale.FR, AppLocale.CS, AppLocale.SK, AppLocale.UK -> "6\u00A0000" to "1\u00A0234\u00A0567"
                AppLocale.HU, AppLocale.PL -> "6000" to "1\u00A0234\u00A0567"
            }
            assertEquals(thousands, groupedNumber(6000, language), language.code)
            assertEquals(millions, groupedNumber(1234567, language), language.code)
        }
    }

    @Test
    fun `a count under a thousand stays whole`() {
        assertEquals("999", groupedNumber(999, AppLocale.DEFAULT))
        assertEquals("1,000", groupedNumber(1000, AppLocale.DEFAULT))
        assertEquals("0", groupedNumber(0, AppLocale.DEFAULT))
    }

    @Test
    fun `a language grouping from five digits leaves four whole`() {
        assertEquals("10.000", groupedNumber(10000, AppLocale.ES))
        assertEquals("9999", groupedNumber(9999, AppLocale.PL))
        assertEquals("10\u00A0000", groupedNumber(10000, AppLocale.HU))
    }

    @Test
    fun `a negative count keeps its sign in front`() {
        assertEquals("-1.234", groupedNumber(-1234, AppLocale.DE))
        val smallest = groupedNumber(Long.MIN_VALUE, AppLocale.DEFAULT)
        assertTrue(smallest.startsWith("-9,") && smallest.endsWith(",808"))
    }

    @Test
    fun `french groups with the no-break space alone`() {
        val french = groupedNumber(1234567, AppLocale.FR)
        assertTrue('\u00A0' in french)
        assertFalse('\u202F' in french || ' ' in french)
    }

    @Test
    fun `every grouped count holds only characters the bundled fonts draw`() {
        AppLocale.entries.forEach { language ->
            assertTrue(groupedNumber(1234567, language).all { it in '0'..'9' || it == ',' || it == '.' || it == '\u00A0' }, language.code)
        }
    }
}
