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
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveError
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.StaleTrash
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

/** Listing and uploading library files, versions being files. */
class GoogleDriveFilesTest {

    private val drive = FakeDrive()

    @Test
    fun `a first listing makes the library and its folders and lists nothing`() = runTest {
        val listing = drive.provider().list()
        assertTrue(listing.files.isEmpty())
        val folders = drive.allFiles().filter { it.isFolder }.map { it.appProperties["campfire"] }.toSet()
        assertEquals(expected = setOf("library", "songs", "setlists", "styles", "files", "shared"), actual = folders)
    }

    @Test
    fun `a song uploaded by one device is listed and downloaded by another`() = runTest {
        val first = drive.provider()
        first.list()
        val written = assertIs<RemoteWriteResult.Written>(first.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val second = drive.provider()
        val listed = second.list().files.single()
        assertEquals(expected = "song.cho", actual = listed.name)
        assertEquals(expected = written.revision, actual = listed.revision)
        assertEquals(expected = "v1", actual = second.download(SONGS, "song.cho", maxSize = 100).bytes.decodeToString())
    }

    @Test
    fun `an upload whose generated id Drive refuses as spent is made under a fresh one`() = runTest {
        val device = drive.provider().also { it.list() }
        drive.spendGeneratedIds()
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        assertEquals(expected = listOf("song.cho"), actual = drive.provider().list().files.map { it.name })
    }

    @Test
    fun `an edit makes a new file and trashes the old one marked as replaced by it`() = runTest {
        val device = drive.provider()
        device.list()
        val first = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val second = written(device.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = first))
        val old = drive.file(DriveRevision.idOf(first))!!
        val new = drive.file(DriveRevision.idOf(second))!!
        assertTrue(old.trashed)
        assertEquals(expected = new.id, actual = old.appProperties["supersededBy"])
        assertEquals(expected = old.id, actual = new.appProperties["replaces"])
        assertEquals(expected = listOf(second), actual = drive.provider().list().files.map { it.revision })
    }

    @Test
    fun `an upload expecting a version another device replaced is a conflict and writes nothing`() = runTest {
        val first = drive.provider().also { it.list() }
        val second = drive.provider().also { it.list() }
        val base = written(first.upload(SONGS, "song.cho", "base".encodeToByteArray(), expectedRevision = null))
        written(second.upload(SONGS, "song.cho", "theirs".encodeToByteArray(), expectedRevision = base))
        val files = drive.allFiles().size
        assertEquals(expected = RemoteWriteResult.Conflict, actual = first.upload(SONGS, "song.cho", "mine".encodeToByteArray(), expectedRevision = base))
        assertEquals(expected = files, actual = drive.allFiles().size)
    }

    @Test
    fun `an upload expecting a version another device deleted writes it again`() = runTest {
        val device = drive.provider().also { it.list() }
        val base = written(device.upload(SONGS, "song.cho", "base".encodeToByteArray(), expectedRevision = null))
        drive.update(DriveRevision.idOf(base), trashed = true)
        val again = written(device.upload(SONGS, "song.cho", "edited".encodeToByteArray(), expectedRevision = base))
        assertEquals(expected = null, actual = drive.file(DriveRevision.idOf(again))!!.appProperties["replaces"])
        assertEquals(expected = listOf("edited"), actual = liveSongs())
    }

    @Test
    fun `an upload expecting a version renamed since is a conflict and writes nothing`() = runTest {
        val device = drive.provider().also { it.list() }
        val base = written(device.upload(SONGS, "song.cho", "base".encodeToByteArray(), expectedRevision = null))
        drive.update(DriveRevision.idOf(base), name = "renamed.cho")
        val files = drive.allFiles().size
        assertEquals(expected = RemoteWriteResult.Conflict, actual = device.upload(SONGS, "song.cho", "mine".encodeToByteArray(), expectedRevision = base))
        assertEquals(expected = files, actual = drive.allFiles().size)
    }

    @Test
    fun `an upload expecting a version whose content moved just before it is a conflict and writes nothing`() = runTest {
        val device = drive.provider().also { it.list() }
        val base = written(device.upload(SONGS, "song.cho", "base".encodeToByteArray(), expectedRevision = null))
        val id = DriveRevision.idOf(base)
        drive.beforeRequest = { request ->
            if (request.method == "GET" && request.fileId == id) {
                drive.beforeRequest = {}
                drive.locked { update(id, bytes = "outside".encodeToByteArray()) }
            }
        }
        val files = drive.allFiles().size
        assertEquals(expected = RemoteWriteResult.Conflict, actual = device.upload(SONGS, "song.cho", "mine".encodeToByteArray(), expectedRevision = base))
        assertEquals(expected = files, actual = drive.allFiles().size)
        assertEquals(expected = listOf("outside"), actual = liveSongs())
    }

