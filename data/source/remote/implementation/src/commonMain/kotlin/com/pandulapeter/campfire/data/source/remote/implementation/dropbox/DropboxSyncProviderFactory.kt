/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.dropbox

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.source.local.api.SyncCredentialsLocalSource
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.source.remote.implementation.auth.SyncCredentialsStore
import com.pandulapeter.campfire.data.source.remote.implementation.network.HttpClientHolder
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher

/**
 * The one public way to a Dropbox provider, as `googleDriveSyncProvider` is Google Drive's: the class stays internal,
 * and so does everything it is built of, so this signature is all a consumer of the provider depends on, what the sync
 * library extraction keeps public when the provider becomes a module of its own. The provider's own tests build it
 * here; the app's wiring builds the class, since its providers share one client and one credentials store.
 *
 * @param createHttpClient Called once, on [dispatcher], for the client every request goes through.
 */
fun dropboxSyncProvider(
    configuration: DropboxConfiguration,
    credentials: SyncCredentialsLocalSource,
    logger: Logger,
    dispatcher: CoroutineDispatcher,
    createHttpClient: () -> HttpClient,
): SyncProvider = DropboxSyncProvider(
    httpClientHolder = HttpClientHolder(dispatcher = dispatcher, create = createHttpClient),
    credentialsStore = SyncCredentialsStore(credentials, logger),
    configuration = configuration,
    logger = logger,
)
