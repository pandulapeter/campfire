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
import com.pandulapeter.campfire.data.model.song.EditedSongs
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongCopy
import com.pandulapeter.campfire.data.model.song.SongContent
import kotlinx.coroutines.flow.Flow

interface SongRepository {

    val songs: Flow<DataState<List<Song>>>

    /** The songs in the library, or null if the directory could not be read. */
    suspend fun loadSongsIfNeeded(): List<Song>?

    /** See `SongLocalSource.loadSongFileSizes`: every song file in the folder with its size, read or not. Never cached. */
    suspend fun loadSongFileSizes(): Map<String, Long>

    /**
     * Reads the whole songs directory again: the app coming back to the front where the folder can be edited outside it,
     * a retry after a failed read, and a sync run cut short by something that is not an exception, which cannot say what
     * it changed. A sync run otherwise hands over the files it changed to [refresh], and an import ends with
     * [adoptImported].
     */
    suspend fun rescan()

    /**
     * Reads these files again, and only these, after something outside the repository changed them (a sync run): a file
     * that is there is put in the list in place of its old entry, and one that is gone or no longer reads drops out, as
     * a rescan would drop it. Their cached texts are invalidated. Before the library has been read at all this is a
     * [rescan], since there is no list yet to put them into.
     */
    suspend fun refresh(fileNames: Set<String>)

    /**
     * Writes the file and updates that one entry of the cached list, without rescanning the library.
     *
     * @param expectedText The text the change was built on. The file is only written while it still holds exactly that
     *   text; otherwise nothing is written, the cached text of the song is dropped, and false is returned, so that the
     *   caller can build the change again on what the file holds now.
     * @return False only when [expectedText] did not match.
     */
    suspend fun saveSong(content: SongContent, expectedText: String): Boolean

    /**
     * Writes what was typed in the editor, whatever the file holds. Where that is neither the text the typing started from
     * nor the one being written, somebody else changed the song meanwhile, and their version is first kept beside it as a
     * numbered copy, named as sync names one. A copy that cannot be written leaves the file as it was, and throws.
     *
     * @param startingTextHash The `songTextHash` of the text the typing started from, null where nothing says: any
     *   other text is then somebody else's.
     * @return The file name of the copy, null where none was needed.
     */
    suspend fun saveEditedSong(content: SongContent, startingTextHash: String?): String?

    /** Writes [text] under a free file name derived from the title and artist, and returns the song it became. */
    suspend fun createSong(title: String, artist: String, text: String): Song

    /** See `SongLocalSource.importFileName`: the name an imported song wants, before anything is written. */
    fun importFileName(fallbackTitle: String, text: String): String

    /**
     * Applies [edit] to each of [fileNames] as the file holds it on disk, and writes the ones whose text it changed: the
     * selection's tags and languages, written into many songs at once. Each file is read and written under the library's
     * file lock, so no sync run writes it in between and there is no expected text to compare, and each write, once
     * begun, is finished whatever happens to the caller. The list and the cached texts are then updated once and the
     * library change announced once, as an import is, rather than once per file - three hundred songs tagged one at a
     * time would be three hundred emissions of the whole library.
     *
     * A file that cannot be read or written is named among the failed ones and the rest carry on; a file whose text
     * the edit leaves as it was is neither written nor named.
     */
    suspend fun editSongs(fileNames: Collection<String>, edit: (text: String) -> String): EditedSongs

    /** Says that an import is about to write new songs under [fileNames], see `SongLocalSource.noteCreated`. */
    suspend fun noteImporting(fileNames: Collection<String>)

    /**
     * Whether the file [fileName] holds exactly [text] already, so that a restore has nothing to write. Sync then takes it
     * for one the user put back all the same: it may be there only until a run hears of its deletion.
     */
    suspend fun confirmRestored(fileName: String, text: String): Boolean

    /**
     * Writes an imported song under [fileName] and returns it, suffixing the name until it is free unless
     * [shouldReplace] says otherwise. The cached list is left alone: an import writes many files at once and ends
     * with a single [adoptImported].
     *
     * [takenNames] are the identity keys (`LibraryFiles.identityKey`) of the library's song file names as the caller
     * holds them, the songs it has written so far included, which spares the storage a listing of the folder per song;
     * null has it listed. The storage still asks the file system about every name, so a stale set never overwrites a
     * file. It is ignored when [shouldReplace].
     */
    suspend fun importSong(fileName: String, text: String, shouldReplace: Boolean, takenNames: Set<String>?): Song

    /**
     * Puts the songs an import wrote into the list, in place of any of the same name, in one change, and drops the
     * cached texts of those names, since a replaced file may have had one. Before the library has been read at all this
     * is a [rescan], since there is no list yet to put them into.
     */
    suspend fun adoptImported(songs: Collection<Song>)

    /**
     * The first half of a rename, see `SongLocalSource.copySongToItsName`: writes the song under the name its own
     * metadata gives it and returns it under that name with its text, or null when nothing was written. The old file is left for
     * [finishSongRename], once the caller has had every reference to the old name follow the new one, and the list
     * goes on showing the song under its old name until then, rather than twice. A write that fails throws.
     */
    suspend fun copySongToItsName(song: Song): SongCopy?

    /**
     * The second half of a rename begun by [copySongToItsName], which returned [copy] for the song at [fileName]:
     * deletes the old file and lists the song under its new name alone. Where [shouldKeepOldFile] (a reference that
     * could not follow, which still names the old file) the old file stays, and both are listed. A new name that
     * differs only in case or Unicode form was the whole move already, and nothing is deleted.
     *
     * The library's file lock is let go between the halves, so the old file may have been changed since it was copied: the
     * change is written under the new name before the old file goes, as every reference is there by now. Where the new
     * file was changed as well or is gone, or the old one cannot be read, the old one stays and both are listed.
     *
     * A deletion that fails throws, with both files listed, since both are still there.
     */
    suspend fun finishSongRename(fileName: String, copy: SongCopy, shouldKeepOldFile: Boolean)

    /**
     * Deletes the file. One that cannot be read is deleted all the same. A deletion that fails throws.
     *
     * @param onBeforeDeletion Waited for with the text the file holds before it goes, for what has to be kept of it; not
     *   called where the text could not be read. The text is read under the library's file lock right before, so that it is
     *   the version deleted even where a sync run replaced the file while the deletion waited, and the call is under that
     *   lock as well: it must not take the lock, nor one that is held while waiting for it.
     */
    suspend fun deleteSong(fileName: String, onBeforeDeletion: suspend (text: String) -> Unit)

    /**
     * Deletes every song file in the folder, the ones that did not read included, as one change to the list. Every file
     * is attempted even after one fails; the list then keeps the ones that are still there, and the first failure is
     * thrown.
     */
    suspend fun deleteAllSongs()
}
