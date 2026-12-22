/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.shared

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.remote.api.hashing.localContentHash
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.sync.implementation.Device
import com.pandulapeter.campfire.data.sync.implementation.FakeLibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.GIG
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.song
import com.pandulapeter.campfire.data.sync.implementation.testEnvironment
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The shared-copy step after a real engine's run: a copy is built only when
 * its inputs or the build changed, and uploaded only when its bytes did.
 */
class SharedCopySyncTest {

    private val cloud = FakeSyncProvider()

    @Test
    fun `a run with nothing changed reads no song and builds no copy and writes no registry`() = runTest {
        val device = sharedDevice()
        val packs = device.sharedContents.packCount
        val registry = cloud.documents.getValue(SharedLinksFormat.NAME).second
        val downloads = cloud.documentDownloadCount
        val reads = mutableListOf<SyncKey>()
        device.library.onRead = { reads += it }

        device.sync(cloud)

        // The run's own pass hashes every file once; the step reads none of the songs again.
        assertEquals(listOf(song(1), song(2)), reads.filter { it != GIG }.sortedBy { it.name })
        assertEquals(packs, device.sharedContents.packCount)
        assertEquals(registry, cloud.documents.getValue(SharedLinksFormat.NAME).second)
        assertEquals(downloads, cloud.documentDownloadCount)
    }

    @Test
    fun `the setlist and one of its songs and a song arriving that it names each rebuild the copy`() = runTest {
        val device = sharedDevice()

        device.library.files[GIG] = setlistDocument("Gig", "song_2.cho", "song_1.cho", "song_3.cho")
        device.sync(cloud)
        assertTrue(cloud.copyOf(SETLIST.shareId).indexOf("[song_2.cho]") < cloud.copyOf(SETLIST.shareId).indexOf("[song_1.cho]"))

        device.library.files[song(1)] = "One, edited".encodeToByteArray()
        device.sync(cloud)
        assertTrue("One, edited" in cloud.copyOf(SETLIST.shareId))

        device.library.files[song(3)] = "Three".encodeToByteArray()
        device.sync(cloud)
        assertTrue("[song_3.cho]\nThree" in cloud.copyOf(SETLIST.shareId))
        assertEquals(SharedLinksEntry.STATE_OK, cloud.entryOf(SETLIST.shareId).state)
    }

    @Test
    fun `a copy carries its songs as UTF-8 text without a byte order mark as the share’s export writes them`() = runTest {
        val device = sharedDevice()

        device.library.files[song(1)] = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "One".encodeToByteArray()
        // Windows-1252, as an older program saved it.
        device.library.files[song(2)] = "Caf".encodeToByteArray() + 0xE9.toByte()
        device.sync(cloud)

        assertTrue("[song_1.cho]\nOne" in cloud.copyOf(SETLIST.shareId))
        assertTrue("[song_2.cho]\nCafé" in cloud.copyOf(SETLIST.shareId))
    }

    @Test
    fun `a copy listed without a hash is current while it is at the revision last written`() = runTest {
        cloud.listsSharedFileHashes = false
        val device = sharedDevice()
        device.sync(cloud)
        val revision = cloud.sharedFiles.getValue(SETLIST.shareId).second
        val packs = device.sharedContents.packCount

        repeat(2) { device.sync(cloud) }

        assertEquals(packs, device.sharedContents.packCount)
        assertEquals(revision, cloud.sharedFiles.getValue(SETLIST.shareId).second)
    }

    @Test
    fun `a copy listed without a hash at another revision is built and uploaded once`() = runTest {
        val device = sharedDevice()
        val copy = cloud.copyOf(SETLIST.shareId)
        cloud.listsSharedFileHashes = false
        cloud.sharedFiles[SETLIST.shareId] = "By hand".encodeToByteArray() to "s-hand"

        device.sync(cloud)
        val revision = cloud.sharedFiles.getValue(SETLIST.shareId).second
        device.sync(cloud)

        assertEquals(copy, cloud.copyOf(SETLIST.shareId))
        assertEquals(revision, cloud.sharedFiles.getValue(SETLIST.shareId).second)
    }

