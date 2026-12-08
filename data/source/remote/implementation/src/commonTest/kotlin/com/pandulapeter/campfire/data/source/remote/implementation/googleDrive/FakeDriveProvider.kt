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
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveCredentials
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.httpClient
import kotlinx.coroutines.Dispatchers
import kotlin.time.TimeSource

/**
 * A Google Drive provider connected to [drive], as one device: each call makes a device of its own, with its own
 * credentials, folder view, and overlay, over the same Drive, its overlay timed by [timeSource].
 */
internal fun FakeDrive.provider(
    storage: SyncCredentialsLocalSource = FakeDriveCredentials(),
    timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    clientSecret: String? = null,
) = googleDriveSyncProvider(
    configuration = GoogleDriveConfiguration(
        clientId = "test-client",
        clientSecret = clientSecret,
        apiKey = "test-key",
        redirect = CAMPFIRE_OAUTH_REDIRECT,
        collections = LibraryCollections.all,
        maxDocumentSize = LibraryCollections.MAX_FOLDER_DOCUMENT_SIZE,
    ),
    credentials = storage,
    logger = Logger.Standard,
    dispatcher = Dispatchers.Default,
    timeSource = timeSource,
    createHttpClient = { httpClient() },
)
