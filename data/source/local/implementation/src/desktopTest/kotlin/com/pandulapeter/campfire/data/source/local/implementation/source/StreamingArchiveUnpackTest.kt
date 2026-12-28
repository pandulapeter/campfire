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

import com.pandulapeter.campfire.data.formats.zip.WrappedArchiveException
import com.pandulapeter.campfire.data.formats.zip.ZipEntry
import com.pandulapeter.campfire.data.formats.zip.ZipException
import com.pandulapeter.campfire.data.formats.zip.ZipWriter
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.ImportedImage
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.importing.StagingRefusedException
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.implementation.InMemoryFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.staging.LimitedFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileSource
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.JvmFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** What only the streaming unpack does: caps across nested archives, and nothing left behind when it ends early. */
class StreamingArchiveUnpackTest {

    private val root: File = Files.createTempDirectory("campfire-streaming-unpack").toFile()

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `nested archives whose records together pass the entry cap leave the one past it unread as too large`() = runBlocking {
        val unpacks = ArchiveUnpacks(JvmFileStorage(root))
        // A zip without ZIP64 holds at most 65,534 records, so the cap is passed by siblings: what one request reads.
        val outerFolders = 10_000
        val fullFolders = 65_000
        suspend fun inner(folders: Int, song: String) = ZipWriter.write(folders(folders) + ZipEntry(song, "{title: B}".encodeToByteArray()))
        suspend fun archive(lastFolders: Int) = ZipWriter.write(
            folders(outerFolders) + listOf(
                ZipEntry("a.cho", "{title: A}".encodeToByteArray()),
                ZipEntry("one.zip", inner(fullFolders, "b1.cho")),
                ZipEntry("two.zip", inner(fullFolders, "b2.cho")),
                ZipEntry("three.zip", inner(lastFolders, "b3.cho")),
            ),
        )
        val fitting = ImportLimits.MAX_ARCHIVE_ENTRIES - (outerFolders + 4) - 2 * (fullFolders + 1) - 1

        assertEquals(listOf("a.cho", "b1.cho", "b2.cho", "b3.cho"), unpacks.unpack(archive(fitting)).map { it.name })
        val past = unpacks.unpack(archive(fitting + 1))
        assertEquals(listOf("a.cho", "b1.cho", "b2.cho", "three.zip"), past.map { it.name })
        assertEquals(ImportedFile.unread("three.zip", ImportedFile.UnreadReason.TOO_LARGE), past.last())
        assertEquals(emptyList(), unpacks.stagedNames())
    }

    @Test
    fun `nested archives whose directories together pass the directory cap leave the nested one unread as too large`() = runBlocking {
        val unpacks = ArchiveUnpacks(JvmFileStorage(root))
        val nameLength = 60_000
        suspend fun archive(innerFolders: Int) = ZipWriter.write(
            longFolders(300, nameLength, seed = 2) + listOf(
                ZipEntry("a.cho", "{title: A}".encodeToByteArray()),
                ZipEntry("inner.zip", ZipWriter.write(longFolders(innerFolders, nameLength, seed = 1) + ZipEntry("b.cho", "{title: B}".encodeToByteArray()))),
            ),
        )
        // Each directory alone is far within the cap, which both together pass with the larger nested one.
        assertTrue(500L * nameLength < ImportLimits.MAX_CENTRAL_DIRECTORY_SIZE && 570L * nameLength > ImportLimits.MAX_CENTRAL_DIRECTORY_SIZE)

        assertEquals(listOf("a.cho", "b.cho"), unpacks.unpack(archive(200)).map { it.name })
        assertEquals(listOf(ImportedFile.unread("inner.zip", ImportedFile.UnreadReason.TOO_LARGE)), unpacks.unpack(archive(270)).drop(1))
        assertEquals(emptyList(), unpacks.stagedNames())
    }

