/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveFile
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksFormat
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksMerge

/**
 * The Campfire library in [drive] as it is now, read the way the provider lays it out (the provider's
 * `googleDrive/CLAUDE.md`): live folders marked `library`, a folder per collection and `shared` inside one, the folder
 * documents at the top of a library folder. Read from the Drive itself, never through a provider, so that reading it
 * neither repairs nor creates anything and no knob or hook of the Drive's applies.
 */
internal class DriveLayout(private val drive: FakeDrive) {

    private val all = drive.allFiles()
    private val libraries = foldersMarked(LIBRARY_MARK, inside = null)
    private val collections = LibraryCollections.all.associateWith { foldersMarked(it.id, inside = libraries) }

    /** The files [kind]'s folders hold live, under the names they hold them by, which may repeat. */
    fun liveFiles(kind: SyncCollection) = childrenOf(collections.getValue(kind), trashed = false)

    /** The song, setlist, or file whose id is [id], or null for anything else. */
    fun keyOf(id: String?): SyncKey? {
        val file = id?.let(drive::file)?.takeIf { !it.isFolder } ?: return null
        val kind = collections.entries.firstOrNull { (_, folders) -> file.parents.any { it in folders } }?.key ?: return null
        return SyncKey(kind = kind, name = file.name)
    }

    /** The ids of the songs, setlists, files, and shared copies whose paths (`songs/<name>`, `shared/<id>`) [isPicked] picks. */
    fun idsWhere(isPicked: (path: String) -> Boolean) = collections.keys.flatMap { kind ->
        liveFiles(kind).filter { isPicked(SyncKey(kind = kind, name = it.name).path) }.map { it.id }
    }.toSet() + sharedCopies().filter { (shareId, _) -> isPicked("$SHARED_MARK/$shareId") }.values.map { it.id }

    fun view() = CloudView(
        files = collections.keys.flatMap { kind -> liveFiles(kind).map { SyncKey(kind = kind, name = it.name) to it.stored() } },
        deleted = collections.flatMap { (kind, folders) -> childrenOf(folders, trashed = true).map { SyncKey(kind = kind, name = it.name) to it.bytes!! } },
        documents = documents(),
        sharedFiles = sharedCopies().mapValues { it.value.stored() },
    )

    /**
     * What a settled library breaks in the Drive itself, judged by ids rather than by the names [view] resolves: each
     * folder document and each shared copy is one live file, every share the list does not mark missing names that copy
     * by its id and the copy is public (the link is the file's id, so a second copy, or a copy the list does not name, is
     * a dead link or a hidden one), no live file is outside the folders a provider reads, and no duplicate folder holds
     * a live file, every one having been moved into the oldest of its role. An empty duplicate is left alone: one is
     * trashed only a day after Drive's newest file, which a simulation's hour never reaches.
     *
     * And no version is only in the trash: every file trashed but those a device's deletion trashed ([deleted]) leads,
     * through the `supersededBy` marks of the versions that replaced it, to a live file or to one a deletion trashed,
     * never round in a circle, nor to a file gone for good but one the trash's purge took ([purged]).
     */
    fun settledProblems(deleted: Set<String>, purged: Set<String>): List<String> {
        val problems = mutableListOf<String>()
        all.filter { !it.isFolder && it.trashed }.forEach { file ->
            val visited = mutableSetOf(file.id)
            var current: FakeDriveFile = file
            while (current.trashed && current.id !in deleted) {
                val next = current.appProperties[SUPERSEDED_BY]
                when {
                    next == null -> problems += "${file.name} (${file.id}) is only in the trash"
                    next in visited -> problems += "${file.name} (${file.id}) is superseded in a circle"
                    next in purged -> Unit
                    drive.file(next) == null -> problems += "${file.name} (${file.id}) is superseded by $next, gone for good"
                }
                current = next?.takeIf { it !in purged && visited.add(it) }?.let(drive::file) ?: break
            }
        }
        val documentFolders = libraries
        val sharedFolders = foldersMarked(SHARED_MARK, inside = libraries)
        val documents = childrenOf(documentFolders, trashed = false).groupBy { LibraryFiles.identityKey(it.name) }
        val copies = childrenOf(sharedFolders, trashed = false).groupBy { LibraryFiles.identityKey(it.name) }
        (documents + copies).values.filter { it.size > 1 }.forEach { files -> problems += "${files.size} live files are named ${files.first().name}" }
        documents[LibraryFiles.identityKey(SharedLinksFormat.NAME)]?.singleOrNull()?.let { registry ->
            val decoded = SharedLinksFormat.decode(registry.bytes!!.decodeToString()) as? SharedLinksFormat.Decoded.Readable
                ?: return@let problems.add("The list of shares does not decode")
            decoded.document.links.filterNot { it.copyMissing }.forEach { entry ->
                val copy = copies[LibraryFiles.identityKey(entry.shareId + SHARED_EXTENSION)]?.singleOrNull()
                val linked = entry.linkParts.singleOrNull()
                if (entry.providerId != SyncProviderId.GOOGLE_DRIVE || copy == null || copy.id != linked || !copy.isPublic) {
                    problems += "Share ${entry.shareId} (${entry.providerId}) names the file $linked, not its one public copy ${copy?.id}"
                }
            }
        }
        val read = documentFolders + sharedFolders + collections.values.flatten()
        all.filter { !it.isFolder && !it.trashed && it.parents.none { parent -> parent in read } }.forEach { problems += "${it.name} is live where no device reads it" }
        val roles = listOf(documentFolders, sharedFolders) + collections.values
        roles.forEach { folders ->
            folders.mapNotNull(drive::file).sortedWith(compareBy({ it.createdTime }, { it.id })).drop(1).forEach { duplicate ->
                val held = childrenOf(setOf(duplicate.id), trashed = false)
                if (held.isNotEmpty()) problems += "The duplicate folder ${duplicate.name} holds ${held.map { it.name }}"
            }
        }
        return problems
    }