    @Test
    fun `an upload expecting a version deleted for good writes it again`() = runTest {
        val device = drive.provider().also { it.list() }
        val base = written(device.upload(SONGS, "song.cho", "base".encodeToByteArray(), expectedRevision = null))
        drive.delete(DriveRevision.idOf(base))
        val again = written(device.upload(SONGS, "song.cho", "edited".encodeToByteArray(), expectedRevision = base))
        assertEquals(expected = null, actual = drive.file(DriveRevision.idOf(again))!!.appProperties["replaces"])
        assertEquals(expected = listOf("edited"), actual = liveSongs())
    }

    @Test
    fun `an upload expecting a version deleted since whose name another file now holds is a conflict`() = runTest {
        val editor = drive.provider().also { it.list() }
        val other = drive.provider().also { it.list() }
        val base = written(editor.upload(SONGS, "song.cho", "base".encodeToByteArray(), expectedRevision = null))
        other.list()
        other.delete(listOf(RemoteDeletion(SONGS, "song.cho", base)))
        written(other.upload(SONGS, "song.cho", "new".encodeToByteArray(), expectedRevision = null))
        editor.list()
        assertEquals(expected = RemoteWriteResult.Conflict, actual = editor.upload(SONGS, "song.cho", "edited".encodeToByteArray(), expectedRevision = base))
        assertEquals(expected = listOf("new"), actual = liveSongs())
    }

    @Test
    fun `an upload expecting no file while one holds the name is a conflict`() = runTest {
        val first = drive.provider().also { it.list() }
        val second = drive.provider().also { it.list() }
        written(first.upload(SONGS, "song.cho", "a".encodeToByteArray(), expectedRevision = null))
        second.list()
        assertEquals(expected = RemoteWriteResult.Conflict, actual = second.upload(SONGS, "Song.cho", "b".encodeToByteArray(), expectedRevision = null))
    }

