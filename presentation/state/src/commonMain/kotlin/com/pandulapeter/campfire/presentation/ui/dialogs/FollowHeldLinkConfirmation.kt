/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.followed_follow
import com.pandulapeter.campfire.presentation.resources.followed_follow_held
import com.pandulapeter.campfire.presentation.resources.followed_follow_held_title
import com.pandulapeter.campfire.presentation.resources.followed_keep_copy_only

/** Asked over the library's own copy, opened behind it, so that keeping that one alone leaves the user where they want to be. */
@Composable
fun FollowHeldLinkConfirmation(
    follow: (SharedLink.CloudCopy) -> Unit,
    onDismiss: () -> Unit,
    dialog: DialogType.FollowHeldLink,
) = ConfirmationDialog(
    title = stringResource(Res.string.followed_follow_held_title),
    text = stringResource(Res.string.followed_follow_held),
    confirmLabel = stringResource(Res.string.followed_follow),
    dismissLabel = stringResource(Res.string.followed_keep_copy_only),
    isDestructive = false,
    onDismiss = onDismiss,
    onConfirm = {
        follow(dialog.link)
        onDismiss()
    },
)
