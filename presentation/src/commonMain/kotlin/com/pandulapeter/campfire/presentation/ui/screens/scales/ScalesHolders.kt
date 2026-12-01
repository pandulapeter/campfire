/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.scales

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.chords.ChordToolStates
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import kotlinx.coroutines.flow.StateFlow

/**
 * What the Scales screen uses of the view model, which the shell hands it so that no file of the screen takes the view
 * model itself.
 */
@Immutable
internal data class ScalesHolders(
    val chordTools: ChordToolStates,
    val dialogHost: DialogHost,
    val navigator: Navigator,
    val preferencesController: PreferencesController,
    val userPreferences: StateFlow<UserPreferences?>,
    val selectTopLevelDestination: (CampfireDestination.TopLevel) -> Unit,
)
