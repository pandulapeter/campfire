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

/**
 * Follows the `supersededBy` marks of a role's live files for [DriveListing]: a restored folder brings back every version
 * of a name, each marked as superseded by the next, so a version stands for all those before it. Each file's answer is
 * kept, so a whole restored history resolves in time proportional to its length.
 *
 * @param live The role's live files, by id.
 * @param supersededTrashed The trashed versions between them, by id, each with the id of the file that superseded it.
 * @param deletedTrashed The trashed versions a chain reached that a deletion trashed, which end it.
 */
internal class SupersededChains(
    private val live: Map<String, DriveFile>,
    private val supersededTrashed: Map<String, String>,
    private val deletedTrashed: Set<String>,
) {

    private val standing = HashMap<String, DriveFile>()

    /**
     * The first live file [file]'s `supersededBy` leads to, through trashed versions, or null where it leads to nothing
     * live or [file] is kept beside its edit on purpose.
     */
    fun nextLive(file: DriveFile): DriveFile? {
        if (file.isKeptBeside) return null
        var id = file.supersededBy ?: return null
        repeat(MAXIMUM_VERSIONS_FOLLOWED) {
            live[id]?.let { return it }
            id = supersededTrashed[id] ?: return null
        }
        return null
    }

    /**
     * Whether [file]'s `supersededBy` leads, through trashed versions alone, to a version a deletion trashed: a version
     * restored with its folder after another device, or this one, already put the deleted head back into the trash.
     */
    fun endsInDeletion(file: DriveFile): Boolean {
        if (file.isKeptBeside) return false
        var id = file.supersededBy ?: return false
        repeat(MAXIMUM_VERSIONS_FOLLOWED) {
            if (id in deletedTrashed) return true
            if (id in live) return false
            id = supersededTrashed[id] ?: return false
        }
        return false
    }

    /** The live version standing for [file]: itself, where nothing live supersedes it, else the one standing for that. */
    fun standing(file: DriveFile): DriveFile {
        val path = mutableListOf<DriveFile>()
        val visited = HashSet<String>()
        var current = file
        var end: DriveFile? = null
        while (end == null) {
            end = standing[current.id] ?: current.takeIf { !visited.add(it.id) }
            if (end == null) {
                path += current
                val next = nextLive(current)
                if (next == null) end = current else current = next
            }
        }
        path.forEach { standing[it.id] = end }
        return end
    }

    companion object {

        /** As far as a chain of trashed versions is followed between two live files, and asked about by id. */
        const val MAXIMUM_VERSIONS_FOLLOWED = 5
    }
}
