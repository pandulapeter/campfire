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

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_move_hint
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_pending_stops
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_shared_links
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_stop_sharing
import com.pandulapeter.campfire.presentation.resources.settings_sync_move
import com.pandulapeter.campfire.presentation.ui.components.checklist.CheckboxListItem
import com.pandulapeter.campfire.presentation.ui.share.ShareLinkController
import com.pandulapeter.campfire.presentation.ui.sync.SyncController
import com.pandulapeter.campfire.presentation.ui.sync.disconnectConfirmation
import com.pandulapeter.campfire.presentation.ui.sync.failedDisconnectConfirmation

/**
 * Disconnecting the account sync runs against, which says what becomes of the links shared from it. Where the build
 * offers another service ([SyncController.isMoveOffered]) it also offers to disconnect to move the library there, telling
 * the devices still syncing with this one; elsewhere it is the dialog it always was. While anything is shared it offers to
 * stop sharing everything first, since the account's links otherwise work on, frozen, until it is connected again: the
 * disconnect then waits for every share to stop, and does not happen where one could not be (the snackbar says why). A
 * failed connection ([DialogType.DisconnectSync.accountName] null) cannot reach its shares to stop them, nor leave the note a
 * move leaves, so it says what becomes of them without either offer.
 */
@Composable
fun DisconnectSyncConfirmation(
    shareLinkController: ShareLinkController,
    syncController: SyncController,
    onDismiss: () -> Unit,
    dialog: DialogType.DisconnectSync,
) {
    val hasShares = shareLinkController.shares.collectAsStateWithLifecycle().value.isNotEmpty()
    val isStopSharingOffered = hasShares && dialog.accountName != null
    // A failed connection's note would go up with the refused credentials, so a move could only ever fail.
    val isMoveOffered = syncController.isMoveOffered && dialog.accountName != null
    var isStopSharingChosen by rememberSaveable { mutableStateOf(false) }
    val disconnect = { isMoving: Boolean ->
        if (isStopSharingOffered && isStopSharingChosen) {
            println("Sync: disconnect once every share is stopped")
            shareLinkController.stopEverything(onStopped = { syncController.disconnectSyncProvider(isMoving) })
        } else {
            syncController.disconnectSyncProvider(isMoving)
        }
        onDismiss()
    }
    ConfirmationDialog(
        title = stringResource(Res.string.settings_sync_disconnect),
        // The shares stay in the cloud folder and keep serving their last copies, which nothing updates any more.
        text = (
            dialog.accountName?.let { textResource(dialog.providerId.disconnectConfirmation, it) }
                ?: stringResource(dialog.providerId.failedDisconnectConfirmation)
            ) +
            (if (hasShares) " " + stringResource(Res.string.settings_sync_disconnect_shared_links) else "") +
            // Deletions not yet told to the account's list are forgotten with it, leaving any of their links working.
            if (shareLinkController.hasPendingStops.collectAsStateWithLifecycle().value) {
                " " + stringResource(Res.string.settings_sync_disconnect_pending_stops)
            } else {
                ""
            } +
            if (isMoveOffered) " " + stringResource(Res.string.settings_sync_disconnect_move_hint) else "",
        confirmLabel = stringResource(Res.string.settings_sync_disconnect),
        onDismiss = onDismiss,
        onConfirm = { disconnect(false) },
        // A disconnect as much as the confirm button is, so it looks like one.
        extraButton = if (isMoveOffered) {
            {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = { disconnect(true) },
                ) { Text(stringResource(Res.string.settings_sync_move)) }
            }
        } else {
            null
        },
        extraContent = if (isStopSharingOffered) {
            {
                CheckboxListItem(
                    title = stringResource(Res.string.settings_sync_disconnect_stop_sharing),
                    isChecked = isStopSharingChosen,
                    onCheckedChange = { isStopSharingChosen = it },
                )
            }
        } else {
            null
        },
    )
}
