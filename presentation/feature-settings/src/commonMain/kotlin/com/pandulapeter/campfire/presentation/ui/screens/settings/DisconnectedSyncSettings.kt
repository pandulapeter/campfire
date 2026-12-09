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

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_cloud
import com.pandulapeter.campfire.presentation.resources.ic_cloud_off
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.sync.connectLabel
import com.pandulapeter.campfire.presentation.ui.sync.connectionFailedMessage
import com.pandulapeter.campfire.presentation.ui.sync.providersToConnect
import com.pandulapeter.campfire.presentation.ui.sync.rememberAuthorizationCompletionPage
import org.jetbrains.compose.resources.painterResource

/**
 * The invitation to connect, one row per service the build offers (Dropbox first), with the reason the last attempt
 * failed under it, in the Sync section. A failed connection whose credentials are still stored offers only its own
 * service, since another's would replace them, and, where the build has a second service to switch to
 * ([isSwitchOffered]), Disconnect, which forgets them once the Disconnect confirmation is answered. The other service's
 * row comes back once they are forgotten. A first connection that failed stored nothing, so it offers every service and
 * nothing to disconnect. Neither Disconnect nor Connect takes clicks while a disconnect is going ([isDisconnecting]).
 */
@Composable
internal fun ColumnScope.DisconnectedSyncSettings(
    syncProviders: List<SyncProviderId>,
    isSwitchOffered: Boolean,
    onConnectSyncProvider: (SyncProviderId, AuthorizationCompletionPage) -> Unit,
    isDisconnecting: Boolean,
    onDisconnect: (SyncProviderId) -> Unit,
    syncState: SyncState,
) {
    val completionPage = rememberAuthorizationCompletionPage()
    val providersToConnect = syncState.providersToConnect(syncProviders)
    (syncProviders + providersToConnect).distinct().forEach { provider ->
        AnimatedSettingsRow(value = provider.takeIf { it in providersToConnect }) { shown ->
            ActionListItem(
                title = stringResource(shown.connectLabel),
                icon = painterResource(Res.drawable.ic_cloud),
                // A connection started under a running disconnect would be forgotten by it, its consent page still open.
                isEnabled = !isDisconnecting,
                onClick = { onConnectSyncProvider(shown, completionPage) },
            )
        }
    }
    // Under the Connect rows rather than above them, so that they are the first rows of their stage with or without a
    // reason: the connecting stage's first rows take no clicks (ConnectingSyncSettings), where one would otherwise be the
    // Cancel that the second click of a double click lands on.
    AnimatedSettingsRow(value = syncState as? SyncState.ConnectionFailed) { failed ->
        SettingsMessage(
            text = stringResource(failed.reason.connectionFailedMessage(failed.providerId)),
            isAnnounced = true,
        )
    }
    AnimatedSettingsRow(value = (syncState as? SyncState.ConnectionFailed)?.takeIf { isSwitchOffered && it.isStored }) { failed ->
        ActionListItem(
            title = stringResource(Res.string.settings_sync_disconnect),
            icon = painterResource(Res.drawable.ic_cloud_off),
            isEnabled = !isDisconnecting,
            isEmphasized = false,
            onClick = { onDisconnect(failed.providerId) },
        )
    }
}
