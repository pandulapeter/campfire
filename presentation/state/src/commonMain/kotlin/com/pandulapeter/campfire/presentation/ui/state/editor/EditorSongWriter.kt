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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Writes an open editor's text into its song's file, and remembers the text of the file that its typing started from, by
 * which the write tells a version somebody else made meanwhile from the one it is meant to replace. That text follows the
 * file for as long as the editor holds just what the file does, and stays from the first change until a Save.
 */
internal class EditorSongWriter(
    private val songTextStore: SongTextStore,
    private val saveEditedSong: SaveEditedSongUseCase,
    private val messageSink: MessageSink,
) {

    /**
     * What the typing of one editor started from: one for as long as it is open, and past that for a Save of it still under
     * way, so that another editor, of the same song too, has a start of its own. Read off the main thread too, as the
     * draft is stored.
     */
    class Start {

        @Volatile
        private var started = Started(fileText = null) { null }

        /** The text the file was last seen to have, however long nobody has shown it in the editor, null where it has not been seen. */
        @Volatile
        var lastFileText: String? = null

        /** The text itself, null where nothing says or only its [hash] is known. */
        val fileText get() = started.fileText

        /** The [songTextHash] of the text, null where nothing says. */
        val hash get() = started.hash

        fun set(fileText: String?) {
            started = Started(fileText) { fileText?.let(::songTextHash) }
        }

        fun setHash(hash: String?) {
            started = Started(fileText = null) { hash }
        }

        private class Started(val fileText: String?, hash: () -> String?) {
            val hash by lazy(hash)
        }
    }

    /** By the editors' keys. */
    @Volatile
    private var starts = emptyMap<String, Start>()

    /** What the editor of [editorKey] started from, null where nothing was typed in one yet. */
    fun startOf(editorKey: String?) = starts[editorKey]

    /** The text of [fileName]'s editor is about to change, [isInFile] where it held what the file does just before or will just after. */
    fun onTextChanged(editorKey: String, fileName: String, isInFile: Boolean) {
        if (isInFile || editorKey !in starts) onWritten(editorKey, songTextStore.songTexts.value[fileName])
    }

    /** The editor's text is the file's, as [fileText], which is what any further typing starts from. */
    fun onWritten(editorKey: String, fileText: String?) = open(editorKey).set(fileText)

    /** The editor was reopened on a draft of a previous run, typed over the text of [hash]. */
    fun onRecovered(editorKey: String, hash: String?) = open(editorKey).setHash(hash)

    private fun open(editorKey: String) = starts[editorKey] ?: Start().also { starts = starts + (editorKey to it) }

    /** Only the editors of [editorKeys] are open now. */
    fun onEditorsChanged(editorKeys: Set<String>) {
        starts = starts.filterKeys { it in editorKeys }
    }

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    /** Runs [save], which answers whether the song's file now holds the text, saying one that failed. */
    suspend fun saving(fileName: String, save: suspend () -> Boolean) = try {
        _isSaving.update { true }
        save()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        println("Could not save the song \"$fileName\": ${exception.message}")
        messageSink.sendFailure(exception, Message.SaveFailed)
        false
    } finally {
        _isSaving.update { false }
    }

    /**
     * Writes [content], typed over what [start] says, saying where the version somebody else made was kept
     * (`SongRepository.saveEditedSong`). The caller holds [SongTextStore.songWriteMutex], under which a save waited for has
     * made its own text the one typed over.
     */
    suspend fun write(start: Start?, content: SongContent) {
        val copyName = saveEditedSong(content = content, startingTextHash = start?.hash)
        songTextStore.holdWritten(fileName = content.fileName, text = content.text)
        start?.set(content.text)
        copyName?.let { messageSink.sendMessage(Message.OtherVersionKept(it)) }
    }
}
