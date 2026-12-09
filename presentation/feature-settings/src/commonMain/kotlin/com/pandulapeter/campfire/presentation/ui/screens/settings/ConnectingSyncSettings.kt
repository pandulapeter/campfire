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

import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.ic_cloud
import com.pandulapeter.campfire.presentation.resources.settings_sync_connecting
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.sync.connectLabel
import org.jetbrains.compose.resources.painterResource

/**
 * A connection to [connectingProvider] waiting for its consent page, and the way out of it, in the Sync section. Every
 * service the build offers keeps a row where its Connect was, the one being connected saying so and the others' Connect
 * disabled, so that Cancel comes under all of them: the second click of a double click on any Connect lands on a row
 * that takes no clicks, never on the Cancel that would give the connection up as soon as it started.
 */
@Composable
internal fun ConnectingSyncSettings(
    syncProviders: List<SyncProviderId>,
    connectingProvider: SyncProviderId,
    onCancel: () -> Unit,
) {
    syncProviders.forEach { provider ->
        if (provider == connectingProvider) {
            CampfireListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text(stringResource(Res.string.settings_sync_connecting)) },
            )
        } else {
            ActionListItem(
                title = stringResource(provider.connectLabel),
                icon = painterResource(Res.drawable.ic_cloud),
                isEnabled = false,
                onClick = {},
            )
        }
    }
    // The way out. Each platform does try to notice that the browser was closed, but a consent page is somewhere
    // the app cannot see, so this state must never be one the user has to restart the app to leave.
    ActionListItem(
        title = stringResource(Res.string.cancel),
        icon = painterResource(Res.drawable.ic_clear),
        isEmphasized = false,
        onClick = onCancel,
    )
}
