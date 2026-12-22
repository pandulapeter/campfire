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

import com.pandulapeter.campfire.data.formats.zip.ZipEntry
import com.pandulapeter.campfire.data.formats.zip.ZipWriter
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistSongDocument
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class OnSongBackupUnpackTest {

    private val unpacks = ArchiveUnpacks()

    @Test
    fun `a backup gives the songs of its database once each and nothing of what else it holds`() = runTest {
        val files = unpacks.unpack(OnSongLibrary.backup())

        assertEquals(
            listOf(
                "Copper Kettle Morning.cho", "Paper Lantern Road.cho", "Paper Lantern Road 2.cho", "Harbour Test Tune.cho",
                "Printed Chart.pdf", "Loose Text.cho", "Gone Chart.cho", "2027-01-03.setlist.json", "Evening by the Water.setlist.json",
            ),
            files.map { it.name },
        )
        assertEquals(mapOf("Gone Chart.cho" to ImportedFile.UnreadReason.COULD_NOT_READ), files.filter { it.unreadReason != null }.associate { it.name to it.unreadReason })
        assertContentEquals(OnSongLibrary.CHART, files.single { it.name == "Printed Chart.pdf" }.bytes)
        assertTrue("[G]Loose as the [D]wind" in files.text("Loose Text.cho"))
    }

    @Test
    fun `the database fills in the header a song’s text leaves out`() = runTest {
        val files = unpacks.unpack(OnSongLibrary.backup())

        val kettle = files.text("Copper Kettle Morning.cho")
        listOf("{artist: The Sample Makers}", "{key: C}", "{tempo: 120}", "{duration: 3:05}", "{tag: Folk}", "{tag: Morning}", "[C]Copper kettle [F]on the flame")
            .forEach { assertTrue(it in kettle, kettle) }
        val lantern = files.text("Paper Lantern Road.cho")
        listOf("{key: F}", "{capo: 2}", "{tempo: 92}", "{time: 3/4}", "[F]Paper lantern [Bb]on the road").forEach { assertTrue(it in lantern, lantern) }
        val switchedOff = files.text("Paper Lantern Road 2.cho")
        listOf("{key: G}", "{comment: Capo 2}", "[G]Paper lantern [C]on the road").forEach { assertTrue(it in switchedOff, switchedOff) }
    }

    @Test
    fun `sets keep their order and play each song in the key and at the capo OnSong does`() = runTest {
        val files = unpacks.unpack(OnSongLibrary.backup())

        val evening = files.setlist("Evening by the Water.setlist.json")
        assertEquals(listOf("Evening by the Water", "Bring the lamp", "2026-12-27"), listOf(evening.title, evening.description, evening.date))
        assertEquals(
            listOf(
                SetlistSongDocument(file = "Copper Kettle Morning.cho"),
                SetlistSongDocument(file = "Harbour Test Tune.cho", transposition = 3),
                // In A, two over its key, as F shapes at the fourth fret.
                SetlistSongDocument(file = "Paper Lantern Road.cho", transposition = 0, capo = 4),
                SetlistSongDocument(file = "Printed Chart.pdf"),
            ),
            evening.songs,
        )
        val untitled = files.setlist("2027-01-03.setlist.json")
        assertEquals("2027-01-03" to "2027-01-03", untitled.title to untitled.date)
        assertEquals(
            listOf(
                SetlistSongDocument(file = "Paper Lantern Road 2.cho"),
                // The file's F shapes back in the G the song sounds in.
                SetlistSongDocument(file = "Paper Lantern Road.cho", transposition = 2, capo = 0),
                SetlistSongDocument(file = "Copper Kettle Morning.cho"),
            ),
            untitled.songs,
        )
    }

    @Test
    fun `a library whose notes are property lists keeps what they say about its songs and sets`() = runTest {
        val files = unpacks.unpack(OnSongLibrary.olderBackup())

        val song = files.text("Mill Stream Turning.cho")
        listOf("{key: G}", "{tempo: 96}", "{time: 6/8}", "{copyright: 2017 Nobody & Sons}", "{comment: Capo 2}", "[G]Mill stream [D]turning")
            .forEach { assertTrue(it in song, song) }
        assertEquals(listOf(SetlistSongDocument(file = "Mill Stream Turning.cho", transposition = 2, tempo = 72)), files.setlist("Harvest.setlist.json").songs)
    }

    @Test
    fun `a backup of the database alone is read as it was last saved`() = runTest {
        val files = unpacks.unpack(ZipWriter.write(listOf(ZipEntry("Library/onsong.backup.sqlite3", OnSongLibrary.file(OnSongLibrary.DATABASE)))))

        assertEquals(listOf("Evening by the Water.setlist.json"), files.map { it.name }.filter { it.endsWith(".json") })
        assertEquals(ImportedFile.UnreadReason.COULD_NOT_READ, files.single { it.name == "Printed Chart.cho" }.unreadReason)
    }

    @Test
    fun `a damaged database is an archive that could not be opened`() = runTest {
        val database = OnSongLibrary.file(OnSongLibrary.DATABASE)
        val damaged = OnSongLibrary.backup(database = database.copyOf(database.size / 2))

        listOf(damaged, OnSongLibrary.backup(database = "no database".encodeToByteArray())).forEach { archive ->
            val failing = ArchiveUnpacks()
            assertFails { failing.unpack(archive) }
            assertEquals(1, failing.stagedNames().size)
        }

        val files = unpacks.unpack(ZipWriter.write(listOf(ZipEntry("old.backup", damaged), ZipEntry("Riverlight.cho", "{title: Riverlight}".encodeToByteArray()))))
        assertEquals(listOf("old.backup" to ImportedFile.UnreadReason.UNOPENED_ARCHIVE, "Riverlight.cho" to null), files.map { it.name to it.unreadReason })
    }

    @Test
    fun `a backup inside another archive is read whatever its name`() = runTest {
        val files = unpacks.unpack(ZipWriter.write(listOf(ZipEntry("Backups/December.backup", OnSongLibrary.backup()))))

        assertEquals(9, files.size)
    }

    @Test
    fun `songs past the import’s budget are reported as too large`() = runTest {
        val files = unpacks.unpack(OnSongLibrary.backup(), maxSize = 400)

        assertTrue(files.any { it.unreadReason == null && it.name.endsWith(".cho") })
        assertTrue(files.any { it.isTooLarge })
        assertEquals(2, files.count { it.name.endsWith(".json") })
    }

    private fun List<ImportedFile>.text(name: String) = single { it.name == name }.bytes.decodeToString()

    private fun List<ImportedFile>.setlist(name: String) = requireNotNull(SetlistDocumentFormat.decode(text(name)))
}