    @Test
    fun `a newer build rebuilds once and uploads nothing for the same bytes`() = runTest {
        val device = sharedDevice()
        val revision = cloud.sharedFiles.getValue(SETLIST.shareId).second
        val packs = device.sharedContents.packCount

        device.buildNumber = 2
        device.sync(cloud)
        device.sync(cloud)

        assertEquals(packs + 1, device.sharedContents.packCount)
        assertEquals(revision, cloud.sharedFiles.getValue(SETLIST.shareId).second)
        assertEquals(2, cloud.entryOf(SETLIST.shareId).built?.build)
    }

    @Test
    fun `devices on different builds leave each other’s copies alone and settle after one run each`() = runTest {
        val newer = Device(library()).apply { buildNumber = 2 }
        val older = Device()
        cloud.share(SETLIST)
        newer.sync(cloud)
        older.sync(cloud)
        assertEquals(0, older.sharedContents.packCount)

        older.library.files[song(1)] = "Edited on the older one".encodeToByteArray()
        older.sync(cloud)
        val revision = cloud.sharedFiles.getValue(SETLIST.shareId).second
        assertTrue("Edited on the older one" in cloud.copyOf(SETLIST.shareId))
        val newerPacks = newer.sharedContents.packCount
        newer.sync(cloud)
        assertEquals(newerPacks + 1, newer.sharedContents.packCount)
        assertEquals(revision, cloud.sharedFiles.getValue(SETLIST.shareId).second)

        val packs = newer.sharedContents.packCount to older.sharedContents.packCount
        val registry = cloud.documents.getValue(SharedLinksFormat.NAME).second
        older.sync(cloud)
        newer.sync(cloud)
        assertEquals(packs, newer.sharedContents.packCount to older.sharedContents.packCount)
        assertEquals(registry, cloud.documents.getValue(SharedLinksFormat.NAME).second)
    }

    @Test
    fun `a copy replaced in the folder is built and uploaded again`() = runTest {
        val device = sharedDevice()
        val copy = cloud.copyOf(SETLIST.shareId)

        cloud.sharedFiles[SETLIST.shareId] = "By hand".encodeToByteArray() to "s-hand"
        device.sync(cloud)

        assertEquals(copy, cloud.copyOf(SETLIST.shareId))
    }

    @Test
    fun `a copy too large to share keeps the last one that fit and is built again only once an input changes`() = runTest {
        val device = sharedDevice()
        val copy = cloud.copyOf(SETLIST.shareId)
        device.sharedContents.isOversized = true

        device.library.files[song(1)] = "One, edited".encodeToByteArray()
        device.sync(cloud)
        assertEquals(SharedLinksEntry.STATE_TOO_LARGE, cloud.entryOf(SETLIST.shareId).state)
        assertEquals(copy, cloud.copyOf(SETLIST.shareId))
        val packs = device.sharedContents.packCount
        device.sync(cloud)
        assertEquals(packs, device.sharedContents.packCount)

        device.sharedContents.isOversized = false
        device.library.files[song(2)] = "Two, edited".encodeToByteArray()
        device.sync(cloud)
        assertEquals(SharedLinksEntry.STATE_OK, cloud.entryOf(SETLIST.shareId).state)
        assertTrue("One, edited" in cloud.copyOf(SETLIST.shareId))
    }

    @Test
    fun `a copy compressed under the import limit that unpacks past it is too large to share`() = runTest {
        val device = sharedDevice()
        val copy = cloud.copyOf(SETLIST.shareId)
        device.sharedContents.isCompressing = true

        device.library.files[song(1)] = ByteArray((ImportLimits.MAX_IMPORT_SIZE + 1).toInt())
        device.sync(cloud)

        assertEquals(SharedLinksEntry.STATE_TOO_LARGE, cloud.entryOf(SETLIST.shareId).state)
        assertEquals(copy, cloud.copyOf(SETLIST.shareId))
    }

    @Test
    fun `a share never built is built and uploaded only where its bytes differ`() = runTest {
        val device = Device(library())
        val packed = FakeSharedCopyContents().pack(
            linkedMapOf(GIG.name to library().getValue(GIG), "song_1.cho" to ONE, "song_2.cho" to TWO),
        )
        cloud.share(SETLIST, copy = packed)

        device.sync(cloud)

        assertEquals("s-${SETLIST.shareId}", cloud.sharedFiles.getValue(SETLIST.shareId).second)
        assertEquals(cloud.contentHashOf(packed), cloud.entryOf(SETLIST.shareId).built?.hash)
    }

