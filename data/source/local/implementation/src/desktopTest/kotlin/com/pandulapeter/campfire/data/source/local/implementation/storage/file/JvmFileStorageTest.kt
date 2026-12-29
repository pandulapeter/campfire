/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.storage.file

import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.file.AccessDeniedException
import java.nio.file.FileSystemException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import kotlin.test.AfterTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What only the file system implementation the JVM platforms share does, against a temporary directory: Windows' names
 * and refusals, permissions, and its own temporary files. The contract every platform keeps is [FileStorageContractTest].
 */
class JvmFileStorageTest {

    private val root: File = Files.createTempDirectory("campfire-file-storage").toFile()
    private val fileStorage = JvmFileStorage(root)

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `removes the temporary files an earlier run left behind`() = runBlocking {
        val songs = root.resolve("library/songs").apply { mkdirs() }
        listOf(".campfire-123.tmp", "a.cho.456.tmp").forEach { File(songs, it).apply { writeText("leftover"); setLastModified(System.currentTimeMillis() - 2 * 60 * 60 * 1000) } }
        File(songs, "notes.tmp").writeText("user")
        File(songs, "a.cho").writeText("song")

        assertEquals(listOf("a.cho"), JvmFileStorage(root).list(StorageDirectory.SONGS).map { it.name })
        assertFalse(File(songs, ".campfire-123.tmp").exists())
        assertFalse(File(songs, "a.cho.456.tmp").exists())
        assertTrue(File(songs, "notes.tmp").exists())
    }

    @Test
    fun `reads a file many read slices long whole and byte for byte`() = runBlocking {
        val bytes = Random(7).nextBytes(3 * 64 * 1024 + 17)
        fileStorage.writeBytes(StorageDirectory.FILES, "a.bin", bytes)

        assertContentEquals(bytes, fileStorage.readBytes(StorageDirectory.FILES, "a.bin"))
    }

    @Test
    fun `writes and reads a file many slices long in one call each`() = runBlocking {
        val bytes = Random(11).nextBytes(3 * 64 * 1024 + 17)
        val sink = fileStorage.openSink(StorageDirectory.EXPORTS, "a.zip")
        sink.write(bytes, 0, bytes.size)
        sink.close()
        val source = assertNotNull(fileStorage.openSource(StorageDirectory.EXPORTS, "a.zip"))
        val read = ByteArray(bytes.size + 5)

        assertEquals(bytes.size.toLong(), sink.position)
        assertEquals(bytes.size, source.read(position = 0, buffer = read, offset = 5, length = bytes.size))
        assertContentEquals(bytes, read.copyOfRange(5, read.size))
        source.close()
    }

    @Test
    fun `stores a Windows device name under an escaped one and reports the name it was given`() = runBlocking {
        val storage = JvmFileStorage(root, isWindows = true)
        storage.writeText(StorageDirectory.SONGS, "con.cho", "content")
        storage.writeText(StorageDirectory.SONGS, "_con.cho", "other")

        assertEquals(setOf("_con.cho", "__con.cho"), root.resolve("library/songs").list()?.toSet())
        assertEquals(listOf("_con.cho", "con.cho"), storage.list(StorageDirectory.SONGS).map { it.name })
        assertEquals(setOf("_con.cho", "con.cho"), storage.listNames(StorageDirectory.SONGS).toSet())
        assertEquals("content", storage.readText(StorageDirectory.SONGS, "con.cho"))
        assertEquals("other", storage.readText(StorageDirectory.SONGS, "_con.cho"))
    }

    @Test
    fun `replaces and deletes a file Windows marked read only`() = runBlocking {
        fileStorage.writeText(StorageDirectory.SONGS, "a.cho", "old")
        fileStorage.writeText(StorageDirectory.SONGS, "b.cho", "old")
        val files = listOf("a.cho", "b.cho").map { name -> root.walk().first { it.name == name }.toPath() }
        // Only Windows' file systems keep the attribute, and only Windows refuses a replace or a deletion for it.
        assumeTrue("The file system has no read only attribute.", "dos" in files.first().fileSystem.supportedFileAttributeViews())
        files.forEach { Files.setAttribute(it, "dos:readonly", true) }

        fileStorage.writeText(StorageDirectory.SONGS, "a.cho", "new")
        fileStorage.delete(StorageDirectory.SONGS, "b.cho")

        assertEquals("new", fileStorage.readText(StorageDirectory.SONGS, "a.cho"))
        assertNull(fileStorage.readText(StorageDirectory.SONGS, "b.cho"))
    }

