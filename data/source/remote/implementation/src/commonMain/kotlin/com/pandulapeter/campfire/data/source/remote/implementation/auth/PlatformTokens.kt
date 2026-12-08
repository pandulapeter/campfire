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

import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/**
 * The tokens of a connection the platform's accounts hold ([PlatformAuthorization]): no refresh token, no expiry named,
 * a token asked of the platform for the stored account and kept in memory only. Renewed once it is [RENEWAL_AGE] old in
 * this process (the platform's tokens live an hour, and the one it answers may have been in its cache a while), and when
 * the service refused it: cleared from the platform's cache first, then asked again, once, as the transport's 401 rule
 * says. A grant gone during a run is [SyncAuthorizationException], which ends it as a refusal; nothing else is.
 *
 * @param account Which account the stored credentials pin, read for every renewal: null where none is stored.
 */
internal class PlatformTokens(
    private val platform: PlatformAuthorization,
    private val scopes: List<String>,
    private val serviceName: String,
    private val timeSource: TimeSource.WithComparableMarks,
    private val account: suspend () -> String?,
) : AccessTokens {

    private val mutex = Mutex()
    private var current: Pair<String, ComparableTimeMark>? = null

    override suspend fun accessToken(refused: String?): String = mutex.withLock {
        val cached = current
        if (cached != null && cached.first != refused && cached.second.elapsedNow() < RENEWAL_AGE) return@withLock cached.first
        if (refused != null && cached?.first == refused) platform.clearToken(refused)
        current = null
        val account = account() ?: throw SyncAuthorizationException("$serviceName is not connected.")
        val token = platform.token(scopes, account) ?: throw SyncAuthorizationException("$serviceName is no longer granted to the app.")
        current = token to timeSource.markNow()
        token
    }

    /** Forgets the token, clearing it from the platform's cache too: a disconnect, or another account connected. */
    suspend fun forget() = mutex.withLock {
        current?.let { platform.clearToken(it.first) }
        current = null
    }

    private companion object {
        val RENEWAL_AGE = 45.minutes
    }
}