    @Test
    fun `a nested archive holding nothing or hidden files alone is left out by its name`() = runBlocking {
        val hidden = ZipWriter.write(listOf(ZipEntry("__MACOSX/._b.cho", byteArrayOf(1)), ZipEntry(".DS_Store", byteArrayOf(1))))
        val archive = ZipWriter.write(
            listOf(ZipEntry("a.cho", "{title: A}".encodeToByteArray()), ZipEntry("empty.zip", ZipWriter.write(emptyList())), ZipEntry("hidden.zip", hidden)),
        )

        assertEquals(listOf("a.cho", "empty.zip", "hidden.zip"), ArchiveUnpacks().unpack(archive).map { it.name })
    }

    @Test
    fun `a storage failure in the middle of the walk leaves nothing of the unpack staged`() = runBlocking {
        val storage = LimitedFileStorage(capacity = 1L shl 30)
        val unpacks = ArchiveUnpacks(storage)
        val staged = unpacks.stage(picturesArchive())
        var writes = 0
        storage.beforeWrite = { if (++writes == 4) throw LibraryStorageException("The disk went away.") }

        assertFailsWith<LibraryStorageException> { unpacks.archiveLocalSource.unpack(archive = staged, maxSize = ImportLimits.MAX_IMPORT_SIZE) }

        assertEquals(listOf(staged.name), storage.stagedNames())
    }

    @Test
    fun `a cancellation in the middle of the walk leaves nothing of the unpack staged`() = runBlocking {
        val storage = LimitedFileStorage(capacity = 1L shl 30)
        val unpacks = ArchiveUnpacks(storage)
        val staged = unpacks.stage(picturesArchive())
        val reached = CompletableDeferred<Unit>()
        var writes = 0
        storage.beforeWrite = {
            if (++writes == 4) {
                reached.complete(Unit)
                awaitCancellation()
            }
        }

        val unpack = async { unpacks.archiveLocalSource.unpack(archive = staged, maxSize = ImportLimits.MAX_IMPORT_SIZE) }
        reached.await()
        unpack.cancelAndJoin()

        assertEquals(listOf(staged.name), storage.stagedNames())
    }

    @Test
    fun `pictures that do not fit the disk are refused before any is staged`() = runBlocking {
        val archive = picturesArchive()
        // Room for the archive and what is kept free beside it, not for the pictures as well.
        val storage = LimitedFileStorage(capacity = archive.size * 5L / 4 + 60_000)
        val unpacks = ArchiveUnpacks(storage)
        val staged = unpacks.stage(archive)
        var writes = 0
        storage.beforeWrite = { writes++ }

        assertFailsWith<StagingRefusedException.NoSpace> { unpacks.archiveLocalSource.unpack(archive = staged, maxSize = ImportLimits.MAX_IMPORT_SIZE) }

        assertEquals(0, writes)
        assertEquals(listOf(staged.name), storage.stagedNames())
    }

    @Test
    fun `a nested archive declaring more than its data can hold sets no room aside and is left out as too large`() = runBlocking {
        val inner = ZipWriter.write(listOf(ZipEntry("b.cho", "{title: B}".encodeToByteArray())))
        val archive = ZipWriter.write(listOf(ZipEntry("a.cho", "{title: A}".encodeToByteArray()), ZipEntry("inner.zip", inner)))
        archive.declareUncompressedSize("inner.zip", 0xF0000000L)
        val unpacks = ArchiveUnpacks(LimitedFileStorage(capacity = 64L shl 20))

        val unpacked = unpacks.unpack(archive)

        assertEquals(listOf("a.cho", "inner.zip"), unpacked.map { it.name })
        assertEquals(ImportedFile.unread("inner.zip", ImportedFile.UnreadReason.TOO_LARGE), unpacked.last())
    }

