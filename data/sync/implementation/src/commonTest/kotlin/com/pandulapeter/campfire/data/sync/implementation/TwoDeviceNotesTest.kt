/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.conflictCopyName
import com.pandulapeter.campfire.data.model.notes.NewSongNote
import com.pandulapeter.campfire.data.model.notes.SongNote
import com.pandulapeter.campfire.data.model.notes.SongNotes
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.sync.implementation.SimulatedNotes.Companion.noted
import com.pandulapeter.campfire.data.sync.implementation.TwoDeviceSyncTest.Companion.OLDEST_INDEX
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Two devices putting notes on one song for themselves, against one cloud folder, on every cloud a subclass names: what sync keeps
 * in a copy is folded by the app's own repository on each ([DeviceNotes]). Each test ends with rounds on both devices after which
 * both show the same notes, and one more that changes nothing.
 */
abstract class TwoDeviceNotesTest {

    /** The cloud of a test, on the test's scheduler. */
    internal abstract fun TestScope.newCloud(): TestCloud

    internal lateinit var cloud: TestCloud
        private set

    internal fun cloudTest(body: suspend TestScope.() -> Unit): TestResult = runTest {
        cloud = newCloud()
        body()
    }

    @Test
    fun `notes put on a song on both devices are on both`() = cloudTest {
        val (a, b) = devicesInStep()
        a.put("Here")
        b.put("There")

        assertSettles(setOf("Shared", "Here", "There"), a, b)
    }

    @Test
    fun `a note taken off on one device while the other adds one is gone from both`() = cloudTest {
        val (a, b) = devicesInStep()
        a.takeOff("Shared")
        b.put("There")

        assertSettles(setOf("There"), a, b)
    }

    @Test
    fun `a picture put on a song on one device is on both and gone from both once it is taken off`() = cloudTest {
        val (a, b) = devicesInStep()
        val picture = SimulatedNotes.PICTURES.first()
        val name = SimulatedNotes.nameOf(picture)
        a.notes.repository.addPicture(noted(SONG), TEXT, line = 0, bytes = picture, width = null)
        b.put("There")
        assertSettles(setOf("Shared", "There", name), a, b)
        assertEquals(setOf(name), a.pictures())
        assertEquals(setOf(name), b.pictures())

        b.takeOff(name)
        assertSettles(setOf("Shared", "There"), a, b)
        // The other device lets go of a picture no note shows any more at the next start of its app.
        a.restarted()
        assertSettles(setOf("Shared", "There"), a, b)
        assertEquals(emptySet(), a.pictures(), "Device A")
        assertEquals(emptySet(), b.pictures(), "Device B ${b.contents}")
        assertEquals(emptySet(), cloud.view().files.map { it.first }.filter { it.kind == LibraryCollections.NOTE_PICTURES }.toSet())
    }

    @Test
    fun `notes follow a song renamed there and back while the other device adds one`() = cloudTest {
        val (a, b) = devicesInStep()
        a.notes.move(SONG, RENAMED)
        a.sync(cloud)
        b.sync(cloud)
        assertEquals(setOf("Shared"), b.shown(RENAMED))
        assertEquals(emptySet(), b.shown())
        b.put("There", song = RENAMED)
        b.sync(cloud)
        a.sync(cloud)
        a.notes.move(RENAMED, SONG)

        assertSettles(setOf("Shared", "There"), a, b)
        assertEquals(emptySet(), a.shown(RENAMED))
    }

    @Test
    fun `a song renamed by who knows nothing of the notes leaves them for its old name`() = cloudTest {
        val (a, b) = devicesInStep()
        val older = Device()
        older.sync(cloud)
        older.library.files -= song(1)
        older.library.files[song("renamed")] = "Song 1".encodeToByteArray()
        older.sync(cloud)
        a.sync(cloud)
        b.sync(cloud)
        older.library.files -= song("renamed")
        older.library.files[song(1)] = "Song 1".encodeToByteArray()
        older.sync(cloud)
        older.sync(cloud)

        assertSettles(setOf("Shared"), a, b)
        assertEquals(librarySongs(3).keys, older.library.files.keys.toSet())

        older.update()
        older.sync(cloud)
        assertEquals(setOf("Shared"), older.shown())
    }

    @Test
    fun `a process that ends once sync kept the other device’s notes beside these folds them in the next`() = cloudTest {
        val (a, b) = devicesInStep()
        a.put("Here")
        b.put("There")
        a.sync(cloud)
        b.attempt(cloud, SyncDeletionPolicy.ASK) { false }
        assertEquals(setOf("Shared", "There"), b.shown())
        b.killed(OLDEST_INDEX)

        assertSettles(setOf("Shared", "Here", "There"), a, b)
    }

