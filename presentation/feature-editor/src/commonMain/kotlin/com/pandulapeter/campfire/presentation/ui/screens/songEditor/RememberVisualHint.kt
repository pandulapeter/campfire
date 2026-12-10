/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.visual.VisualHint

/**
 * The Visual pane's hint as [preferences] have it: shown until dismissed on this device, and never in read only mode
 * ([isReadOnly]), where an editor is open only on a shared text. Hidden while the preferences are not read yet, which
 * they are before an editor opens, so it never flashes.
 */
@Composable
internal fun rememberVisualHint(preferences: UserPreferences?, isReadOnly: Boolean, preferencesController: PreferencesController): VisualHint {
    val isShown = preferences?.isVisualHintDismissed == false && !isReadOnly
    return remember(isShown, preferencesController) {
        VisualHint(
            isShown = isShown,
            onDismissed = {
                println("Visual hint dismissed")
                preferencesController.changeUserPreferences { copy(isVisualHintDismissed = true) }
            },
        )
    }
}