    @Test
    fun `pictures declaring more than their data can hold set no room aside and are unreadable`() = runBlocking {
        val count = 150
        val song = (listOf("{title: A}") + List(count) { "{image: src=p$it.png}" }).joinToString("\n")
        val archive = ZipWriter.write(listOf(ZipEntry("a.cho", song.encodeToByteArray())) + List(count) { ZipEntry("p$it.png", Random(it).nextBytes(100)) })
        repeat(count) { archive.declareUncompressedSize("p$it.png", ImportLimits.MAX_IMAGE_FILE_SIZE) }
        val storage = LimitedFileStorage(capacity = 256L shl 20)
        val unpacks = ArchiveUnpacks(storage)

        val unpacked = unpacks.unpack(archive)

        assertEquals(List(count) { ImportedImage.Problem.UNREADABLE }, unpacked.single().images.map { it.problem })
        assertEquals(emptyList(), storage.stagedNames())
    }

    @Test
    fun `a nested archive is staged and unpacked with its pictures and then deleted`() = runBlocking {
        val storage = LimitedFileStorage(capacity = 1L shl 30)
        val unpacks = ArchiveUnpacks(storage)
        val staged = unpacks.stage(ZipWriter.write(listOf(ZipEntry("nested/inner.zip", picturesArchive()))))
        val names = mutableListOf<String>()
        storage.beforeWrite = { names += storage.stagedNames() }

        val unpacked = unpacks.archiveLocalSource.unpack(archive = staged, maxSize = ImportLimits.MAX_IMPORT_SIZE)

        assertTrue(names.any { it.endsWith(".zip") && it != staged.name }, "The nested archive was never staged: $names")
        val pictures = unpacked.single().images.map { (it.content as IncomingContent.Staged).file.name }
        assertEquals((pictures + staged.name).sorted(), storage.stagedNames())
    }

    @Test
    fun `an unpack tells the bytes it reads of the archive and of each nested one it stages`() = runBlocking {
        val storage = LimitedFileStorage(capacity = 1L shl 30)
        val unpacks = ArchiveUnpacks(storage)
        val nested = picturesArchive()
        val staged = unpacks.stage(ZipWriter.write(listOf(ZipEntry("nested/inner.zip", nested))))
        val reported = mutableListOf<Pair<Long, Long>>()

        unpacks.archiveLocalSource.unpack(archive = staged, maxSize = ImportLimits.MAX_IMPORT_SIZE) { read, total -> reported += read to total }

        assertEquals(staged.size, reported.first().second)
        assertEquals(staged.size + nested.size, reported.last().second)
        assertTrue(reported.zipWithNext().all { (before, after) -> after.first >= before.first && after.second >= before.second })
        assertTrue(reported.all { (read, total) -> read <= total })
        // Both archives are read through, the nested one's pictures included, but for a few headers the walks skip.
        assertTrue(reported.last().first > reported.last().second * 9 / 10, "$reported")
    }

    @Test
    fun `room reserved for a picture the walk leaves unread is given back when the unpack ends`() = runBlocking {
        val storage = LimitedFileStorage(capacity = 1L shl 30)
        val unpacks = ArchiveUnpacks(storage)
        val staged = unpacks.stage(withUnknownMethod(picturesArchive(), entryName = "two.png"))
        val request = unpacks.staging.requestOf(staged)

        val unpacked = unpacks.archiveLocalSource.unpack(archive = staged, maxSize = ImportLimits.MAX_IMPORT_SIZE)

        val picture = unpacked.single().images.mapNotNull { (it.content as? IncomingContent.Staged)?.file }.single()
        assertEquals(staged.size + picture.size, unpacks.staging.ledger.reservedBy(request.id))
        assertEquals(0, unpacks.staging.ledger.outstanding())
    }

    @Test
    fun `room reserved for pictures a failed walk never reached is given back`() = runBlocking {
        val storage = LimitedFileStorage(capacity = 1L shl 30)
        val unpacks = ArchiveUnpacks(storage)
        val staged = unpacks.stage(picturesArchive())
        val request = unpacks.staging.requestOf(staged)
        var writes = 0
        storage.beforeWrite = { if (++writes == 2) throw LibraryStorageException("The disk went away.") }

        assertFailsWith<LibraryStorageException> { unpacks.archiveLocalSource.unpack(archive = staged, maxSize = ImportLimits.MAX_IMPORT_SIZE) }

        assertEquals(staged.size, unpacks.staging.ledger.reservedBy(request.id))
        assertEquals(0, unpacks.staging.ledger.outstanding())
    }