    @Test
    fun `notes kept beside a document are not left behind by a process that ended as the library goes elsewhere`() = cloudTest {
        val (a, b) = devicesInStep()
        a.put("Here")
        a.sync(cloud)
        // A copy of the document as it was, which the document here has gone on from, left by a run cut off with its process.
        b.sync(cloud)
        b.library.files[COPY] = SongNotes.emptyFor(SONG)
            .changed(noted(SONG), TEXT, added = listOf(NewSongNote(line = null, content = SongNote.Content.Text("There"))), removedIds = emptySet())
            .copy(fileName = COPY.name).encoded()
        b.restarted()
        a.deleteLibrary()
        a.sync(cloud, SyncDeletionPolicy.DELETE_REMOTELY)
        b.sync(cloud, SyncDeletionPolicy.DELETE_LOCALLY)

        assertSettles(setOf("Shared", "Here", "There"), a, b)
    }

    @Test
    fun `a library deleted on one device is not brought back from a copy whose document a run cut off on the other took`() = cloudTest {
        val (a, b) = devicesInStep()
        // Held by the document already, so never emptied.
        a.library.files[COPY] = a.documents().single().copy(fileName = COPY.name).encoded()
        assertSettles(setOf("Shared"), a, b)
        a.deleteLibrary()
        a.sync(cloud, SyncDeletionPolicy.DELETE_REMOTELY)

        b.library.onDelete = { key -> if (key == COPY) throw LibraryStorageException("Busy") }
        b.attempt(cloud, SyncDeletionPolicy.DELETE_LOCALLY)
        b.library.onDelete = {}
        assertEquals(listOf(COPY.name), b.documents().map { it.fileName })
        b.restarted()
        b.notes.repository.loadNotesIfNeeded()
        repeat(2) {
            b.attempt(cloud, SyncDeletionPolicy.DELETE_LOCALLY)
            a.sync(cloud)
        }

        assertEquals(emptyList(), b.documents())
        assertEquals(emptyList(), a.documents())
        assertEquals(emptyList(), cloud.view().files)
    }

    @Test
    fun `a copy whose document a failed run did not bring waits for it`() = cloudTest {
        val (a, b) = devicesInStep()
        a.put("Here")
        b.put("There")
        a.sync(cloud)
        b.sync(cloud)
        val c = newDevice()
        cloud.onDownload = { key ->
            if (key.name == NAME) {
                while (COPY !in c.library.files) delay(1)
                throw SyncNetworkException("Offline")
            }
        }
        assertFailsWith<SyncNetworkException> { c.attempt(cloud, SyncDeletionPolicy.ASK) }
        cloud.onDownload = {}
        assertEquals(emptySet(), c.shown())

        assertSettles(setOf("Shared", "Here", "There"), a, b)
        c.sync(cloud)
        assertEquals(setOf("Shared", "Here", "There"), c.shown())
        assertSettles(setOf("Shared", "Here", "There"), b, c)
    }

    @Test
    fun `an emptied copy is not sent before the document that took its notes`() = cloudTest {
        val (a, b) = devicesInStep()
        a.put("Here")
        b.put("There")
        a.sync(cloud)
        b.sync(cloud)
        assertEquals(setOf("Shared", "Here", "There"), b.shown())
        cloud.onUpload = { key -> if (key.name == NAME) throw Exception("Refused") }
        b.attempt(cloud, SyncDeletionPolicy.ASK)
        cloud.onUpload = {}

        assertEquals(setOf("Shared", "Here", "There"), cloud.view().files.filter { it.first.kind == LibraryCollections.NOTES }.flatMap { (key, file) -> decodeNotes(key.name, file.bytes).items }.map { it.text }.toSet())
        assertSettles(setOf("Shared", "Here", "There"), a, b)
    }

    @Test
    fun `notes whose upload landed unanswered are there once`() = cloudTest {
        val (a, b) = devicesInStep()
        a.put("Here")
        b.put("There")
        a.sync(cloud)
        cloud.onRequest = { request -> if (request.isWrite == true) request.dropConnection?.invoke() }
        assertFailsWith<SyncNetworkException> { b.attempt(cloud, SyncDeletionPolicy.ASK) }
        cloud.onRequest = {}
        cloud.restoreNetwork()

        assertSettles(setOf("Shared", "Here", "There"), a, b)
    }

    internal fun newDevice(files: Map<SyncKey, ByteArray> = emptyMap()) = Device(files, collections = COLLECTIONS_WITH_NOTES)

