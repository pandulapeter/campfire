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
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.followed_unfollow
import com.pandulapeter.campfire.presentation.resources.followed_unfollow_confirmation
import com.pandulapeter.campfire.presentation.resources.followed_unfollow_setlist
import com.pandulapeter.campfire.presentation.resources.followed_unfollow_setlist_confirmation

/** Asked because the reader's own key, tempo, and capo go with the link, though the link itself could be followed again. */
@Composable
fun UnfollowConfirmation(
    unfollow: (key: String) -> Unit,
    onDismiss: () -> Unit,
    dialog: DialogType.Unfollow,
) = ConfirmationDialog(
    title = stringResource(if (dialog.isSetlist) Res.string.followed_unfollow_setlist else Res.string.followed_unfollow),
    text = textResource(if (dialog.isSetlist) Res.string.followed_unfollow_setlist_confirmation else Res.string.followed_unfollow_confirmation, dialog.title),
    confirmLabel = stringResource(Res.string.followed_unfollow),
    onDismiss = onDismiss,
    onConfirm = {
        unfollow(dialog.key)
        onDismiss()
    },
)
