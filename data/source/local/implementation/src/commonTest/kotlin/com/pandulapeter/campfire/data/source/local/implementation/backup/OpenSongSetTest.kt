/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpenSongSetTest {

    @Test
    fun `a set is told by its root element past a byte order mark - its declaration - and its comments`() {
        assertTrue(OpenSongSet.isSet("\uFEFF<?xml version=\"1.0\"?>\n<!-- Saved by OpenSong -->\n<!-- a -> b -->\n<set name=\"Sunday\"/>"))
        assertTrue(OpenSongSet.isSet("<os:set xmlns:os=\"x\"/>"))
        assertFalse(OpenSongSet.isSet("<?xml version=\"1.0\"?>\n<song><title>Riverlight</title></song>"))
        assertTrue(OpenSongSet.isSong("<?xml version=\"1.0\"?>\n<song/>"))
    }

    @Test
    fun `a set whose root element is capitalized is read`() {
        val text = "<?xml version=\"1.0\"?>\n<Set name=\"Sunday\"><slide_groups><slide_group name=\"Riverlight\" type=\"song\"/></slide_groups></Set>"

        assertTrue(OpenSongSet.isSet(text))
        assertEquals(listOf("Riverlight"), OpenSongSet.read(text)?.songs?.map { it.name })
    }

    @Test
    fun `a set named only inside a comment or past text that is no markup is no set`() {
        assertFalse(OpenSongSet.isSet("<!-- <set> -->\n<song/>"))
        assertFalse(OpenSongSet.isSet("<!-- a --> words <!-- b --><set/>"))
        assertFalse(OpenSongSet.isSet("<?xml version=\"1.0\"?>\n<!-- a comment never closed <set/>"))
    }

    @Test
    fun `many comments before no element at all are no set`() {
        assertFalse(OpenSongSet.isSet("<?xml version=\"1.0\"?>\n" + "<!-- c -->\n".repeat(28) + "<!DOCTYPE html>"))
        assertTrue(OpenSongSet.isSet("<?xml version=\"1.0\"?>\n" + "<!-- c -->\n".repeat(28) + "<set/>"))
    }
}
