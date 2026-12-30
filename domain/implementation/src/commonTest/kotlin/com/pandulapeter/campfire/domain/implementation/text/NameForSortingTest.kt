/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.text

import com.pandulapeter.campfire.domain.api.text.nameForSorting
import com.pandulapeter.campfire.testing.HardName
import kotlin.test.Test
import kotlin.test.assertEquals

class NameForSortingTest {

    @Test
    fun `a leading The is left out`() {
        assertEquals("Beatles", nameForSorting("The Beatles"))
        assertEquals("doors", nameForSorting("the doors"))
        assertEquals("WHO", nameForSorting(" THE  WHO "))
        assertEquals("The", nameForSorting("The The"))
        assertEquals("1975", nameForSorting("The\u00A01975"))
    }

    @Test
    fun `a name that only starts like it is kept`() {
        listOf("Thé dansant", "The\u0301 dansant", "Theatre", "Them", "The", "The ", "The-Dream", "In the End", "Die Another Day", "").forEach { assertEquals(it, nameForSorting(it)) }
    }

    @Test
    fun `a name of any script keeps every character`() {
        HardName.entries.map { it.text }.filter { it.isNotBlank() }.forEach { name ->
            assertEquals(name, nameForSorting(name))
            assertEquals(name.trim(), nameForSorting("The $name"))
        }
    }
}
