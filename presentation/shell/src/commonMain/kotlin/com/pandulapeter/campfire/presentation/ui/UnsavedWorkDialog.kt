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

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.app_link_closes_form
import com.pandulapeter.campfire.presentation.resources.app_link_drops_import
import com.pandulapeter.campfire.presentation.resources.backing_discard_changes_title
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.crash_report_not_now
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.drawing_unsaved_confirmation
import com.pandulapeter.campfire.presentation.resources.import_exit_keep
import com.pandulapeter.campfire.presentation.resources.import_exit_title
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_set_aside_open
import com.pandulapeter.campfire.presentation.resources.song_editor_set_aside_text
import com.pandulapeter.campfire.presentation.resources.song_editor_unsaved_changes
import com.pandulapeter.campfire.presentation.ui.dialogs.ConfirmationDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.UnsavedChangesDialog

/** Asks what becomes of work not saved yet: the editor's, the strokes being drawn on a song, or what an app link would close. */
@Composable
internal fun UnsavedWorkDialog(dialog: DialogType, viewModel: CampfireViewModel) = when (dialog) {
    is DialogType.UnsavedDrawing -> UnsavedDrawingHost(dialog = dialog, dialogHost = viewModel.dialogHost)
    is DialogType.LeaveForLink -> LeaveForLinkHost(dialog = dialog, dialogHost = viewModel.dialogHost)
    DialogType.SetAsideDraft -> SetAsideDraftHost(viewModel = viewModel)
    else -> UnsavedChangesHost(viewModel = viewModel)
}

/** [UnsavedChangesDialog] over the editor session. */
@Composable
private fun UnsavedChangesHost(viewModel: CampfireViewModel) = UnsavedChangesDialog(
    isSaving = viewModel.editorSession.isSavingSong.collectAsStateWithLifecycle().value,
    onCancel = viewModel.dialogHost::dismissDialog,
    onDiscard = viewModel.editorSession::leaveEditorWithoutSaving,
    onSave = viewModel.editorSession::saveEditorChangesAndLeave,
)

/** Three answers: the text is neither opened nor thrown away unasked, and closing the question keeps it for the next start's. */
@Composable
private fun SetAsideDraftHost(viewModel: CampfireViewModel) {
    val editorSession = viewModel.editorSession
    val dialogHost = viewModel.dialogHost
    val setAside by editorSession.reopening.setAside.collectAsStateWithLifecycle()
    val songs by viewModel.libraryState.songsByFileName.collectAsStateWithLifecycle()
    ConfirmationDialog(
        title = stringResource(Res.string.song_editor_unsaved_changes),
        text = stringResource(Res.string.song_editor_set_aside_text),
        confirmLabel = stringResource(Res.string.song_editor_set_aside_open),
        isDestructive = false,
        dismissLabel = stringResource(Res.string.crash_report_not_now),
        extraButton = {
            TextButton(
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                onClick = {
                    dialogHost.dismissDialog()
                    editorSession.reopening.delete()
                },
            ) { Text(stringResource(Res.string.delete)) }
        },
        onDismiss = dialogHost::dismissDialog,
        onConfirm = editorSession::openSetAsideDraft,
        // The song as the library names it: the text itself may be what fails. One never saved has no name but the text's.
        extraContent = songs[setAside?.fileName]?.let { song -> { Text(song.title) } },
    )
}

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

/** The import or the sheet an app link would close can only be let go of or kept: neither has a Save to offer from here. */
@Composable
private fun LeaveForLinkHost(dialog: DialogType.LeaveForLink, dialogHost: DialogHost) = ConfirmationDialog(
    title = stringResource(if (dialog.isImport) Res.string.import_exit_title else Res.string.backing_discard_changes_title),
    text = stringResource(if (dialog.isImport) Res.string.app_link_drops_import else Res.string.app_link_closes_form),
    confirmLabel = stringResource(Res.string.song_editor_discard),
    dismissLabel = stringResource(if (dialog.isImport) Res.string.import_exit_keep else Res.string.cancel),
    onDismiss = dialogHost::dismissDialog,
    onConfirm = {
        dialogHost.dismissDialog()
        dialog.onConfirmed()
    },
)
