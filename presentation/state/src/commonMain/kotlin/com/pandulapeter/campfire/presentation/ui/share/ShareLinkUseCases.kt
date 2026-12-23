/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.share

import com.pandulapeter.campfire.domain.api.sharing.CreateShareLinkUseCase
import com.pandulapeter.campfire.domain.api.sharing.GetPendingShareStopsUseCase
import com.pandulapeter.campfire.domain.api.sharing.GetSharedLinksUseCase
import com.pandulapeter.campfire.domain.api.sharing.LoadSharedLinksUseCase
import com.pandulapeter.campfire.domain.api.sharing.SetShareDrawingsUseCase
import com.pandulapeter.campfire.domain.api.sharing.StopSharingEverythingUseCase
import com.pandulapeter.campfire.domain.api.sharing.StopSharingUseCase
import org.koin.core.annotation.Factory

/** The use cases [ShareLinkController] lists, makes, changes, and stops shared links with, which Koin hands it as one. */
@Factory
class ShareLinkUseCases(
    internal val getSharedLinks: GetSharedLinksUseCase,
    internal val getPendingShareStops: GetPendingShareStopsUseCase,
    internal val createShareLink: CreateShareLinkUseCase,
    internal val setShareDrawings: SetShareDrawingsUseCase,
    internal val stopSharing: StopSharingUseCase,
    internal val stopSharingEverything: StopSharingEverythingUseCase,
    internal val loadSharedLinks: LoadSharedLinksUseCase,
)
