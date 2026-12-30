/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.shortcuts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.isAudienceScreenOffered
import com.pandulapeter.campfire.presentation.ui.backing.SongSpaceBackings
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.ShortcutFeatures
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.SongStep
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.rememberShownSongLayout

/**
 * The features the shortcuts listed depend on, as [preferencesController] has them, [audienceController] can show them, and
 * [songSpaceBackings] says of the song read, for the sheet and the shells' lists.
 */
@Composable
fun shortcutFeatures(
    preferencesController: PreferencesController,
    audienceController: AudienceController,
    songSpaceBackings: SongSpaceBackings,
): ShortcutFeatures {
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val isReadOnly by preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
    val audienceTargets by audienceController.targets.collectAsStateWithLifecycle()
    val areBackingTracksEnabled = userPreferences?.areBackingTracksEnabled != false
    return ShortcutFeatures(
        areSongsEnabled = userPreferences?.areSongsEnabled != false,
        isMetronomeEnabled = userPreferences?.isMetronomeEnabled != false,
        isTunerEnabled = userPreferences?.isTunerEnabled != false,
        isAudienceScreenEnabled = userPreferences.isAudienceScreenOffered && audienceTargets != null,
        areBackingTracksEnabled = areBackingTracksEnabled,
        isReadOnly = isReadOnly,
        songStep = when {
            rememberShownSongLayout(userPreferences) == SongLayout.CONTINUOUS -> SongStep.NUDGE
            userPreferences?.pageTurn == PageTurn.COLUMN -> SongStep.COLUMN
            else -> SongStep.PAGE
        },
        hasSongBacking = areBackingTracksEnabled && songSpaceBackings.onTop != false,
    )
}
