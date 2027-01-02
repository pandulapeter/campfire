/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.SetlistItem
import com.pandulapeter.campfire.data.model.setlist.items
import com.pandulapeter.campfire.data.model.setlist.withBreakAfter
import com.pandulapeter.campfire.data.model.setlist.withBreakChanged
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlin.time.Duration

/**
 * What the setlists screen writes between and beside a setlist's songs: its breaks, and the notes on its songs' places.
 * Each is one write on the setlist as the library has it then, through [updateEditableSetlist], which leaves an archived one alone
 * and returns null for one that is gone; a form whose setlist, song, or break is gone or locked by then is told so and stays open.
 */
class SetlistBreakEditing(
    private val messageSink: MessageSink,
    private val updateEditableSetlist: suspend (fileName: String, transform: (Setlist) -> Setlist) -> Setlist?,
) {

    /** A new break after the row [afterItemId] (`SetlistItem.id`), or after the last one for null. */
    fun addBreak(setlistFileName: String, afterItemId: String?, title: String, length: Duration?) = messageSink.launchLibraryChange("add a break to a setlist") {
        change(setlistFileName) { it.withBreakAfter(afterItemId, Setlist.Break(title = title.trim(), length = length)) }
    }

    fun editBreak(setlistFileName: String, itemId: String, title: String, length: Duration?) = messageSink.launchLibraryChange("edit a break of a setlist") {
        change(setlistFileName) { setlist -> setlist.withBreakChanged(itemId) { it.copy(title = title.trim(), length = length) } }
    }

    /** Removed without a question, since the message offers it back, to the row it stood after. */
    fun removeBreak(setlistFileName: String, itemId: String) = messageSink.launchLibraryChange("remove a break from a setlist") {
        var removed: Setlist.Break? = null
        var previousItemId: String? = null
        change(setlistFileName) { setlist ->
            val items = setlist.items
            val index = items.indexOfFirst { it is SetlistItem.Break && it.id == itemId }
            removed = (items.getOrNull(index) as? SetlistItem.Break)?.setlistBreak
            previousItemId = items.getOrNull(index - 1)?.id
            setlist.withBreakChanged(itemId) { null }
        }
        removed?.let { setlistBreak ->
            messageSink.sendMessage(Message.SetlistBreakRemoved(title = setlistBreak.title, undo = { restoreBreak(setlistFileName, previousItemId, setlistBreak) }))
        }
    }

    private fun restoreBreak(setlistFileName: String, previousItemId: String?, setlistBreak: Setlist.Break) {
        messageSink.launchLibraryChange("put a break back into a setlist") {
            change(setlistFileName) { setlist ->
                // The first row has none before it to come back after.
                if (previousItemId == null) setlist.withBreakFirst(setlistBreak) else setlist.withBreakAfter(previousItemId, setlistBreak)
            }
        }
    }

    /** What is to be remembered as [songFileName] comes up in the setlist; an empty [note] takes it away. */
    fun setSongNote(setlistFileName: String, songFileName: String, note: String) = messageSink.launchLibraryChange("write a note on a song of a setlist") {
        change(setlistFileName) { it.withSongNote(songFileName, note.trim()) }
    }

    private suspend fun change(setlistFileName: String, transform: (Setlist) -> Setlist?) {
        var isChanged = false
        val written = updateEditableSetlist(setlistFileName) { setlist -> transform(setlist)?.also { isChanged = true } ?: setlist }
        check(written != null && isChanged) { "The setlist, or what was changed in it, is gone or archived." }
    }
}

/** The setlist with [note] on the place of [songFileName], null where it does not name the song. */
internal fun Setlist.withSongNote(songFileName: String, note: String): Setlist? {
    if (entries.none { LibraryFiles.isSameLibraryName(it.songFileName, songFileName) }) return null
    return copy(entries = entries.map { if (LibraryFiles.isSameLibraryName(it.songFileName, songFileName)) it.copy(note = note) else it })
}

internal fun Setlist.withBreakFirst(setlistBreak: Setlist.Break): Setlist {
    val first = entries.firstOrNull() ?: return copy(closingBreaks = listOf(setlistBreak) + closingBreaks)
    return copy(entries = listOf(first.copy(breaks = listOf(setlistBreak) + first.breaks)) + entries.drop(1))
}
