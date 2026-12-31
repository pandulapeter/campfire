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
import com.pandulapeter.campfire.data.formats.zip.UnreadZipEntry
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.testing.TIMED_TEST_TIMEOUT
import kotlinx.coroutines.test.runTest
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
        listOf("songs/a.cho", "setlists/a.setlist.json", "styles/folk_strum.style").forEach { name ->
            assertEquals(EntryPolicy.Read(ImportLimits.MAX_TEXT_FILE_SIZE), ArchiveEntryPolicy.limitOf(name, declaredSize = 100), name)
        }
    }

    @Test
    fun `a style is known by its name and never taken for a text read for its bytes`() = runTest {
        val style = ArchiveEntryPolicy.importedFileOf("styles/folk_strum.style", "{x_campfire_start_of_style: label=\"Folk strum\"}\n".encodeToByteArray())

        assertEquals("folk_strum.style", style.name)
        assertFalse(style.isPlainTextByContent)
        assertNull(ArchiveEntryPolicy.foreignSongs(style))
    }

    @Test
    fun `a song of another app too long to convert is left unread as too large`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        for (name in listOf("song.onsong", "song.cpm")) {
            val file = ImportedFile(name, "G\na\n".repeat(200_000).encodeToByteArray())
            assertEquals(listOf(ImportedFile.unread(name, ImportedFile.UnreadReason.TOO_LARGE)), ArchiveEntryPolicy.foreignSongs(file), name)
        }
    }

    @Test
    fun `the files the archiving tool wrote for itself are still skipped`() {
        assertEquals(EntryPolicy.Skip, ArchiveEntryPolicy.limitOf("styles/._folk_strum.style", declaredSize = 100))
        assertEquals(EntryPolicy.Skip, ArchiveEntryPolicy.limitOf(".Trash/folk_strum.style", declaredSize = 100))
    }

    @Test
    fun `a nested archive that is damaged or locked is reported unopened and one too large as that`() {
        val unread = listOf(
            UnreadZipEntry("songs/inner.zip", UnreadZipEntry.Reason.UNREADABLE),
            UnreadZipEntry("locked.zip", UnreadZipEntry.Reason.ENCRYPTED),
            UnreadZipEntry("huge.zip", UnreadZipEntry.Reason.TOO_LARGE),
            UnreadZipEntry("broken.cho", UnreadZipEntry.Reason.UNREADABLE),
            UnreadZipEntry("taken.png", UnreadZipEntry.Reason.NOT_WANTED),
        )

        assertEquals(
            listOf(
                ImportedFile.unread("inner.zip", ImportedFile.UnreadReason.UNOPENED_ARCHIVE),
                ImportedFile.unread("locked.zip", ImportedFile.UnreadReason.UNOPENED_ARCHIVE),
                ImportedFile.unread("huge.zip", ImportedFile.UnreadReason.TOO_LARGE),
                ImportedFile.unread("broken.cho", ImportedFile.UnreadReason.COULD_NOT_READ),
            ),
            ArchiveEntryPolicy.unreadFilesOf(unread, takenEntryNames = setOf("taken.png")),
        )
    }
}
