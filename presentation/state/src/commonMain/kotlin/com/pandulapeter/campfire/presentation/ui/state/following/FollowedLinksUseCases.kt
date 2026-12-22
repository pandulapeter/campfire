/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.following

import com.pandulapeter.campfire.domain.api.follow.CheckFollowedLinksUseCase
import com.pandulapeter.campfire.domain.api.follow.FollowSharedLinkUseCase
import com.pandulapeter.campfire.domain.api.follow.SetOpenFollowedLinksUseCase
import com.pandulapeter.campfire.domain.api.follow.StageFollowedCopyUseCase
import com.pandulapeter.campfire.domain.api.follow.UnfollowLinkUseCase
import org.koin.core.annotation.Factory

/** The use cases [SharedLinkFollowing] follows links with and [FollowedLinksController] keeps them with, which Koin hands them as one. */
@Factory
class FollowedLinksUseCases(
    internal val follow: FollowSharedLinkUseCase,
    internal val unfollow: UnfollowLinkUseCase,
    internal val check: CheckFollowedLinksUseCase,
    internal val setOpen: SetOpenFollowedLinksUseCase,
    internal val stageCopy: StageFollowedCopyUseCase,
)
