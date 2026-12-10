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
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveCredentials
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield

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
    fun `a collection folder moved out of the library is read by a new device and moved back`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val library = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        val songs = drive.allFiles().single { it.appProperties["campfire"] == "songs" }
        drive.update(songs.id, addParents = listOf("elsewhere"))
        assertEquals(expected = listOf("song.cho"), actual = drive.provider().list().files.map { it.name })
        device.list()
        assertEquals(expected = listOf(library.id), actual = drive.file(songs.id)!!.parents)
        assertEquals(expected = listOf(songs.id), actual = drive.allFiles().filter { it.appProperties["campfire"] == "songs" }.map { it.id })
    }

    @Test
    fun `a collection folder moved out of the library by a device that knows it is moved back`() = runTest {
        val device = drive.provider().also { it.list() }
        val library = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        val songs = drive.allFiles().single { it.appProperties["campfire"] == "songs" }
        drive.update(songs.id, addParents = listOf("elsewhere"))
        device.list()
        assertEquals(expected = listOf(library.id), actual = drive.file(songs.id)!!.parents)
    }

    @Test
    fun `folders the search misses are found by the ids stored with the credentials`() = runTest {
        val storage = FakeDriveCredentials()
        written(drive.provider(storage).also { it.list() }.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        assertEquals(expected = listOf("song.cho"), actual = drive.provider(storage).list().files.map { it.name })
        assertEquals(expected = 6, actual = drive.allFiles().count { it.isFolder })
    }

    @Test
    fun `a listing of an unchanged library asks for the library by id and each folder’s files once`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        device.list()
        val before = drive.requests.size
        assertEquals(expected = listOf("song.cho"), actual = device.list().files.map { it.name })
        // The change feed's cursor, the library by id, the search by its mark, its children, and each of its five folders'.
        assertEquals(expected = 9, actual = drive.requests.size - before)
    }

    @Test
    fun `one device listing twice at once on an empty Drive makes its folders once`() = runTest {
        drive.beforeRequest = { yield() }
        val device = drive.provider()
        coroutineScope { repeat(2) { launch { device.list() } } }
        assertEquals(expected = 6, actual = drive.allFiles().count { it.isFolder })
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
    fun `an empty duplicate folder is kept while nothing in the library is a day newer than it`() = runTest {
        val (first, duplicates) = duplicateLibrary()
        drive.elapsed = 23.hours
        written(first.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        repeat(2) { drive.provider().list() }
        assertTrue(duplicates.none { drive.file(it)!!.trashed })
    }

    @Test
    fun `empty duplicate folders are trashed once something in the library is a day newer than them`() = runTest {
        val (first, duplicates) = duplicateLibrary()
        drive.elapsed = 25.hours
        written(first.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        repeat(2) { drive.provider().list() }
        assertTrue(duplicates.all { drive.file(it)!!.trashed })
        assertEquals(expected = listOf("song.cho"), actual = drive.provider().list().files.map { it.name })
    }

    @Test
    fun `a file another device makes in an empty duplicate just before its trash keeps the duplicate`() = runTest {
        val (first, duplicates) = duplicateLibrary()
        val duplicateSongs = duplicates.single { drive.file(it)!!.appProperties["campfire"] == "songs" }
        drive.elapsed = 25.hours
        written(first.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        var listed = false
        var made = false
        drive.beforeRequest = { request ->
            val isListing = request.parameters["q"] == "'$duplicateSongs' in parents and trashed = false"
            if (!made && listed && (isListing || request.fileId == duplicateSongs)) {
                made = true
                drive.locked { create(name = "late.cho", parentId = duplicateSongs, bytes = "late".encodeToByteArray()) }
            }
            if (isListing) listed = true
        }
        drive.provider().list()
        drive.beforeRequest = {}
        assertTrue(made)
        assertFalse(drive.file(duplicateSongs)!!.trashed)
        assertEquals(expected = setOf("song.cho", "late.cho"), actual = drive.provider().list().files.map { it.name }.toSet())
    }

    @Test
    fun `a collection folder left in a duplicate library is moved into the one written into`() = runTest {
        val kept = drive.create(name = "Campfire", parentId = null, bytes = null, appProperties = mapOf("campfire" to "library"))!!
        val duplicate = drive.create(name = "Campfire", parentId = null, bytes = null, appProperties = mapOf("campfire" to "library"))!!
        drive.create(name = "songs", parentId = duplicate.id, bytes = null, appProperties = mapOf("campfire" to "songs"))!!
        val device = drive.provider()
        repeat(2) { device.list() }
        assertTrue(drive.allFiles().filter { it.isFolder && !it.trashed && it.id != kept.id && it.id != duplicate.id }.all { it.parents == listOf(kept.id) })
        drive.elapsed = 25.hours
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        device.list()
        assertTrue(drive.file(duplicate.id)!!.trashed)
        assertEquals(expected = listOf("song.cho"), actual = drive.provider().list().files.map { it.name })
    }

    /** A library and a duplicate of each of its folders, made by a device whose search missed the first: the duplicates' ids. */
    private suspend fun duplicateLibrary(): Pair<SyncProvider, Set<String>> {
        val first = drive.provider().also { it.list() }
        val firstFolders = drive.allFiles().map { it.id }.toSet()
        drive.missedBySearch += firstFolders
        drive.provider().list()
        drive.missedBySearch.clear()
        return first to drive.allFiles().map { it.id }.toSet() - firstFolders
    }

    @Test
    fun `a library trashed in Drive is no library and a new one is made`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        drive.update(drive.allFiles().single { it.appProperties["campfire"] == "library" }.id, trashed = true)
        assertTrue(device.list().files.isEmpty())
        assertEquals(expected = 2, actual = drive.allFiles().count { it.appProperties["campfire"] == "library" })
    }

    @Test
    fun `a library made while the old one is in the trash merges into it once restored and goes a day later`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "old.cho", "old".encodeToByteArray(), expectedRevision = null))
        val restored = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        drive.update(restored.id, trashed = true)
        assertTrue(device.list().files.isEmpty())
        assertEquals(expected = 12, actual = drive.allFiles().count { it.isFolder })
        written(device.upload(SONGS, "gap.cho", "gap".encodeToByteArray(), expectedRevision = null))
        drive.update(restored.id, trashed = false)
        repeat(2) { assertEquals(expected = setOf("old.cho", "gap.cho"), actual = device.list().files.map { it.name }.toSet()) }
        assertTrue(drive.allFiles().filter { !it.isFolder }.all { drive.file(it.parents.single())!!.parents == listOf(restored.id) })
        drive.elapsed = 25.hours
        written(device.upload(SONGS, "later.cho", "later".encodeToByteArray(), expectedRevision = null))
        repeat(2) { device.list() }
        assertEquals(expected = 6, actual = drive.allFiles().count { it.isFolder && !it.trashed })
        assertEquals(expected = setOf("old.cho", "gap.cho", "later.cho"), actual = drive.provider().list().files.map { it.name }.toSet())
    }

    @Test
    fun `a restored library keeps what was deleted from it deleted and its current versions under their names`() = runTest {
        val device = drive.provider().also { it.list() }
        val other = drive.provider().also { it.list() }
        val deleted = written(device.upload(SONGS, "deleted.cho", "deleted".encodeToByteArray(), expectedRevision = null))
        val picture = written(device.upload(FILES, "picture.png", "picture".encodeToByteArray(), expectedRevision = null))
        val base = written(device.upload(SONGS, "song.cho", "base".encodeToByteArray(), expectedRevision = null))
        written(device.upload(SONGS, "edited.cho", "first".encodeToByteArray(), expectedRevision = null)).let { first ->
            written(device.upload(SONGS, "edited.cho", "second".encodeToByteArray(), expectedRevision = first))
        }
        device.delete(listOf(RemoteDeletion(SONGS, "deleted.cho", deleted), RemoteDeletion(FILES, "picture.png", picture)))
        // One device deletes the song while another edits it: the edit wins, a new file beside the deleted one.
        other.delete(listOf(RemoteDeletion(SONGS, "song.cho", base)))
        written(device.upload(SONGS, "song.cho", "current".encodeToByteArray(), expectedRevision = base))
        val current = mapOf("song.cho" to "current", "edited.cho" to "second")
        assertEquals(expected = current.keys, actual = device.list().files.map { it.name }.toSet())
        val restored = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        drive.update(restored.id, trashed = true)
        assertTrue(device.list().files.isEmpty())
        current.forEach { (name, bytes) -> written(device.upload(SONGS, name, bytes.encodeToByteArray(), expectedRevision = null)) }
        drive.update(restored.id, trashed = false)
        // A device that wrote none of it, whose overlay cannot hide what Drive brought back.
        val reader = drive.provider()
        repeat(2) {
            assertEquals(expected = current.keys, actual = reader.list().files.map { it.name }.toSet())
            current.forEach { (name, bytes) -> assertEquals(expected = bytes, actual = reader.download(SONGS, name, maxSize = 100).bytes.decodeToString()) }
        }
        assertEquals(expected = current.keys, actual = drive.provider().list().files.map { it.name }.toSet())
    }

    @Test
    fun `a restored library never lists a deleted song whose head is back in the trash while its own repair fails`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "kept.cho", "kept".encodeToByteArray(), expectedRevision = null))
        val first = written(device.upload(SONGS, "song.cho", "first".encodeToByteArray(), expectedRevision = null))
        val head = written(device.upload(SONGS, "song.cho", "second".encodeToByteArray(), expectedRevision = first))
        device.delete(listOf(RemoteDeletion(SONGS, "song.cho", head)))
        val library = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        drive.update(library.id, trashed = true)
        drive.update(library.id, trashed = false)
        // Another device's repair has put the deleted head back already, and every trash this device asks for is refused.
        drive.update(DriveRevision.idOf(head), trashed = true)
        drive.answerInstead = { request -> FakeDriveError(403, "insufficientFilePermissions").takeIf { request.method == "PATCH" } }
        val reader = drive.provider()
        repeat(2) { assertEquals(expected = listOf("kept.cho"), actual = reader.list().files.map { it.name }) }
        drive.answerInstead = { null }
        assertEquals(expected = listOf("kept.cho"), actual = reader.list().files.map { it.name })
        assertTrue(drive.file(DriveRevision.idOf(first))!!.trashed)
    }

    @Test
    fun `devices repairing a restored library at once never list what was deleted from it`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "kept.cho", "kept".encodeToByteArray(), expectedRevision = null))
        val firsts = mutableSetOf<String>()
        val heads = List(8) { index ->
            val name = "song$index.cho"
            val first = written(device.upload(SONGS, name, "first".encodeToByteArray(), expectedRevision = null)).also { firsts += DriveRevision.idOf(it) }
            RemoteDeletion(SONGS, name, written(device.upload(SONGS, name, "second $index".encodeToByteArray(), expectedRevision = first)))
        }
        device.delete(heads)
        val library = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        drive.update(library.id, trashed = true)
        drive.update(library.id, trashed = false)
        drive.trashListingLag = 4
        // The heads go back into the trash, the older versions' trash is refused until the end: each device's second
        // listing finds them live beside heads that its own repair, or another device's, has trashed already.
        drive.answerInstead = { request -> FakeDriveError(403, "insufficientFilePermissions").takeIf { request.method == "PATCH" && request.fileId in firsts } }
        val listings = coroutineScope {
            List(3) { drive.provider() }.map { reader -> async { List(2) { reader.list().files.map { it.name } } } }.awaitAll().flatten()
        }
        listings.forEach { assertEquals(expected = listOf("kept.cho"), actual = it) }
        drive.answerInstead = { null }
        drive.provider().list()
        assertEquals(expected = listOf("kept.cho"), actual = drive.allFiles().filter { !it.trashed && !it.isFolder }.map { it.name })
    }

    @Test
    fun `a library deleted for good while the device that made it is running is made again under a new id`() = runTest {
        val device = drive.provider().also { it.list() }
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val library = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        drive.update(library.id, trashed = true)
        drive.delete(library.id)
        assertTrue(device.list().files.isEmpty())
        written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        assertEquals(expected = listOf("song.cho"), actual = drive.provider().list().files.map { it.name })
        assertEquals(expected = 1, actual = drive.allFiles().count { it.appProperties["campfire"] == "library" })
    }

    @Test
    fun `a library trashed and restored lists the current versions under their names and trashes the versions they replaced again`() = runTest {
        val device = drive.provider().also { it.list() }
        val first = written(device.upload(SONGS, "song.cho", "v1".encodeToByteArray(), expectedRevision = null))
        val second = written(device.upload(SONGS, "song.cho", "v2".encodeToByteArray(), expectedRevision = first))
        written(device.upload(SONGS, "song.cho", "v3".encodeToByteArray(), expectedRevision = second))
        val preferences = written(device.uploadDocument("preferences.json", "p1".encodeToByteArray(), expectedRevision = null))
        written(device.uploadDocument("preferences.json", "p2".encodeToByteArray(), expectedRevision = preferences))
        val library = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        drive.update(library.id, trashed = true)
        drive.update(library.id, trashed = false)
        val other = drive.provider()
        assertEquals(expected = listOf("song.cho"), actual = other.list().files.map { it.name })
        assertEquals(expected = "v3", actual = other.download(SONGS, "song.cho", maxSize = 100).bytes.decodeToString())
        assertEquals(expected = "p2", actual = other.downloadDocument("preferences.json")!!.bytes.decodeToString())
        assertEquals(expected = setOf("v3", "p2"), actual = drive.allFiles().filter { !it.trashed && !it.isFolder }.map { it.bytes!!.decodeToString() }.toSet())
    }

    @Test
    fun `a library restored from the trash keeps its songs beside the current ones - its preferences give way and its shares are merged`() = runTest {
        val device = drive.provider().also { it.list() }
        // Each edited once before the trash: the versions replaced come back with the folder too, and go back to the trash.
        val older = written(device.upload(SONGS, "song.cho", "older".encodeToByteArray(), expectedRevision = null))
        val song = written(device.upload(SONGS, "song.cho", "before".encodeToByteArray(), expectedRevision = older))
        val olderPreferences = written(device.uploadDocument("preferences.json", "older".encodeToByteArray(), expectedRevision = null))
        val preferences = written(device.uploadDocument("preferences.json", "before".encodeToByteArray(), expectedRevision = olderPreferences))
        val olderLinks = written(device.uploadDocument("shared-links.json", "older".encodeToByteArray(), expectedRevision = null))
        written(device.uploadDocument("shared-links.json", "before".encodeToByteArray(), expectedRevision = olderLinks))
        val restored = drive.allFiles().single { it.appProperties["campfire"] == "library" }
        drive.update(restored.id, trashed = true)
        device.list()
        written(device.upload(SONGS, "song.cho", "after".encodeToByteArray(), expectedRevision = song))
        written(device.uploadDocument("preferences.json", "after".encodeToByteArray(), expectedRevision = preferences))
        written(device.uploadDocument("shared-links.json", "after".encodeToByteArray(), expectedRevision = null))
        drive.update(restored.id, trashed = false)
        device.list()
        val other = drive.provider()
        val songs = other.list().files.map { it.name }.toSet()
        assertEquals(expected = setOf("song.cho", "song (2).cho"), actual = songs)
        assertEquals(expected = setOf("before", "after"), actual = songs.map { other.download(SONGS, it, maxSize = 100).bytes.decodeToString() }.toSet())
        other.list()
        mapOf("preferences.json" to "after", "shared-links.json" to "after\nbefore").forEach { (name, expected) ->
            assertEquals(expected = expected, actual = other.downloadDocument(name)!!.bytes.decodeToString())
            val versions = drive.allFiles().filter { it.name == name && !it.trashed }
            assertEquals(expected = listOf(expected), actual = versions.map { it.bytes!!.decodeToString() })
        }
    }

    @Test
    fun `two libraries each with a list of shares keep both lists merged into one - the other version going once that stands`() = runTest {
        val first = drive.provider().also { it.list() }
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        val second = drive.provider().also { it.list() }
        written(first.uploadDocument("shared-links.json", "first".encodeToByteArray(), expectedRevision = null))
        written(first.uploadDocument("preferences.json", "first".encodeToByteArray(), expectedRevision = null))
        written(second.uploadDocument("shared-links.json", "second".encodeToByteArray(), expectedRevision = null))
        written(second.uploadDocument("preferences.json", "second".encodeToByteArray(), expectedRevision = null))
        drive.missedBySearch.clear()
        val third = drive.provider()
        third.list()
        // The merged version is written, and the other one stays live until a listing finds the merge standing.
        assertEquals(expected = 2, actual = drive.allFiles().count { it.name == "shared-links.json" && !it.trashed })
        third.list()
        val lists = drive.allFiles().filter { it.name == "shared-links.json" && !it.trashed }
        assertEquals(expected = listOf("first\nsecond"), actual = lists.map { it.bytes!!.decodeToString() })
        assertEquals(expected = "first\nsecond", actual = drive.provider().downloadDocument("shared-links.json")!!.bytes.decodeToString())
        assertEquals(expected = 1, actual = drive.allFiles().count { it.name == "preferences.json" && !it.trashed })
    }

    @Test
    fun `a list of shares edited on another lineage after a merge is read merged and written onto the kept lineage`() = runTest {
        val first = drive.provider().also { it.list() }
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        val second = drive.provider().also { it.list() }
        written(first.uploadDocument("shared-links.json", "first".encodeToByteArray(), expectedRevision = null))
        val secondList = written(second.uploadDocument("shared-links.json", "second".encodeToByteArray(), expectedRevision = null))
        drive.missedBySearch.clear()
        val third = drive.provider().also { it.list() }
        val merged = drive.allFiles().single { !it.trashed && it.appProperties[DriveRequests.MERGED] != null }
        // A device that has not listed since edits the version it knew, which stays live beside the merge by design.
        written(second.uploadDocument("shared-links.json", "second\nlate".encodeToByteArray(), expectedRevision = secondList))
        assertEquals(expected = 2, actual = drive.allFiles().count { it.name == "shared-links.json" && !it.trashed })

        val read = third.downloadDocument("shared-links.json")!!
        assertEquals(expected = listOf("first", "second", "late"), actual = read.bytes.decodeToString().lines())
        assertEquals(expected = merged.id, actual = DriveRevision.idOf(read.revision))

        val edit = written(third.uploadDocument("shared-links.json", "${read.bytes.decodeToString()}\nmore".encodeToByteArray(), expectedRevision = read.revision))
        assertEquals(expected = merged.id, actual = drive.file(DriveRevision.idOf(edit))!!.appProperties[DriveRequests.REPLACES])
    }

    @Test
    fun `a list of shares replaced since the last look is read merged with a version another library made meanwhile`() = runTest {
        val first = drive.provider().also { it.list() }
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        val second = drive.provider().also { it.list() }
        val firstList = written(first.uploadDocument("shared-links.json", "first".encodeToByteArray(), expectedRevision = null))
        drive.missedBySearch.clear()
        val third = drive.provider().also { it.list() }
        assertEquals(expected = 1, actual = drive.allFiles().count { it.name == "shared-links.json" && !it.trashed })
        val secondList = written(second.uploadDocument("shared-links.json", "second".encodeToByteArray(), expectedRevision = null))
        written(first.uploadDocument("shared-links.json", "first\nmore".encodeToByteArray(), expectedRevision = firstList))

        val read = third.downloadDocument("shared-links.json")!!
        assertEquals(expected = setOf("first", "more", "second"), actual = read.bytes.decodeToString().lines().toSet())
        // Of the two made since the newest library, the older stands: the second library's.
        assertEquals(expected = DriveRevision.idOf(secondList), actual = DriveRevision.idOf(read.revision))
    }

    @Test
    fun `a list of shares a writer outside Campfire changes while a merge replaces it keeps that change`() = runTest {
        val first = drive.provider().also { it.list() }
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        val second = drive.provider().also { it.list() }
        written(first.uploadDocument("shared-links.json", "first".encodeToByteArray(), expectedRevision = null))
        written(second.uploadDocument("shared-links.json", "second".encodeToByteArray(), expectedRevision = null))
        drive.missedBySearch.clear()
        val kept = drive.allFiles().single { it.name == "shared-links.json" && it.bytes!!.decodeToString() == "first" }
        drive.beforeRequest = { request ->
            val isTrashOrMark = request.method == "PATCH" && request.fileId == kept.id && request.parameters["addParents"] == null
            if (isTrashOrMark && drive.file(kept.id)!!.bytes!!.decodeToString() == "first") {
                drive.locked { update(kept.id, bytes = "first\noutside".encodeToByteArray()) }
            }
        }
        val third = drive.provider()
        third.list()
        drive.beforeRequest = {}
        repeat(3) { third.list() }
        val lists = drive.allFiles().filter { it.name == "shared-links.json" && !it.trashed }.map { it.bytes!!.decodeToString().lines().toSet() }
        assertEquals(expected = listOf(setOf("first", "second", "outside")), actual = lists)
    }

    @Test
    fun `a list of shares that holds all the other one does trashes it without writing`() = runTest {
        val first = drive.provider().also { it.list() }
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        val second = drive.provider().also { it.list() }
        written(first.uploadDocument("shared-links.json", "one\ntwo".encodeToByteArray(), expectedRevision = null))
        written(second.uploadDocument("shared-links.json", "two".encodeToByteArray(), expectedRevision = null))
        drive.missedBySearch.clear()
        val writes = drive.allFiles().size
        drive.provider().list()
        assertEquals(expected = writes, actual = drive.allFiles().size)
        assertEquals(expected = listOf("one\ntwo"), actual = drive.allFiles().filter { it.name == "shared-links.json" && !it.trashed }.map { it.bytes!!.decodeToString() })
    }

    private companion object {
        val SONGS = LibraryCollections.SONGS
        val FILES = LibraryCollections.FILES
    }
}
