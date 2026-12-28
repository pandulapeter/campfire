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
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropbox
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropboxCredentials
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.httpClient
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope

/** A Dropbox provider connected to [dropbox], as one device: each call makes a device of its own, in the test's virtual time. */
internal fun TestScope.providerOf(
    dropbox: FakeDropbox,
    storage: SyncCredentialsLocalSource = FakeDropboxCredentials(),
) = StandardTestDispatcher(testScheduler).let { dispatcher ->
    dropboxSyncProvider(
        configuration = TEST_CONFIGURATION,
        credentials = storage,
        logger = Logger.Standard,
        dispatcher = dispatcher,
        createHttpClient = { dropbox.httpClient(dispatcher).config { install(HttpTimeout) } },
    )
}
