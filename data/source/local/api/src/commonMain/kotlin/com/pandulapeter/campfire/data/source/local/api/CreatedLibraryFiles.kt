/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.api

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.SyncCollection

/**
 * This device's record of the songs, setlists, and styles the user put where the library held none, until sync has carried
 * each up: a restored or imported file under the name of one deleted before is told by it from one another device deleted,
 * which its bytes cannot say. Each is marked with a generation, a new one every time a file is put there.
 *
 * A mark is stored before its file is written, under [LibraryFileLock] with it, and only while a cloud is connected: a
 * device with no index meets every file for the first time anyway. Sync's own writes ([LibraryFileLocalSource]) are never
 * marked, nor are pictures and attachments, which the songs naming them keep. Ahead of its files an import may mark all of
 * them at once: a mark with no file says nothing, and is removed by a run that finds it so, or that writes the file itself.
 *
 * Generations are of the running process: they tell a mark from a later one of the same file while a run goes, and are
 * dealt out anew when the stored marks are read.
 */
interface CreatedLibraryFiles {

    /** The generation of every mark, by [pathOf]. */
    suspend fun marks(): Map<String, Long>

    /** The generation of the mark at [path], or null where there is none. */
    suspend fun markAt(path: String): Long?

    /**
     * Removes the [marks] that are still of the generation given. One that cannot be removed from the disk is only logged,
     * since it costs no more than one upload too many.
     */
    suspend fun forget(marks: Map<String, Long>)

    /** Removes every mark, with the connection they were made under. */
    suspend fun clear()

    companion object {

        /** One path for every spelling the cloud services take for one name (`LibraryFiles.identityKey`). */
        fun pathOf(kind: SyncCollection, name: String) = "${kind.id}/${LibraryFiles.identityKey(name)}"
    }
}