    @Test
    fun `nothing shared and nothing journaled asks for nothing`() = runTest {
        val device = Device(library())

        device.sync(cloud)

        assertEquals(0, cloud.documentDownloadCount)
        assertEquals(0, device.sharedContents.packCount)
    }

    @Test
    fun `an item deleted by name after a rename is found under its new name and stopped`() = runTest {
        val device = sharedDevice()

        device.journal(SharedLinksJournal.Entry.Rename(from = GIG.name, to = "summer.setlist.json"))
        device.journal(SharedLinksJournal.Entry.StopItem(kind = SharedLinkKind.SETLIST.id, fileName = "summer.setlist.json"))
        device.sync(cloud)

        assertFalse(SETLIST.shareId in cloud.sharedFiles)
        assertEquals(emptyList(), cloud.registry().links)
        assertEquals(emptyList(), SharedLinksJournal(device.sharedLinks, testEnvironment()).load())
    }

    @Test
    fun `the run and the applier never apply one entry twice`() = runTest {
        val environment = testEnvironment()
        val localSource = FakeSharedLinksLocalSource()
        val mirror = SharedLinksMirror(localSource, environment)
        val registry = SharedLinksRegistry(mirror, environment)
        val journal = SharedLinksJournal(localSource, environment)
        val applier = SharedLinksJournalApplier(journal, registry, environment)
        val library = FakeLibraryFileLocalSource()
        val contents = FakeSharedCopyContents()
        val step = SharedCopySync(
            libraryFileLocalSource = library,
            contents = contents,
            builder = SharedCopyBuilder(library, contents),
            registry = registry,
            mirror = mirror,
            journal = journal,
            logger = Logger.Standard,
            buildNumber = 1,
        )
        cloud.share(SETLIST)
        journal.append(listOf(SharedLinksJournal.Entry.Rename(from = GIG.name, to = "summer.setlist.json")))
        val release = CompletableDeferred<Unit>()
        cloud.onDownloadDocument = { release.await() }

        val applying = launch { applier.apply(cloud) }
        runCurrent()
        // Launched, not called: the step waits for the applier to finish applying, and only then loads the journal.
        val running = launch { step.synchronize(folder = cloud, index = emptyMap(), sharedFiles = emptyList(), registryRevision = null) }
        runCurrent()
        // Renamed back and forth while both wait: the last rename equals the one the applier is applying.
        journal.append(
            listOf(
                SharedLinksJournal.Entry.Rename(from = "summer.setlist.json", to = GIG.name),
                SharedLinksJournal.Entry.Rename(from = GIG.name, to = "summer.setlist.json"),
            ),
        )
        cloud.onDownloadDocument = {}
        release.complete(Unit)
        applying.join()
        running.join()

        assertEquals(emptyList(), journal.load())
        assertNull(localSource.journal)
        assertEquals("summer.setlist.json", cloud.entryOf(SETLIST.shareId).fileName)
    }

    @Test
    fun `a setlist shared under another spelling of its name is read under this device’s`() = runTest {
        val device = Device(library())
        cloud.share(sharedEntry(shareId = SETLIST.shareId, kind = SharedLinkKind.SETLIST, fileName = "Gig.setlist.json", title = "Gig"))
        device.sync(cloud)

        device.library.files[song(1)] = "One, edited".encodeToByteArray()
        device.sync(cloud)

        assertTrue("One, edited" in cloud.copyOf(SETLIST.shareId))
        assertEquals(SharedLinksEntry.STATE_OK, cloud.entryOf(SETLIST.shareId).state)
    }

    @Test
    fun `copies deleted by hand mark their shares as dead`() = runTest {
        val device = sharedDevice()

        cloud.sharedFiles.clear()
        device.sync(cloud)

        val entry = cloud.entryOf(SETLIST.shareId)
        assertTrue(entry.copyMissing)
        assertEquals(SharedLinksEntry.STATE_ORPHANED, entry.state)
        val registry = cloud.documents.getValue(SharedLinksFormat.NAME).second
        val downloads = cloud.documentDownloadCount
        device.sync(cloud)
        assertEquals(registry, cloud.documents.getValue(SharedLinksFormat.NAME).second)
        assertEquals(downloads, cloud.documentDownloadCount)
    }

