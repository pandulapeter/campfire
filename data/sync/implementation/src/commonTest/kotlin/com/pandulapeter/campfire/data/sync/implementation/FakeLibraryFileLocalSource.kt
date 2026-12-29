/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalTime::class)

package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.sync.implementation.run.SyncEngine
import com.pandulapeter.campfire.data.model.OutOfSpaceException
import com.pandulapeter.campfire.data.model.library.LibraryFile
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * The library held in memory, for running [SyncEngine] against. [onRead] runs before a read answers, which is where a
 * test makes a file that is there impossible to read, and [onWrite] before a write is stored, with the name it chose,
 * which is where a test makes the disk full, and [onDelete] before a deletion, [onDeleted] once one removed a file, and [onWritten] once a write is stored. The last two may suspend, which is
 * where a test lets the app write a file in the middle of the engine's own change to it. [canHoldFileName] is where a
 * test makes a Windows PC, and [naming] how the platform's file system compares names: [files] is the directory as it
 * lists, and every call finds a name the way that file system would. What the real source answers on top of the file
 * system is answered the way `LibraryFileLocalSourceImpl` and `uniqueName` answer it: a free name, and a numbered
 * variant of one, under any case or Unicode form, and an existing spelling as the file system's own check finds it.
 * A file the test puts where none was, through [put] or [files], is marked in [createdFiles] as the app marks what the user
 * puts there; what the source writes for sync never is. A file written through [put] or the source is listed as modified at [clock]'s time then, where a test gives one; every
 * other file as 0, as the web lists every file.
 */
