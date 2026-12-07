/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveCredentials
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class GoogleDriveFoldersTest {

    private val drive = FakeDrive()

    @Test
    fun `the folders are found by their mark when renamed and moved`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val library = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        drive.update(library.id, name = "My songs", addParents = listOf("elsewhere"))
        assertEquals(expected = listOf("song.cho"), actual = drive.provider().list().files.map { it.name })
    }

    @Test
    fun `folders the search misses are found by the ids stored with the credentials`() = runTest {
        val storage = FakeDriveCredentials()
        written(drive.provider(storage).also { it.list() }.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        assertEquals(expected = listOf("song.cho"), actual = drive.provider(storage).list().files.map { it.name })
        assertEquals(expected = 5, actual = drive.allFiles().count { it.isFolder })
    }

    @Test
    fun `two devices connecting at once make duplicates whose files are all read and moved into the oldest`() = runTest {
        val first = drive.provider().also { it.list() }
        val firstFolders = drive.allFiles().filter { it.isFolder }.map { it.id }.toSet()
        drive.missedBySearch += firstFolders
        val second = drive.provider().also { it.list() }
        drive.missedBySearch.clear()
        written(first.upload(SONGS, "one.cho", "1".encodeToByteArray(), expectedRevision = null))
        written(second.upload(SONGS, "two.cho", "2".encodeToByteArray(), expectedRevision = null))
        assertEquals(expected = setOf("one.cho", "two.cho"), actual = drive.provider().list().files.map { it.name }.toSet())
        val oldestSongs = drive.allFiles().filter { it.appProperties["campfire"] == "songs" }.minBy { it.createdTime }
        assertTrue(drive.allFiles().filter { !it.isFolder }.all { oldestSongs.id in it.parents })
    }

    @Test
    fun `a duplicate folder is not trashed until it is a day old so a device still writing into it is read`() = runTest {
        val first = drive.provider().also { it.list() }
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        val second = drive.provider().also { it.list() }
        drive.missedBySearch.clear()
        drive.provider().list()
        written(second.upload(SONGS, "late.cho", "late".encodeToByteArray(), expectedRevision = null))
        assertFalse(drive.allFiles().any { it.isFolder && it.trashed })
        assertEquals(expected = listOf("late.cho"), actual = first.list().files.map { it.name })
    }

    @Test
    fun `a library trashed in Drive is no library and a new one is made`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        drive.update(drive.allFiles().single { it.appProperties["campfire"] == "library" }.id, trashed = true)
        assertTrue(device.list().files.isEmpty())
        assertEquals(expected = 2, actual = drive.allFiles().count { it.appProperties["campfire"] == "library" })
    }

    private companion object {
        val SONGS = LibraryCollections.SONGS
    }
}
