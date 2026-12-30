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
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.domain.api.songs.SaveEditorDraftUseCase
import com.pandulapeter.campfire.presentation.ui.state.atRest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile

/**
 * The copy of the editor's unsaved text kept on the device, in case the process ends with it. Nothing is ever handed here
 * to be written: every write brings the copy in line with what is unsaved as the write begins, so that none can put back a
 * text that was saved, discarded, or deleted while it waited for the one before, nor write one song's text as another's.
 *
 * @param unsavedDraft What is unsaved now, as its file would hold it, null for nothing.
 * @param computation Where [unsavedDraft] is asked, which reads the whole song.
 */
internal class EditorDraftStore(
    private val saveEditorDraft: SaveEditorDraftUseCase,
    private val unsavedDraft: () -> EditorDraft?,
    private val computation: CoroutineDispatcher,
) {
    private val mutex = Mutex()

    /** The copy as it was last written, so that a pause that finds the same text writes nothing. Set under [mutex]. */
    @Volatile
    private var stored: EditorDraft? = null

    /** Whether the last write failed, so that a full disk is logged once rather than for as long as one types. */
    private var hasFailed = false

    /** What tells the copy on the device now from any other, the same in every process. */
    val mark get() = markOf(stored)

    fun markOf(draft: EditorDraft?) = draft?.let { SongContent(fileName = it.fileName, text = it.text) }.hashCode()

    /** Whether the copy the last run left could be read, without which no [stored] copy does not say that there is none. */
    @Volatile
    private var isRead = false

    /** Takes the draft [read] from the device for the copy there, and answers it. */
    suspend fun adopt(read: Result<EditorDraft?>) = mutex.withLock {
        isRead = read.isSuccess
        read.getOrNull().also { stored = it }
    }

    /**
     * Whether [text] was the copy on the device when [mark] was taken and the device has none now, which only saving,
     * discarding, or deleting it brings about. False wherever that is not certain, since nothing else may hold the text: a
     * [mark] of another copy or of none (one not written yet, refused by a full disk, or set over it), another copy there
     * now, or one that could not be read.
     */
    fun hasLetGoOf(text: SongContent, mark: Int?) = isRead && stored == null && mark == text.hashCode()

    /**
     * Writes or removes the copy where it is not what is unsaved, answering why the device does not hold it now, null
     * where it does. Not cancellable once started: a pause is often the last thing the process does. A write that fails is
     * only a copy lost, and is tried again with the next one.
     */
    @IgnorableReturnValue
    suspend fun store() = withContext(NonCancellable + computation) {
        mutex.withLock {
            val draft = unsavedDraft()
            if (draft == stored) return@withLock null
            try {
                saveEditorDraft(draft)
                stored = draft
                hasFailed = false
                null
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (!hasFailed) println("Could not store the editor's draft: ${exception::class.simpleName}")
                hasFailed = true
                exception
            }
        }
    }

    /** Keeps the copy in line while [changes] report that the text may have changed, for a process that ends without a pause. */
    suspend fun follow(changes: Flow<Unit>) = changes.atRest(TYPING_REST_MILLIS, MAXIMUM_TYPING_WAIT_MILLIS).collect { store() }
}

/** Short enough that a crash loses a word or two, long enough that a song is not written at every letter. */
private const val TYPING_REST_MILLIS = 500L
private const val MAXIMUM_TYPING_WAIT_MILLIS = 1_000L
