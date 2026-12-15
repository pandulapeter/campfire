/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import com.pandulapeter.campfire.data.model.OutOfSpaceException
import com.pandulapeter.campfire.data.model.importing.ReceivedArchive
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.importing.StagingRefusedException
import com.pandulapeter.campfire.data.model.isOutOfSpace
import com.pandulapeter.campfire.domain.api.importing.DeleteImportStagingUseCase
import com.pandulapeter.campfire.domain.api.importing.ReceiveImportArchiveUseCase
import com.pandulapeter.campfire.presentation.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The copy Android and the desktop receive an archive with ([copyInto], [receiveStream]) through the [ArchiveReceiver]'s
 * job, over a staging that keeps what it is written in memory, as the real one keeps it on disk: whatever ends a copy but
 * its end leaves nothing staged, and the stream is closed however it ends. Real threads (the copy is blocking I/O), so
 * every wait is bounded.
 */
class ArchiveCopyTest {

    private val staged = mutableMapOf<String, ByteArray>()
    private val deleted = mutableListOf<StagedFile>()
    private var room = Long.MAX_VALUE

    /** Numbers the staged archives: two files received at once on the receiver's threads must never share one. */
    private val sessions = AtomicInteger()

    private val receiver = ArchiveReceiver(
        scope = ApplicationScope(CoroutineScope(SupervisorJob() + Dispatchers.Default)),
        receiveImportArchive = object : ReceiveImportArchiveUseCase {
            override suspend fun invoke(announcedSize: Long?): ReceivedArchive {
                if (announcedSize != null && announcedSize > room) throw StagingRefusedException.NoSpace(announcedSize)
                return MemoryArchive("session-${sessions.incrementAndGet()}-1.zip")
            }
        },
        deleteImportStaging = object : DeleteImportStagingUseCase {
            override suspend fun invoke(files: Collection<StagedFile>) {
                deleted += files
                files.forEach { staged -= it.name }
            }
        },
    )

    private inner class MemoryArchive(private val name: String, private val onEnd: () -> Unit = {}) : ReceivedArchive {

        private var isFinished = false

        init {
            synchronized(staged) { staged[name] = ByteArray(0) }
        }

        override suspend fun write(bytes: ByteArray, offset: Int, length: Int) = synchronized(staged) {
            val written = staged.getValue(name) + bytes.copyOfRange(offset, offset + length)
            if (written.size > room) {
                staged -= name
                throw IOException("No space left on device", OutOfSpaceException())
            }
            staged[name] = written
        }

        override suspend fun take(file: Any, size: Long, onProgress: (Long) -> Unit) = throw UnsupportedOperationException()

        override suspend fun finish(): StagedFile {
            isFinished = true
            onEnd()
            return StagedFile(name = name, size = staged.getValue(name).size.toLong(), sha256Hex = null)
        }

        override suspend fun abandon() {
            if (isFinished) return
            synchronized(staged) { staged -= name }
            onEnd()
        }
    }

    /** A stream that says when it was closed. */
    private class TrackedStream(private val input: InputStream) : InputStream() {
        var isClosed = false

        override fun read() = input.read()

        override fun read(b: ByteArray, off: Int, len: Int) = input.read(b, off, len)

        override fun close() {
            isClosed = true
            input.close()
        }
    }

    private fun bytes(size: Int) = Random(size).nextBytes(size)

    @Test
    fun `an archive is copied whole after its head and the stream closed`() = runBlocking<Unit> {
        val content = bytes(700 * 1024)
        val input = TrackedStream(ByteArrayInputStream(content, 512, content.size - 512))

        val file = receiver.receiveStream(name = "library.zip", size = content.size.toLong(), head = content.copyOf(512), input = input)
        val archive = withTimeout(TIMEOUT) { assertNotNull(file.receiving).await() }

        assertContentEquals(content, staged[archive.name])
        assertEquals(content.size.toLong(), archive.size)
        assertEquals(content.size.toLong(), file.receiving!!.receivedBytes.value)
        assertTrue(input.isClosed)
    }

    @Test
    fun `a copy awaited while its stream is being closed ends only once it is`() = runBlocking<Unit> {
        val closing = CountDownLatch(1)
        val isClosed = AtomicBoolean(false)
        val file = receiver.receiveStream(
            name = "library.zip",
            size = null,
            head = ByteArray(0),
            input = ByteArrayInputStream(bytes(10)),
            close = {
                closing.countDown()
                Thread.sleep(200)
                isClosed.set(true)
            },
        )

        assertTrue(closing.await(TIMEOUT, TimeUnit.MILLISECONDS))
        withTimeout(TIMEOUT) { file.receiving!!.await() }

        assertTrue(isClosed.get())
    }

    @Test
    fun `a copy shorter than its announced size fails with nothing staged`() = runBlocking<Unit> {
        val content = bytes(100_000)
        val input = TrackedStream(ByteArrayInputStream(content, 0, 60_000))

        val file = receiver.receiveStream(name = "library.zip", size = content.size.toLong(), head = ByteArray(0), input = input)

        assertFailsWith<IOException> { withTimeout(TIMEOUT) { file.receiving!!.await() } }
        assertTrue(staged.isEmpty())
        assertTrue(input.isClosed)
    }

