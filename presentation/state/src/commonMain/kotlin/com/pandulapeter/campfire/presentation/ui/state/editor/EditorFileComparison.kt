/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.editor

import com.pandulapeter.campfire.data.model.song.SongContent
import kotlinx.coroutines.flow.StateFlow

/**
 * How the text an editor last reported stands to its song's file, which a sync run or another program may write while the
 * editor is open or under another screen. An editor holding just what its typing started from
 * ([EditorSongWriter.startOf]) has nothing typed in it, whatever its file holds by now.
 */
internal class EditorFileComparison(
    private val songTexts: StateFlow<Map<String, String>>,
    private val songWriter: EditorSongWriter,
    private val editorKeyOf: (fileName: String) -> String?,
    private val fileNameOf: (editorKey: String) -> String?,
    private val editorTextOf: (fileText: String) -> String,
) {

    fun isInFile(draft: SongContent) = draft.text == songTexts.value[draft.fileName]?.let(editorTextOf)

    /** Whether leaving the editor would lose [draft]: a text nothing was typed in is lost only where its file has gone. */
    fun isUnsaved(draft: SongContent) = isUnsaved(draft, songTexts.value)

    fun isUnsaved(draft: SongContent, songTexts: Map<String, String>): Boolean {
        val fileText = songTexts[draft.fileName] ?: return true
        return draft.text != editorTextOf(fileText) && !isAsStarted(draft.text, startOf(draft))
    }

    /**
     * What brings the editor [draft] is from to the text its file has now, null where it has it already, something was typed,
     * or the file has gone. Decided again as it is applied, since the editor may hold more by then than it has reported, and
     * the file may have changed again, been renamed, or gone, which leaves the last text it had.
     */
    fun followingEdit(draft: SongContent): EditorTextEdit? {
        val editorKey = editorKeyOf(draft.fileName) ?: return null
        val start = songWriter.startOf(editorKey) ?: return null
        start.lastFileText = songTexts.value[draft.fileName] ?: return null
        if (isInFile(draft) || !isAsStarted(draft.text, start)) return null
        return EditorTextEdit(editorKey) { current ->
            val fileText = fileNameOf(editorKey)?.let(songTexts.value::get) ?: start.lastFileText
            if (fileText == null || !isAsStarted(current, start)) return@EditorTextEdit current
            // What is typed from here on is typed over this text, which a file that has gone no longer says.
            start.set(fileText)
            editorTextOf(fileText)
        }
    }

    /**
     * What is kept of [draft] where it is unsaved: its text, but where nothing was typed in it, the last one its file had
     * before it went, which a covered editor has yet to take ([followingEdit]).
     */
    fun textToKeep(draft: SongContent): String {
        val start = startOf(draft)
        return start?.lastFileText?.takeIf { draft.fileName !in songTexts.value && isAsStarted(draft.text, start) }?.let(editorTextOf) ?: draft.text
    }

    private fun startOf(draft: SongContent) = songWriter.startOf(editorKeyOf(draft.fileName))

    private fun isAsStarted(text: String, start: EditorSongWriter.Start?) = text == start?.fileText?.let(editorTextOf)
}
