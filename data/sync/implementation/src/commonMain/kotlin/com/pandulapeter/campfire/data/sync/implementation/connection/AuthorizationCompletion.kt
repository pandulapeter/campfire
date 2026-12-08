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
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.source.local.api.SyncIndexLocalSource
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.sync.implementation.SyncStateHolder
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexStore
import com.pandulapeter.campfire.data.sync.implementation.index.indexKey
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunner
import com.pandulapeter.campfire.data.sync.implementation.scheduling.toFailureReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * The end of every authorization, whichever way the consent came back: a redirect's code exchanged, or the platform's
 * own grant (a native sign-in). The provider stores the connection, and the account it ends with becomes the connected
 * one; every other ending forgets what it stored, so that the next launch never finds itself connected to an account the
 * screen said was not. Both ways take this one path, so a native sign-in keeps every rule of `connection/CLAUDE.md`.
 *
 * @param forgetSteps Forgets what the run steps keep on this device, which describes the account's folder as the index does.
 */
internal class AuthorizationCompletion(
    private val stateHolder: SyncStateHolder,
    private val indexStore: SyncIndexStore,
    private val runner: SyncRunner,
    private val syncIndexLocalSource: SyncIndexLocalSource,
    private val connectionBefore: ConnectionBeforeConnecting,
    private val cleanUp: ConnectionCleanUp,
    private val forgetSteps: suspend () -> Unit,
    private val logger: Logger,
) {

    /** Answers whether it ended connected, after [complete] asked [provider] to store the connection. */
    suspend fun complete(provider: SyncProvider, complete: suspend () -> SyncAccount): Boolean = try {
        val account = complete()
        // Connected on this installation, so whatever an earlier one left in the store has just been written over, and a
        // forgetting still owed for it must not take this connection down at the next start up.
        logger.recovering(describe = { "Could not note that the sync credentials are this installation's: ${it::class.simpleName}" }, fallback = {}) {
            syncIndexLocalSource.setForgettingCredentialsOwed(false)
        }
        // The account decides which remote folder the index describes, so one written for a different account is
        // worthless rather than merely stale. One that cannot be read is left for the run to find: replaced here, it
        // could be the good index of this very account. Under the run lock, as in disconnect: a run started for the
        // account before can still be writing its index on its way out, and none may start between the reset and the new
        // account's state.
        runner.withRunLock {
            val document = indexStore.loadOrNull()?.adoptedBy(account)
            if (document != null && document.accountId != account.indexKey()) {
                indexStore.save(SyncIndexDocument())
                forgetSteps()
            }
            connectionBefore.forget()
            stateHolder.update {
                SyncState.Connected(account = account, progress = null, lastSyncedAt = null, lastOutcome = null)
            }
        }
        true
    } catch (exception: CancellationException) {
        // Giving up while the provider completes is not the completion failing: connect() answers it by going back to
        // Disconnected, which it can only do if this arrives there as a cancellation. The tokens may be stored by now - a
        // provider writes them before it asks whose they are - and left there, the next launch would find itself
        // connected to an account the screen said was not, and sync it.
        withContext(NonCancellable) { cleanUp.forgetCredentialsOf(provider) }
        throw exception
    } catch (exception: Exception) {
        // A network or authorization failure comes from before anything was stored (see completeAuthorization), so a
        // reconnect of a stored connection still has its working tokens.
        if ((exception is SyncNetworkException || exception is SyncAuthorizationException) && connectionBefore.hasStoredConnection) {
            logger.log("The reconnect could not be completed, the connection stays: ${exception.message}")
            connectionBefore.backOut()
            false
        } else {
            withContext(NonCancellable) { cleanUp.forgetCredentialsOf(provider) }
            stateHolder.fail(
                providerId = provider.id,
                reason = exception.toFailureReason(),
                isStored = provider.mayHoldStoredCredentials(),
                message = "The authorization could not be completed: ${exception.message}",
            )
        }
    }
}
