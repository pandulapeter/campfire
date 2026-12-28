/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.testing.dropbox

import com.pandulapeter.campfire.data.source.local.api.SyncCredentialsLocalSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import kotlinx.coroutines.CoroutineDispatcher

/**
 * A client whose every request [FakeDropbox] answers, as one device's: give each device a client of its own, as each
 * process has one. [dispatcher] is where the answers are made, a test's own to keep them in its virtual time.
 */
fun FakeDropbox.httpClient(dispatcher: CoroutineDispatcher? = null) = HttpClient(
    MockEngine(
        MockEngineConfig().apply {
            if (dispatcher != null) this.dispatcher = dispatcher
            addHandler { request -> handleDropbox(this@httpClient, request) }
        },
    ),
)

/**
 * Stored credentials of a connected Dropbox account, in memory, whose access token is good until
 * [FakeDropbox.expireTokens]. One per device.
 */
class FakeDropboxCredentials(private var credentials: String? = CONNECTED) : SyncCredentialsLocalSource {

    override suspend fun loadSyncCredentials() = credentials

    override suspend fun saveSyncCredentials(document: String?) {
        credentials = document
    }

    internal companion object {
        const val ACCESS_TOKEN = "access"
        const val REFRESH_TOKEN = "refresh"
        private val CONNECTED = """{"providerId":"dropbox","accessToken":"$ACCESS_TOKEN","refreshToken":"$REFRESH_TOKEN","expiresAt":${Long.MAX_VALUE}}"""
    }
}
