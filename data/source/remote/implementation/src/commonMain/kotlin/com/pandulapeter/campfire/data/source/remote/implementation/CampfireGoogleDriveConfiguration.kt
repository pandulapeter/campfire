/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.remote.api.sync.FolderDocumentMerges
import com.pandulapeter.campfire.data.source.remote.api.sync.model.OAuthRedirectConfiguration
import com.pandulapeter.campfire.data.source.remote.implementation.googleDrive.GoogleDriveConfiguration

/**
 * What Campfire registered with Google: this platform's client from the build ([GoogleDriveKeys]), its redirect, and the
 * library's collections with its folder document cap and the merges of its folder documents (the sync engine's). Android has no client id, and so no redirect: it signs in through
 * Google's Identity Services.
 */
internal fun campfireGoogleDriveConfiguration(keys: GoogleDriveKeys, documentMerges: FolderDocumentMerges) = GoogleDriveConfiguration(
    clientId = keys.clientId.orEmpty(),
    clientSecret = keys.clientSecret,
    apiKey = keys.apiKey,
    redirect = keys.clientId?.let(::googleDriveRedirect),
    collections = LibraryCollections.all,
    maxDocumentSize = LibraryCollections.MAX_FOLDER_DOCUMENT_SIZE,
    documentMerges = documentMerges,
)

/**
 * Google's redirect for a client: on iOS the reversed client id as the scheme with `/oauth2redirect` as the path, which
 * Google registers for every iOS client itself (nothing in `Info.plist`: `ASWebAuthenticationSession` is called back on
 * the scheme directly); on the desktop any loopback port, which Google's desktop clients take; the web's is its page.
 */
internal fun googleDriveRedirect(clientId: String) = OAuthRedirectConfiguration(
    scheme = clientId.split('.').reversed().joinToString("."),
    host = "",
    desktopPort = 0,
    path = "/oauth2redirect",
)

/**
 * Whether the build offers Google Drive: only where [isOffered] (`campfire.googleDrive.offered`, off until the release
 * that turns Drive on), every value this platform needs is in the build, and, on Android, which signs in through the
 * platform's accounts ([GoogleDriveKeys.clientId] null), Google Play services answer.
 */
internal fun isGoogleDriveOffered(isOffered: Boolean, keys: GoogleDriveKeys, isPlatformAuthorizationAvailable: Boolean) =
    isOffered && keys.isComplete && (keys.clientId != null || isPlatformAuthorizationAvailable)