    private suspend fun devicesInStep(): Pair<Device, Device> {
        val a = newDevice(librarySongs(3))
        val b = newDevice()
        a.put("Shared")
        a.sync(cloud)
        b.sync(cloud)
        assertEquals(setOf("Shared"), b.shown())
        return a to b
    }

    internal suspend fun Device.put(text: String, song: String = SONG) {
        notes.repository.changeNotes(noted(song), TEXT, added = listOf(NewSongNote(line = null, content = SongNote.Content.Text(text))), removedIds = emptySet())
    }

    private suspend fun Device.takeOff(text: String) {
        val id = documents().single { it.fileName == NAME }.items.single { it.text == text }.id
        notes.repository.changeNotes(noted(SONG), TEXT, added = emptyList(), removedIds = setOf(id))
    }

    private fun Device.deleteLibrary() = library.files.keys.toList().forEach(library::remove)

    private fun Device.documents() = library.files.filterKeys { it.kind == LibraryCollections.NOTES }.map { (key, bytes) -> decodeNotes(key.name, bytes) }

    private fun Device.pictures() = library.files.keys.filter { it.kind == LibraryCollections.NOTE_PICTURES }.map { it.name }.toSet()

    /** What [song] shows on this device: its document's notes, whatever a copy beside that holds. */
    private fun Device.shown(song: String = SONG) =
        documents().firstOrNull { it.fileName == SongNotes.fileNameFor(song) }?.items.orEmpty().map { it.text }.toSet()

    private val SongNote.text get() = (content as? SongNote.Content.Picture)?.fileName ?: (content as SongNote.Content.Text).text

    /** Rounds on both devices, after which both show [expected] and no note twice, and one more, which moves nothing. */
    internal suspend fun assertSettles(expected: Set<String>, a: Device, b: Device) {
        repeat(3) {
            a.sync(cloud)
            b.sync(cloud)
        }
        listOf(a, b).forEach { device ->
            assertEquals(expected, device.shown())
            assertEquals(expected.size, device.documents().single { it.fileName == NAME }.items.size)
        }
        val before = listOf(a.contents, b.contents, revisions())
        a.sync(cloud)
        b.sync(cloud)
        assertEquals(before, listOf(a.contents, b.contents, revisions()))
    }

    private fun revisions() = cloud.view().files.associate { (key, file) -> key.path to file.revision }

    internal companion object {
        const val SONG = "song_1.cho"
        const val RENAMED = "renamed.cho"
        const val TEXT = "[G]Some words"
        val NAME = SongNotes.fileNameFor(SONG)
        val COPY = SyncKey(kind = LibraryCollections.NOTES, name = conflictCopyName(NAME, 2))
    }
}

/** Dropbox's real provider on the in-memory folder. */
class DropboxTwoDeviceNotesTest : TwoDeviceNotesTest() {

    override fun TestScope.newCloud() = DropboxCloud(StandardTestDispatcher(testScheduler))
}

/** Google Drive's real provider on the in-memory Drive, where a name may be there twice. */
class GoogleDriveTwoDeviceNotesTest : TwoDeviceNotesTest() {

    override fun TestScope.newCloud() = DriveCloud(StandardTestDispatcher(testScheduler))

    @Test
    fun `notes of devices that each made the folders of the library without seeing the other’s are on both`() = cloudTest {
        val drive = (cloud as DriveCloud).drive
        val a = newDevice(librarySongs(1))
        val b = newDevice(mapOf(song(2) to "Song 2".encodeToByteArray()))
        a.put("Here")
        b.put("There")
        a.sync(cloud)
        drive.missedBySearch += drive.allFiles().filter { it.isFolder }.map { it.id }
        b.sync(cloud)
        drive.missedBySearch.clear()
        assertEquals(2, drive.allFiles().count { it.isFolder && it.name == LibraryCollections.NOTES.id }, "Two folders of notes")
        a.restarted()
        b.restarted()

        assertSettles(setOf("Here", "There"), a, b)
    }

    @Test
    fun `notes two devices sent at once under one name are on both`() = cloudTest {
        val a = newDevice(librarySongs(1))
        val b = newDevice(mapOf(song(2) to "Song 2".encodeToByteArray()))
        a.sync(cloud)
        b.sync(cloud)
        a.put("Here")
        b.put("There")
        var isFirst = true
        cloud.onUpload = { key ->
            if (key.name == NAME && isFirst) {
                isFirst = false
                b.sync(cloud)
            }
        }
        a.sync(cloud)
        cloud.onUpload = {}

        assertSettles(setOf("Here", "There"), a, b)
    }
}
