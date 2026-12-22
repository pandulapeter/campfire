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
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_devices
import com.pandulapeter.campfire.presentation.resources.preference_sync_off
import com.pandulapeter.campfire.presentation.resources.preference_sync_on
import com.pandulapeter.campfire.presentation.resources.preference_sync_title
import com.pandulapeter.campfire.presentation.resources.preference_sync_waiting
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import org.jetbrains.compose.resources.painterResource

/** The one row the Sync section has about the preferences, opening the sheet that holds every choice about them. */
@Composable
internal fun PreferenceSyncListItem(
    preferencesController: PreferencesController,
    isEnabled: Boolean,
    onClick: () -> Unit,
) {
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val sync = userPreferences?.preferenceSync
    ActionListItem(
        title = stringResource(Res.string.preference_sync_title),
        description = stringResource(
            when {
                sync?.isQuestionPending == true -> Res.string.preference_sync_waiting
                sync?.isEnabled == true -> Res.string.preference_sync_on
                else -> Res.string.preference_sync_off
            },
        ),
        icon = painterResource(Res.drawable.ic_devices),
        isEnabled = isEnabled,
        isEmphasized = false,
        onClick = onClick,
    )
}
