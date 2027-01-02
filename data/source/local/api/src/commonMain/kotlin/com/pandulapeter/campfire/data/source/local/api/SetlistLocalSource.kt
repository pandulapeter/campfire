/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.api

import com.pandulapeter.campfire.data.model.setlist.NewerSetlistException
import com.pandulapeter.campfire.data.model.setlist.ParsedSetlist
import com.pandulapeter.campfire.data.model.setlist.Setlist
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate

interface SetlistLocalSource {

    /**
     * The files the reads so far found in a format only a later version of the app knows ([NewerSetlistException]): they are in
     * no list and nothing is written over them, so this is all that says they are there.
     */
    val newerFileNames: StateFlow<Set<String>>

    /**
     * Every `*.setlist.json` file in the library. Files that cannot be parsed are skipped, never deleted. Writes nothing:
     * one that names no day is given today's in memory, [ParsedSetlist.isDated] saying so, and it is for the caller to
     * have it saved with that day through [loadSetlist] - under whatever lock keeps the other writers of the file out,
     * since a write built from this read would put back what it read over anything written since.
     */
    suspend fun loadSetlists(): List<ParsedSetlist>

    /**
     * The setlist stored under [fileName], read from the file rather than from anything cached, so that a change built
     * on it builds on what is really there - which a sync run may have replaced a moment ago. Null if there is no such
     * file; throws if it is there and cannot be read or decoded. A file that names no day is given today's and saved
     * with it at once, so that every setlist has a date and keeps it.
     */
    suspend fun loadSetlist(fileName: String): Setlist?

    /**
     * Writes a setlist of [entries] under a file name derived from the title, suffixed until it is free, and returns it,
     * carrying the size of its file. File naming is the storage layer's business, so callers only supply what goes inside.
     */
    suspend fun createSetlist(title: String, description: String, date: LocalDate, isCountdownShown: Boolean, entries: List<Setlist.Entry> = emptyList(), closingBreaks: List<Setlist.Break> = emptyList()): Setlist

    /** Writes [setlist] under the file name it carries and returns it carrying the size of the file it became. */
    suspend fun saveSetlist(setlist: Setlist): Setlist

    /**
     * Saves the setlist under [title] and, when the title changed, moves its file to the name that title gives it,
     * returning the setlist as it now is, carrying the size of its file. The file name is the identity of a setlist, so
     * this is a different thing from [saveSetlist]: the caller ends up with a setlist whose `fileName` may have
     * changed. Everything else the setlist carries is written as it is handed over, the description included, since
     * only the title decides the name. A [title] that gives the name the setlist's stored title gives moves nothing,
     * so a file that is not named by today's rule keeps its name until the title itself changes.
     *
     * Nothing inside the library points at a setlist by name. What outside it does can follow the move in
     * [onBeforeDeletion], which runs only for one, while the file is there under both names.
     */
    suspend fun renameSetlist(setlist: Setlist, title: String, onBeforeDeletion: suspend (newFileName: String) -> Unit = {}): Setlist

    /**
     * Parses an exported `*.setlist.json` document. The result carries the file name it would like to have, derived
     * from its title, which [importSetlist] turns into a free one, and today's date where the document names no day of
     * its own, which [ParsedSetlist.isDated] says. Null when the document is not a setlist.
     *
     * @throws NewerSetlistException for a setlist in a format only a later version of the app knows.
     */
    suspend fun parseSetlist(document: String): ParsedSetlist?

    /**
     * Writes [setlist] under the file name it carries, suffixed until it is free unless [shouldReplace] says
     * otherwise, and returns it under the name it ended up with, carrying the size of its file.
     */
    suspend fun importSetlist(setlist: Setlist, shouldReplace: Boolean): Setlist

    /**
     * Every setlist file in the library folder with its size in bytes, whether [loadSetlists] could read it or not,
     * without opening any of them. What an export works from, for the same reason as `SongLocalSource.loadSongFileSizes`:
     * a setlist the scan skipped - one written since, or one hand-edited into JSON that no longer decodes, which is left
     * on disk as the user's to fix - would otherwise be missing from a backup without a word.
     */
    suspend fun loadSetlistFileSizes(): Map<String, Long>

    /**
     * The setlist file exactly as it is stored, so that exporting it changes nothing, whether it decodes or not. Null
     * if it is missing.
     */
    suspend fun loadSetlistDocument(fileName: String): String?

    /** Marks the setlist as put here by the user ([CreatedLibraryFiles]), where a restore found it there already. */
    suspend fun noteCreated(fileName: String)

    suspend fun deleteSetlist(fileName: String)
}