    @Test
    fun `reports a file it cannot read as a failure rather than as missing`() = runBlocking<Unit> {
        fileStorage.writeText(StorageDirectory.SONGS, "a.cho", "content")
        val file = root.walk().first { it.name == "a.cho" }
        file.setReadable(false)
        // Permissions mean nothing to a superuser, and the case cannot be set up there.
        assumeTrue("Permissions are not enforced.", !file.canRead())

        assertFailsWith<LibraryStorageException> { fileStorage.readText(StorageDirectory.SONGS, "a.cho") }
        assertFailsWith<LibraryStorageException> { fileStorage.readBytes(StorageDirectory.SONGS, "a.cho") }
        file.setReadable(true)
    }

    @Test
    fun `lists a file whose attributes cannot be read`() = runBlocking {
        fileStorage.writeText(StorageDirectory.SONGS, "a.cho", "content")
        val directory = root.resolve("library/songs")
        // A folder that can be listed but not searched.
        directory.setExecutable(false)
        try {
            // Permissions mean nothing to a superuser or on Windows, and the case cannot be set up there.
            assumeTrue("Permissions are not enforced.", !directory.resolve("a.cho").exists())

            assertEquals(listOf(StoredFileInfo(name = "a.cho", size = 0, lastModified = 0)), fileStorage.list(StorageDirectory.SONGS))
        } finally {
            directory.setExecutable(true)
        }
    }

    @Test
    fun `reports a directory it cannot list as a storage failure`() = runBlocking<Unit> {
        fileStorage.writeText(StorageDirectory.SONGS, "a.cho", "content")
        val directory = root.walk().first { it.name == "songs" && it.isDirectory }
        directory.setReadable(false)
        // Permissions mean nothing to a superuser or on Windows, and the case cannot be set up there.
        assumeTrue(directory.list() == null)

        assertFailsWith<LibraryStorageException> { fileStorage.list(StorageDirectory.SONGS) }
        assertFailsWith<LibraryStorageException> { fileStorage.listNames(StorageDirectory.SONGS) }
        directory.setReadable(true)
    }

    @Test
    fun `lists the files of a scan by name alone, sorted and without the temporary files of a write`() = runBlocking {
        fileStorage.writeText(StorageDirectory.SONGS, "b.cho", "{title: B}")
        fileStorage.writeText(StorageDirectory.SONGS, "a.cho", "{title: A}")
        File(root.resolve("library/songs"), ".campfire-123.tmp").writeText("leftover")

        assertEquals(listOf(ScanEntry("a.cho", null), ScanEntry("b.cho", null)), fileStorage.listForScan(StorageDirectory.SONGS))
        assertEquals(emptyList(), fileStorage.listForScan(StorageDirectory.SETLISTS))
    }

    @Test
    fun `reports a directory a scan cannot list as a storage failure`() = runBlocking<Unit> {
        fileStorage.writeText(StorageDirectory.SONGS, "a.cho", "content")
        val directory = root.walk().first { it.name == "songs" && it.isDirectory }
        directory.setReadable(false)
        // Permissions mean nothing to a superuser or on Windows, and the case cannot be set up there.
        assumeTrue(directory.list() == null)

        assertFailsWith<LibraryStorageException> { fileStorage.listForScan(StorageDirectory.SONGS) }
        directory.setReadable(true)
    }

