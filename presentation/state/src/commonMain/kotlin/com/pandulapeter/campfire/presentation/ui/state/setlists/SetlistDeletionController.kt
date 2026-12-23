/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.CancellationException

/**
 * Deleting a setlist of the library, and the Undo the message about it offers for as long as it is up.
 *
 * @param stopReordering Ends the reorder mode where it is this setlist's.
 */
class SetlistDeletionController(
    private val messageSink: MessageSink,
    private val stopReordering: (fileName: String) -> Unit,
    private val followReportedFileNames: ((String) -> String?) -> Unit,
    private val useCases: SetlistDeletionUseCases,
) {

    /** @param title What the message calls the setlist, several of which may be waiting to be read. */
    fun deleteSetlist(fileName: String, title: String) = messageSink.launchLibraryChange("delete a setlist") {
        stopReordering(fileName)
        val deleted = useCases.delete(fileName)
        followReportedFileNames { it.takeUnless { it == fileName } }
        val isKept = deleted?.isKept == true
        if (!isKept) println("Library: no copy of the deleted setlist could be kept")
        messageSink.sendMessage(Message.SetlistDeleted(title = title, isKept = isKept, undo = deleted?.let { { restore(it, title) } }))
    }

    private fun restore(setlist: RecentlyDeleted.Setlist, title: String) {
        messageSink.launchLibraryChange("undo the deletion of a setlist") {
            try {
                useCases.restore(setlist)
                println("Library: the deleted setlist is back")
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                println("The deleted setlist could not be written back: ${exception.message}")
                messageSink.sendFailure(exception, Message.OperationFailed)
                // Pressing Undo took the message that offered it, which is the only way back where no copy could be kept.
                messageSink.sendMessage(Message.SetlistDeleted(title = title, isKept = setlist.isKept, undo = { restore(setlist, title) }))
            }
        }
    }
}
