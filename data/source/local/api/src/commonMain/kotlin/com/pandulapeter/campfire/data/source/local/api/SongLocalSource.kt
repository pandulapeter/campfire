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

import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongCopy
import com.pandulapeter.campfire.data.model.song.SongContent

interface SongLocalSource {

    /**
     * Every `.cho` file in the library, with the metadata parsed out of it. Unreadable files are skipped.
     *
     * Reading a whole library is the slowest thing the app does at start, so the songs arrive in batches rather than
     * all at the end: [onProgress] is called with everything read so far after the first batch and then whenever the list
     * has doubled, never with the last one (which is the returned list). An implementation is free to hand over one batch of everything, but not to leave
     * the caller with nothing until it has finished.
     *
     * @param known The songs an earlier scan read, empty for a first one. One whose file still has the size and the date
     *   it was read with is handed back as it is, without opening the file; where nothing has changed at all the answer is
     *   [known] itself, so that nothing downstream sorts the same library again. Good enough for a list only: a text is
     *   always read from its file, and sync goes by content, never by a date.
     */
    suspend fun loadSongs(known: List<Song> = emptyList(), onProgress: (List<Song>) -> Unit): List<Song>

    /**
     * Every song file in the library folder with its size in bytes, whether [loadSongs] could read it or not, without
     * opening any of them. What an export works from, since the songs a scan skipped, and the ones written since it
     * ran, are exactly the ones that would otherwise be left out of it without a word - and the size is what tells one
     * that can be read from one too large to be a song, which is not opened at all.
     */
    suspend fun loadSongFileSizes(): Map<String, Long>

    /** The metadata of a single file, so that saving one song does not have to rescan the whole library. */
    suspend fun loadSong(fileName: String): Song?

    /** Null if the file does not exist. */
    suspend fun loadSongContent(fileName: String): SongContent?

    /**
     * [loadSongContent] for every one of [fileNames] at once, in their order, which on the web is one call into the
     * browser rather than several per file. A file that is missing or cannot be read is left out, with a log line.
     */
    suspend fun loadSongContents(fileNames: List<String>): List<SongContent>

    /** Creates the file or overwrites it. */
    suspend fun saveSongContent(content: SongContent)

    /**
     * Writes [text] under a file name derived from the title and artist, suffixed until it is free, and returns the
     * song it became. File naming is the storage layer's business, so callers only supply the content.
     */
    suspend fun createSong(title: String, artist: String, text: String): Song

    /**
     * The name [text] wants in the library: the one its own title and artist give it, normalized the way every other
     * name the app writes is. Where an incoming file declares no title of its own there is nothing in it to be named
     * after, and [fallbackTitle] - the name it arrived under, for a file that held a single song - stands in as the
     * title, since that is what would title the song in the library anyway.
     *
     * An import is named by what is in the file rather than by what the file was called, so that a song arrives under
     * the same name whether it was written in the app, exported from another copy of it or downloaded from a site
     * that names its downloads after the page they came from.
     *
     * Nothing is read or written, and a name that is already taken is returned as it is - deciding what to do about
     * that is the caller's business.
     */
    fun importFileName(fallbackTitle: String, text: String): String

    /**
     * Writes [text] under [fileName] and returns the song it became, built from [text] rather than read back from the
     * file. The name is suffixed until it is free unless [shouldReplace] says otherwise, which is the one way an import
     * ever overwrites a file the library already has.
     *
     * [takenNames] are the identity keys (`LibraryFiles.identityKey`) of the names the songs folder holds, where the
     * caller already has them, so that an import writing many songs does not list the folder for every one; null lists
     * it. The set only stands in for the listing: the file system is still asked about every name, so a stale set can
     * cost a number too many or let a name through that differs from a file added since only in case or Unicode form,
     * never an overwrite. It is ignored when [shouldReplace].
     */
    suspend fun importSong(fileName: String, text: String, shouldReplace: Boolean, takenNames: Set<String>?): Song

    /**
     * The first half of a rename: writes the song's text, unchanged, under the name its own metadata gives it and returns
     * the song under that name with the text, or null when nothing was written: the file could not be read, or is already named that
     * way ([Song.canUpdateFileName] is what asks beforehand). Once the new file is written the answer is never null - a
     * song that cannot be read back is returned as it was, under the new name - since a caller told that nothing was
     * written would leave a copy behind that nothing knows about. A write that fails throws, and leaves no new file.
     *
     * The old file stays, for the caller to delete ([deleteSong]) once everything that refers to the song by its old
     * name - the setlists holding it, the saved transposition - follows the new one, so that a process killed in
     * between leaves the song twice rather than a reference to a file that is gone. The one exception is a new name
     * that differs from the old one only in case or Unicode form (`LibraryFiles.isSameLibraryName`): it is the same
     * file to the file systems that ignore those, so it is moved whole here, through a temporary name, and the old name
     * is not there to be deleted afterwards - deleting it would remove the song.
     */
    suspend fun copySongToItsName(song: Song): SongCopy?

    /**
     * Copies the file, byte for byte, beside itself under the first free number, as sync numbers the second version of a
     * file changed in two places (`conflictCopyName`), and returns the copy's name, or null where there is no file.
     */
    suspend fun copySongAsOtherVersion(fileName: String): String?

    /**
     * Marks the songs of these names as put here by the user ([CreatedLibraryFiles]): ahead of an import writing them, which
     * then takes one write rather than one a song, or where a restore found its text there already.
     */
    suspend fun noteCreated(fileNames: Collection<String>)

    suspend fun deleteSong(fileName: String)

    suspend fun exists(fileName: String): Boolean
}
