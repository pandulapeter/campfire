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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.drawing_unsaved_confirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.UnsavedChangesDialog

/** Asks what becomes of work not saved yet, the editor's or the strokes being drawn on a song. */
@Composable
internal fun UnsavedWorkDialog(dialog: DialogType, viewModel: CampfireViewModel) =
    if (dialog is DialogType.UnsavedDrawing) UnsavedDrawingHost(dialog = dialog, dialogHost = viewModel.dialogHost) else UnsavedChangesHost(viewModel = viewModel)

/** [UnsavedChangesDialog] over the editor session. */
@Composable
private fun UnsavedChangesHost(viewModel: CampfireViewModel) = UnsavedChangesDialog(
    isSaving = viewModel.editorSession.isSavingSong.collectAsStateWithLifecycle().value,
    onCancel = viewModel.dialogHost::dismissDialog,
    onDiscard = viewModel.editorSession::leaveEditorWithoutSaving,
    onSave = viewModel.editorSession::saveEditorChangesAndLeave,
)

/** [UnsavedChangesDialog] over the strokes being drawn on a song. */
@Composable
private fun UnsavedDrawingHost(dialog: DialogType.UnsavedDrawing, dialogHost: DialogHost) {
    val answer = { isSaved: Boolean ->
        dialogHost.dismissDialog()
        dialog.onAnswered(isSaved)
    }
    UnsavedChangesDialog(
        text = stringResource(Res.string.drawing_unsaved_confirmation),
        isSaving = false,
        onCancel = dialogHost::dismissDialog,
        onDiscard = { answer(false) },
        onSave = { answer(true) },
    )
}