    @Test
    fun `an archive past 4 GB written without ZIP64 ends the unpack as wrapped and not as a damaged one`() = runBlocking {
        val delegate = InMemoryFileStorage()
        val endRecord = byteArrayOf(0x50, 0x4B, 5, 6) + ByteArray(18)
        val wrappedSize = 5L shl 30
        // Every staged archive reads as the end record of a 5 GiB file with no ZIP64 locator before it.
        val storage = object : FileStorage by delegate {
            override suspend fun openSource(directory: StorageDirectory, name: String) = object : FileSource {
                override val size = wrappedSize

                override suspend fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Int {
                    val count = minOf(length.toLong(), size - position).toInt().coerceAtLeast(0)
                    for (index in 0 until count) {
                        val at = position + index - (size - endRecord.size)
                        buffer[offset + index] = if (at >= 0) endRecord[at.toInt()] else 0
                    }
                    return count
                }

                override suspend fun close() = Unit
            }
        }
        val unpacks = ArchiveUnpacks(storage)
        val staged = unpacks.stage(picturesArchive())

        assertFailsWith<WrappedArchiveException> { unpacks.archiveLocalSource.unpack(archive = staged, maxSize = ImportLimits.MAX_IMPORT_SIZE) }

        assertEquals(listOf(staged.name), unpacks.stagedNames())
    }

    @Test
    fun `an archive cut off as a broken download leaves it cannot be opened and leaves nothing of the unpack staged`() = runBlocking {
        val unpacks = ArchiveUnpacks(JvmFileStorage(root))
        val staged = unpacks.stage(songsArchive().copyOf(CUT_OFF_SIZE))

        assertFailsWith<ZipException> { unpacks.archiveLocalSource.unpack(archive = staged, maxSize = ImportLimits.MAX_IMPORT_SIZE) }

        assertEquals(listOf(staged.name), unpacks.stagedNames())
    }

    @Test
    fun `an archive with nothing but entries protected by a password cannot be opened`() = runBlocking {
        val unpacks = ArchiveUnpacks(JvmFileStorage(root))
        val staged = unpacks.stage(withPassword(songsArchive(), "a.cho", "b.cho"))

        assertFailsWith<ProtectedArchiveException> { unpacks.archiveLocalSource.unpack(archive = staged, maxSize = ImportLimits.MAX_IMPORT_SIZE) }
        assertEquals(listOf(staged.name), unpacks.stagedNames())
    }

    @Test
    fun `an archive with some entries protected by a password is read but for those`() = runBlocking {
        val unpacked = ArchiveUnpacks(JvmFileStorage(root)).unpack(withPassword(songsArchive(), "b.cho"))

        assertEquals(listOf("a.cho", "b.cho"), unpacked.map { it.name })
        assertTrue(unpacked.first().bytes.isNotEmpty())
        assertEquals(ImportedFile.unread("b.cho", ImportedFile.UnreadReason.COULD_NOT_READ), unpacked.last())
    }

    @Test
    fun `a nested archive cut off or protected by a password is reported by its name as one that could not be opened`() = runBlocking {
        val archive = ZipWriter.write(
            listOf(
                ZipEntry("song.cho", "{title: Song}".encodeToByteArray()),
                ZipEntry("cut.zip", songsArchive().copyOf(CUT_OFF_SIZE)),
                ZipEntry("locked.zip", withPassword(songsArchive(), "a.cho", "b.cho")),
            ),
        )

        val unpacked = ArchiveUnpacks(JvmFileStorage(root)).unpack(archive)

        assertEquals(
            listOf(ImportedFile.unread("cut.zip", ImportedFile.UnreadReason.UNOPENED_ARCHIVE), ImportedFile.unread("locked.zip", ImportedFile.UnreadReason.UNOPENED_ARCHIVE)),
            unpacked.drop(1),
        )
        assertEquals("song.cho", unpacked.first().name)
    }

