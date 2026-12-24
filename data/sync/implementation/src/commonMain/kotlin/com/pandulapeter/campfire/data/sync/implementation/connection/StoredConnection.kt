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

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProviders
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexStore

/** Reads the connection the stored credentials make, for a start up, changing nothing: neither the state nor a file. */
internal class StoredConnection(
    private val syncProviders: SyncProviders,
    private val indexStore: SyncIndexStore,
    private val logger: Logger,
) {

    /**
     * @param interruptedRun The index of a run the process never came back from, null where the last one ended.
     * @param refreshable The provider whose account was known here, and may have been renamed at the service since.
     */
    class Read(
        val state: SyncState,
        val interruptedRun: SyncIndexDocument? = null,
        val refreshable: SyncProvider? = null,
    )

    suspend fun read(): Read {
        var stored: SyncProvider? = null
        val connected = try {
            stored = syncProviders.stored()
            stored?.takeIf { it.isConnected() }
        } catch (exception: LibraryStorageException) {
            // The credentials are there and could not be read right now. Shown as not connected, the user would
            // connect again and the new authorization would be written over tokens that still work; this says
            // what happened, starts no run, and the next start - or the next attempt - reads them again. Whose they
            // are is known only when that much could be read; otherwise they go to the first provider, which in a
            // build with one is right anyway.
            logger.log("Could not read the stored sync credentials: ${exception.message}")
            return Read(SyncState.ConnectionFailed((stored ?: syncProviders.all.first()).id, SyncFailureReason.STORAGE, isStored = true))
        }
        if (connected == null) return Read(SyncState.Disconnected)
        // What this device already knows about the account goes on screen before the service is asked anything: on a
        // bad network that answer can take over a minute, and until it came the settings screen would offer to connect
        // an account that is connected. Only a connection nothing was ever stored about has to wait for it.
        val storedAccount = connected.storedAccount()
        // Start up must never end in an exception because of a service: the library is what the app is for, and sync
        // is a thing it does on the side.
        val account = storedAccount ?: logger.recovering(
            describe = { "Could not restore the ${connected.id} connection: ${it.message}" },
            fallback = { null },
        ) { connected.loadAccount() }
        // The credentials are there but the service will not say who they belong to, which only happens once
        // they have been revoked. Nothing is deleted here: the user is told, and disconnecting is their call.
        if (account == null) return Read(SyncState.ConnectionFailed(connected.id, SyncFailureReason.AUTHORIZATION, isStored = true))
        val document = indexStore.loadOrNull() ?: SyncIndexDocument()
        return Read(
            state = SyncState.Connected(
                account = account,
                progress = null,
                lastSyncedAt = document.lastSyncedAt.takeIf { at -> at > 0 },
                lastOutcome = null,
            ),
            interruptedRun = document.takeIf { it.isRunInProgress },
            refreshable = connected.takeIf { storedAccount != null },
        )
    }
}
