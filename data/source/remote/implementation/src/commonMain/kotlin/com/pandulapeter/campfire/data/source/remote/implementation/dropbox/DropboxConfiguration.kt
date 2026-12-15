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

import com.pandulapeter.campfire.data.model.library.SyncCollections
import com.pandulapeter.campfire.data.source.remote.api.sync.model.OAuthRedirectConfiguration

/**
 * What the app registered with Dropbox and keeps in its app folder, which a Dropbox provider is built with. Public with
 * [dropboxSyncProvider], the one way in from outside this module.
 *
 * @param appKey The registered app's key, a public client identifier (PKCE, no client secret), named in the
 *   authorization URL and every token request.
 * @param redirect The redirect URIs registered with the app, which every authorization sends the user back to.
 * @param collections The library's collections, a folder of the app folder each, named by its id.
 * @param maxDocumentSize The largest folder document downloaded, refused above it with its revision.
 */
data class DropboxConfiguration(
    val appKey: String,
    val redirect: OAuthRedirectConfiguration,
    val collections: SyncCollections,
    val maxDocumentSize: Long,
)
