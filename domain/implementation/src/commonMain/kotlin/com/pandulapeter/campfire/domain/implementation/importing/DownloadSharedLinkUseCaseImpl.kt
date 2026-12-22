/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.repository.api.ImportDownloadRepository
import com.pandulapeter.campfire.domain.api.importing.DownloadSharedLinkUseCase
import org.koin.core.annotation.Factory

@Factory
internal class DownloadSharedLinkUseCaseImpl(
    private val importDownloadRepository: ImportDownloadRepository,
) : DownloadSharedLinkUseCase {

    override suspend operator fun invoke(link: SharedLink.Readable, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit) =
        importDownloadRepository.downloadSharedLink(link = link, maxSizeBytes = ImportLimits.MAX_STAGED_ARCHIVE_SIZE, onProgress = onProgress)
}
