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
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveFile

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
        documents = standing(childrenOf(libraries, trashed = false)).mapValues { it.value.stored() },
        sharedFiles = sharedCopies().mapValues { it.value.stored() },
    )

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
