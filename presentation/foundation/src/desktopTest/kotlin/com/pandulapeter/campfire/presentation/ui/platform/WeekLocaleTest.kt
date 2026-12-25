/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import java.util.Calendar
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class WeekLocaleTest {

    @Test
    fun `the week starts as in the device’s region whatever the app’s language`() {
        assertEquals(Calendar.MONDAY, firstDayOfWeek("en", region = "GB"))
        assertEquals(Calendar.MONDAY, firstDayOfWeek("hu", region = "HU"))
        assertEquals(Calendar.SUNDAY, firstDayOfWeek("hu", region = "US"))
    }

    @Test
    fun `without a region the week starts as where the language is mostly spoken`() {
        assertEquals(Calendar.MONDAY, firstDayOfWeek("de", region = ""))
        assertEquals(Calendar.MONDAY, firstDayOfWeek("hu", region = ""))
        assertEquals(Calendar.SUNDAY, firstDayOfWeek("en", region = ""))
        assertEquals(Calendar.SUNDAY, firstDayOfWeek("he", region = ""))
        assertEquals(Calendar.SATURDAY, firstDayOfWeek("fa", region = ""))
    }

    @Test
    fun `the months keep the app’s language`() = assertEquals("hu", weekLocale("hu", region = "US").language)

    private fun firstDayOfWeek(languageCode: String, region: String): Int {
        val locale: Locale = weekLocale(languageCode, region)
        return Calendar.getInstance(locale).firstDayOfWeek
    }
}
