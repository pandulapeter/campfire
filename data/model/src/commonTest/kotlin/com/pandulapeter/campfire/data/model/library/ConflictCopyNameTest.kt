/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.library

import com.pandulapeter.campfire.testing.HardName
import kotlin.test.Test
import kotlin.test.assertEquals

class ConflictCopyNameTest {

    @Test
    fun `the number goes before the extension`() = assertEquals(expected = "artist-song (2).cho", actual = conflictCopyName("artist-song.cho", 2))

    @Test
    fun `a setlist keeps its two part extension after the number`() =
        assertEquals(expected = "gig (3).setlist.json", actual = conflictCopyName("gig.setlist.json", 3))

    @Test
    fun `numbers are taken off as often as they were put in and from nowhere else`() {
        listOf("gig.setlist.json", "a (2)b.notes.json", "song_2.cho", "notes").forEach { name ->
            assertEquals(name, withoutConflictCopyNumbers(name))
            assertEquals(name, withoutConflictCopyNumbers(conflictCopyName(name, 2)))
            assertEquals(name, withoutConflictCopyNumbers(conflictCopyName(conflictCopyName(name, 12), 3)))
        }
    }

    @Test
    fun `a name without an extension ends in the number`() = assertEquals(expected = "notes (2)", actual = conflictCopyName("notes", 2))

    @Test
    fun `a name as long as a file system takes is cut to make room for the number`() {
        assertEquals("a".repeat(247) + " (2).cho", conflictCopyName("a".repeat(251) + ".cho", 2))
        assertEquals("a" + "🔥".repeat(61) + " (2).cho", conflictCopyName("a" + "🔥".repeat(62) + ".cho", 2))
    }

    @Test
    fun `every copy of any name is a file of its own of the same kind`() = HardName.entries.filter { it.canNameFile() }.forEach { hard ->
        listOf("", ".cho", ".SETLIST.json", ".notes.json").map { hard.text + it }.forEach { name ->
            val copies = (2..3).map { conflictCopyName(name, it) }
            assertEquals(3, (copies + name).map(LibraryFiles::identityKey).toSet().size, name)
            copies.forEach { assertEquals(numberedNameExtension(name), numberedNameExtension(it), name) }
        }
    }
}