    @Test
    fun `an edit asked for under another spelling of the name keeps the spelling the file has`() = runTest {
        val device = drive.provider().also { it.list() }
        val base = written(device.upload(SONGS, "Song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        written(device.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = base))
        assertEquals(expected = listOf("Song.cho"), actual = drive.provider().list().files.map { it.name })
    }

    @Test
    fun `a folder document whose write landed and whose look again failed is a write of unknown outcome`() = runTest {
        val device = drive.provider().also { it.list() }
        var uploaded = false
        drive.answerInstead = { request ->
            if (request.path.startsWith("/upload")) uploaded = true
            FakeDriveError(403, "insufficientFilePermissions").takeIf { uploaded && request.parameters["q"] != null }
        }
        assertFailsWith<SyncNetworkException> { device.uploadDocument("preferences.json", "{}".encodeToByteArray(), expectedRevision = null) }
        drive.answerInstead = { null }
        assertEquals(expected = listOf("{}"), actual = liveSongs())
    }

    @Test
    fun `an edit stopped before the old version was trashed is finished by the next listing`() = runTest {
        val device = drive.provider().also { it.list() }
        val base = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        drive.answerInstead = { request -> FakeDriveError(403, "insufficientFilePermissions").takeIf { request.method == "PATCH" && request.fileId == DriveRevision.idOf(base) } }
        val edited = written(device.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = base))
        drive.answerInstead = { null }
        assertEquals(expected = listOf(edited), actual = drive.provider().list().files.map { it.revision })
        assertTrue(drive.file(DriveRevision.idOf(base))!!.trashed)
    }

    @Test
    fun `a file too large for one request is uploaded in a session and listed with its revision`() = runTest {
        val device = drive.provider().also { it.list() }
        val bytes = ByteArray(6_000_000) { it.toByte() }
        val revision = written(device.upload(FILES, "ab.pdf", bytes, expectedRevision = null))
        val listed = drive.provider().list().files.single()
        assertEquals(expected = revision to device.contentHashOf(bytes), actual = listed.revision to listed.contentHash)
    }

    @Test
    fun `a shared copy too large for one request is updated in place in a session`() = runTest {
        val device = drive.provider().also { it.list() }
        val first = written(device.uploadSharedFile("share1", "zip".encodeToByteArray(), expectedRevision = null))
        val bytes = ByteArray(6_000_000) { it.toByte() }
        val second = written(device.uploadSharedFile("share1", bytes, expectedRevision = first))
        assertEquals(expected = DriveRevision.idOf(first), actual = DriveRevision.idOf(second))
        assertEquals(expected = listOf(second), actual = drive.provider().list().sharedFiles.map { it.revision })
        assertTrue(drive.file(DriveRevision.idOf(second))!!.bytes!!.contentEquals(bytes))
    }

    @Test
    fun `a create whose answer was lost and was sent again makes one file`() = runTest {
        val device = drive.provider().also { it.list() }
        var lost = false
        drive.landsThenTimesOut = { request -> request.path.startsWith("/upload") && !lost.also { lost = true } }
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        assertEquals(expected = listOf("v1"), actual = liveSongs())
    }

    @Test
    fun `two devices editing one song at once keep both versions and number the later`() = runTest {
        val first = drive.provider().also { it.list() }
        val base = written(first.upload(SONGS, "song.cho", "base".encodeToByteArray(), expectedRevision = null))
        val second = drive.provider().also { it.list() }
        // The second device checks the version before the first one trashes it, as two devices writing at the same moment do.
        var raced = false
        drive.beforeRequest = { request ->
            if (!raced && request.method == "PATCH" && request.fileId == DriveRevision.idOf(base)) {
                raced = true
                written(second.upload(SONGS, "song.cho", "theirs".encodeToByteArray(), expectedRevision = base))
            }
        }
        written(first.upload(SONGS, "song.cho", "mine".encodeToByteArray(), expectedRevision = base))
        drive.beforeRequest = {}
        val listing = drive.provider().list().files.associate { it.name to it.revision }
        assertEquals(expected = setOf("song.cho", "song (2).cho"), actual = listing.keys)
        assertEquals(expected = setOf("mine", "theirs"), actual = liveSongs().toSet())
    }

    @Test
    fun `a writer outside Campfire changing the old version during an edit leaves both`() = runTest {
        val device = drive.provider().also { it.list() }
        val base = written(device.upload(SONGS, "song.cho", "base".encodeToByteArray(), expectedRevision = null))
        drive.beforeRequest = { request ->
            val id = DriveRevision.idOf(base)
            if (request.method == "PATCH" && request.fileId == id && drive.file(id)!!.bytes!!.decodeToString() == "base") {
                drive.locked { update(id, bytes = "outside".encodeToByteArray()) }
            }
        }
        written(device.upload(SONGS, "song.cho", "mine".encodeToByteArray(), expectedRevision = base))
        drive.beforeRequest = {}
        assertEquals(expected = setOf("outside", "mine"), actual = liveSongs().toSet())
        assertEquals(expected = 2, actual = drive.provider().list().files.size)
        assertEquals(expected = setOf("outside", "mine"), actual = liveSongs().toSet())
    }

    @Test
    fun `a version taken back out of the trash by hand while its replacement stands goes back to the trash`() = runTest {
        val device = drive.provider().also { it.list() }
        val base = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val edited = written(device.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = base))
        drive.update(DriveRevision.idOf(base), trashed = false)
        assertEquals(expected = listOf("song.cho" to edited), actual = drive.provider().list().files.map { it.name to it.revision })
        assertEquals(expected = listOf("v2"), actual = liveSongs())
    }

    @Test
    fun `this device’s own writes are listed while the listing lags behind them`() = runTest {
        val device = drive.provider().also { it.list() }
        val kept = written(device.upload(SONGS, "kept.cho", "k".encodeToByteArray(), expectedRevision = null))
        val gone = written(device.upload(SONGS, "gone.cho", "g".encodeToByteArray(), expectedRevision = null))
        device.list()
        drive.listingLag = 1
        val added = written(device.upload(SONGS, "added.cho", "a".encodeToByteArray(), expectedRevision = null))
        device.delete(listOf(RemoteDeletion(SONGS, "gone.cho", gone)))
        drive.listingLag = 2
        assertEquals(expected = setOf(kept, added), actual = device.list().files.map { it.revision }.toSet())
    }

    @Test
    fun `a listing that still shows a file this device trashed over ten minutes ago lists it`() = runTest {
        val time = TestTimeSource()
        val device = drive.provider(timeSource = time).also { it.list() }
        val gone = written(device.upload(SONGS, "gone.cho", "g".encodeToByteArray(), expectedRevision = null))
        drive.trashListingLag = FakeDrive.MAXIMUM_LAG
        drive.staleTrashShows = StaleTrash.BEFORE_TRASH
        device.delete(listOf(RemoteDeletion(SONGS, "gone.cho", gone)))
        assertEquals(expected = emptyList(), actual = device.list().files.map { it.name })
        // Drive's lag after a trash was measured at 8 s at most: a listing this far behind is past what the overlay answers.
        time += 11.minutes
        assertEquals(expected = listOf("gone.cho"), actual = device.list().files.map { it.name })
    }

