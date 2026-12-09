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
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteChanges
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest

class GoogleDriveChangeFeedTest {

    private val drive = FakeDrive()

    @Test
    fun `an edit is reported as the file with its revision and no deletion`() = runTest {
        val device = drive.provider()
        device.list()
        val base = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val cursor = device.list().cursor!!
        val edited = written(device.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = base))
        val changes = device.changesSince(cursor)
        assertEquals(expected = listOf("song.cho" to edited), actual = changes.files.map { it.name to it.revision })
        assertTrue(changes.deletedFiles.isEmpty())
    }

    @Test
    fun `another device’s edit is reported to a reader as the file with its revision and no deletion`() = runTest {
        val writer = drive.provider().also { it.list() }
        val base = written(writer.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val reader = drive.provider()
        val cursor = reader.list().cursor!!
        val edited = written(writer.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = base))
        val changes = reader.changesSince(cursor)
        assertEquals(expected = listOf("song.cho" to edited), actual = changes.files.map { it.name to it.revision })
        assertTrue(changes.deletedFiles.isEmpty())
    }

    @Test
    fun `two devices making one name at once are reported by the name each wrote and then by the number the listing gives`() = runTest {
        val reader = drive.provider()
        val cursor = reader.list().cursor!!
        val (one, other) = List(2) { drive.provider().also { it.list() } }
        val first = written(one.upload(SONGS, "song.cho", "first".encodeToByteArray(), expectedRevision = null))
        val second = written(other.upload(SONGS, "song.cho", "second".encodeToByteArray(), expectedRevision = null))
        val made = reader.changesSince(cursor)
        // Revisions no index holds, so the watcher runs the engine, whose listing numbers the later one.
        assertEquals(expected = setOf("song.cho" to first, "song.cho" to second), actual = made.files.map { it.name to it.revision }.toSet())
        assertTrue(made.deletedFiles.isEmpty())
        val listing = reader.list()
        assertEquals(expected = setOf("song.cho" to first, "song (2).cho" to second), actual = listing.files.map { it.name to it.revision }.toSet())
        // The repair is a rename, which keeps the revision the run then holds in its index: nothing for the watcher.
        val renamed = reader.changesSince(listing.cursor!!)
        assertEquals(expected = listOf("song (2).cho" to second), actual = renamed.files.map { it.name to it.revision })
        assertTrue(renamed.deletedFiles.isEmpty())
    }

    @Test
    fun `a deletion is reported by name and a shared copy never`() = runTest {
        val device = drive.provider()
        device.list()
        val song = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val copy = written(device.uploadSharedFile("share1", "zip".encodeToByteArray(), expectedRevision = null))
        val cursor = device.list().cursor!!
        device.delete(listOf(RemoteDeletion(SONGS, "song.cho", song)))
        device.uploadSharedFile("share1", "zip2".encodeToByteArray(), expectedRevision = copy)
        device.deleteSharedFile("share1", linkParts = emptyList())
        val changes = device.changesSince(cursor)
        assertEquals(expected = listOf(RemoteChanges.DeletedFile(SONGS, "song.cho")), actual = changes.deletedFiles)
        assertTrue(changes.files.isEmpty())
    }

    @Test
    fun `a folder document is reported by its name`() = runTest {
        val device = drive.provider()
        val cursor = device.list().cursor!!
        device.uploadDocument("shared-links.json", "{}".encodeToByteArray(), expectedRevision = null)
        assertEquals(expected = setOf("shared-links.json"), actual = device.changesSince(cursor).documents)
    }

    @Test
    fun `a file no listing knew deleted for good is no change`() = runTest {
        val device = drive.provider()
        val cursor = device.list().cursor!!
        val stranger = drive.create(name = "x.cho", parentId = null, bytes = "x".encodeToByteArray())!!
        drive.delete(stranger.id)
        assertTrue(device.changesSince(cursor).isEmpty())
    }

    @Test
    fun `a replaced version Drive purges from the trash is no deletion`() = runTest {
        val device = drive.provider().also { it.list() }
        val base = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        device.list()
        written(device.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = base))
        val cursor = device.list().cursor!!
        drive.emptyTrash()
        assertTrue(device.changesSince(cursor).isEmpty())
    }

    @Test
    fun `a shared copy another device made and stopped is no change`() = runTest {
        val device = drive.provider()
        val cursor = device.list().cursor!!
        val other = drive.provider().also { it.list() }
        written(other.uploadSharedFile("share1", "zip".encodeToByteArray(), expectedRevision = null))
        other.deleteSharedFile("share1", linkParts = emptyList())
        assertTrue(device.changesSince(cursor).isEmpty())
    }

    @Test
    fun `a listed song deleted for good in Drive is reported deleted`() = runTest {
        val device = drive.provider().also { it.list() }
        val song = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val cursor = device.list().cursor!!
        drive.delete(DriveRevision.idOf(song))
        assertEquals(expected = listOf(RemoteChanges.DeletedFile(SONGS, "song.cho")), actual = device.changesSince(cursor).deletedFiles)
    }

    @Test
    fun `a library folder taken back out of the trash after a listing made a new one is reported`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val library = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        drive.update(library.id, trashed = true)
        val cursor = device.list().cursor!!
        drive.update(library.id, trashed = false)
        assertTrue(device.awaitChanges(cursor))
        assertTrue(device.changesSince(cursor).documents.isNotEmpty())
    }

    @Test
    fun `waiting for a change gives up after four quiet minutes`() = runTest {
        val device = drive.provider()
        val cursor = device.list().cursor!!
        val start = currentTime
        assertFalse(device.awaitChanges(cursor))
        assertEquals(expected = 4.minutes.inWholeMilliseconds, actual = currentTime - start)
    }

    @Test
    fun `waiting answers at another device’s change and gives up after a few quiet minutes`() = runTest {
        val device = drive.provider()
        val cursor = device.list().cursor!!
        assertFalse(device.awaitChanges(cursor))
        val other = drive.provider().also { it.list() }
        written(other.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        assertTrue(device.awaitChanges(cursor))
    }

    @Test
    fun `a cursor Drive no longer takes is answered as a change`() = runTest {
        assertTrue(drive.provider().also { it.list() }.awaitChanges("999999"))
    }

    private fun RemoteChanges.isEmpty() = files.isEmpty() && deletedFiles.isEmpty() && documents.isEmpty()

    private companion object {
        val SONGS = LibraryCollections.SONGS
    }
}
