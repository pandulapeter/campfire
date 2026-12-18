/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.metronome

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import kotlinx.coroutines.flow.StateFlow

/**
 * What the Metronome screen uses of the view model, which the shell hands it so that no file of the screen takes the view
 * model itself.
 */
@Immutable
data class MetronomeHolders(
    val libraryState: LibraryState,
    val metronomeController: MetronomeController,
    val navigator: Navigator,
    val preferencesController: PreferencesController,
    val songTextStore: SongTextStore,
    val selectTopLevelDestination: (CampfireDestination.TopLevel) -> Unit,
    val userPreferences: StateFlow<UserPreferences?>,
)
