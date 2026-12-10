/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.formats.zip.EntryPolicy
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/**
 * Which entries of a library backup the import reads, by name alone: a text folder of the library's that the policy
 * skipped, or only peeked at, would make the backup lose it on the way back. Pictures and attachments are read for the
 * songs naming them (`ArchiveSongImages`), never here.
 */
class ArchiveEntryPolicyTest {

    @Test
    fun `every text folder of the library is read with the text limit`() {
        listOf("songs/a.cho", "setlists/a.setlist.json", "grooves/folk_strum.groove").forEach { name ->
            assertEquals(EntryPolicy.Read(ImportLimits.MAX_TEXT_FILE_SIZE), ArchiveEntryPolicy.limitOf(name, declaredSize = 100), name)
        }
    }

    @Test
    fun `a groove is known by its name and never taken for a text read for its bytes`() {
        val groove = ArchiveEntryPolicy.importedFileOf("grooves/folk_strum.groove", "{x_campfire_start_of_groove: label=\"Folk strum\"}\n".encodeToByteArray())

        assertEquals("folk_strum.groove", groove.name)
        assertFalse(groove.isPlainTextByContent)
        assertNull(ArchiveEntryPolicy.foreignSongs(groove))
    }

    @Test
    fun `the files the archiving tool wrote for itself are still skipped`() {
        assertEquals(EntryPolicy.Skip, ArchiveEntryPolicy.limitOf("grooves/._folk_strum.groove", declaredSize = 100))
        assertEquals(EntryPolicy.Skip, ArchiveEntryPolicy.limitOf(".Trash/folk_strum.groove", declaredSize = 100))
    }
}
