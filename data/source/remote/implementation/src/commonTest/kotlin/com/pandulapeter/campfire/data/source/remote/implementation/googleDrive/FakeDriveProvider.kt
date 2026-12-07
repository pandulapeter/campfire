/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.local.api.SyncCredentialsLocalSource
import com.pandulapeter.campfire.data.source.remote.implementation.CAMPFIRE_OAUTH_REDIRECT
import com.pandulapeter.campfire.data.source.remote.implementation.auth.StoredSyncCredentials
import com.pandulapeter.campfire.data.source.remote.implementation.auth.SyncCredentialsStore
import com.pandulapeter.campfire.data.source.remote.implementation.network.HttpClientHolder
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * A [GoogleDriveSyncProvider] connected to [drive], as one device: each call makes a device of its own, with its own
 * credentials, folder view, and overlay, over the same Drive.
 */
internal fun FakeDrive.provider(
    storage: SyncCredentialsLocalSource = StoredSyncCredentials(driveCredentials()),
    engineDispatcher: CoroutineDispatcher? = null,
) = GoogleDriveSyncProvider(
    httpClientHolder = HttpClientHolder(dispatcher = engineDispatcher ?: Dispatchers.Default) {
        val engine = MockEngineConfig().apply {
            if (engineDispatcher != null) dispatcher = engineDispatcher
            addHandler { request -> handleDrive(this@provider, request) }
        }
        HttpClient(MockEngine(engine))
    },
    credentialsStore = SyncCredentialsStore(storage, Logger.Standard),
    configuration = GoogleDriveConfiguration(
        clientId = "test-client",
        clientSecret = null,
        apiKey = "test-key",
        redirect = CAMPFIRE_OAUTH_REDIRECT,
        collections = LibraryCollections.all,
        maxDocumentSize = LibraryCollections.MAX_FOLDER_DOCUMENT_SIZE,
    ),
    logger = Logger.Standard,
)

/** A stored Google Drive connection whose access token outlives any test. */
internal fun driveCredentials() = """{"providerId":"googleDrive","accessToken":"access","refreshToken":"refresh","expiresAt":${Long.MAX_VALUE}}"""
