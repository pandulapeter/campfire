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

import com.pandulapeter.campfire.data.model.library.decodeLibraryText
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AccessDeniedException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.DirectoryIteratorException
import java.nio.file.FileSystemException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * The [FileStorage] of every JVM based platform, on top of [java.io.File]. The root is chosen by the `actual` factory
 * of each platform, which also makes it possible to point a test at a temporary directory.
 *
 * Writes go to a temporary file first and are moved into place afterwards, so that a crash in the middle of one leaves
 * the previous content intact instead of a half written file.
 *
 * Shared by Android and desktop through the `jvmShared` source set the `campfire-library` convention plugin declares.
 */
internal class JvmFileStorage(
    private val root: File,
    private val isWindows: Boolean = System.getProperty("os.name").orEmpty().startsWith("windows", ignoreCase = true),
) : FileStorage {

    /**
     * Each directory resolved once. It is only created by a write ([writeAtomically]): a read or a listing of one that
     * is not there answers what it answers for a file that is not there, and a folder deleted under the running app is
     * recreated by the next save, as it would be by the first one.
     */
    private val directoryFiles = ConcurrentHashMap<StorageDirectory, File>()
    private val sweptDirectories = ConcurrentHashMap.newKeySet<StorageDirectory>()

    /**
     * Windows refuses to replace or delete a file while another replace of the same name is under way, with the same
     * `AccessDeniedException` an anti-virus scanner causes: the move holds the name open without sharing deletion until
     * it is done. Sixteen saves of one song racing each other then exhaust [retryingWhileDenied] on each other alone,
     * so the app's own replacements and deletions of one name take turns, which leaves the retry only for holders
     * outside the process. Striped rather than one lock per name, so a large library does not grow a lock per song;
     * two names sharing a stripe only take turns as well. Keyed case-insensitively, as Windows and macOS name files.
     */
    private val nameLocks = Array(NAME_LOCK_STRIPES) { Mutex() }

    /**
     * One attribute read per entry, which answers whether it is a file, its size and its date at once, where asking
     * [File] for the three is three calls into the file system each. An entry whose attributes cannot be read is listed
     * all the same, see [FileStorage.list].
     */
    override suspend fun list(directory: StorageDirectory) = withContext(Dispatchers.IO) {
        listPaths(directory)
            .mapNotNull { path ->
                val name = path.fileName.toString().toLibraryName()
                try {
                    Files.readAttributes(path, BasicFileAttributes::class.java)
                        .takeIf { it.isRegularFile }
                        ?.let { StoredFileInfo(name = name, size = it.size(), lastModified = it.lastModifiedTime().toMillis()) }
                } catch (_: NoSuchFileException) {
                    // Gone since the listing, or a link to nothing.
                    null
                } catch (_: IOException) {
                    StoredFileInfo(name = name, size = 0, lastModified = 0)
                }
            }
            .sortedBy { it.name }
    }

    /** Names only: the attributes are read with each file, by [readScan], rather than all of them before the first read. */
    override suspend fun listForScan(directory: StorageDirectory) = withContext(Dispatchers.IO) {
        listPaths(directory)
            .map { path -> ScanEntry(name = path.fileName.toString().toLibraryName(), info = null) }
            .sortedBy { it.name }
    }

    /**
     * One attribute read and one read of the content per file, in parallel; the caller's batch is what bounds how many
     * are open at once. Something under the name that is not a regular file is missing, as [list] leaves it out.
     */
    override suspend fun readScan(directory: StorageDirectory, entries: List<ScanEntry>, maxSize: Long) = withContext(Dispatchers.IO) {
        coroutineScope {
            entries.map { entry ->
                async {
                    try {
                        scan(directory, entry, maxSize)
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (exception: Exception) {
                        ScannedFile.Failed(exception)
                    }
                }
            }.awaitAll()
        }
    }

    private fun scan(directory: StorageDirectory, entry: ScanEntry, maxSize: Long): ScannedFile {
        val file = file(directory, entry.name)
        val attributes = try {
            Files.readAttributes(file.toPath(), BasicFileAttributes::class.java)
        } catch (_: NoSuchFileException) {
            return ScannedFile.Missing
        } catch (exception: IOException) {
            throw LibraryStorageException("Could not access \"${entry.name}\".", exception)
        }
        if (!attributes.isRegularFile) return ScannedFile.Missing
        val info = StoredFileInfo(name = entry.name, size = attributes.size(), lastModified = attributes.lastModifiedTime().toMillis())
        if (info.size > maxSize) return ScannedFile.TooLarge(info)
        return file.readIfFile(entry.name)?.decodeLibraryText()?.let { ScannedFile.Text(info = info, text = it) } ?: ScannedFile.Missing
    }

    /** Every entry of the directory but the temporary files of writes in progress. */
    private fun listPaths(directory: StorageDirectory) = listAllPaths(directory).filterNot { it.fileName.toString().endsWith(TEMPORARY_FILE_SUFFIX) }

    /**
     * Every entry of the directory. A directory that is not there yet is the same as an empty one. One that is there but
     * cannot be listed is a failure and has to be reported as one: passing it off as an empty library would invite the
     * user to create songs in a folder the app cannot read.
     *
     * Never [File.list], which on macOS spells an accented name otherwise than the file system does on some runtimes.
     */
    private fun listAllPaths(directory: StorageDirectory): List<Path> {
        val directoryFile = directoryFile(directory)
        return try {
            Files.newDirectoryStream(directoryFile.toPath()).use { it.toList() }
        } catch (_: NoSuchFileException) {
            emptyList()
        } catch (exception: IOException) {
            throw LibraryStorageException("Could not read \"${directoryFile.absolutePath}\".", exception)
        } catch (exception: DirectoryIteratorException) {
            // One that fails part of the way through, which is no IOException.
            throw LibraryStorageException("Could not read \"${directoryFile.absolutePath}\".", exception)
        }
    }

    override suspend fun isDirectoryThere(directory: StorageDirectory) = withContext(Dispatchers.IO) {
        // Not Files.exists, which is false for a directory that cannot be checked too.
        !Files.notExists(directoryFile(directory).toPath())
    }

    override suspend fun listNames(directory: StorageDirectory) = withContext(Dispatchers.IO) {
        listAllPaths(directory).map { it.fileName.toString().toLibraryName() }
    }

    override suspend fun info(directory: StorageDirectory, name: String) = withContext(Dispatchers.IO) {
        file(directory, name).let { if (it.isFile) StoredFileInfo(name = name, size = it.length(), lastModified = it.lastModified()) else null }
    }

    override suspend fun exists(directory: StorageDirectory, name: String) = withContext(Dispatchers.IO) {
        file(directory, name).isFile
    }

    override suspend fun readText(directory: StorageDirectory, name: String) = withContext(Dispatchers.IO) {
        file(directory, name).readIfFile(name)?.decodeLibraryText()
    }

    override suspend fun readBytes(directory: StorageDirectory, name: String) = withContext(Dispatchers.IO) {
        file(directory, name).readIfFile(name)
    }

    override suspend fun writeText(directory: StorageDirectory, name: String, text: String) = withContext(Dispatchers.IO) {
        failingAsStorage(name) { writeAtomically(directory, name) { it.writeText(text) } }
    }

    override suspend fun writeBytes(directory: StorageDirectory, name: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        failingAsStorage(name) { writeAtomically(directory, name) { it.writeBytes(bytes) } }
    }

    override suspend fun openSink(directory: StorageDirectory, name: String): FileSink = withContext(Dispatchers.IO) {
        val file = file(directory, name)
        failingAsStorage(name) { Files.createDirectories(file.toPath().parent) }
        JvmFileSink(path = file.toPath(), name = name)
    }

    override suspend fun openSource(directory: StorageDirectory, name: String): FileSource? = withContext(Dispatchers.IO) {
        val file = file(directory, name)
        // READ alone: a channel opened so shares deletion on Windows, as readAllBytes' does, so an open source never
        // blocks sync's renames. A directory opens on some systems and fails on others; it is no file either way.
        val channel = try {
            readingAsStorage(name) { FileChannel.open(file.toPath(), StandardOpenOption.READ) }
        } catch (exception: LibraryStorageException) {
            if (file.isDirectory) null else throw exception
        }
        if (channel != null && file.isDirectory) channel.close()
        channel?.takeIf { it.isOpen }?.let { JvmFileSource(channel = it, name = name) }
    }

    override suspend fun moveInto(from: StorageDirectory, fromName: String, to: StorageDirectory, toName: String) = withContext(Dispatchers.IO) {
        val source = file(from, fromName).toPath()
        val target = file(to, toName).toPath()
        failingAsStorage(fromName) {
            directoryFile(to).mkdirs()
            withNameLock(to, toName) { retryingWhileDenied { clearingReadOnly(target) { moveReplacing(source, target) } } }
        }
    }

    override suspend fun copyInto(from: StorageDirectory, fromName: String, to: StorageDirectory, toName: String) = withContext(Dispatchers.IO) {
        val source = file(from, fromName).toPath()
        failingAsStorage(fromName) { writeAtomically(to, toName) { Files.copy(source, it.toPath(), StandardCopyOption.REPLACE_EXISTING) } }
    }

    override suspend fun availableSpace(directory: StorageDirectory) = withContext(Dispatchers.IO) {
        // The nearest folder that is there, since a directory is only created by its first write.
        generateSequence(directoryFile(directory)) { it.parentFile }.first { it.exists() }.usableSpace
    }

    override fun pathOf(directory: StorageDirectory, name: String): String = file(directory, name).absolutePath

    override suspend fun delete(directory: StorageDirectory, name: String) = withContext(Dispatchers.IO) {
        val file = file(directory, name)
        // Not File.delete(), whose false says nothing about why: an AccessDeniedException is a file somebody else is
        // holding open and worth retrying, and anything else belongs in the message.
        val path = file.toPath()
        failingAsStorage(name) { withNameLock(directory, name) { retryingWhileDenied { clearingReadOnly(path) { Files.deleteIfExists(path) } } } }
        Unit
    }

    /**
     * Device names are not refused here, since they are mapped (see [toStoredName]) and so can be held. These cannot:
     * no escape character exists that could not also be part of a name, and a name is a song's identity, so a mapping
     * that failed to reverse on one name would upload a second copy of that song from this device to every other one.
     * A trailing space or dot is one Windows strips, and a control character one it refuses.
     */
    override fun canHoldFileName(name: String) = isValidFileName(name) && (
        !isWindows || (name.none { it in WINDOWS_RESERVED_CHARACTERS || it < ' ' } && !name.endsWith(' ') && !name.endsWith('.'))
    )

    /**
     * Retries [operation] while Windows refuses it because somebody else is holding the file open. An anti-virus
     * scanner opens every file that appears, and a rename over it or a deletion of it is refused for as long as it
     * does - for tens of milliseconds, not for seconds. A bounded retry of one named operating-system failure rather
     * than a wait for a race to settle: the app's own reads share deletion (see [readAllBytes]), so anything still
     * holding the file is outside the process and will let go or will not. Anywhere else the same exception is a
     * permission that will not clear, and is thrown at once.
     */
    internal suspend fun <T> retryingWhileDenied(operation: () -> T): T {
        if (isWindows) {
            repeat(DENIED_RETRIES) { attempt ->
                try {
                    return operation()
                } catch (exception: FileSystemException) {
                    if (!exception.isHeldOpen()) throw exception
                    delay(DENIED_RETRY_DELAY_MILLIS shl attempt)
                }
            }
        }
        return operation()
    }

    /**
     * Whether this is one of the two ways the JDK reports a file somebody else holds open: Windows' "access denied", and
     * its sharing violation, which has no exception of its own and arrives as a plain [FileSystemException].
     */
    private fun FileSystemException.isHeldOpen() = this is AccessDeniedException || javaClass == FileSystemException::class.java

    /**
     * Not [File.readBytes], which opens a `FileInputStream`: on Windows the JDK opens one without
     * `FILE_SHARE_DELETE`, so for as long as a scan holds the stream, a rename over that file or a deletion of it is
     * refused - and a scan reads sixty-four files at a time while a sync run is writing. An NIO channel shares deletion,
     * so the same read leaves the file movable.
     *
     * Not `Files.readAllBytes` either, nor one channel read into the whole array: slices of [JVM_IO_SLICE_SIZE] keep
     * Android from holding a second copy of the file.
     */
    private fun File.readAllBytes(): ByteArray = FileChannel.open(toPath(), StandardOpenOption.READ).use { channel ->
        val size = channel.size()
        if (size > Int.MAX_VALUE - 8) throw IOException("${toPath()} is too large to read whole.")
        val bytes = ByteArray(size.toInt())
        var filled = 0
        while (filled < bytes.size) {
            val read = channel.read(ByteBuffer.wrap(bytes, filled, minOf(JVM_IO_SLICE_SIZE, bytes.size - filled)))
            if (read < 0) return@use bytes.copyOf(filled)
            filled += read
        }
        // A file that grew since its size was asked for is read to its end, as a whole read always was.
        val rest = ByteArrayOutputStream()
        val slice = ByteArray(JVM_IO_SLICE_SIZE)
        while (true) {
            val read = channel.read(ByteBuffer.wrap(slice))
            if (read < 0) break
            rest.write(slice, 0, read)
        }
        if (rest.size() == 0) bytes else bytes + rest.toByteArray()
    }

    /**
     * Read without asking first whether it is a file, which is a call into the file system per read: a file that is
     * not there answers [NoSuchFileException] (see [readingAsStorage]), and a directory under the name, which is not a
     * file either, is only asked about once the read has failed.
     */
    private fun File.readIfFile(name: String): ByteArray? = try {
        readingAsStorage(name) { readAllBytes() }
    } catch (exception: LibraryStorageException) {
        if (isDirectory) null else throw exception
    }

    private suspend fun writeAtomically(directory: StorageDirectory, name: String, write: (File) -> Unit) {
        directoryFile(directory).mkdirs()
        val target = file(directory, name).toPath()
        // A name of its own per write, so two writes of one file cannot share a temporary file.
        val temporary = Files.createTempFile(target.parent, TEMPORARY_FILE_PREFIX, TEMPORARY_FILE_SUFFIX)
        try {
            write(temporary.toFile())
            // Flushed to the device before the rename, or a power loss right after could keep the name and lose the bytes.
            FileChannel.open(temporary, StandardOpenOption.WRITE).use { it.force(true) }
            withNameLock(directory, name) { retryingWhileDenied { clearingReadOnly(target) { moveReplacing(temporary, target) } } }
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    /**
     * [operation] on [target], run once more with Windows' read-only attribute taken off [target] where that is what
     * refused it. The attribute is no permission but a flag a file keeps when it is copied in from a read-only source,
     * and Windows refuses every replacement and deletion of a file carrying it: a song copied into the library that way
     * could never be saved, deleted, or updated by sync, each attempt failing as a file held open. The library is the
     * app's own folder, so a write it was asked for wins over the flag, as it does over the file's previous content.
     */
    private fun <T> clearingReadOnly(target: Path, operation: () -> T): T = try {
        operation()
    } catch (exception: AccessDeniedException) {
        if (!isWindows || !target.isReadOnlyOnWindows()) throw exception
        Files.setAttribute(target, DOS_READ_ONLY, false)
        operation()
    }

    private fun Path.isReadOnlyOnWindows() =
        "dos" in fileSystem.supportedFileAttributeViews() && Files.exists(this) && Files.getAttribute(this, DOS_READ_ONLY) == true

    private fun moveReplacing(source: Path, target: Path) {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            // Some file systems (network shares, some Android storage) cannot do it in one step; the plain move still
            // never leaves the target truncated, since it copies first and replaces at the end.
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private suspend inline fun <T> withNameLock(directory: StorageDirectory, name: String, operation: () -> T): T {
        val key = directory.name + '/' + name.lowercase(Locale.ROOT)
        return nameLocks[Math.floorMod(key.hashCode(), NAME_LOCK_STRIPES)].withLock { operation() }
    }

    /** A file that is there but will not be read or written is a failure of the storage, not of whoever asked. */
    private inline fun <T> failingAsStorage(name: String, operation: () -> T): T = try {
        operation()
    } catch (exception: IOException) {
        throw LibraryStorageException("Could not access \"$name\".", exception.asStorageCause())
    }

    /**
     * [failingAsStorage] for a read, which has one more answer: a file that is not there, or was removed just before
     * the read, is not there, and null is what the contract says about a file that is not there. Anything else is a
     * file that is there and could not be read. Internal so that the test can hand it the exception.
     */
    internal inline fun <T : Any> readingAsStorage(name: String, read: () -> T): T? = try {
        read()
    } catch (_: NoSuchFileException) {
        null
    } catch (exception: IOException) {
        throw LibraryStorageException("Could not access \"$name\".", exception)
    }

    private fun file(directory: StorageDirectory, name: String): File {
        requireValidFileName(name)
        return File(directoryFile(directory), name.toStoredName())
    }

    private fun directoryFile(directory: StorageDirectory) = directoryFiles
        .getOrPut(directory) { directory.pathSegments.fold(root) { parent, segment -> File(parent, segment) } }
        .also { if (sweptDirectories.add(directory)) removeLeftovers(it) }

    private fun removeLeftovers(directoryFile: File) {
        val newestLeftover = System.currentTimeMillis() - LEFTOVER_AGE_MILLIS
        directoryFile.listFiles { _, name -> LEFTOVER_NAME.matches(name) }
            ?.filter { it.isFile && it.lastModified() in 1..newestLeftover }
            ?.forEach { it.delete() }
    }

    private fun String.toStoredName() = if (isWindows && trimStart(DEVICE_NAME_ESCAPE).isDeviceName()) DEVICE_NAME_ESCAPE + this else this

    private fun String.toLibraryName() = if (isWindows && startsWith(DEVICE_NAME_ESCAPE) && trimStart(DEVICE_NAME_ESCAPE).isDeviceName()) drop(1) else this

    private fun String.isDeviceName() = DEVICE_NAME.matches(substringBefore('.').trimEnd(' '))

    private companion object {

        const val TEMPORARY_FILE_PREFIX = ".campfire-"
        const val TEMPORARY_FILE_SUFFIX = ".tmp"
        val LEFTOVER_NAME = Regex("""\.campfire-\d+\.tmp|.+\.\d+\.tmp""")
        const val LEFTOVER_AGE_MILLIS = 60L * 60L * 1000L
        const val DEVICE_NAME_ESCAPE = '_'
        /** The characters Windows refuses in a file name; `/` and `\` are already refused everywhere by `requireValidFileName`. */
        const val WINDOWS_RESERVED_CHARACTERS = "?:*\"<>|"
        const val DOS_READ_ONLY = "dos:readonly"
        const val DENIED_RETRIES = 3
        const val DENIED_RETRY_DELAY_MILLIS = 20L
        const val NAME_LOCK_STRIPES = 64
        val DEVICE_NAME = Regex("""con|prn|aux|nul|(com|lpt)[0-9¹²³]""", RegexOption.IGNORE_CASE)
    }
}