    @Test
    fun `a copy of no announced size is taken as long as it is`() = runBlocking<Unit> {
        val content = bytes(100_000)

        val file = receiver.receiveStream(name = "library.zip", size = null, head = ByteArray(0), input = ByteArrayInputStream(content))

        assertContentEquals(content, staged[withTimeout(TIMEOUT) { file.receiving!!.await() }.name])
    }

    @Test
    fun `a disk filling up during the copy fails as out of space with nothing staged`() = runBlocking<Unit> {
        room = 300_000
        val input = TrackedStream(ByteArrayInputStream(bytes(1_000_000)))

        val file = receiver.receiveStream(name = "library.zip", size = null, head = ByteArray(0), input = input)

        val failure = assertFailsWith<IOException> { withTimeout(TIMEOUT) { file.receiving!!.await() } }
        assertTrue(failure.isOutOfSpace())
        assertTrue(staged.isEmpty())
        assertTrue(input.isClosed)
    }

    @Test
    fun `an archive announced larger than the room is refused before anything is copied`() = runBlocking<Unit> {
        room = 1000
        val input = TrackedStream(ByteArrayInputStream(bytes(10)))

        val file = receiver.receiveStream(name = "library.zip", size = 2000, head = ByteArray(0), input = input)

        assertFailsWith<StagingRefusedException.NoSpace> { withTimeout(TIMEOUT) { file.receiving!!.await() } }
        assertTrue(staged.isEmpty())
        assertTrue(input.isClosed)
    }

    /**
     * A pipe whose writer stalls after [head]: a read then blocks until the stream is closed, as Android's file streams
     * wake a thread blocked on their descriptor when it is closed.
     */
    private class StalledPipe(private val head: ByteArray) : InputStream() {
        private val closed = CountDownLatch(1)
        private var position = 0

        override fun read() = throw UnsupportedOperationException()

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (position < head.size) {
                val count = minOf(len, head.size - position)
                head.copyInto(b, off, position, position + count)
                position += count
                return count
            }
            closed.await()
            throw IOException("The stream was closed.")
        }

