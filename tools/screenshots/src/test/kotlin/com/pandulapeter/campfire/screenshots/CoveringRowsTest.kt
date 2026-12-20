/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class CoveringRowsTest {

    @Test
    fun `every pair of values of two settings is in a row`() {
        val rows = coveringRows(SIZES)
        SIZES.indices.forEach { first ->
            (first + 1 until SIZES.size).forEach { second ->
                val covered = rows.map { it[first] to it[second] }.toSet()
                assertEquals(SIZES[first] * SIZES[second], covered.size, "Settings $first and $second meet only as $covered.")
            }
        }
    }

    @Test
    fun `a required combination is whole in a row`() {
        val required = listOf(mapOf(0 to 3, 4 to 1, 6 to 1), mapOf(1 to 2, 2 to 0, 3 to 1))
        val rows = coveringRows(SIZES, required)
        required.forEach { choices -> assertTrue(rows.any { row -> choices.all { (setting, value) -> row[setting] == value } }, "$choices is in no row.") }
    }

    @Test
    fun `the rows are the same at every run and few`() {
        assertEquals(coveringRows(SIZES), coveringRows(SIZES))
        // The two largest settings alone take twelve.
        assertTrue(coveringRows(SIZES).size <= 20, "${coveringRows(SIZES).size} rows")
    }

    private companion object {
        val SIZES = listOf(4, 3, 3, 2, 2, 2, 2, 2, 2)
    }
}