    @Test
    fun `a copy a listing as new as the registry leaves out by mistake keeps its share working`() = runTest {
        cloud.share(SETLIST)

        sharedCopySync(library = FakeLibraryFileLocalSource(library()), environment = testEnvironment()).synchronize(
            folder = cloud,
            index = emptyMap(),
            sharedFiles = emptyList(),
            registryRevision = cloud.documents.getValue(SharedLinksFormat.NAME).second,
        )

        val entry = cloud.entryOf(SETLIST.shareId)
        assertFalse(entry.copyMissing)
        assertEquals(SharedLinksEntry.STATE_OK, entry.state)
    }

    @Test
    fun `a copy missing from a listing older than the registry is left alone`() = runTest {
        cloud.share(SETLIST)

        sharedCopySync(library = FakeLibraryFileLocalSource(library()), environment = testEnvironment()).synchronize(
            folder = cloud,
            index = emptyMap(),
            sharedFiles = emptyList(),
            registryRevision = "older",
        )

        assertFalse(cloud.entryOf(SETLIST.shareId).copyMissing)
        assertEquals(SharedLinksEntry.STATE_OK, cloud.entryOf(SETLIST.shareId).state)
    }

    @Test
    fun `an oversized list fails no run`() = runTest {
        val device = sharedDevice()
        cloud.writeDocumentElsewhere(SharedLinksFormat.NAME, "not read".encodeToByteArray())
        cloud.oversizedDocuments += SharedLinksFormat.NAME

        device.sync(cloud)

        assertTrue(device.areSharedCopiesSettled)
    }

    @Test
    fun `a list a newer version wrote is left alone and leaves the copies unsettled`() = runTest {
        val device = sharedDevice()
        val copy = cloud.copyOf(SETLIST.shareId)
        cloud.writeDocumentElsewhere(SharedLinksFormat.NAME, "{\"version\":${SharedLinksFormat.VERSION + 1},\"links\":[]}".encodeToByteArray())

        device.library.files[song(1)] = "One, edited".encodeToByteArray()
        device.sync(cloud)

        assertFalse(device.areSharedCopiesSettled)
        assertEquals(copy, cloud.copyOf(SETLIST.shareId))
    }

    @Test
    fun `an upload another device got ahead of leaves the copies unsettled until the next run`() = runTest {
        val device = sharedDevice()
        cloud.onUploadSharedFile = { cloud.sharedFiles[it] = "Another device’s".encodeToByteArray() to "s-elsewhere" }

        device.library.files[song(1)] = "One, edited".encodeToByteArray()
        device.sync(cloud)
        assertFalse(device.areSharedCopiesSettled)
        assertEquals("Another device’s", cloud.copyOf(SETLIST.shareId))

        cloud.onUploadSharedFile = {}
        device.sync(cloud)
        assertTrue(device.areSharedCopiesSettled)
        assertTrue("One, edited" in cloud.copyOf(SETLIST.shareId))
    }

    @Test
    fun `an upload another device got ahead of with the same bytes settles the copy within the run`() = runTest {
        val device = sharedDevice()
        val edited = "One, edited".encodeToByteArray()
        val copy = FakeSharedCopyContents().pack(linkedMapOf(GIG.name to library().getValue(GIG), "song_1.cho" to edited, "song_2.cho" to TWO))
        var uploadAttempts = 0
        cloud.onUploadSharedFile = {
            uploadAttempts++
            cloud.sharedFiles[it] = copy to "s-elsewhere"
        }

        device.library.files[song(1)] = edited
        device.sync(cloud)

        assertTrue(device.areSharedCopiesSettled)
        assertEquals(1, uploadAttempts)
        val built = cloud.entryOf(SETLIST.shareId).built
        assertEquals(cloud.contentHashOf(copy), built?.hash)
        assertEquals("s-elsewhere", built?.revision)
    }

    @Test
    fun `a copy gone after another device’s upload got ahead stays unsettled and is not marked missing`() = runTest {
        sharedDevice()
        val listed = cloud.list().sharedFiles
        cloud.onUploadSharedFile = { cloud.sharedFiles[it] = "Another device’s".encodeToByteArray() to "s-elsewhere" }
        cloud.onList = { cloud.sharedFiles.clear() }

        val isSettled = sharedCopySync(
            library = FakeLibraryFileLocalSource(library() + (song(1) to "One, edited".encodeToByteArray())),
            environment = testEnvironment(),
        ).synchronize(
            folder = cloud,
            index = emptyMap(),
            sharedFiles = listed,
            registryRevision = cloud.documents.getValue(SharedLinksFormat.NAME).second,
        )

        assertFalse(isSettled)
        assertFalse(cloud.entryOf(SETLIST.shareId).copyMissing)
    }