    @Test
    fun `a file this device made over ten minutes ago that a lagging listing leaves out is still held when asked by id`() = runTest {
        val time = TestTimeSource()
        val device = drive.provider(timeSource = time).also { it.list() }
        val made = written(device.upload(SONGS, "made.cho", "m".encodeToByteArray(), expectedRevision = null))
        drive.listingLag = 1
        assertEquals(expected = listOf("made.cho"), actual = device.list().files.map { it.name })
        time += 11.minutes
        assertEquals(expected = emptyList(), actual = device.list().files.map { it.name })
        val asked = listOf(RemoteDeletion(SONGS, "made.cho", made))
        assertEquals(expected = asked.associateWith { made }, actual = device.stillHolds(asked))
    }

    @Test
    fun `a version just replaced that a listing still shows trashed is not listed beside its replacement`() = runTest {
        assertEditListedOnceWhileTrashLags(StaleTrash.CURRENT)
    }

    @Test
    fun `a version just replaced that a listing still shows as it was is finished as superseded`() = runTest {
        assertEditListedOnceWhileTrashLags(StaleTrash.BEFORE_TRASH)
        assertTrue(drive.allFiles().filter { it.trashed && !it.isFolder }.all { it.appProperties["supersededBy"] != null })
    }

    /** Another device edits a song and a folder document, and a device that never listed them reads the folder at once. */
    private suspend fun assertEditListedOnceWhileTrashLags(shows: StaleTrash) {
        val writer = drive.provider().also { it.list() }
        val song = written(writer.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val document = written(writer.uploadDocument("preferences.json", "d1".encodeToByteArray(), expectedRevision = null))
        drive.trashListingLag = 10
        drive.staleTrashShows = shows
        val editedSong = written(writer.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = song))
        val editedDocument = written(writer.uploadDocument("preferences.json", "d2".encodeToByteArray(), expectedRevision = document))
        val listing = drive.provider().list()
        assertEquals(expected = listOf("song.cho" to editedSong), actual = listing.files.map { it.name to it.revision })
        assertEquals(expected = mapOf("preferences.json" to editedDocument), actual = listing.documentRevisions)
        assertEquals(expected = setOf("song.cho" to "v2", "preferences.json" to "d2"), actual = drive.allFiles().filter { !it.trashed && !it.isFolder }.map { it.name to it.bytes!!.decodeToString() }.toSet())
    }

    @Test
    fun `a file deleted moments ago that a listing still shows as it was takes no name from the file written since`() = runTest {
        val writer = drive.provider().also { it.list() }
        val deleted = written(writer.upload(SONGS, "song.cho", "deleted".encodeToByteArray(), expectedRevision = null))
        writer.delete(listOf(RemoteDeletion(SONGS, "song.cho", deleted)))
        val standing = written(writer.upload(SONGS, "Song.cho", "standing".encodeToByteArray(), expectedRevision = null))
        drive.trashListingLag = 10
        drive.staleTrashShows = StaleTrash.BEFORE_TRASH
        assertEquals(expected = listOf("Song.cho" to standing), actual = drive.provider().list().files.map { it.name to it.revision })
        assertEquals(expected = "Song.cho", actual = drive.file(DriveRevision.idOf(standing))!!.name)
    }

    @Test
    fun `a listing Drive says is incomplete fails rather than leaving files out`() = runTest {
        val device = drive.provider().also { it.list() }
        drive.isListingIncomplete = true
        assertFailsWith<SyncNetworkException> { device.list() }
    }

    @Test
    fun `a name holding an apostrophe never reaches a query`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "don't stop.cho", "x".encodeToByteArray(), expectedRevision = null))
        assertEquals(expected = listOf("don't stop.cho"), actual = drive.provider().list().files.map { it.name })
        assertTrue(drive.requests.none { it.parameters["q"].orEmpty().contains("don") })
    }

    @Test
    fun `the listing’s hash is the hash the provider computes for the same bytes`() = runTest {
        val device = drive.provider().also { it.list() }
        val bytes = "song".encodeToByteArray()
        written(device.upload(SONGS, "song.cho", bytes, expectedRevision = null))
        assertEquals(expected = device.contentHashOf(bytes), actual = device.list().files.single().contentHash)
        assertNotEquals<String?>(illegal = null, actual = device.contentHashOf(bytes))
    }

    private fun liveSongs() = drive.allFiles().filter { !it.trashed && !it.isFolder }.map { it.bytes!!.decodeToString() }

    private companion object {
        val SONGS = LibraryCollections.SONGS
        val FILES = LibraryCollections.FILES
    }
}

internal fun written(result: RemoteWriteResult) = assertIs<RemoteWriteResult.Written>(result).revision
