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
import com.pandulapeter.campfire.data.model.song.songTextHash
import com.pandulapeter.campfire.domain.api.songs.SaveEditedSongUseCase
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import kotlin.concurrent.Volatile

/**
 * Writes the open editor's text into its song's file, and remembers the text of the file that the typing started from, by
 * which the write tells a version somebody else made meanwhile from the one it is meant to replace. That text follows the
 * file for as long as the editor holds just what the file does, and stays from the first change until a Save.
 */
internal class EditorSongWriter(
    private val songTextStore: SongTextStore,
    private val saveEditedSong: SaveEditedSongUseCase,
    private val messageSink: MessageSink,
) {

    private class Start(val editorKey: String, hash: () -> String?) {
        val hash by lazy(hash)
    }

    /** Read off the main thread too, as the draft is stored. */
    @Volatile
    private var start: Start? = null

    /** The [songTextHash] of the text the editor of [editorKey] started from, null where nothing says. */
    fun startingTextHash(editorKey: String?) = start?.takeIf { it.editorKey == editorKey }?.hash

    /** The text of [fileName]'s editor is about to change, [isUntouched] where it held what the file does just before or will just after. */
    fun onTextChanged(editorKey: String, fileName: String, isUntouched: Boolean) {
        if (isUntouched || start?.editorKey != editorKey) onWritten(editorKey, songTextStore.songTexts.value[fileName])
    }

    /** The editor's text is the file's, as [fileText], which is what any further typing starts from. */
    fun onWritten(editorKey: String, fileText: String?) {
        start = Start(editorKey) { fileText?.let(::songTextHash) }
    }

    /** The editor was reopened on a draft of a previous run, typed over the text of [hash]. */
    fun onRecovered(editorKey: String, hash: String?) {
        start = Start(editorKey) { hash }
    }

    /**
     * Writes [content], saying where the version somebody else made was kept (`SongRepository.saveEditedSong`). The caller holds
     * [SongTextStore.songWriteMutex], under which a save waited for has made its own text the one typed over;
     * [startingTextHash] is for an editor that another one took the place of meanwhile.
     */
    suspend fun write(editorKey: String?, content: SongContent, startingTextHash: String?) {
        val copyName = saveEditedSong(content = content, startingTextHash = startingTextHash(editorKey) ?: startingTextHash)
        songTextStore.holdWritten(fileName = content.fileName, text = content.text)
        editorKey?.let { onWritten(it, content.text) }
        copyName?.let { messageSink.sendMessage(Message.OtherVersionKept(it)) }
    }
}
