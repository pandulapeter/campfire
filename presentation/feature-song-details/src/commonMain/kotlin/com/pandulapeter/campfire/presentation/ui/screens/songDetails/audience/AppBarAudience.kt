/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.audience.isAudienceScreenOffered
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesContext
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SongDetailsHolders

/**
 * What the audience screen adds to song details' app bar: the room of its pill, none without one, and the menu's way to
 * the picker, null where the feature is off or the platform has no screen to offer.
 */
internal class AppBarAudience(val pillRoom: Dp, val isCompact: Boolean, val onPickerClicked: (() -> Unit)?, val onPreferencesClicked: () -> Unit)

@Composable
internal fun rememberAppBarAudience(
    holders: SongDetailsHolders,
    userPreferences: UserPreferences?,
    isCompact: Boolean,
    isImportPreview: Boolean,
): AppBarAudience {
    val target by holders.audienceController.target.collectAsStateWithLifecycle()
    val targets by holders.audienceController.targets.collectAsStateWithLifecycle()
    val isOffered = targets != null && !isImportPreview && userPreferences.isAudienceScreenOffered
    return AppBarAudience(
        pillRoom = if (target == null) 0.dp else audiencePillRoom(isCompact),
        isCompact = isCompact,
        onPickerClicked = if (isOffered) {
            { holders.dialogHost.showDialog(DialogType.AudienceScreen) }
        } else {
            null
        },
        onPreferencesClicked = { holders.dialogHost.showDialog(DialogType.Preferences(PreferencesContext.SONG_DETAILS, PreferencesPage.AUDIENCE)) },
    )
}
