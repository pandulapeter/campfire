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

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The folder as this process last read it, and how it is read: every role's folders listed one parent at a time (never
 * an `or` of parents, which Drive has answered with nothing), this process's own writes laid over that
 * ([DriveOverlay]), and [DriveListing]'s unique names, its repairs made best effort. The names are kept, by their folded
 * form, for the calls that address a file by name; a role never read is read on its own when one asks.
 */
internal class DriveFolderView(
    private val requests: DriveRequests,
    private val folders: DriveFolders,
    private val overlay: DriveOverlay,
    private val logger: Logger,
) {

    private val mutex = Mutex()
    private var library: DriveLibrary? = null
    private val named = mutableMapOf<DriveRole, MutableMap<String, DriveFile>>()

    /**
     * Every file this process has listed or written, kept after it is gone: Drive reports a file deleted for good by its id
     * alone, and the change feed has to tell a library file's deletion from a shared copy's.
     */
    private val seen = mutableMapOf<String, Pair<DriveRole, String>>()

    /** The whole folder, every role resolved, with the folders it was found in. */
    suspend fun list(): Listed = coroutineScope {
        val found = folders.find()
        val folderChildren = found.folders.filterKeys { it != DriveRole.Documents }.values.flatten()
            .map { folder -> async { folder.id to requests.children(folder.id, trashed = false) } }.awaitAll().toMap()
        // A library's own children are its documents and its collection folders: one holding either is not empty.
        val libraryChildren = found.folderIds(DriveRole.Documents).associateWith { libraryId ->
            (found.documents + found.folders.filterKeys { it != DriveRole.Documents }.values.flatten()).filter { libraryId in it.parents }
        }
        folders.tidy(found, folderChildren + libraryChildren)
        val children = found.folders.mapValues { (role, roleFolders) ->
            if (role == DriveRole.Documents) found.documents else roleFolders.flatMap { folderChildren[it.id].orEmpty() }
        }
        val listed = resolve(found, children)
        mutex.withLock {
            library = found
            named.clear()
            listed.forEach { (role, files) -> remember(role, files.associateByTo(mutableMapOf()) { LibraryFiles.identityKey(it.name) }) }
        }
        Listed(library = found, files = listed)
    }

    /** The folders the last look found, looking now where none has. */
    suspend fun library(): DriveLibrary = mutex.withLock { library } ?: list().library

    /** The file listed under [name] in [role], by its folded form; a role this process never read is read first. */
    suspend fun fileNamed(role: DriveRole, name: String): DriveFile? {
        val known = mutex.withLock { named[role] }
        val files = known ?: listRole(role)
        return files[LibraryFiles.identityKey(name)]
    }

    /** Re-reads one role alone: a document's writer looks again with it. */
    suspend fun listRole(role: DriveRole): Map<String, DriveFile> {
        val found = library()
        val raw = if (role == DriveRole.Documents) {
            found.folderIds(DriveRole.Documents).flatMap { requests.children(it, trashed = false) }.filterNot { it.isFolder }
        } else {
            found.folderIds(role).flatMap { requests.children(it, trashed = false) }
        }
        val files = resolve(found, mapOf(role to raw)).getValue(role).associateByTo(mutableMapOf()) { LibraryFiles.identityKey(it.name) }
        mutex.withLock { remember(role, files) }
        return files
    }

    /** The role and name a listing or a write of this process last knew the file [id] under, gone since or not. */
    suspend fun knownFile(id: String): Pair<DriveRole, String>? = mutex.withLock {
        seen[id]
    }

    /** What this process wrote, at once in the names and in the overlay. */
    suspend fun written(role: DriveRole, file: DriveFile) {
        overlay.written(role, file)
        mutex.withLock {
            named[role]?.set(LibraryFiles.identityKey(file.name), file)
            seen[file.id] = role to file.name
        }
    }

    private fun remember(role: DriveRole, files: MutableMap<String, DriveFile>) {
        named[role] = files
        files.values.forEach { seen[it.id] = role to it.name }
    }

    /** What this process trashed, at once in the names (where the name still led to it) and in the overlay. */
    suspend fun trashed(role: DriveRole, id: String) {
        overlay.trashed(role, id)
        mutex.withLock { named[role]?.values?.removeAll { it.id == id } }
    }

    private suspend fun resolve(found: DriveLibrary, children: Map<DriveRole, List<DriveFileResource>>): Map<DriveRole, List<DriveFile>> {
        val files = children.mapValues { (_, resources) -> resources.mapNotNull { it.toDriveFile() }.associateByTo(LinkedHashMap()) { it.id } }
        overlay.recent().filter { it.role in files }.forEach { entry ->
            val roleFiles = files.getValue(entry.role)
            val listed = roleFiles[entry.id]
            when {
                entry.written == null -> roleFiles.remove(entry.id)
                listed == null || listed.headRevisionId != entry.written.headRevisionId || listed.name != entry.written.name -> {
                    val current = requests.get(entry.id)?.takeIf { !it.trashed && it.parents.any { parent -> parent in found.folderIds(entry.role) } }
                    val file = current?.toDriveFile()
                    if (file == null) roleFiles.remove(entry.id) else roleFiles[entry.id] = file
                }
            }
        }
        val resolution = DriveListing.resolve(files.mapValues { it.value.values.toList() })
        repair(resolution.repairs)
        return resolution.listed.mapValues { (_, listed) -> listed.map { it.file.copy(name = it.name) } }
    }

    private suspend fun repair(repairs: List<DriveRepair>) = repairs.forEach { repair ->
        try {
            when (repair) {
                is DriveRepair.Trash -> requests.update(id = repair.id, trashed = true, appProperties = mapOf(DriveRequests.SUPERSEDED_BY to repair.supersededBy))
                is DriveRepair.Rename -> requests.update(id = repair.id, name = repair.name)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not repair a Google Drive file (${repair::class.simpleName}): ${exception.message}")
        }
    }

    /** One look at the whole folder: per role, every name once, under the name a repair gives it. */
    class Listed(
        val library: DriveLibrary,
        val files: Map<DriveRole, List<DriveFile>>,
    )
}