internal class FakeLibraryFileLocalSource(
    files: Map<SyncKey, ByteArray> = emptyMap(),
    var onRead: suspend (SyncKey) -> Unit = {},
    var onWrite: suspend (SyncKey) -> Unit = {},
    var onDelete: suspend (SyncKey) -> Unit = {},
    var onDeleted: (SyncKey) -> Unit = {},
    var onWritten: (SyncKey) -> Unit = {},
    private val canHoldFileName: (String) -> Boolean = { true },
    naming: FileSystemNaming = FileSystemNaming.EXACT,
    private val clock: Clock? = null,
) : LibraryFileLocalSource {

    var naming = naming
        private set

    val createdFiles = FakeCreatedFiles()

    private val stored = files.toMutableMap()

    val files: MutableMap<SyncKey, ByteArray> = object : MutableMap<SyncKey, ByteArray> by stored {

        override fun put(key: SyncKey, value: ByteArray): ByteArray? {
            markIfNew(key)
            return stored.put(key, value)
        }

        override fun putAll(from: Map<out SyncKey, ByteArray>) = from.forEach { (key, bytes) -> put(key, bytes) }
    }

    /** The collections whose folder is not there. */
    var missingFolders = emptySet<SyncCollection>()

    /** The most bytes a write may hold before it is refused as a full disk refuses it, or null for a disk with room for all. */
    var maxWrittenSize: Int? = null

    private val modifiedAt = mutableMapOf<SyncKey, Long>()

    /** The key [kind] / [name] finds on this file system, or null for a name no file answers to. */
    fun held(kind: SyncCollection, name: String) = SyncKey(kind = kind, name = name).takeIf { it in files }
        ?: naming.key(name).let { key -> files.keys.firstOrNull { it.kind == kind && naming.key(it.name) == key } }

    /** The app is updated to a version whose storage lists the same files by [naming], which is no change of the user's. */
    fun updateNaming(naming: FileSystemNaming) {
        this.naming = naming
        val listed = stored.toMap()
        val dates = modifiedAt.toMap()
        stored.clear()
        modifiedAt.clear()
        listed.forEach { (key, bytes) -> stored[key.copy(name = naming.stored(key.name))] = bytes }
        dates.forEach { (key, date) -> modifiedAt[key.copy(name = naming.stored(key.name))] = date }
    }

    private fun markIfNew(key: SyncKey) {
        if (held(key.kind, key.name) == null) createdFiles.mark(key)
    }

    /** What a save does: the file [key] finds is replaced, under the spelling the file system leaves it, or created. */
    fun put(key: SyncKey, bytes: ByteArray): ByteArray? {
        markIfNew(key)
        return store(key, bytes)
    }

    private fun store(key: SyncKey, bytes: ByteArray): ByteArray? {
        val held = held(key.kind, key.name)
        val previous = held?.let(stored::remove)
        val written = if (held == null || naming.takesWrittenSpelling) key.copy(name = naming.stored(key.name)) else held
        stored[written] = bytes
        held?.let(modifiedAt::remove)
        clock?.let { modifiedAt[written] = it.now().toEpochMilliseconds() }
        return previous
    }

    /** What a deletion does: removes the file [key] finds. */
    fun remove(key: SyncKey) = held(key.kind, key.name)?.let { held ->
        modifiedAt -= held
        files.remove(held)
    }

    override suspend fun loadLibraryFiles() = files.filterKeys { it.kind.matches(it.name) }.map { (key, bytes) ->
        LibraryFile(kind = key.kind, name = key.name, size = bytes.size.toLong(), lastModified = modifiedAt[key] ?: 0)
    }

    override suspend fun isFolderMissing(kind: SyncCollection) = kind in missingFolders

    override suspend fun readLibraryFile(kind: SyncCollection, name: String): ByteArray? {
        val key = SyncKey(kind = kind, name = name)
        onRead(key)
        return held(kind, name)?.let(files::get)
    }

    override suspend fun libraryFileSize(kind: SyncCollection, name: String) = held(kind, name)?.let(files::get)?.size?.toLong()

    override suspend fun existingSpellingOf(kind: SyncCollection, name: String) = if (held(kind, name) != null) {
        name
    } else {
        files.keys.firstOrNull { it.kind == kind && LibraryFiles.isSameLibraryName(it.name, name) }?.name
    }

    override suspend fun writeLibraryFile(kind: SyncCollection, name: String, bytes: ByteArray) {
        val key = SyncKey(kind = kind, name = name)
        onWrite(key)
        refuseIfFull(bytes)
        store(key, bytes)
        onWritten(key)
    }

    override suspend fun writeLibraryFileToFreeName(
        kind: SyncCollection,
        desiredName: String,
        bytes: ByteArray,
        isTaken: (name: String) -> Boolean,
    ): String {
        val taken = files.keys.filter { it.kind == kind }.mapTo(mutableSetOf()) { LibraryFiles.identityKey(it.name) }
        fun isFree(candidate: String) = LibraryFiles.identityKey(candidate) !in taken && !isTaken(candidate) && held(kind, candidate) == null
        val extension = desiredName.extension()
        val base = desiredName.removeSuffix(extension)
        val name = (sequenceOf(desiredName) + generateSequence(2) { it + 1 }.map { "$base ($it)$extension" }).first(::isFree)
        val key = SyncKey(kind = kind, name = name)
        onWrite(key)
        refuseIfFull(bytes)
        store(key, bytes)
        onWritten(key)
        return name
    }

    /** The variants [writeLibraryFileToFreeName] names, under any case or Unicode form, as the real storage finds them. */
    override suspend fun numberedVariantHolding(kind: SyncCollection, name: String, bytes: ByteArray): String? {
        val extension = LibraryFiles.identityKey(name.extension())
        val base = LibraryFiles.identityKey(name.removeSuffix(name.extension()))
        val variant = Regex("""${Regex.escape(base)} \((\d+)\)${Regex.escape(extension)}""")
        return files.entries
            .filter { (key, _) -> key.kind == kind }
            .mapNotNull { (key, held) ->
                variant.matchEntire(LibraryFiles.identityKey(key.name))?.let { it.groupValues[1].toInt() to (key.name to held) }
            }
            .filter { (number, _) -> number >= 2 }
            .sortedBy { (number, _) -> number }
            .firstOrNull { (_, file) -> file.second.contentEquals(bytes) }
            ?.second
            ?.first
    }

    override suspend fun deleteLibraryFile(kind: SyncCollection, name: String) {
        val key = SyncKey(kind = kind, name = name)
        onDelete(key)
        if (remove(key) != null) onDeleted(key)
    }

    override fun canHoldFileName(kind: SyncCollection, name: String) = canHoldFileName(name)

    private fun refuseIfFull(bytes: ByteArray) {
        if (maxWrittenSize?.let { bytes.size > it } == true) throw LibraryStorageException("Could not write.", OutOfSpaceException())
    }

    /** ".setlist.json" before the part after the last dot, as the real storage reads an extension. */
    private fun String.extension() = when {
        endsWith(".setlist.json", ignoreCase = true) -> takeLast(".setlist.json".length)
        contains('.') -> substring(lastIndexOf('.'))
        else -> ""
    }
}
