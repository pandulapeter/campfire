/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.importing

import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.share.SharedLink

interface DownloadSharedLinkUseCase {

    /**
     * Downloads [link]'s shared copy as [DownloadImportFileUseCase] downloads an address, from the address its service
     * serves it at, built from the link's validated parts. Needs no account and no connection of the user's own, whatever
     * service the link names.
     */
    suspend operator fun invoke(link: SharedLink.Readable, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit): ImportDownload
}
