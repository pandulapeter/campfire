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
import com.pandulapeter.campfire.data.source.remote.implementation.dropbox.DropboxConfiguration

/**
 * What Campfire registered with Dropbox: the build's app key, Campfire's redirect on the scheme of the build the shell
 * says it is ([SyncRedirectScheme]), and the library's collections with its folder document cap.
 */
internal fun campfireDropboxConfiguration(appKey: String, scheme: SyncRedirectScheme) = DropboxConfiguration(
    appKey = appKey,
    redirect = scheme.redirect,
    collections = LibraryCollections.all,
    maxDocumentSize = LibraryCollections.MAX_FOLDER_DOCUMENT_SIZE,
)
