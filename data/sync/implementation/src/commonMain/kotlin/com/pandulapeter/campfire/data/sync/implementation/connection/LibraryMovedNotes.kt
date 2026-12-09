/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.connection

import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.source.local.api.SyncIndexLocalSource
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteSharedFile
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.sync.implementation.SyncEnvironment
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.SyncStateHolder
import com.pandulapeter.campfire.data.sync.implementation.downloadFolderDocument
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexStore
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunStep
import org.koin.core.annotation.Single

/**
 * Reads the folder's [LibraryMovedNote] after every completed run, and whenever the change feed reports it, into
 * `SyncState.Connected.libraryMovedNotice`, unless the user dismissed that very note on this connection. The note is
 * downloaded only when the listing names a revision this device has not read, and a folder without one shows nothing.
 *
 * A connection made after one that ended in a move ([SyncIndexLocalSource.isArrivingFromMove]) takes the note its first
 * completed run finds as dismissed: it tells of the move this device made, or of one it was already shown. Nothing is
 * written into the folder for that and no date is compared, so a note another device writes later still shows.
 *
 * A note this device left itself ([SyncIndexLocalSource.leftMoveNotes]) found in a folder means it came back to the folder
 * it moved away from: the note is withdrawn there, overwritten by one with no id (which every version reads as no note) on
 * the condition that the folder still holds the revision read, so another device's newer note stays. Tried again by
 * every run until it is done or the folder holds another note, and never what fails the step.
 *
 * A run step for its timing and its forgetting: it writes nothing remote, and its failure is a network one at worst.
 */
@Single
internal class LibraryMovedNotes(
    private val stateHolder: SyncStateHolder,
    private val indexStore: SyncIndexStore,
    private val syncIndexLocalSource: SyncIndexLocalSource,
    private val environment: SyncEnvironment,
) : SyncRunStep {

    override val id = "libraryMoved"

    override val documentNames = setOf(LibraryMovedNote.FILE_NAME)

    /** The note the folder held when last read, and the revision that was read; kept so that most runs download nothing. */
    private var note: LibraryMovedNote? = null
    private var readRevision: String? = null

    /** The note id the user dismissed on this connection, read from the index once; [isDismissalKnown] says whether it was. */
    private var dismissedId: String? = null
    private var isDismissalKnown = false

    /** Whether this connection has looked for the mark of a move yet, which only its first completed run takes. */
    private var isArrivalChecked = false

    /** The note taken as dismissed on arriving from a move, for the run to save into the index ([addTo]). */
    private var arrivalDismissal: String? = null

    override suspend fun run(
        folder: SyncFolder,
        index: Map<SyncKey, SyncIndexEntry>,
        documentRevisions: Map<String, String>,
        sharedFiles: List<RemoteSharedFile>,
    ): Boolean {
        val revision = documentRevisions[LibraryMovedNote.FILE_NAME]
        if (revision == null) {
            note = null
            readRevision = null
        } else if (revision != readRevision) {
            read(folder)
        }
        withdrawOwnNote(folder)
        if (!isArrivalChecked) takeArrivalFromMove()
        // Published by every run, not only when the note changed: a connection made again in the meantime started a new
        // connected state without it.
        publishWithDismissal()
        return true
    }

    override suspend fun onDocumentChanged(folder: SyncFolder) {
        read(folder)
        publishWithDismissal()
    }

    override fun addTo(document: SyncIndexDocument) = arrivalDismissal?.let { document.copy(dismissedLibraryMovedNote = it) } ?: document

    override suspend fun forget() {
        note = null
        readRevision = null
        dismissedId = null
        isDismissalKnown = false
        isArrivalChecked = false
        arrivalDismissal = null
    }

    /** Stops showing the note [id] names, which [LibraryMove.dismissNotice] also writes into the index. */
    fun dismiss(id: String) {
        dismissedId = id
        isDismissalKnown = true
        // Written into the index by the caller itself; one taken on arrival would otherwise be saved over it by a later run.
        arrivalDismissal = null
        environment.logger.log("Sync: the moved library notice was dismissed")
        publish()
    }

    /** Takes the note found as dismissed where the last connection ended in a move, then crosses the mark off either way. */
    private suspend fun takeArrivalFromMove() {
        if (syncIndexLocalSource.isArrivingFromMove()) {
            note?.let { found ->
                dismissedId = found.id
                isDismissalKnown = true
                arrivalDismissal = found.id
                environment.logger.log("Sync: arrived from a move, the folder's moved library note is taken as read")
            }
            syncIndexLocalSource.setArrivingFromMove(false)
        }
        isArrivalChecked = true
    }

    private suspend fun withdrawOwnNote(folder: SyncFolder) {
        val own = note?.id?.takeIf { it in syncIndexLocalSource.leftMoveNotes() } ?: return
        val result = environment.logger.recovering(
            describe = { "Sync: could not withdraw this device's moved library note: ${it::class.simpleName}" },
            fallback = { null },
        ) { folder.uploadDocument(LibraryMovedNote.FILE_NAME, WITHDRAWN, readRevision) }
        when (result) {
            null -> return
            // Another device's newer note, which the next run reads.
            RemoteWriteResult.Conflict -> environment.logger.log("Sync: this device's moved library note was replaced before it could be withdrawn")
            is RemoteWriteResult.Written -> {
                environment.logger.log("Sync: back in a folder this device moved away from, its moved library note was withdrawn")
                note = null
                readRevision = result.revision
            }
        }
        environment.logger.recovering(describe = { "Could not forget the moved library note: ${it::class.simpleName}" }, fallback = {}) {
            syncIndexLocalSource.setLeftMoveNotes(syncIndexLocalSource.leftMoveNotes() - own)
        }
    }

    private suspend fun read(folder: SyncFolder) {
        val document = folder.downloadFolderDocument(LibraryMovedNote.FILE_NAME)
        note = document?.bytes?.let(LibraryMovedNote::decode)
        readRevision = document?.revision
        if (document != null && note == null) environment.logger.log("Sync: the folder's moved library note could not be read, nothing shown")
    }

    /** [publish], reading the dismissed id from the index first where a note is there to compare it with. */
    private suspend fun publishWithDismissal() {
        if (!isDismissalKnown && note != null) {
            dismissedId = indexStore.loadOrNull()?.dismissedLibraryMovedNote
            isDismissalKnown = true
        }
        publish()
    }

    private fun publish() {
        val notice = note?.takeIf { it.id != dismissedId }?.toNotice()
        stateHolder.updateConnected { connected ->
            if (connected.libraryMovedNotice == notice) return@updateConnected connected
            if (notice != null) environment.logger.log("Sync: the folder says another device moved this library")
            connected.copy(libraryMovedNotice = notice)
        }
    }

    private companion object {
        val WITHDRAWN = LibraryMovedNote(version = LibraryMovedNote.VERSION, id = "", movedAt = 0).encode()
    }
}
