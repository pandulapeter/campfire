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

import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.model.song.songTextHash
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The song being drawn on with its strokes, kept with the editor's draft on this device alone in case the process ends before
 * they are saved. Never written into the song as the pen rests: sync would make a conflict of an edit made elsewhere and not
 * downloaded yet.
 *
 * @param songText The text a song's file holds.
 * @param store Brings the draft on the device in line.
 */
class DrawingDraft(
    private val songText: (fileName: String) -> String?,
    private val store: suspend () -> Unit,
) {
    /** The drawing kept, and what works its draft out, off the main thread; another one with every stroke. */
    internal val current = MutableStateFlow<Pair<Any, () -> EditorDraft?>?>(null)

    /**
     * From now on what is kept is [fileName] as [draw] puts the strokes of [drawing] into its text, for as long as the text lacks
     * them. Called from any thread and again after each stroke.
     */
    fun keep(drawing: Any, fileName: String, draw: (String) -> String) {
        current.value = drawing to { songText(fileName)?.let { drawnDraftOf(fileName = fileName, text = it, drawn = draw(it)) } }
    }

    /**
     * [drawing] has ended, and nothing of it is kept but what the disk [refused]: as it was refused rather than worked out again,
     * so that no stroke is put into what becomes of the song later.
     */
    suspend fun end(drawing: Any, refused: EditorDraft?) {
        // Another drawing may have begun while this one was being written.
        current.update { kept -> if (kept == null || kept.first === drawing) refused?.let { drawing to { it } } else kept }
        store()
    }

    /** Takes what was just written out of the copy on the device, drawing on: a quit has stored that copy before the song is written. */
    suspend fun settle() = store()

    /** The strokes on a song just deleted go with it, or whatever is kept with the library where [fileName] is null. */
    fun onDeleted(fileName: String?) = current.update { kept -> kept?.takeUnless { fileName == null || it.second()?.fileName == fileName } }

    /** What is kept under [texts], which it never takes the place of. */
    fun under(texts: EditorDraft?) = (texts?.all.orEmpty() + listOfNotNull(current.value?.second?.invoke())).toList().stacked()
}

/** The song [fileName] holding [text] with its strokes, [drawn], as they are kept beside it, null where it holds them. */
fun drawnDraftOf(fileName: String, text: String, drawn: String) =
    if (drawn == text) null else EditorDraft(fileName = fileName, text = drawn, startingTextHash = songTextHash(text), isSetAside = true, isDrawing = true)

/**
 * What a previous run left but the drawings, written into their songs as a pause would have. One whose song has changed or gone since,
 * or could not be written, stays among the texts set aside.
 */
internal suspend fun EditorDraft.withDrawingsWritten(songTextStore: SongTextStore, messageSink: MessageSink) = all.toList().filterNot { draft ->
    var isWritten = false
    if (draft.isDrawing) {
        messageSink.changeLibrary("write the strokes drawn on a song before the app ended") {
            songTextStore.editSongText(draft.fileName) { if (songTextHash(it) == draft.startingTextHash) draft.text else it }
            isWritten = songTextStore.readSongText(draft.fileName) == draft.text
        }
    }
    isWritten
}.stacked()