    /** [archive] with the entries called [entryNames] marked in their central headers as encrypted, as a password leaves them. */
    private fun withPassword(archive: ByteArray, vararg entryNames: String): ByteArray {
        val bytes = archive.copyOf()
        fun u16(at: Int) = (bytes[at].toInt() and 0xFF) or ((bytes[at + 1].toInt() and 0xFF) shl 8)
        fun u32(at: Int) = u16(at) or (u16(at + 2) shl 16)
        val names = entryNames.map { it.encodeToByteArray() }
        for (at in 0 until bytes.size - 4) {
            if (u32(at) == CENTRAL_HEADER_SIGNATURE && names.any { bytes.copyOfRange(at + 46, at + 46 + u16(at + 28)).contentEquals(it) }) {
                bytes[at + 8] = (bytes[at + 8].toInt() or ENCRYPTED_FLAG).toByte()
            }
        }
        return bytes
    }

    /** Two songs of random text, which nothing compresses, so that the archive is several times [CUT_OFF_SIZE]. */
    @OptIn(ExperimentalStdlibApi::class)
    private suspend fun songsArchive() = ZipWriter.write(
        listOf(
            ZipEntry("a.cho", "{title: A}\n${Random(1).nextBytes(6_000).toHexString()}\n".encodeToByteArray()),
            ZipEntry("b.cho", "{title: B}\n${Random(2).nextBytes(6_000).toHexString()}\n".encodeToByteArray()),
        ),
    )

    /**
     * [archive] with the entry called [entryName] marked as compressed by a method no reader knows, in its local and its
     * central header, so that a walk leaves it out before opening a sink for it.
     */
    private fun withUnknownMethod(archive: ByteArray, entryName: String): ByteArray {
        val bytes = archive.copyOf()
        fun u16(at: Int) = (bytes[at].toInt() and 0xFF) or ((bytes[at + 1].toInt() and 0xFF) shl 8)
        fun u32(at: Int) = u16(at) or (u16(at + 2) shl 16)
        val name = entryName.encodeToByteArray()
        var at = 0
        while (at < bytes.size - 4) {
            if (u32(at) == CENTRAL_HEADER_SIGNATURE && bytes.copyOfRange(at + 46, at + 46 + u16(at + 28)).contentEquals(name)) {
                bytes[at + 10] = UNKNOWN_METHOD
                bytes[u32(at + 42) + 8] = UNKNOWN_METHOD
                return bytes
            }
            at++
        }
        error("No entry called \"$entryName\".")
    }

    /** A song naming two pictures of 100 kB each, which take several writes to stage. */
    private suspend fun picturesArchive() = ZipWriter.write(
        listOf(
            ZipEntry("a.cho", "{title: A}\n{image: src=one.png}\n{image: src=two.png}\n".encodeToByteArray()),
            ZipEntry("one.png", Random(1).nextBytes(100_000)),
            ZipEntry("two.png", Random(2).nextBytes(100_000)),
        ),
    )

    private fun folders(count: Int) = List(count) { ZipEntry("f$it/", ByteArray(0)) }

    @OptIn(ExperimentalStdlibApi::class)
    private fun longFolders(count: Int, nameLength: Int, seed: Int): List<ZipEntry> {
        val random = Random(seed)
        return List(count) { ZipEntry(random.nextBytes(nameLength / 2).toHexString() + "/", ByteArray(0)) }
    }

    private companion object {
        const val CENTRAL_HEADER_SIGNATURE = 0x02014b50
        const val UNKNOWN_METHOD: Byte = 99
        const val ENCRYPTED_FLAG = 0x01

        /** Where a broken download stopped. */
        const val CUT_OFF_SIZE = 5 * 1024
    }
}