    @Test
    fun `a run no other device got ahead of lists the folder no second time`() = runTest {
        val device = sharedDevice()
        device.library.files[song(1)] = "One, edited".encodeToByteArray()
        val lists = cloud.listCount
        val copy = cloud.copyOf(SETLIST.shareId)

        sharedCopySync(library = device.library, environment = testEnvironment()).synchronize(
            folder = cloud,
            index = emptyMap(),
            sharedFiles = cloud.list().sharedFiles,
            registryRevision = cloud.documents.getValue(SharedLinksFormat.NAME).second,
        )

        assertFalse(copy == cloud.copyOf(SETLIST.shareId))
        assertEquals(lists + 1, cloud.listCount)
    }

    @Test
    fun `a shared song gaining a picture rebuilds its copy with the picture and saving it again unchanged builds nothing`() = runTest {
        val device = Device(library())
        cloud.share(SONG)
        device.sync(cloud)
        assertFalse("images/" in cloud.copyOf(SONG.shareId))

        val photo = picture("photo")
        device.library.files[photo.first] = photo.second
        device.library.files[song(1)] = "One\n{image: src=${photo.first.name}}".encodeToByteArray()
        device.sync(cloud)
        assertTrue("[images/${photo.first.name}]\nphoto" in cloud.copyOf(SONG.shareId))
        val packs = device.sharedContents.packCount
        val revision = cloud.sharedFiles.getValue(SONG.shareId).second

        device.library.files[song(1)] = "One\n{image: src=${photo.first.name}}".encodeToByteArray()
        device.sync(cloud)
        assertEquals(packs, device.sharedContents.packCount)
        assertEquals(revision, cloud.sharedFiles.getValue(SONG.shareId).second)
    }

    @Test
    fun `a picture arriving that a shared song already names rebuilds its copy`() = runTest {
        val photo = picture("photo")
        val device = Device(library() + (song(1) to "One\n{image: src=${photo.first.name}}".encodeToByteArray()))
        cloud.share(SONG)
        // Another picture, so that the library holds one and the songs are read for the ones they name.
        val other = picture("other")
        device.library.files[other.first] = other.second
        device.sync(cloud)
        assertFalse("images/" in cloud.copyOf(SONG.shareId))

        device.library.files[photo.first] = photo.second
        device.sync(cloud)

        assertTrue("[images/${photo.first.name}]\nphoto" in cloud.copyOf(SONG.shareId))
        assertFalse(other.first.name in cloud.copyOf(SONG.shareId))
    }

    @Test
    fun `a setlist’s copy carries each picture its songs name once - after the songs and in the order of their names`() = runTest {
        val first = picture("first")
        val second = picture("second")
        val (early, late) = listOf(first, second).sortedBy { it.first.name }
        val device = Device(
            library() + mapOf(
                song(1) to "One\n{image: src=${late.first.name}}\n{image: src=${early.first.name}}".encodeToByteArray(),
                song(2) to "Two\n{image: src=${late.first.name}}".encodeToByteArray(),
                first.first to first.second,
                second.first to second.second,
            ),
        )
        cloud.share(SETLIST)
        device.sync(cloud)

        val copy = cloud.copyOf(SETLIST.shareId)
        assertEquals(1, Regex.escape("[images/${late.first.name}]").toRegex().findAll(copy).count())
        assertTrue(copy.indexOf("[song_2.cho]") < copy.indexOf("[images/${early.first.name}]"))
        assertTrue(copy.indexOf("[images/${early.first.name}]") < copy.indexOf("[images/${late.first.name}]"))
    }

    @Test
    fun `pictures past what a share may hold make the copy too large without packing it or reading them again`() = runTest {
        val pictures = (1..4).map { index -> picture("$index".repeat(7 shl 20)) }
        val device = Device(library() + pictures.associate { it } + (song(1) to ("One\n" + pictures.joinToString("\n") { "{image: src=${it.first.name}}" }).encodeToByteArray()))
        cloud.share(SONG)
        device.sync(cloud)
        val copy = cloud.copyOf(SONG.shareId)
        val packs = device.sharedContents.packCount

        assertEquals(SharedLinksEntry.STATE_TOO_LARGE, cloud.entryOf(SONG.shareId).state)
        assertEquals("copy", copy)
        val reads = mutableListOf<SyncKey>()
        device.library.onRead = { reads += it }
        device.sync(cloud)
        assertEquals(packs, device.sharedContents.packCount)
        assertTrue(reads.none { key -> pictures.any { it.first == key } })
    }

