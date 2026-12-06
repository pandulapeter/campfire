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

import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteSharedFile
import com.pandulapeter.campfire.data.sync.implementation.SyncEnvironment
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.SyncStateHolder
import com.pandulapeter.campfire.data.sync.implementation.downloadFolderDocument
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexStore
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunStep
import org.koin.core.annotation.Single

/**
 * Reads the folder's [LibraryMovedNote] after every completed run, and whenever the change feed reports it, into
 * `SyncState.Connected.libraryMovedNotice`, unless the user dismissed that very note on this connection. The note is
 * downloaded only when the listing names a revision this device has not read, and a folder without one shows nothing.
 *
 * A run step for its timing and its forgetting only: it writes nothing, and its failure is a network one at worst.
 */
@Single
internal class LibraryMovedNotes(
    private val stateHolder: SyncStateHolder,
    private val indexStore: SyncIndexStore,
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
        // Published by every run, not only when the note changed: a connection made again in the meantime started a new
        // connected state without it.
        publishWithDismissal()
        return true
    }

    override suspend fun onDocumentChanged(folder: SyncFolder) {
        read(folder)
        publishWithDismissal()
    }

    override suspend fun forget() {
        note = null
        readRevision = null
        dismissedId = null
        isDismissalKnown = false
    }

    /** Stops showing the note [id] names, which [LibraryMove.dismissNotice] also writes into the index. */
    fun dismiss(id: String) {
        dismissedId = id
        isDismissalKnown = true
        environment.logger.log("Sync: the moved library notice was dismissed")
        publish()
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
}
