/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.FollowHeldLinkConfirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.UnfollowConfirmation

@Composable
internal fun FollowedLinkConfirmation(
    viewModel: CampfireViewModel,
    dialog: DialogType.FollowedLinkQuestion,
) = when (dialog) {
    is DialogType.Unfollow -> UnfollowConfirmation(
        unfollow = { viewModel.followedLinksController.unfollow(it) },
        onDismiss = viewModel.dialogHost::dismissDialog,
        dialog = dialog,
    )

    is DialogType.FollowHeldLink -> FollowHeldLinkConfirmation(
        follow = { viewModel.sharedLinkFollowing.follow(it) },
        onDismiss = viewModel.dialogHost::dismissDialog,
        dialog = dialog,
    )
}
