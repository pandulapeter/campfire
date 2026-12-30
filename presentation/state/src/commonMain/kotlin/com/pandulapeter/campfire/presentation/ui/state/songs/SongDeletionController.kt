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

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.domain.api.songs.RestoreSongUseCase
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.withLock

/**
 * Deleting a song of the library, and the Undo the message about it offers for as long as it is up.
 *
 * @param writeWaitingOverrides Writes what was set of how the song is played a moment ago, which its deletion then keeps.
 * @param closeScreensShowing Lets go of the editor's draft of the file first, since nobody is asked to save a file that
 *   has just been deleted, and of whatever else is kept by its name.
 * @param unsavedTextsOf What was typed in a song and never saved, kept with its deletion.
 * @param takeBackUnsavedTexts Keeps those of a song that is back on the device again, see [RestoreSongUseCase].
 */
class SongDeletionController(
    private val messageSink: MessageSink,
    private val songTextStore: SongTextStore,
    private val writeWaitingOverrides: suspend (fileName: String) -> Unit,
    private val closeScreensShowing: (fileName: String) -> Unit,
    private val unsavedTextsOf: (fileName: String) -> List<EditorDraft>,
    private val takeBackUnsavedTexts: suspend (List<EditorDraft>) -> Unit,
    private val followReportedFileNames: ((String) -> String?) -> Unit,
    private val useCases: SongDeletionUseCases,
) {

    /**
     * Deletes the song once what was written to it before is, and lets no other song take its name until nothing in memory
     * has it any more ([SongTextStore.songWriteMutex]).
     *
     * @param title What the message calls the song, several of which may be waiting to be read.
     */
    fun deleteSong(fileName: String, title: String) = messageSink.launchLibraryChange("delete a song") {
        val file = songTextStore.following(fileName)
        writeWaitingOverrides(fileName)
        val deletion = songTextStore.songWriteMutex.withLock {
            val fileName = file() ?: return@launchLibraryChange
            useCases.delete(fileName) { unsavedTextsOf(fileName) }.also {
                // A screen showing the file that has just gone is closed first, or it would sit there on nothing.
                closeScreensShowing(fileName)
                songTextStore.followFileName(from = fileName, to = null)
                followReportedFileNames { it.takeUnless { it == fileName } }
            }
        }
        val isKept = deletion.deleted?.isKept == true
        if (!isKept) println("Library: no copy of the deleted song could be kept")
        // Said once the screens have let go of the file, which is gone whatever else could not be rewritten.
        messageSink.sendMessage(
            Message.SongDeleted(
                title = title,
                haveReferencesBeenRemoved = deletion.haveReferencesBeenRemoved,
                isKept = isKept,
                undo = deletion.deleted?.let { { restore(it, title) } },
            ),
        )
    }

    private fun restore(song: RecentlyDeleted.Song, title: String) {
        messageSink.launchLibraryChange("undo the deletion of a song") {
            val isWhole = try {
                useCases.restore(song, takeBackUnsavedTexts)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                println("The deleted song could not be written back: ${exception.message}")
                messageSink.sendFailure(exception, Message.OperationFailed)
                // Pressing Undo took the message that offered it, which is the only way back where no copy could be kept.
                messageSink.sendMessage(
                    Message.SongDeleted(title = title, haveReferencesBeenRemoved = true, isKept = song.isKept, undo = { restore(song, title) }),
                )
                return@launchLibraryChange
            }
            println("Library: the deleted song is back" + if (isWhole) "" else ", but not everything that named it")
            if (!isWhole) messageSink.sendMessage(Message.SongRestoredPartly)
        }
    }
}
