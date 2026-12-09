/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalUuidApi::class)

package com.pandulapeter.campfire.data.sync.implementation.connection

import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.source.local.api.SyncIndexLocalSource
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProviders
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.sync.implementation.SyncEnvironment
import com.pandulapeter.campfire.data.sync.implementation.SyncStateHolder
import com.pandulapeter.campfire.data.sync.implementation.downloadFolderDocument
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexStore
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.annotation.Single
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * The two things a person does about a move: leaving the [LibraryMovedNote] in the folder while disconnecting to move, and
 * keeping on syncing with a folder whose note says another device moved away ([dismissNotice]). Apart from
 * [LibraryMovedNotes], which a run holds, since this one waits for the run lock.
 */
@Single
internal class LibraryMove(
    private val syncProviders: SyncProviders,
    private val notes: LibraryMovedNotes,
    private val runner: SyncRunner,
    private val indexStore: SyncIndexStore,
    private val stateHolder: SyncStateHolder,
    private val syncIndexLocalSource: SyncIndexLocalSource,
    private val environment: SyncEnvironment,
) {

    /**
     * Writes a new note into the connected provider's folder over whatever is there, and answers whether it was written.
     * Called before the credentials are forgotten, which it needs. Bounded in time, since a disconnect waits for it, and
     * never throws but cancellation: the disconnect goes ahead whatever this answers. A conflict is another device writing
     * a note at the same moment, and is tried once more over it. Called under the run lock, so it must never take it: the
     * lock is not reentrant. A note written is remembered as this device's own, which it withdraws if it comes back.
     */
    suspend fun leaveNote(): Boolean {
        environment.logger.log("Sync: disconnecting to move the library, leaving a note in the folder")
        val id = Uuid.random().toString()
        val bytes = LibraryMovedNote(
            version = LibraryMovedNote.VERSION,
            id = id,
            movedAt = environment.clock.now().toEpochMilliseconds(),
        ).encode()
        val isWritten = try {
            val folder = syncProviders.connected() ?: return false.also { environment.logger.log("Sync: no moved library note left, nothing is connected") }
            withTimeoutOrNull(NOTE_WRITE_BOUND) {
                repeat(2) {
                    val current = folder.downloadFolderDocument(LibraryMovedNote.FILE_NAME)
                    if (folder.uploadDocument(LibraryMovedNote.FILE_NAME, bytes, current?.revision) is RemoteWriteResult.Written) return@withTimeoutOrNull true
                }
                environment.logger.log("Sync: the moved library note met a conflict twice")
                false
            } ?: false.also { environment.logger.log("Sync: the moved library note took too long to write") }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            environment.logger.log("Sync: could not write the moved library note: ${exception::class.simpleName}")
            false
        }
        if (isWritten) {
            environment.logger.log("Sync: the moved library note was written")
            environment.logger.recovering(describe = { "Could not remember the moved library note: ${it::class.simpleName}" }, fallback = {}) {
                syncIndexLocalSource.setLeftMoveNotes((syncIndexLocalSource.leftMoveNotes() + id).takeLast(LEFT_NOTES_KEPT))
            }
        }
        return isWritten
    }

    /**
     * Hides the notice at once and remembers its note in the index, under the run lock: a run going now writes the index it
     * started from when it ends, and the dismissal is written after it rather than under it.
     */
    suspend fun dismissNotice() {
        val notice = (stateHolder.value as? SyncState.Connected)?.libraryMovedNotice ?: return
        notes.dismiss(notice.id)
        runner.withRunLock {
            // An index with no account is a connection that was let go of meanwhile, or one that never completed a run.
            val document = indexStore.loadOrNull()?.takeIf { it.accountId.isNotEmpty() } ?: return@withRunLock
            if (stateHolder.value !is SyncState.Connected) return@withRunLock
            indexStore.saveQuietly(document.copy(dismissedLibraryMovedNote = notice.id))
        }
    }

    private companion object {

        /** How long a disconnect waits for the note: past a slow network's two requests, short of a user giving up on it. */
        val NOTE_WRITE_BOUND = 15.seconds

        /** How many of its own notes a device remembers: one per folder it moved away from, a handful at most. */
        const val LEFT_NOTES_KEPT = 8
    }
}
