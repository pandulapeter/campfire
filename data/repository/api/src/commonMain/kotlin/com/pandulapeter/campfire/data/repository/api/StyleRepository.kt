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
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import kotlinx.coroutines.flow.Flow

/**
 * The library's styles, the backing styles the user saved, cached as [SetlistRepository] caches the setlists: only
 * [rescan] lists the folder again, [refresh] re-reads what a sync run changed, and every write updates its one entry.
 * A style's text is the style block alone; its name is read from it, and the file is named by it.
 */
interface StyleRepository {

    val styles: Flow<DataState<List<LibraryStyle>>>

    /** The saved styles, or null if they could not be read. */
    suspend fun loadStylesIfNeeded(): List<LibraryStyle>?

    /** Reads the whole styles directory again, when the songs directory is, see `SongRepository.rescan`. */
    suspend fun rescan()

    /**
     * Reads these files again, and only these, after something outside the repository changed them (a sync run): one
     * that is there replaces its entry, one that is gone drops out. Before the library has been read at all this is a
     * [rescan].
     */
    suspend fun refresh(fileNames: Set<String>)

    /** The style as its file holds it now, read from the file, never the cache. Null where there is no such file. */
    suspend fun loadStyle(fileName: String): LibraryStyle?

    /** Writes [text] as a new style, under a free file name its style's name gives, and returns it. */
    suspend fun createStyle(text: String): LibraryStyle

    /**
     * Writes [text] over the style stored under [fileName] (the style being edited saved over the library's), and
     * returns it.
     *
     * @param expectedText The text the caller opened the style with. The file is only written while it still holds
     *   exactly that, checked and written under the write lock, so that a sync download in between is never overwritten
     *   silently; otherwise, a file gone included, nothing is written and null is returned. Null writes whatever the
     *   file holds, a file deleted meanwhile written again: what Replace, asked first, means.
     */
    suspend fun saveStyle(fileName: String, text: String, expectedText: String?): LibraryStyle?

    /**
     * Reads the style stored under [fileName] under the write lock, writes what [rename] makes of its text, and moves
     * the file to the name its style's new name gives (see `StyleLocalSource.renameStyle`), so the style that comes
     * back may have another `fileName`. Null where there is no such file or [rename] gives null, and nothing is written.
     *
     * [rename] runs holding the write lock and `LibraryFileLock`, neither of them reentrant, so that a sync download
     * cannot land between the read and the write: it must only compute, never call this repository or anything else that
     * takes them, which is why it is not `suspend`. One that throws leaves the file and the cache as they were.
     */
    suspend fun renameStyle(fileName: String, rename: (text: String) -> String?): LibraryStyle?

    /** See `StyleLocalSource.parseStyle`. */
    suspend fun parseStyle(fileName: String, text: String): LibraryStyle

    /**
     * Writes an imported style under the file name it carries, suffixed until it is free unless [shouldReplace] says
     * otherwise, and returns it. The cached list is left alone until [adoptImported].
     */
    suspend fun importStyle(style: LibraryStyle, shouldReplace: Boolean): LibraryStyle

    /** Puts the styles an import wrote into the list, in place of any of the same name, in one change. */
    suspend fun adoptImported(styles: Collection<LibraryStyle>)

    /** Every style file in the folder with its size, read or not, for an export. Never cached. */
    suspend fun loadStyleFileSizes(): Map<String, Long>

    suspend fun deleteStyle(fileName: String)

    /** Deletes every style file in the folder, the way [SongRepository.deleteAllSongs] deletes the songs. */
    suspend fun deleteAllStyles()
}
