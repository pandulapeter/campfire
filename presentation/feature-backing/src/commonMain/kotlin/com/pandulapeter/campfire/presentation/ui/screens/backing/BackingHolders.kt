/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import kotlinx.coroutines.flow.StateFlow

/**
 * What the Backing screen uses of the view model, which the shell hands it so that no file of the screen takes the view
 * model itself. The draft and the backing player are the metronome controller's, since a backing is a layer of the
 * click's engine; the styles it is saved as and picked from are [backingStyles]'.
 */
@Immutable
data class BackingHolders(
    val backingStyles: BackingStyles,
    val dialogHost: DialogHost,
    val metronomeController: MetronomeController,
    val navigator: Navigator,
    val preferencesController: PreferencesController,
    val userPreferences: StateFlow<UserPreferences?>,
    val selectTopLevelDestination: (CampfireDestination.TopLevel) -> Unit,
)