    @Test
    fun `scans a Windows device name under the name it was given`() = runBlocking {
        val storage = JvmFileStorage(root, isWindows = true)
        storage.writeText(StorageDirectory.SONGS, "con.cho", "content")

        val entries = storage.listForScan(StorageDirectory.SONGS)

        assertEquals(listOf("con.cho"), entries.map { it.name })
        assertEquals("content", (storage.readScan(StorageDirectory.SONGS, entries, maxSize = 100L).single() as ScannedFile.Text).text)
    }

    @Test
    fun `reads a file removed just before the read as missing`() {
        assertNull(fileStorage.readingAsStorage("a.cho") { throw NoSuchFileException("a.cho") })
    }

    @Test
    fun `still reports any other failure of a read as a storage failure`() {
        assertFailsWith<LibraryStorageException> { fileStorage.readingAsStorage("a.cho") { throw AccessDeniedException("a.cho") } }
    }

    @Test
    fun `refuses to hold a name Windows cannot store`() {
        val storage = JvmFileStorage(root, isWindows = true)

        UNSTORABLE_ON_WINDOWS.forEach { assertFalse(storage.canHoldFileName(it), it) }
        assertTrue(storage.canHoldFileName("con.cho"))
        assertTrue(storage.canHoldFileName("катюша.cho"))
    }

    /** Every name that is a name at all, that is: one that is a path or nothing is refused everywhere, see the next test. */
    @Test
    fun `holds every name on a file system that is not Windows`() = runBlocking {
        val storage = JvmFileStorage(root, isWindows = false)

        UNSTORABLE_ON_WINDOWS.forEach { assertTrue(storage.canHoldFileName(it), it) }
        // Writing one needs a host whose file system takes it, which a Windows runner's does not.
        if (!System.getProperty("os.name").startsWith("Windows")) {
            storage.writeText(StorageDirectory.SONGS, "who?.cho", "content")
            assertEquals("content", storage.readText(StorageDirectory.SONGS, "who?.cho"))
        }
    }

    @Test
    fun `refuses to hold a name that is a path on every platform`() {
        listOf(true, false).forEach { isWindows ->
            val storage = JvmFileStorage(root, isWindows = isWindows)
            listOf("a\\b.cho", "a/b.cho", ".", "..", "").forEach { assertFalse(storage.canHoldFileName(it), "\"$it\" on Windows: $isWindows") }
        }
    }

    @Test
    fun `retries an operation Windows refuses while somebody else holds the file`() = runBlocking {
        var calls = 0

        val result = JvmFileStorage(root, isWindows = true).retryingWhileDenied {
            if (++calls < 3) throw AccessDeniedException("a.cho")
            "done"
        }

        assertEquals("done", result)
        assertEquals(3, calls)
    }

    @Test
    fun `retries a sharing violation and no other failure on Windows`() = runBlocking {
        val storage = JvmFileStorage(root, isWindows = true)
        var calls = 0

        storage.retryingWhileDenied { if (++calls < 3) throw FileSystemException("a.cho", null, "The file is being used by another process.") }
        assertEquals(3, calls)

        calls = 0
        assertFailsWith<NoSuchFileException> { storage.retryingWhileDenied { calls++; throw NoSuchFileException("a.cho") } }
        assertEquals(1, calls)
    }

    @Test
    fun `gives up on an operation Windows keeps refusing`() = runBlocking {
        var calls = 0

        assertFailsWith<AccessDeniedException> {
            JvmFileStorage(root, isWindows = true).retryingWhileDenied { calls++; throw AccessDeniedException("a.cho") }
        }
        assertEquals(4, calls)
    }

    @Test
    fun `does not retry a refusal outside Windows`() = runBlocking {
        var calls = 0

        assertFailsWith<AccessDeniedException> {
            JvmFileStorage(root, isWindows = false).retryingWhileDenied { calls++; throw AccessDeniedException("a.cho") }
        }
        assertEquals(1, calls)
    }

    private companion object {
        val UNSTORABLE_ON_WINDOWS = listOf(
            "who?.cho",
            "a:b.cho",
            "a*b.cho",
            "a\".cho",
            "a<b.cho",
            "a>b.cho",
            "a|b.cho",
            "a.cho ",
            "a.cho.",
            "a\u0001.cho",
        )
    }
}
