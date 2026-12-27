/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.preference_sync_waiting
import com.pandulapeter.campfire.presentation.resources.settings_sync_connecting
import com.pandulapeter.campfire.presentation.resources.settings_sync_connection_failed_unknown
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnecting
import com.pandulapeter.campfire.presentation.resources.settings_sync_not_connected
import com.pandulapeter.campfire.presentation.ui.sync.SyncController

/**
 * How sync is doing in a line, for the list of categories: what waits for the user before anything else, since the line
 * stands beside the dot that says something does.
 */
@Composable
internal fun syncSummary(syncController: SyncController): String {
    val syncState by syncController.syncState.collectAsStateWithLifecycle()
    val isWaitingForUser by syncController.isWaitingForUser.collectAsStateWithLifecycle()
    val isDisconnecting by syncController.isDisconnecting.collectAsStateWithLifecycle()
    return when (val state = syncState) {
        SyncState.Disconnected -> stringResource(Res.string.settings_sync_not_connected)
        is SyncState.Connecting -> stringResource(Res.string.settings_sync_connecting)
        is SyncState.ConnectionFailed -> stringResource(Res.string.settings_sync_connection_failed_unknown)
        is SyncState.Connected -> when {
            isDisconnecting -> stringResource(Res.string.settings_sync_disconnecting)
            isWaitingForUser -> stringResource(Res.string.preference_sync_waiting)
            else -> state.statusText()
        }
    }
}
