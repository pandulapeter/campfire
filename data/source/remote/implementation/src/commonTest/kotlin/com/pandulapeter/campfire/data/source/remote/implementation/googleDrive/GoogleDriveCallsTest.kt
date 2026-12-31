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
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncDocumentTooLargeException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.source.remote.api.sync.model.SharedLinkResult
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveError
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.StaleTrash
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** Downloads, deletions, the questions asked by id, folder documents, and shared copies, each with Drive moving under it. */
class GoogleDriveCallsTest {

    private val drive = FakeDrive()

    @Test
    fun `a download of a listed file is one request`() = runTest {
        val writer = drive.provider().also { it.list() }
        written(writer.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val reader = drive.provider().also { it.list() }
        val before = drive.requests.size
        assertEquals(expected = "v1", actual = reader.download(SONGS, "song.cho", maxSize = 100).bytes.decodeToString())
        assertEquals(expected = 1, actual = drive.requests.size - before)
    }

    @Test
    fun `a download of a version replaced since the listing answers the version listed with its revision`() = runTest {
        val reader = drive.provider().also { it.list() }
        val writer = drive.provider().also { it.list() }
        val base = written(writer.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        reader.list()
        written(writer.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = base))
        val downloaded = reader.download(SONGS, "song.cho", maxSize = 100)
        assertEquals(expected = "v1" to base, actual = downloaded.bytes.decodeToString() to downloaded.revision)
    }

    @Test
    fun `a download of a version replaced since the listing whose content is not found fetches the replacement and its revision`() = runTest {
        val reader = drive.provider().also { it.list() }
        val writer = drive.provider().also { it.list() }
        val base = written(writer.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        reader.list()
        val edited = written(writer.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = base))
        drive.answerInstead = { request -> FakeDriveError(404, "notFound").takeIf { request.parameters["alt"] == "media" && request.fileId == DriveRevision.idOf(base) } }
        val downloaded = reader.download(SONGS, "song.cho", maxSize = 100)
        assertEquals(expected = "v2", actual = downloaded.bytes.decodeToString())
        assertEquals(expected = edited, actual = downloaded.revision)
    }

    @Test
    fun `a download of a listed file without a checksum is checked against the file read by id`() = runTest {
        val device = drive.provider().also { it.list() }
        val id = DriveRevision.idOf(written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null)))
        drive.withoutChecksum += id
        val reader = drive.provider().also { it.list() }
        drive.update(id, bytes = "v2".encodeToByteArray())
        assertEquals(expected = "v2", actual = reader.download(SONGS, "song.cho", maxSize = 100).bytes.decodeToString())
    }

    @Test
    fun `a download whose file changes between its two requests reads it again`() = runTest {
        val device = drive.provider().also { it.list() }
        val id = DriveRevision.idOf(written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null)))
        var changed = false
        drive.beforeRequest = { request ->
            if (!changed && request.parameters["alt"] == "media") {
                changed = true
                drive.locked { update(id, bytes = "changed in between".encodeToByteArray()) }
            }
        }
        assertEquals(expected = "changed in between", actual = device.download(SONGS, "song.cho", maxSize = 100).bytes.decodeToString())
    }

    @Test
    fun `a download whose version is replaced between its two requests answers the version it read with its revision`() = runTest {
        val reader = drive.provider().also { it.list() }
        val writer = drive.provider().also { it.list() }
        val base = written(writer.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        reader.list()
        writer.list()
        var edited: String? = null
        drive.beforeRequest = { request ->
            if (edited == null && request.parameters["alt"] == "media") {
                drive.beforeRequest = {}
                edited = written(writer.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = base))
            }
        }
        val downloaded = reader.download(SONGS, "song.cho", maxSize = 100)
        assertEquals(expected = "v1" to base, actual = downloaded.bytes.decodeToString() to downloaded.revision)
        assertEquals(expected = listOf("song.cho" to edited), actual = reader.list().files.map { it.name to it.revision })
    }

    @Test
    fun `a file over the limit is refused before its body`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "song.cho", ByteArray(200), expectedRevision = null))
        assertFailsWith<DriveApiException> { device.download(SONGS, "song.cho", maxSize = 100) }
        assertTrue(drive.requests.none { it.parameters["alt"] == "media" })
    }

    @Test
    fun `a deletion trashes the version it knew`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        assertEquals(expected = emptyMap(), actual = device.delete(listOf(RemoteDeletion(SONGS, "song.cho", revision))))
        assertTrue(drive.file(DriveRevision.idOf(revision))!!.trashed)
    }

    @Test
    fun `every file deleted or asked about is counted as it is answered`() = runTest {
        val device = drive.provider().also { it.list() }
        val deletions = (1..3).map { number ->
            val name = "song_$number.cho"
            RemoteDeletion(SONGS, name, written(device.upload(SONGS, name, "$number".encodeToByteArray(), expectedRevision = null)))
        }
        val answered = mutableListOf<Int>()
        device.stillHolds(deletions) { answered += it }
        val finished = mutableListOf<Int>()
        device.delete(deletions + RemoteDeletion(SONGS, "never.cho", expectedRevision = null)) { finished += it }
        assertEquals(expected = listOf(1, 1, 1), actual = answered)
        assertEquals(expected = listOf(1, 1, 1, 1), actual = finished)
    }

    @Test
    fun `a deletion of a file changed in place since leaves it and counts as done`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        drive.update(DriveRevision.idOf(revision), bytes = "outside".encodeToByteArray())
        assertEquals(expected = emptyMap(), actual = device.delete(listOf(RemoteDeletion(SONGS, "song.cho", revision))))
        assertFalse(drive.file(DriveRevision.idOf(revision))!!.trashed)
    }

    @Test
    fun `a deletion racing another device’s edit leaves the edit standing`() = runTest {
        val deleter = drive.provider().also { it.list() }
        val editor = drive.provider().also { it.list() }
        val base = written(deleter.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        editor.list()
        written(editor.upload(SONGS, "song.cho", "edited".encodeToByteArray(), expectedRevision = base))
        assertEquals(expected = emptyMap(), actual = deleter.delete(listOf(RemoteDeletion(SONGS, "song.cho", base))))
        assertEquals(expected = listOf("song.cho"), actual = drive.provider().list().files.map { it.name })
    }

    @Test
    fun `a deletion of a version another device replaced after a writer outside Campfire changed it leaves it in the trash`() = runTest {
        val deleter = drive.provider().also { it.list() }
        val base = written(deleter.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val id = DriveRevision.idOf(base)
        drive.update(id, bytes = "outside".encodeToByteArray())
        val replacer = drive.provider()
        val changed = replacer.list().files.single().revision
        val replacement = written(replacer.upload(SONGS, "song.cho", "intact".encodeToByteArray(), expectedRevision = changed))
        assertEquals(expected = emptyMap(), actual = deleter.delete(listOf(RemoteDeletion(SONGS, "song.cho", base))))
        assertTrue(drive.file(id)!!.trashed)
        assertEquals(expected = listOf(replacement), actual = drive.provider().list().files.map { it.revision })
    }

    @Test
    fun `a deletion taking back a file changed in place puts it back in the trash when another device replaced it meanwhile`() = runTest {
        val deleter = drive.provider().also { it.list() }
        val base = written(deleter.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val id = DriveRevision.idOf(base)
        var patches = 0
        drive.beforeRequest = { request ->
            if (request.method == "PATCH" && request.fileId == id) {
                when (++patches) {
                    1 -> drive.locked { update(id, bytes = "outside".encodeToByteArray()) }
                    2 -> drive.locked { update(id, trashed = true, appProperties = mapOf("supersededBy" to "replacement")) }
                }
            }
        }
        assertEquals(expected = emptyMap(), actual = deleter.delete(listOf(RemoteDeletion(SONGS, "song.cho", base))))
        drive.beforeRequest = {}
        assertTrue(drive.file(id)!!.trashed)
    }

    @Test
    fun `a deletion of a file already gone is done`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        drive.delete(DriveRevision.idOf(revision))
        assertEquals(expected = emptyMap(), actual = device.delete(listOf(RemoteDeletion(SONGS, "song.cho", revision))))
    }

    @Test
    fun `the folder still holds a file a listing left out and one replaced by an edit but not one deleted`() = runTest {
        val device = drive.provider().also { it.list() }
        val hidden = written(device.upload(SONGS, "hidden.cho", "h".encodeToByteArray(), expectedRevision = null))
        val replaced = written(device.upload(SONGS, "edited.cho", "1".encodeToByteArray(), expectedRevision = null))
        val edited = written(device.upload(SONGS, "edited.cho", "2".encodeToByteArray(), expectedRevision = replaced))
        val deleted = written(device.upload(SONGS, "deleted.cho", "d".encodeToByteArray(), expectedRevision = null))
        drive.update(DriveRevision.idOf(deleted), trashed = true)
        drive.hiddenFromListings += DriveRevision.idOf(hidden)
        val asked = listOf(RemoteDeletion(SONGS, "hidden.cho", hidden), RemoteDeletion(SONGS, "edited.cho", replaced), RemoteDeletion(SONGS, "deleted.cho", deleted))
        assertEquals(expected = mapOf(asked[0] to hidden, asked[1] to edited), actual = drive.provider().stillHolds(asked))
    }

    @Test
    fun `the folder still holds a version two edits have replaced since`() = runTest {
        val asker = drive.provider().also { it.list() }
        val editor = drive.provider().also { it.list() }
        val first = written(asker.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        editor.list()
        val second = written(editor.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = first))
        written(editor.upload(SONGS, "song.cho", "v3".encodeToByteArray(), expectedRevision = second))
        val asked = listOf(RemoteDeletion(SONGS, "song.cho", first))
        assertEquals(expected = asked.toSet(), actual = asker.stillHolds(asked).keys)
        editor.list()
        editor.delete(listOf(RemoteDeletion(SONGS, "song.cho", editor.list().files.single().revision)))
        assertEquals(expected = emptyMap(), actual = asker.stillHolds(asked))
    }

    @Test
    fun `the folder still holds a file in a folder of its collection this device never found`() = runTest {
        val asker = drive.provider().also { it.list() }
        drive.missedBySearch += drive.allFiles().map { it.id }
        val other = drive.provider().also { it.list() }
        val song = written(other.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val folder = drive.file(DriveRevision.idOf(song))!!.parents.single()
        val asked = listOf(RemoteDeletion(SONGS, "song.cho", song))
        assertEquals(expected = asked.toSet(), actual = asker.stillHolds(asked).keys)
        drive.update(folder, trashed = true)
        drive.update(DriveRevision.idOf(song), trashed = false)
        assertEquals(expected = emptyMap(), actual = asker.stillHolds(asked))
    }

    @Test
    fun `a file numbered aside as a conflict copy is no longer held under the name it was written under`() = runTest {
        val first = drive.provider().also { it.list() }
        val second = drive.provider().also { it.list() }
        written(first.upload(SONGS, "song.cho", "first".encodeToByteArray(), expectedRevision = null))
        val later = written(second.upload(SONGS, "song.cho", "second".encodeToByteArray(), expectedRevision = null))
        assertEquals(expected = setOf("song.cho", "song (2).cho"), actual = second.list().files.map { it.name }.toSet())
        assertEquals(expected = emptyMap(), actual = second.stillHolds(listOf(RemoteDeletion(SONGS, "song.cho", later))))
        assertEquals(
            expected = mapOf(RemoteDeletion(SONGS, "song (2).cho", later) to later),
            actual = second.stillHolds(listOf(RemoteDeletion(SONGS, "song (2).cho", later))),
        )
    }

    @Test
    fun `a restored file comes back as a revision no device knew`() = runTest {
        val device = drive.provider().also { it.list() }
        val deleted = written(device.upload(FILES, "ab.jpg", "picture".encodeToByteArray(), expectedRevision = null))
        device.delete(listOf(RemoteDeletion(FILES, "ab.jpg", deleted)))
        val other = drive.provider().also { it.list() }
        assertTrue(other.restoreDeleted(FILES, "ab.jpg"))
        val restored = other.list().files.single()
        assertNotEquals(illegal = deleted, actual = restored.revision)
        assertEquals(expected = "picture", actual = other.download(FILES, "ab.jpg", maxSize = 100).bytes.decodeToString())
    }

    @Test
    fun `a restore brings back the file a device deleted rather than a newer duplicate trashed as damaged`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(device.upload(FILES, "ab.jpg", "picture".encodeToByteArray(), expectedRevision = null))
        val folder = drive.file(DriveRevision.idOf(revision))!!.parents.single()
        device.delete(listOf(RemoteDeletion(FILES, "ab.jpg", revision)))
        val damaged = drive.create(name = "ab.jpg", parentId = folder, bytes = "damaged".encodeToByteArray())!!
        drive.update(damaged.id, trashed = true, appProperties = mapOf("supersededBy" to DriveRevision.idOf(revision)))
        assertTrue(device.restoreDeleted(FILES, "ab.jpg"))
        assertEquals(expected = "picture", actual = drive.provider().also { it.list() }.download(FILES, "ab.jpg", maxSize = 100).bytes.decodeToString())
    }

    @Test
    fun `a restore of a song edited twice before its deletion brings back its last version`() = runTest {
        val device = drive.provider().also { it.list() }
        val first = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val second = written(device.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = first))
        val third = written(device.upload(SONGS, "song.cho", "v3".encodeToByteArray(), expectedRevision = second))
        device.delete(listOf(RemoteDeletion(SONGS, "song.cho", third)))
        val other = drive.provider().also { it.list() }
        assertTrue(other.restoreDeleted(SONGS, "song.cho"))
        assertEquals(expected = "v3", actual = other.also { it.list() }.download(SONGS, "song.cho", maxSize = 100).bytes.decodeToString())
    }

    @Test
    fun `a restore of a song deleted twice brings back the later one`() = runTest {
        val device = drive.provider().also { it.list() }
        val first = written(device.upload(SONGS, "song.cho", "first".encodeToByteArray(), expectedRevision = null))
        device.delete(listOf(RemoteDeletion(SONGS, "song.cho", first)))
        device.list()
        val second = written(device.upload(SONGS, "song.cho", "second".encodeToByteArray(), expectedRevision = null))
        device.delete(listOf(RemoteDeletion(SONGS, "song.cho", second)))
        val other = drive.provider().also { it.list() }
        assertTrue(other.restoreDeleted(SONGS, "song.cho"))
        assertEquals(expected = listOf("second"), actual = other.list().files.map { other.download(SONGS, it.name, maxSize = 100).bytes.decodeToString() })
    }

    @Test
    fun `a restored file keeps the spelling it was deleted under`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(device.upload(FILES, "AB.jpg", "picture".encodeToByteArray(), expectedRevision = null))
        device.delete(listOf(RemoteDeletion(FILES, "AB.jpg", revision)))
        assertTrue(device.restoreDeleted(FILES, "ab.jpg"))
        assertEquals(expected = listOf("AB.jpg"), actual = drive.provider().list().files.map { it.name })
    }

    @Test
    fun `a deleted file is brought back from the trash`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(device.upload(FILES, "ab.jpg", "picture".encodeToByteArray(), expectedRevision = null))
        device.delete(listOf(RemoteDeletion(FILES, "ab.jpg", revision)))
        val other = drive.provider().also { it.list() }
        assertTrue(other.restoreDeleted(FILES, "ab.jpg"))
        assertEquals(expected = listOf("ab.jpg"), actual = other.list().files.map { it.name })
        assertFalse(other.restoreDeleted(FILES, "never.jpg"))
    }

    @Test
    fun `of two devices writing a folder document at once the later one withdraws and answers a conflict`() = runTest {
        val late = drive.provider().also { it.list() }
        val early = drive.provider().also { it.list() }
        var raced = false
        drive.beforeRequest = { request ->
            if (!raced && request.path.startsWith("/upload")) {
                raced = true
                written(early.uploadDocument("shared-links.json", "early".encodeToByteArray(), expectedRevision = null))
            }
        }
        assertEquals(expected = RemoteWriteResult.Conflict, actual = late.uploadDocument("shared-links.json", "late".encodeToByteArray(), expectedRevision = null))
        drive.beforeRequest = {}
        assertEquals(expected = listOf("early"), actual = drive.allFiles().filter { !it.trashed && !it.isFolder }.map { it.bytes!!.decodeToString() })
        assertEquals(expected = "early", actual = late.downloadDocument("shared-links.json")!!.bytes.decodeToString())
    }

    @Test
    fun `a folder document written again after a lost race stands while listings still show the version withdrawn`() = runTest {
        val late = drive.provider().also { it.list() }
        val early = drive.provider().also { it.list() }
        var raced = false
        drive.beforeRequest = { request ->
            if (!raced && request.path.startsWith("/upload")) {
                raced = true
                written(early.uploadDocument("shared-links.json", "early".encodeToByteArray(), expectedRevision = null))
            }
        }
        assertEquals(expected = RemoteWriteResult.Conflict, actual = late.uploadDocument("shared-links.json", "late".encodeToByteArray(), expectedRevision = null))
        drive.beforeRequest = {}
        drive.trashListingLag = 20
        drive.staleTrashShows = StaleTrash.BEFORE_TRASH
        val standing = late.downloadDocument("shared-links.json")!!
        written(late.uploadDocument("shared-links.json", "late again".encodeToByteArray(), expectedRevision = standing.revision))
        assertEquals(expected = "late again", actual = late.downloadDocument("shared-links.json")?.bytes?.decodeToString())
        assertEquals(expected = "late again", actual = drive.provider().downloadDocument("shared-links.json")?.bytes?.decodeToString())
        assertEquals(expected = listOf("late again"), actual = drive.allFiles().filter { !it.trashed && !it.isFolder }.map { it.bytes!!.decodeToString() })
    }

    @Test
    fun `a folder document is listed by its revision and read again by it`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(device.uploadDocument("preferences.json", "{}".encodeToByteArray(), expectedRevision = null))
        val other = drive.provider()
        assertEquals(expected = mapOf("preferences.json" to revision), actual = other.list().documentRevisions)
        assertEquals(expected = revision, actual = other.downloadDocument("preferences.json")!!.revision)
        assertNull(other.downloadDocument("library-moved.json"))
    }

    @Test
    fun `a folder document another device edited six times since this device listed is read in its last version`() = runTest {
        val reader = drive.provider().also { it.list() }
        val writer = drive.provider().also { it.list() }
        var revision = written(writer.uploadDocument("shared-links.json", "0".encodeToByteArray(), expectedRevision = null))
        reader.list()
        repeat(6) { revision = written(writer.uploadDocument("shared-links.json", "${it + 1}".encodeToByteArray(), expectedRevision = revision)) }
        val read = reader.downloadDocument("shared-links.json")
        assertEquals(expected = "6" to revision, actual = read?.bytes?.decodeToString() to read?.revision)
    }

    @Test
    fun `a folder document made since this device listed is read`() = runTest {
        val reader = drive.provider().also { it.list() }
        written(drive.provider().also { it.list() }.uploadDocument("library-moved.json", "moved".encodeToByteArray(), expectedRevision = null))
        assertEquals(expected = "moved", actual = reader.downloadDocument("library-moved.json")?.bytes?.decodeToString())
    }

    @Test
    fun `a folder document over the cap is refused with its revision`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(device.uploadDocument("preferences.json", ByteArray((LibraryCollections.MAX_FOLDER_DOCUMENT_SIZE + 1).toInt()), expectedRevision = null))
        assertEquals(expected = revision, actual = assertFailsWith<SyncDocumentTooLargeException> { drive.provider().also { it.list() }.downloadDocument("preferences.json") }.revision)
    }

    @Test
    fun `a shared copy is updated in place and keeps its id`() = runTest {
        val device = drive.provider().also { it.list() }
        val first = written(device.uploadSharedFile("share1", "zip1".encodeToByteArray(), expectedRevision = null))
        val second = written(device.uploadSharedFile("share1", "zip2".encodeToByteArray(), expectedRevision = first))
        assertEquals(expected = DriveRevision.idOf(first), actual = DriveRevision.idOf(second))
        assertEquals(expected = listOf("share1"), actual = drive.provider().list().sharedFiles.map { it.shareId })
    }

    @Test
    fun `a shared copy that is gone answers a conflict rather than a new file with a dead link`() = runTest {
        val device = drive.provider().also { it.list() }
        val first = written(device.uploadSharedFile("share1", "zip1".encodeToByteArray(), expectedRevision = null))
        device.deleteSharedFile("share1", linkParts = emptyList())
        assertEquals(expected = RemoteWriteResult.Conflict, actual = device.uploadSharedFile("share1", "zip2".encodeToByteArray(), expectedRevision = first))
        assertTrue(drive.allFiles().none { it.name == "share1.zip" })
    }

    @Test
    fun `a link is the copy’s id and a domain refusing public links says so`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(device.uploadSharedFile("share1", "zip".encodeToByteArray(), expectedRevision = null))
        assertEquals(expected = SharedLinkResult.Created(SyncProviderId.GOOGLE_DRIVE, listOf(DriveRevision.idOf(revision))), actual = device.createSharedLink("share1"))
        assertTrue(drive.file(DriveRevision.idOf(revision))!!.isPublic)
        drive.answerInstead = { request -> FakeDriveError(400, "invalidSharingRequest").takeIf { request.path.endsWith("/permissions") } }
        assertEquals(expected = SharedLinkResult.NotPublic, actual = device.createSharedLink("share1"))
    }

    @Test
    fun `a share refused for sharing too often is the network’s to try again`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.uploadSharedFile("share1", "zip".encodeToByteArray(), expectedRevision = null))
        drive.answerInstead = { request -> FakeDriveError(403, "sharingRateLimitExceeded").takeIf { request.path.endsWith("/permissions") } }
        assertFailsWith<SyncNetworkException> { device.createSharedLink("share1") }
    }

    @Test
    fun `a copy a listing leaves out is still there when asked about alone`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(device.uploadSharedFile("share1", "zip".encodeToByteArray(), expectedRevision = null))
        drive.hiddenFromListings += DriveRevision.idOf(revision)
        assertTrue(device.hasSharedFile("share1", linkParts = emptyList()))
        device.deleteSharedFile("share1", linkParts = emptyList())
        assertFalse(device.hasSharedFile("share1", linkParts = emptyList()))
    }

    @Test
    fun `a copy another device made that a later listing leaves out is still there when asked about alone`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(drive.provider().also { it.list() }.uploadSharedFile("share1", "zip".encodeToByteArray(), expectedRevision = null))
        device.list()
        drive.hiddenFromListings += DriveRevision.idOf(revision)
        device.list()
        assertTrue(device.hasSharedFile("share1", linkParts = emptyList()))
    }

    @Test
    fun `a copy in another library folder this device has not found is still there when asked by the id its link serves`() = runTest {
        val device = drive.provider().also { it.list() }
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        val revision = written(drive.provider().also { it.list() }.uploadSharedFile("share1", "zip".encodeToByteArray(), expectedRevision = null))
        drive.missedBySearch.clear()
        assertTrue(device.hasSharedFile("share1", linkParts = listOf(DriveRevision.idOf(revision))))
        drive.update(drive.file(DriveRevision.idOf(revision))!!.parents.single(), trashed = true)
        assertFalse(device.hasSharedFile("share1", linkParts = listOf(DriveRevision.idOf(revision))))
    }

    @Test
    fun `stopping a share deletes its copy in another library folder this device has not found`() = runTest {
        val device = drive.provider().also { it.list() }
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        val revision = written(drive.provider().also { it.list() }.uploadSharedFile("share1", "zip".encodeToByteArray(), expectedRevision = null))
        drive.missedBySearch.clear()
        device.deleteSharedFile("share1", linkParts = emptyList())
        assertEquals(expected = null, actual = drive.file(DriveRevision.idOf(revision)))
    }

    @Test
    fun `a copy a fresh process’s listing leaves out is still there when asked by the id its link serves`() = runTest {
        val revision = written(drive.provider().also { it.list() }.uploadSharedFile("share1", "zip".encodeToByteArray(), expectedRevision = null))
        val song = written(drive.provider().also { it.list() }.upload(SONGS, "song.cho", "song".encodeToByteArray(), expectedRevision = null))
        drive.hiddenFromListings += DriveRevision.idOf(revision)
        val fresh = drive.provider().also { it.list() }
        assertFalse(fresh.hasSharedFile("share1", linkParts = emptyList()))
        assertTrue(fresh.hasSharedFile("share1", linkParts = listOf(DriveRevision.idOf(revision))))
        assertFalse(fresh.hasSharedFile("share1", linkParts = listOf(DriveRevision.idOf(song))))
        assertFalse(fresh.hasSharedFile("share1", linkParts = listOf("../x")))
    }

    @Test
    fun `a fresh process whose listing leaves out a copy deletes it by the id its link serves and nothing another id names`() = runTest {
        val revision = written(drive.provider().also { it.list() }.uploadSharedFile("share1", "zip".encodeToByteArray(), expectedRevision = null))
        val song = written(drive.provider().also { it.list() }.upload(SONGS, "song.cho", "song".encodeToByteArray(), expectedRevision = null))
        drive.hiddenFromListings += DriveRevision.idOf(revision)
        val fresh = drive.provider().also { it.list() }
        fresh.deleteSharedFile("share1", linkParts = listOf(DriveRevision.idOf(song)))
        fresh.deleteSharedFile("share1", linkParts = listOf("../x"))
        assertFalse(drive.file(DriveRevision.idOf(song))!!.trashed)
        assertFalse(drive.file(DriveRevision.idOf(revision))!!.trashed)
        fresh.deleteSharedFile("share1", linkParts = listOf(DriveRevision.idOf(revision)))
        assertEquals(expected = null, actual = drive.file(DriveRevision.idOf(revision)))
        assertFalse(drive.file(DriveRevision.idOf(song))!!.trashed)
    }

    @Test
    fun `a folder named like a shared copy is never deleted as one`() = runTest {
        val device = drive.provider().also { it.list() }
        val shared = drive.allFiles().single { it.appProperties["campfire"] == "shared" }
        val folder = drive.create(name = "share1.zip", parentId = shared.id, bytes = null)!!
        device.deleteSharedFile("share1", linkParts = listOf(folder.id))
        assertFalse(drive.file(folder.id)!!.trashed)
    }

    @Test
    fun `a shared copy deleted while it is being updated answers a conflict`() = runTest {
        val device = drive.provider().also { it.list() }
        val revision = written(device.uploadSharedFile("share1", "zip1".encodeToByteArray(), expectedRevision = null))
        drive.beforeRequest = { request -> if (request.path.startsWith("/upload")) drive.locked { delete(DriveRevision.idOf(revision)) } }
        assertEquals(expected = RemoteWriteResult.Conflict, actual = device.uploadSharedFile("share1", "zip2".encodeToByteArray(), expectedRevision = revision))
    }

    @Test
    fun `a share id that is not a plain name is refused before a request`() = runTest {
        val device = drive.provider().also { it.list() }
        val before = drive.requests.size
        assertFailsWith<IllegalArgumentException> { device.uploadSharedFile("../x", "zip".encodeToByteArray(), expectedRevision = null) }
        assertFailsWith<IllegalArgumentException> { device.uploadSharedFile("../x", "zip".encodeToByteArray(), expectedRevision = "id:head") }
        assertFailsWith<IllegalArgumentException> { device.hasSharedFile("../x", linkParts = emptyList()) }
        assertFailsWith<IllegalArgumentException> { device.deleteSharedFile("../x", linkParts = emptyList()) }
        assertEquals(expected = before, actual = drive.requests.size)
    }

    private companion object {
        val SONGS = LibraryCollections.SONGS
        val FILES = LibraryCollections.FILES
    }
}
