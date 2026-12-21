/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StagedRemovalTest {

    @Test
    fun `what leaves is what the new list lacks and in the order it was listed`() =
        assertEquals(listOf("b", "d"), departuresOf(from = listOf("a", "b", "c", "d"), to = listOf("a", "c", "e")))

    @Test
    fun `a list read from inside what leaves goes on from where that began`() =
        assertEquals(3, indexAfterRemoval(departures = listOf("header", "summary", "song"), firstKey = "song", firstIndex = 5))

    @Test
    fun `a list keeps its place when what is at its top stays or is the first to leave`() {
        assertNull(indexAfterRemoval(departures = listOf("header", "song"), firstKey = "other", firstIndex = 5))
        assertNull(indexAfterRemoval(departures = listOf("header", "song"), firstKey = "header", firstIndex = 5))
        assertNull(indexAfterRemoval(departures = listOf("header", "song"), firstKey = null, firstIndex = 0))
    }

    @Test
    fun `a row staying while another fades out is shown as it was last edited`() =
        assertEquals(
            listOf("a" to "typed", "b" to "leaving", "c" to "kept"),
            latestRows(shown = listOf("a" to "old", "b" to "leaving", "c" to "kept"), latest = listOf("a" to "typed", "c" to "kept"), key = { it.first }),
        )
}