    @Test
    fun `a shared song gaining an attachment rebuilds its copy with the attachment`() = runTest {
        val sheet = attachment("sheet")
        val device = Device(library() + (sheet.first to sheet.second))
        cloud.share(SONG)
        device.sync(cloud)
        val revision = cloud.sharedFiles.getValue(SONG.shareId).second

        device.library.files[song(1)] = "One\n{meta: attachment ${sheet.first.name} Sheet.pdf}".encodeToByteArray()
        device.sync(cloud)

        assertTrue("[images/${sheet.first.name}]\nsheet" in cloud.copyOf(SONG.shareId))
        assertFalse(revision == cloud.sharedFiles.getValue(SONG.shareId).second)
        assertEquals(0, cloud.entryOf(SONG.shareId).leftOutAttachments)
    }

    @Test
    fun `attachments fill their own budget in the order the songs name them and what does not fit is left out and counted`() = runTest(timeout = 10.minutes) {
        // Each within what a run moves today, together all but the last 2 MiB of the budget. Packing that much takes an
        // unoptimized iOS test binary past runTest's default minute, a harness limit.
        val chunk = ImportLimits.MAX_SHARED_ATTACHMENTS_SIZE.toInt() / 25 * 4
        val large = (1..6).map { index -> attachment(index.toString().repeat(chunk)) }
        val small = attachment("b".repeat(chunk / 2))
        val tiny = attachment("c")
        val all = large + small + tiny
        val text = "One\n" + all.joinToString("\n") { "{meta: attachment ${it.first.name} File}" }
        val device = Device(library() + all.associate { it } + (song(1) to text.encodeToByteArray()))
        cloud.share(SONG)

        device.sync(cloud)

        val copy = cloud.copyOf(SONG.shareId)
        assertEquals(SharedLinksEntry.STATE_OK, cloud.entryOf(SONG.shareId).state)
        assertTrue(large.all { "[images/${it.first.name}]" in copy })
        assertFalse("[images/${small.first.name}]" in copy)
        assertTrue("[images/${tiny.first.name}]" in copy)
        // The copy's song names no file the copy lacks, and every one it carries.
        assertFalse(small.first.name in copy)
        assertTrue((large + tiny).all { "{meta: attachment ${it.first.name} File}" in copy })
        assertEquals(1, cloud.entryOf(SONG.shareId).leftOutAttachments)
        val packs = device.sharedContents.packCount
        device.sync(cloud)
        assertEquals(packs, device.sharedContents.packCount)
    }

    /** A device with [library] whose setlist is shared, after the run that built its first copy. */
    private suspend fun sharedDevice() = Device(library()).also {
        cloud.share(SETLIST)
        it.sync(cloud)
    }

    private fun library() = mapOf(
        GIG to setlistDocument("Gig", "song_1.cho", "song_2.cho", "song_3.cho"),
        song(1) to ONE,
        song(2) to TWO,
    )

    private companion object {
        val SETLIST = sharedEntry(shareId = "setlistshare0001", kind = SharedLinkKind.SETLIST, fileName = GIG.name, title = "Gig")
        val SONG = sharedEntry(shareId = "songshare0000001", kind = SharedLinkKind.SONG, fileName = song(1).name, title = "One")

        /** A picture of the library, named by its content as sync requires, and its bytes. */
        fun picture(content: String): Pair<SyncKey, ByteArray> {
            val bytes = content.encodeToByteArray()
            return SyncKey(kind = LibraryCollections.FILES, name = localContentHash(bytes).take(16) + ".png") to bytes
        }
        /** A file attached to a song of the library, named by its content as sync requires, and its bytes. */
        fun attachment(content: String): Pair<SyncKey, ByteArray> {
            val bytes = content.encodeToByteArray()
            return SyncKey(kind = LibraryCollections.FILES, name = localContentHash(bytes).take(16) + ".pdf") to bytes
        }

        val ONE = "One".encodeToByteArray()
        val TWO = "Two".encodeToByteArray()
    }
}
