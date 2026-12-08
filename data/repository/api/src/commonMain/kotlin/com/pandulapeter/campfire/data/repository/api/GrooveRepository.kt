/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.api

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.groove.Groove
import kotlinx.coroutines.flow.Flow

/**
 * The library's grooves, the backing styles the user saved, cached as [SetlistRepository] caches the setlists: only
 * [rescan] lists the folder again, [refresh] re-reads what a sync run changed, and every write updates its one entry.
 * A groove's text is the style block alone; its name is read from it, and the file is named by it.
 */
interface GrooveRepository {

    val grooves: Flow<DataState<List<Groove>>>

    /** The saved grooves, or null if they could not be read. */
    suspend fun loadGroovesIfNeeded(): List<Groove>?

    /** Reads the whole grooves directory again, when the songs directory is, see `SongRepository.rescan`. */
    suspend fun rescan()

    /**
     * Reads these files again, and only these, after something outside the repository changed them (a sync run): one
     * that is there replaces its entry, one that is gone drops out. Before the library has been read at all this is a
     * [rescan].
     */
    suspend fun refresh(fileNames: Set<String>)

    /** The groove as its file holds it now, read from the file, never the cache. Null where there is no such file. */
    suspend fun loadGroove(fileName: String): Groove?

    /** Writes [text] as a new groove, under a free file name its style's name gives, and returns it. */
    suspend fun createGroove(text: String): Groove

    /**
     * Writes [text] over the groove stored under [fileName] (the groove being edited saved over the library's), and
     * returns it.
     *
     * @param expectedText The text the caller opened the groove with. The file is only written while it still holds
     *   exactly that, checked and written under the write lock, so that a sync download in between is never overwritten
     *   silently; otherwise, a file gone included, nothing is written and null is returned. Null writes whatever the
     *   file holds, a file deleted meanwhile written again: what Replace, asked first, means.
     */
    suspend fun saveGroove(fileName: String, text: String, expectedText: String?): Groove?

    /**
     * Reads the groove stored under [fileName] under the write lock, writes what [rename] makes of its text, and moves
     * the file to the name its style's new name gives (see `GrooveLocalSource.renameGroove`), so the groove that comes
     * back may have another `fileName`. Null where there is no such file or [rename] gives null, and nothing is written.
     *
     * [rename] runs holding the write lock and `LibraryFileLock`, neither of them reentrant, so that a sync download
     * cannot land between the read and the write: it must only compute, never call this repository or anything else that
     * takes them, which is why it is not `suspend`. One that throws leaves the file and the cache as they were.
     */
    suspend fun renameGroove(fileName: String, rename: (text: String) -> String?): Groove?

    /** See `GrooveLocalSource.parseGroove`. */
    suspend fun parseGroove(fileName: String, text: String): Groove

    /**
     * Writes an imported groove under the file name it carries, suffixed until it is free unless [shouldReplace] says
     * otherwise, and returns it. The cached list is left alone until [adoptImported].
     */
    suspend fun importGroove(groove: Groove, shouldReplace: Boolean): Groove

    /** Puts the grooves an import wrote into the list, in place of any of the same name, in one change. */
    suspend fun adoptImported(grooves: Collection<Groove>)

    /** Every groove file in the folder with its size, read or not, for an export. Never cached. */
    suspend fun loadGrooveFileSizes(): Map<String, Long>

    suspend fun deleteGroove(fileName: String)

    /** Deletes every groove file in the folder, the way [SongRepository.deleteAllSongs] deletes the songs. */
    suspend fun deleteAllGrooves()
}
