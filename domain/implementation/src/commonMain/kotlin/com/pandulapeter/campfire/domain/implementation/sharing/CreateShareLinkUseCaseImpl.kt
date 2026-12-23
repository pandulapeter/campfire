/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.sharing

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.share.CreateShareResult
import com.pandulapeter.campfire.data.model.share.ShareState
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.repository.api.SharedLinksRepository
import com.pandulapeter.campfire.domain.api.sharing.CreateShareLinkUseCase
import kotlinx.coroutines.flow.first
import org.koin.core.annotation.Factory

@Factory
internal class CreateShareLinkUseCaseImpl(
    private val sharedLinksRepository: SharedLinksRepository,
) : CreateShareLinkUseCase {

    override suspend operator fun invoke(
        kind: SharedLinkKind,
        fileName: String,
        title: String,
        includesDrawings: Boolean,
    ): CreateShareResult {
        // Read first, so that an item another device shared already gets that link back, before a copy is built. A share
        // whose copy is gone opens nothing, so the item is shared anew, and the new share replaces it.
        sharedLinksRepository.refresh()?.let { return CreateShareResult.Failed(it) }
        val shared = sharedLinksRepository.shares.first()
            .firstOrNull { it.kind == kind && LibraryFiles.isSameLibraryName(it.fileName, fileName) }
            ?.takeIf { it.state != ShareState.COPY_MISSING }
            ?.let(CreateShareResult::Shared)
            ?: sharedLinksRepository.share(kind = kind, fileName = fileName, title = title, includesDrawings = includesDrawings)
        // Answered as it is, a share made on another device would hand out the drawings this one was asked to leave out.
        if (includesDrawings || shared !is CreateShareResult.Shared || !shared.share.includesDrawings) return shared
        return sharedLinksRepository.setDrawingsIncluded(shareId = shared.share.shareId, isIncluded = false)
            ?.let(CreateShareResult::Failed)
            ?: CreateShareResult.Shared(shared.share.copy(includesDrawings = false))
    }
}