    /**
     * Each folder document as it stands, but the list of shares, where several versions are live (two library folders),
     * as the provider's merges will leave it: what any live version names is still shared.
     */
    private fun documents(): Map<String, StoredFile> {
        val live = childrenOf(libraries, trashed = false)
        return standing(live).mapValues { (name, standing) ->
            val others = live.filter { LibraryFiles.isSameLibraryName(it.name, name) && it.id != standing.id }
            val bytes = if (LibraryFiles.isSameLibraryName(name, SharedLinksFormat.NAME)) {
                others.fold(standing.bytes!!) { kept, other -> SharedLinksMerge.merge(kept, other.bytes!!) ?: kept }
            } else {
                standing.bytes!!
            }
            StoredFile(bytes = bytes, revision = standing.stored().revision)
        }
    }

    private fun sharedCopies() = standing(childrenOf(foldersMarked(SHARED_MARK, inside = libraries), trashed = false))
        .mapKeys { it.key.removeSuffix(SHARED_EXTENSION) }

    private fun foldersMarked(mark: String, inside: Set<String>?) = all.filter { file ->
        file.isFolder && !file.trashed && file.appProperties[FakeDrive.CAMPFIRE_MARK] == mark && (inside == null || file.parents.any { it in inside })
    }.mapTo(hashSetOf()) { it.id }

    private fun childrenOf(folders: Set<String>, trashed: Boolean) = all.filter { file ->
        !file.isFolder && file.trashed == trashed && file.parents.any { it in folders }
    }

    /**
     * The version of each name that stands where a name cannot repeat (a folder document, a shared copy): of its live
     * files, those another live one replaces are the trash of an edit not finished, and of the rest the oldest stands.
     */
    private fun standing(files: List<FakeDriveFile>) = files.groupBy { LibraryFiles.identityKey(it.name) }.values.associate { versions ->
        val replaced = versions.mapNotNullTo(hashSetOf()) { it.appProperties[REPLACES] }
        val current = versions.filter { it.id !in replaced || SUPERSEDED_BY in it.appProperties }.ifEmpty { versions }
        current.minWith(compareBy({ it.createdTime }, { it.id })).let { it.name to it }
    }

    private fun FakeDriveFile.stored() = StoredFile(bytes = bytes!!, revision = "$id:$headRevisionId")

    companion object {
        const val LIBRARY_MARK = "library"
        const val SHARED_MARK = "shared"
        const val SHARED_EXTENSION = ".zip"

        /** The marks of a version, as the provider writes them: a new file names the one it replaces, a trashed one what superseded it. */
        const val REPLACES = "replaces"
        const val SUPERSEDED_BY = "supersededBy"
    }
}
