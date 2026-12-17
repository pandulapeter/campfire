/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.labels

import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.data.model.song.Tag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TagsSheetDecisionsTest {

    private val library = listOf(Tag(name = "rock", songCount = 3), Tag(name = "Blues", songCount = 1))

    @Test
    fun `the library’s tags lead in their order and spelled as the songs spell them and each tag is offered once`() {
        assertEquals(
            listOf("Rock", "blues", "Folk"),
            offeredTagsOf(libraryTags = library, sortingMode = LabelSortingMode.BY_USAGE, ownTags = listOf("Rock", "Folk", "FOLK", "blues")),
        )
    }

    @Test
    fun `alphabetical sorting puts a new tag among the library’s`() {
        assertEquals(
            listOf("Blues", "Folk", "rock"),
            offeredTagsOf(libraryTags = library, sortingMode = LabelSortingMode.ALPHABETICAL, ownTags = listOf("Folk")),
        )
    }

    @Test
    fun `the value standing for no tag is not a tag to put on a song`() {
        LabelSortingMode.entries.forEach { sortingMode ->
            val offered = offeredTagsOf(libraryTags = library + Tag(Tag.NONE, 5), sortingMode = sortingMode, ownTags = listOf("Folk"))
            assertEquals(setOf("rock", "Blues", "Folk"), offered.toSet())
        }
    }

    @Test
    fun `a typed tag ticks the offered one it spells whatever its case`() {
        assertEquals("Blues", spelledTagOf("BLUES", listOf("Rock", "Blues")))
        assertNull(spelledTagOf("Jazz", listOf("Rock", "Blues")))
    }

    @Test
    fun `a held order keeps the rows where they were and puts new ones after them`() {
        assertEquals(listOf("Blues", "rock", "Folk"), listOf("rock", "Folk", "Blues").inHeldOrder(listOf("blues", "Rock")) { it.lowercase() })
    }
}