        override fun close() = closed.countDown()
    }

    @Test
    fun `discarding a copy midway on a stalled stream ends it with nothing staged`() = runBlocking<Unit> {
        val input = TrackedStream(StalledPipe(bytes(1000)))

        val file = receiver.receiveStream(name = "library.zip", size = null, head = ByteArray(0), input = input)
        withTimeout(TIMEOUT) { while (file.receiving!!.receivedBytes.value < 1000) Thread.sleep(5) }
        withTimeout(TIMEOUT) { file.receiving!!.discard() }

        assertTrue(input.isClosed)
        assertTrue(staged.isEmpty())
        assertFailsWith<IllegalStateException> { file.receiving!!.await() }
    }

    @Test
    fun `discarding a finished copy deletes its archive`() = runBlocking<Unit> {
        val file = receiver.receiveStream(name = "library.zip", size = null, head = ByteArray(0), input = ByteArrayInputStream(bytes(10)))
        val archive = withTimeout(TIMEOUT) { file.receiving!!.await() }

        file.receiving!!.discard()

        assertEquals(listOf(archive), deleted)
        assertTrue(staged.isEmpty())
    }

    @Test
    fun `a head is read whole across short reads and only as far as a short stream goes`() {
        val content = bytes(2000)
        // A stream that hands over a few bytes a read, as a pipe does.
        val trickling = object : InputStream() {
            private val input = ByteArrayInputStream(content)

            override fun read() = input.read()

            override fun read(b: ByteArray, off: Int, len: Int) = input.read(b, off, minOf(len, 7))
        }

        assertContentEquals(content.copyOf(512), trickling.readHead())
        assertContentEquals(content.copyOf(100), ByteArrayInputStream(content, 0, 100).readHead())
    }

    @Test
    fun `the desktop intake stages an archive and reads a song whole`() = runBlocking<Unit> {
        val folder = Files.createTempDirectory("campfire-intake").toFile().apply { deleteOnExit() }
        val archiveBytes = byteArrayOf(0x50, 0x4B, 3, 4) + bytes(5000)
        val archive = folder.resolve("backup.json").apply { writeBytes(archiveBytes) }
        val song = folder.resolve("a.cho").apply { writeText("{title: A}") }

        val files = listOf(archive.absolutePath, song.absolutePath).readAsImportedFiles(receiver = receiver)

        assertContentEquals(archiveBytes, staged[withTimeout(TIMEOUT) { assertNotNull(files[0].receiving).await() }.name])
        assertNull(files[1].receiving)
        assertContentEquals("{title: A}".encodeToByteArray(), files[1].bytes)
        assertTrue(archive.delete(), "The copy left the file open.")
    }

    @Test
    fun `the desktop intake finds the files a song names beside it and nothing outside its folder`() = runBlocking<Unit> {
        val parent = Files.createTempDirectory("campfire-intake").toFile().apply { deleteOnExit() }
        val folder = parent.resolve("songs").apply { resolve("images").mkdirs() }
        parent.resolve("secret.pdf").writeText("secret")
        folder.resolve("images/take.mp3").writeBytes(bytes(5000))
        folder.resolve("images/unnamed.mp3").writeBytes(bytes(10))
        Files.createSymbolicLink(folder.resolve("link.pdf").toPath(), parent.resolve("secret.pdf").toPath())
        val song = folder.resolve("a.cho").apply {
            writeText("{title: A}\n{meta: attachment take.mp3}\n{meta: attachment link.pdf}\n{image: src=../secret.pdf}\n{image: src=${parent.resolve("secret.pdf")}}\n")
        }

        val alone = listOf(song.absolutePath).readAsImportedFiles(receiver = receiver)
        val inFolder = listOf(folder.absolutePath).readAsImportedFiles(receiver = receiver)

        assertEquals(listOf("a.cho", "take.mp3"), alone.map { it.name })
        assertContentEquals(bytes(5000), staged[withTimeout(TIMEOUT) { assertNotNull(alone[1].receiving).await() }.name])
        assertTrue(alone[1].isCompanion)
        assertEquals(listOf("take.mp3"), inFolder.filter { it.receiving != null }.map { it.name })
        inFolder.forEach { file -> file.receiving?.let { withTimeout(TIMEOUT) { it.await() } } }
    }

    @Test
    fun `the desktop intake says which folder each file lay in`() = runBlocking<Unit> {
        val parent = Files.createTempDirectory("campfire-intake").toFile().apply { deleteOnExit() }
        val folders = listOf("A", "B").map { name ->
            parent.resolve(name).apply {
                mkdirs()
                resolve("cover.png").writeBytes(bytes(600))
                resolve("$name.cho").writeText("{title: $name}\n{image: src=cover.png}\n")
            }
        }

        val files = folders.map { it.absolutePath }.readAsImportedFiles(receiver = receiver)
        files.forEach { file -> file.receiving?.let { withTimeout(TIMEOUT) { it.await() } } }

        val (folderOfA, folderOfB) = folders.map { it.toPath().toRealPath().toString().replace('\\', '/') }
        assertEquals(
            setOf("A.cho" to folderOfA, "cover.png" to folderOfA, "B.cho" to folderOfB, "cover.png" to folderOfB),
            files.map { it.name to it.folder }.toSet(),
        )
        assertEquals(4, files.size)
    }

    /** A receiver whose jobs run on the test's scheduler, saying how many archives are [opened] and how many have [ended]. */
    private fun TestScope.countingReceiver(opened: AtomicInteger, ended: AtomicInteger, onOpened: () -> Unit = {}) = ArchiveReceiver(
        scope = ApplicationScope(CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))),
        receiveImportArchive = object : ReceiveImportArchiveUseCase {
            override suspend fun invoke(announcedSize: Long?): ReceivedArchive {
                val number = opened.incrementAndGet()
                onOpened()
                return MemoryArchive(name = "$number", onEnd = { ended.incrementAndGet() })
            }
        },
        deleteImportStaging = object : DeleteImportStagingUseCase {
            override suspend fun invoke(files: Collection<StagedFile>) = Unit
        },
    )

    @Test
    fun `the desktop intake receives the files beside songs a few at a time`() = runTest {
        val opened = AtomicInteger()
        val ended = AtomicInteger()
        var mostOpen = 0
        val receiver = countingReceiver(opened, ended, onOpened = { mostOpen = maxOf(mostOpen, opened.get() - ended.get()) })
        val folder = Files.createTempDirectory("campfire-intake").toFile().apply { deleteOnExit() }
        val songs = (1..40).map { index ->
            folder.resolve("p$index.png").writeBytes(bytes(600 + index))
            folder.resolve("s$index.cho").apply { writeText("{title: S$index}\n{image: src=p$index.png}\n") }
        }

        val companions = songs.map { it.absolutePath }.readAsImportedFiles(receiver = receiver).filter { it.receiving != null }
        val received = companions.map { it.name to it.receiving!!.await() }

        assertEquals((1..40).map { "p$it.png" }, received.map { it.first })
        received.forEachIndexed { index, (_, file) -> assertContentEquals(bytes(601 + index), staged[file.name]) }
        assertTrue(mostOpen <= 4, "$mostOpen received at once")
    }

    @Test
    fun `a companion discarded while it waits for its turn opens nothing`() = runTest {
        val opened = AtomicInteger()
        val receiver = countingReceiver(opened, ended = AtomicInteger())
        val companions = (1..8).map { receiver.receiveCompanion(name = "p$it.png", announcedSize = 1) { awaitCancellation() } }
        runCurrent()
        assertEquals(4, opened.get())

        companions.asReversed().forEach { it.receiving!!.discard() }
        runCurrent()

        assertEquals(4, opened.get())
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
