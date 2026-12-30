/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.songs

import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.songs.CreateSongUseCase
import com.pandulapeter.campfire.domain.api.songs.DuplicateSongUseCase
import com.pandulapeter.campfire.domain.api.songs.GetSongContentUseCase
import com.pandulapeter.campfire.domain.api.songs.RenameSongFileUseCase
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Creating, duplicating, and renaming a song file, and making everything that holds the file's name in memory
 * follow: the texts read from it, the metronome and the overrides it is played with, the screens opened on it and the
 * import report. The holders it calls are
 * passed in as the narrow functions it uses of them.
 *
 * @param awaitInLibrary Returns once the lookup the screens resolve songs from holds the file.
 */
class SongFilesController(
    private val messageSink: MessageSink,
    private val songTextStore: SongTextStore,
    private val dialogHost: DialogHost,
    private val duplicateSongDialog: (song: Song, text: String) -> DialogType,
    private val openEditor: (fileName: String, shouldStartInsideFirstSection: Boolean) -> Unit,
    private val followPlayingRename: (from: String, to: String) -> Unit,
    private val followScreensRename: (from: String, to: String) -> Unit,
    private val awaitInLibrary: suspend (fileName: String) -> Unit,
    private val followReportedFileNames: ((String) -> String?) -> Unit,
    private val getSongContent: GetSongContentUseCase,
    private val createSongFile: CreateSongUseCase,
    private val duplicateSongFile: DuplicateSongUseCase,
    private val renameSongFile: RenameSongFileUseCase,
) {

    /**
     * Creates the file and opens it in the editor, which is the only useful thing to do with an empty song. The caret
     * starts inside the template's empty verse. Nothing opens under a dialog that has come up while the file was being
     * written ([DialogHost.following]).
     */
    fun createSong(values: Map<ChordProMetadataFields.Field, String>): Deferred<Boolean> {
        val openCreated = dialogHost.following<Song> { openEditor(it.fileName, true) }
        return messageSink.launchLibraryChange("create a song") {
            // Not while the name it may take is being freed by a rename or a deletion, which end by closing or rewriting whatever has it.
            val song = songTextStore.songWriteMutex.withLock {
                createSongFile(
                    title = values[ChordProMetadataFields.Field.TITLE].orEmpty(),
                    artist = values[ChordProMetadataFields.Field.ARTIST].orEmpty(),
                )
            }
            openCreated(song)
        }
    }

    /**
     * Opens the New song form filled in with what [song] says about itself, read from its file, since the subtitle,
     * the album and the rest are not part of the song list's lighter metadata. The file is read here rather than into
     * the texts the open screens hold, which are all read again on every sync run.
     */
    fun showDuplicateSongDialog(song: Song) {
        val showForm = dialogHost.following<DialogType> { dialogHost.showDialog(it) }
        messageSink.launchLibraryChange("offer to duplicate a song") {
            showForm(duplicateSongDialogOf(song) ?: error("The song to duplicate is gone."))
        }
    }

    suspend fun duplicateSongDialogOf(song: Song) = getSongContent(song.fileName)?.let { duplicateSongDialog(song, it.text) }

    /**
     * Writes a copy of [song] with the fields of the form that were changed there written over it, as
     * `setSongMetadata` writes them, and opens the copy in the editor: a copy is made to be changed, a "Live" or an
     * "Acoustic" version of the song, and what makes it one is rarely in its header alone.
     */
    fun duplicateSong(
        song: Song,
        values: Map<ChordProMetadataFields.Field, String>,
        offeredValues: Map<ChordProMetadataFields.Field, String>,
    ): Deferred<Boolean> {
        val file = songTextStore.following(song.fileName)
        val openCopy = dialogHost.following<Song> { openEditor(it.fileName, false) }
        return messageSink.launchLibraryChange("duplicate a song") {
            val changes = values.filter { (field, value) -> value.trim() != offeredValues[field]?.trim() }
            val copy = songTextStore.inTurn(file) { it?.let { fileName -> duplicateSongFile(fileName = fileName, changes = changes) } }
            openCopy(copy ?: error("The song to duplicate is gone."))
        }
    }

    /**
     * Renames the song's file to the one its own metadata gives it, offered by the song's menu wherever the two have
     * drifted apart (`Song.canUpdateFileName`). The use case follows the references that are on disk - the setlists
     * holding the song, its saved transposition - and what is left here is the two places the old name lives in
     * memory: the text read from the file, and the screens that were opened on it. Where a setlist or the
     * transposition could not follow, the rename still stands and the screens still follow it; that is said
     * afterwards (`Message.SongFileRenamedPartly`).
     *
     * [SongTextStore.songWriteMutex] is held from before the file moves until all of that names the new one, so that
     * nothing is written under the old name meanwhile and no other song takes it.
     */
    fun updateSongFileName(song: Song) = messageSink.launchLibraryChange("update a song's file name") {
        val file = songTextStore.following(song.fileName)
        // Before the file moves, so that the moment the library drops the old name is already covered.
        songTextStore.updateSongsBeingRenamed { it + (song.fileName to song) }
        var renamedTo = song.fileName
        try {
            songTextStore.songWriteMutex.withLock {
                // Renamed or deleted while this waited, and its name may be another song's by now.
                if (file() != song.fileName) return@launchLibraryChange
                val rename = renameSongFile(song) ?: return@launchLibraryChange
                val fileName = rename.fileName
                renamedTo = fileName
                // Only while the screen being rewritten is the one on top, which is what makes sure the context moves off
                // the old name and the entry is taken out again. Before the screens follow: the metronome reads whether
                // the click plays for the old name from the back stack, which must still name it, and a tempo or capo set
                // under the old name is on the new one by the time a screen reads it there.
                followPlayingRename(song.fileName, fileName)
                songTextStore.followFileName(from = song.fileName, to = fileName)
                // The library's lookup is built anew on another dispatcher, so it may hold neither name by the time the screens
                // name the new one, and a screen finding none of its songs closes itself: the song is here until it does.
                songTextStore.updateSongsBeingRenamed { it + (fileName to song.copy(fileName = fileName, canUpdateFileName = false)) }
                followScreensRename(song.fileName, fileName)
                followReportedFileNames { if (it == song.fileName) fileName else it }
                // Said after the screens have followed the file, which has moved whatever else could not be rewritten.
                if (!rename.haveReferencesFollowed) messageSink.sendMessage(Message.SongFileRenamedPartly)
            }
            // Bounded, since a sync run may delete the new file before the library was ever seen to hold it.
            val _ = withTimeoutOrNull(LIBRARY_TIMEOUT_MILLIS) { awaitInLibrary(renamedTo) }
        } finally {
            // Cleared once the screens name the new file and the library holds it - and on the paths that never got that
            // far: a rename that found nothing to do, one that threw, and a view model going away mid-rename.
            songTextStore.updateSongsBeingRenamed { it - song.fileName - renamedTo }
        }
    }

    private companion object {
        const val LIBRARY_TIMEOUT_MILLIS = 10_000L
    }
}
