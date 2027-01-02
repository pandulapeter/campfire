/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.duplicate
import com.pandulapeter.campfire.presentation.resources.setlists_duplicate_setlist
import com.pandulapeter.campfire.presentation.resources.setlists_duplicate_title
import com.pandulapeter.campfire.presentation.resources.setlists_new_setlist
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.forms.EditSetlistDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.forms.SetlistBreakDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.forms.SetlistDatePickerSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.forms.SetlistDetailsDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.forms.SetlistNoteDialog

/** The forms a setlist is written with: its details, its date, and its breaks and notes. */
@Composable
internal fun SetlistFormDialog(
    viewModel: CampfireViewModel,
    dialog: DialogType,
    dismissSheet: () -> Unit,
) {
    when (dialog) {
        DialogType.NewSetlist -> SetlistDetailsDialog(
            title = stringResource(Res.string.setlists_new_setlist),
            confirmLabel = stringResource(Res.string.create),
            onDismiss = dismissSheet,
            onConfirm = { setlistTitle, description, date, isCountdownShown ->
                viewModel.setlistsController.createSetlist(
                    title = setlistTitle,
                    description = description,
                    date = date,
                    isCountdownShown = isCountdownShown,
                )
            },
        )

        is DialogType.EditSetlist -> EditSetlistDialog(
            editSetlist = viewModel.setlistsController::editSetlist,
            onDismiss = dismissSheet,
            dialog = dialog,
        )

        is DialogType.SetlistDate -> SetlistDatePickerSheet(
            date = dialog.setlist.date,
            // The other details are the ones offered, so the edit writes the day and nothing else.
            onDateChange = { date ->
                viewModel.setlistsController.editSetlist(
                    offered = dialog.setlist,
                    title = dialog.setlist.title,
                    description = dialog.setlist.description,
                    date = date,
                    isCountdownShown = dialog.setlist.isCountdownShown,
                )
            },
            onDismiss = dismissSheet,
        )

        // Named before it is made rather than after: two setlists can carry the same title (a setlist is identified
        // by its file name), so a copy nobody named would sit under the original's title until somebody noticed.
        is DialogType.DuplicateSetlist -> SetlistDetailsDialog(
            title = stringResource(Res.string.setlists_duplicate_setlist),
            subtitle = dialog.setlist.title,
            initialTitle = plainTextResource(Res.string.setlists_duplicate_title, dialog.setlist.title),
            initialDescription = dialog.setlist.description,
            initialIsCountdownShown = dialog.setlist.isCountdownShown,
            confirmLabel = stringResource(Res.string.duplicate),
            onDismiss = dismissSheet,
            onConfirm = { setlistTitle, description, date, isCountdownShown ->
                viewModel.setlistsController.duplicateSetlist(
                    setlist = dialog.setlist,
                    title = setlistTitle,
                    description = description,
                    date = date,
                    isCountdownShown = isCountdownShown,
                )
            },
        )

        is DialogType.SetlistBreak -> SetlistBreakDialog(breakEditing = viewModel.setlistsController.breakEditing, dialog = dialog, onDismiss = dismissSheet)
        is DialogType.SetlistNote -> SetlistNoteDialog(breakEditing = viewModel.setlistsController.breakEditing, dialog = dialog, onDismiss = dismissSheet)
        else -> Unit
    }
}
