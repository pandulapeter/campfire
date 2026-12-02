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
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.settings_sync_connecting
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import org.jetbrains.compose.resources.painterResource

/** A connection waiting for its consent page, and the way out of it, in the Sync section. */
@Composable
internal fun ConnectingSyncSettings(onCancel: () -> Unit) {
    CampfireListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(stringResource(Res.string.settings_sync_connecting)) },
    )
    // The way out. Each platform does try to notice that the browser was closed, but a consent page is somewhere
    // the app cannot see, so this state must never be one the user has to restart the app to leave.
    ActionListItem(
        title = stringResource(Res.string.cancel),
        icon = painterResource(Res.drawable.ic_clear),
        isEmphasized = false,
        onClick = onCancel,
    )
}
