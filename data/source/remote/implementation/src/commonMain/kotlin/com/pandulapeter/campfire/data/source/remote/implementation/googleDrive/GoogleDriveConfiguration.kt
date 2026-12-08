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

import com.pandulapeter.campfire.data.model.library.SyncCollections
import com.pandulapeter.campfire.data.source.remote.api.sync.FolderDocumentMerges
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncConnection
import com.pandulapeter.campfire.data.source.remote.api.sync.model.OAuthRedirectConfiguration

/**
 * What a Google Drive provider is built with: this platform's OAuth client, the "Campfire Links" project's API key
 * shared links are downloaded with, the redirect, the collections, the folder document cap, and how the folder documents
 * that two library folders each hold a version of are merged. Public with
 * [googleDriveSyncProvider], the one way in from outside this module.
 *
 * @param clientId Unused on Android, where Google matches the app by its package and signing certificate.
 * @param clientSecret Sent with every exchange and renewal by the desktop's and the web's clients, which Google refuses
 *   without one (PKCE or not); null for iOS's.
 * @param redirect Null on Android, which signs in through Google's Identity Services instead ([SyncConnection.redirect]),
 *   with no redirect of its own.
 */
data class GoogleDriveConfiguration(
    val clientId: String,
    val clientSecret: String?,
    val apiKey: String,
    val redirect: OAuthRedirectConfiguration?,
    val collections: SyncCollections,
    val maxDocumentSize: Long,
    val documentMerges: FolderDocumentMerges,
)
