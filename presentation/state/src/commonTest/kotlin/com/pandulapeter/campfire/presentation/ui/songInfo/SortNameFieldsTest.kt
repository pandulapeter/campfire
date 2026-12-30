/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songInfo

import androidx.compose.runtime.saveable.SaverScope
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

internal class SortNameFieldsTest {

    private val offered = mapOf(Field.TITLE to "The Boxer", Field.SORT_TITLE to "Boxer", Field.ARTIST to "Paul Simon, Art Garfunkel", Field.SORT_ARTIST to "Simon")
    private val fields = SortNameFields(offered = offered, filedArtist = "Paul Simon")

    private fun shown(field: Field, vararg typed: Pair<Field, String>) = fields.offeredFor(fields.draft + typed)[field]

    @Test
    fun `a sort name goes with the name it is for and is back with it`() {
        assertFalse(Field.SORT_TITLE in fields.draft || Field.SORT_ARTIST in fields.draft)
        assertEquals("Boxer", shown(Field.SORT_TITLE))
        assertEquals("Boxer", shown(Field.SORT_TITLE, Field.TITLE to "The Boxer (live)"))
        assertEquals("", shown(Field.SORT_TITLE, Field.TITLE to "Yesterday"))
        assertEquals("Boxer", shown(Field.SORT_TITLE, Field.TITLE to "The Boxer "))
        assertEquals("Simon", shown(Field.SORT_ARTIST, Field.TITLE to "Yesterday"))
        assertEquals("", shown(Field.SORT_ARTIST, Field.ARTIST to "Art Garfunkel"))
    }

    @Test
    fun `a draft restored holds the sort names that were typed and no other`() {
        val typed = fields.draft + (Field.SORT_ARTIST to "")
        listOf(fields.draft, typed).forEach { draft ->
            val saved = with(songMetadataSaver) { SaverScope { true }.save(draft) }
            assertEquals(draft, songMetadataSaver.restore(saved!!))
        }
    }

    @Test
    fun `an empty sort name stands for the name past its article and for the first artist’s alone`() {
        assertEquals("Boxer", fields.automaticFor(Field.SORT_TITLE, fields.draft))
        assertEquals("Paul Simon", fields.automaticFor(Field.SORT_ARTIST, fields.draft))
        assertEquals("Beatles", fields.automaticFor(Field.SORT_ARTIST, fields.draft + (Field.ARTIST to "The Beatles")))
        assertNull(fields.automaticFor(Field.SORT_TITLE, fields.draft + (Field.TITLE to " ")))
        assertNull(fields.automaticFor(Field.TITLE, fields.draft))
    }
}
