/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.library

import com.pandulapeter.campfire.data.model.OutOfSpaceException
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.implementation.InMemoryFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileSink
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What goes wrong with a write of the library, see [FaultyFileStorage]. */
internal enum class Fault {
    /** One write or deletion fails, and the next one works again. */
    ERROR,

    /** Every write from then on is refused for room, while deletions still work. */
    FULL,

    /** The process ends before the write, and nothing after it reaches the disk. */
    DEATH,
}

/** Thrown by a storage whose process is dead: no `Exception`, so that no handler of the code under test runs on. */
internal class ProcessDeath : Error()

/**
 * One process's view of [disk], which outlives it. Every write is whole or not made, as [FileStorage] promises for the
 * library's folders; what [arm] sets up is which of them is the first not to be made, and how. Only what an operation
 * writes itself is counted, never the pruning of pictures, which runs beside it at moments of its own.
 */
internal class FaultyFileStorage(private val disk: InMemoryFileStorage) : FileStorage by disk {

    private val mutex = Mutex()
    private var fault: Fault? = null
    private var writesLeft = 0
    private var isDead = false

    /** Whether the fault [arm] set up has happened. */
    var hasTripped = false
        private set

    fun arm(fault: Fault, writesBefore: Int) {
        this.fault = fault
        writesLeft = writesBefore
        hasTripped = false
    }

    fun heal() {
        fault = null
        hasTripped = false
    }

    /** Ends the process this storage belongs to, for whatever it still runs. */
    suspend fun kill() = mutex.withLock {
        isDead = true
    }

    private suspend fun <T> reading(read: suspend () -> T): T = mutex.withLock {
        if (isDead) throw ProcessDeath()
        read()
    }

    private suspend fun <T> writing(directory: StorageDirectory, isDeletion: Boolean = false, isCounted: Boolean = true, write: suspend () -> T): T = mutex.withLock {
        if (isDead) throw ProcessDeath()
        if (isCounted && directory in COUNTED) step(isDeletion)
        write()
    }

    private fun step(isDeletion: Boolean) {
        val fault = fault ?: return
        if (writesLeft-- > 0) return
        when (fault) {
            Fault.ERROR -> {
                this.fault = null
                hasTripped = true
                throw LibraryStorageException("The write failed.")
            }

            Fault.FULL -> if (!isDeletion) {
                hasTripped = true
                throw LibraryStorageException("The write failed for room.", OutOfSpaceException())
            }

            Fault.DEATH -> {
                hasTripped = true
                isDead = true
                throw ProcessDeath()
            }
        }
    }

    override suspend fun list(directory: StorageDirectory) = reading { disk.list(directory) }

    override suspend fun listNames(directory: StorageDirectory) = reading { disk.listNames(directory) }

    override suspend fun info(directory: StorageDirectory, name: String) = reading { disk.info(directory, name) }

    override suspend fun exists(directory: StorageDirectory, name: String) = reading { disk.exists(directory, name) }

    override suspend fun readText(directory: StorageDirectory, name: String) = reading { disk.readText(directory, name) }

    override suspend fun readBytes(directory: StorageDirectory, name: String) = reading { disk.readBytes(directory, name) }

    override suspend fun openSource(directory: StorageDirectory, name: String) = reading { disk.openSource(directory, name) }

    override suspend fun writeText(directory: StorageDirectory, name: String, text: String) = writing(directory) { disk.writeText(directory, name, text) }

    override suspend fun writeBytes(directory: StorageDirectory, name: String, bytes: ByteArray) = writing(directory) { disk.writeBytes(directory, name, bytes) }

    override suspend fun moveInto(from: StorageDirectory, fromName: String, to: StorageDirectory, toName: String) =
        writing(to) { disk.moveInto(from, fromName, to, toName) }

    override suspend fun copyInto(from: StorageDirectory, fromName: String, to: StorageDirectory, toName: String) =
        writing(to) { disk.copyInto(from, fromName, to, toName) }

    override suspend fun delete(directory: StorageDirectory, name: String) =
        writing(directory, isDeletion = true, isCounted = directory != StorageDirectory.FILES) { disk.delete(directory, name) }

    override suspend fun openSink(directory: StorageDirectory, name: String): FileSink {
        val sink = writing(directory) { disk.openSink(directory, name) }
        return object : FileSink by sink {
            override suspend fun write(bytes: ByteArray, offset: Int, length: Int) = writing(directory) { sink.write(bytes, offset, length) }

            override suspend fun abandon() = writing(directory) { sink.abandon() }
        }
    }

    private companion object {
        /** What the user is promised: the library, what was deleted from it, and the preferences kept for its songs. */
        val COUNTED = setOf(
            StorageDirectory.SONGS,
            StorageDirectory.SETLISTS,
            StorageDirectory.STYLES,
            StorageDirectory.FILES,
            StorageDirectory.DELETED,
            StorageDirectory.PREFERENCES,
        )
    }
}
