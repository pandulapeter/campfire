/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.auth

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.api.SyncCredentialsLocalSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single

/**
 * The one place the credentials document is read and written. Cached in memory (every request needs the access
 * token) and guarded by a mutex, so that two requests noticing an expired token at the same time cannot both start
 * a refresh and have the loser overwrite the winner's tokens.
 */
@Single
internal class SyncCredentialsStore(
    private val syncCredentialsLocalSource: SyncCredentialsLocalSource,
    private val logger: Logger,
) {

    private val mutex = Mutex()
    private var cached: SyncCredentialsDocument? = null
    private var hasRead = false

    suspend fun load(): SyncCredentialsDocument? = mutex.withLock { read() }

    suspend fun save(document: SyncCredentialsDocument?) = mutex.withLock { write(document) }

    /**
     * The provider the stored tokens belong to, for `SyncProviders` to pick the connected one by. Every document that
     * holds tokens has named its provider since sync first shipped; one that names none holds at most an authorization
     * that was started, which belongs to no provider until its tokens arrive.
     */
    suspend fun storedProviderId() = load()?.providerId?.takeIf { it.isNotEmpty() }?.let(::SyncProviderId)

    /**
     * Forgets what [providerId] stored, its tokens and an authorization it started, and leaves what another provider
     * stored where it is: a provider forgetting its own (an authorization backed out of, a disconnect) must never take
     * another's working connection with it. A document left with nothing in it goes. Answers the document as it was
     * when it held [providerId]'s tokens, which a disconnect revokes, and null otherwise.
     */
    suspend fun forget(providerId: SyncProviderId) = mutex.withLock {
        val current = read()
        val ownsTokens = current?.providerId == providerId.id
        val pending = current?.pending?.takeIf { it.providerId != providerId.id }
        val remaining = when {
            // An account without a token of its own is a connection the platform's accounts hold, and stays too.
            !ownsTokens -> current?.copy(pending = pending)?.takeIf { it.refreshToken.isNotEmpty() || it.accountId.isNotEmpty() || it.pending != null }
            pending != null -> SyncCredentialsDocument(pending = pending)
            else -> null
        }
        // Written when nothing was read too: a document that cannot be parsed reads as none, and is still one to forget.
        if (remaining != current || current == null) write(remaining)
        current?.takeIf { ownsTokens }
    }

    /**
     * Reads, changes and (where anything changed) writes the document as one step. The whole update runs under the
     * lock, which is what makes a token refresh safe to start from several requests at once.
     */
    suspend fun <T> update(block: suspend (SyncCredentialsDocument?) -> Pair<SyncCredentialsDocument?, T>): T = mutex.withLock {
        val current = read()
        val (updated, result) = block(current)
        // The common case is a token that is still good, and that is not a change worth a file write.
        if (updated != current) write(updated)
        result
    }

    private suspend fun read(): SyncCredentialsDocument? {
        if (!hasRead) {
            cached = try {
                syncCredentialsLocalSource.loadSyncCredentials()?.let { json.decodeFromString<SyncCredentialsDocument>(it) }
            } catch (exception: CancellationException) {
                // Nothing has been found out yet, so nothing may be remembered: this object outlives whoever was
                // cancelled, and "no credentials" kept from here on is what a later authorization would write its
                // pending state over.
                throw exception
            } catch (exception: LibraryStorageException) {
                // Unreadable for now, which is not the same as none: remembered, "none" is what the next authorization
                // would write its pending state over, destroying tokens that were never lost. Asked again next time.
                throw exception
            } catch (exception: Exception) {
                // A parse failure's message quotes the input around where it failed, which here can be a piece of a token.
                logger.log("Could not read the sync credentials: ${exception::class.simpleName}")
                null
            }
            hasRead = true
        }
        return cached
    }

    private suspend fun write(document: SyncCredentialsDocument?) {
        try {
            syncCredentialsLocalSource.saveSyncCredentials(document?.let { json.encodeToString(it) })
        } catch (exception: Exception) {
            // Refused, or cancelled somewhere between starting and being seen to finish: either way what is stored
            // is no longer known here, and a guess would be acted on - a pending authorization that was never
            // written being "cleared" by a second write, a disconnect that did not happen being believed for the
            // rest of the process. The storage is asked again by whoever comes next.
            cached = null
            hasRead = false
            throw exception
        }
        cached = document
        hasRead = true
    }

    private companion object {
        val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            encodeDefaults = true
        }
    }
}
