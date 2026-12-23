/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.deletion

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.recently_deleted_delete_all
import com.pandulapeter.campfire.presentation.resources.recently_deleted_delete_all_confirmation
import com.pandulapeter.campfire.presentation.resources.recently_deleted_delete_confirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.ConfirmationDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType

/** Asked whether one entry of [RecentlyDeletedSheet] is deleted for good or all of them, since nothing undoes either. */
@Composable
fun ForgetDeletedConfirmation(
    dialog: DialogType.ForgetDeleted,
    forget: (id: String?) -> Unit,
    onDismiss: () -> Unit,
) = ConfirmationDialog(
    title = stringResource(if (dialog.id == null) Res.string.recently_deleted_delete_all else Res.string.delete),
    text = if (dialog.id == null) {
        stringResource(Res.string.recently_deleted_delete_all_confirmation)
    } else {
        textResource(Res.string.recently_deleted_delete_confirmation, dialog.title)
    },
    confirmLabel = stringResource(Res.string.delete),
    onDismiss = onDismiss,
    onConfirm = {
        forget(dialog.id)
        onDismiss()
    },
)
