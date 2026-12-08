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
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.SongBacking
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import kotlinx.coroutines.flow.StateFlow

/**
 * What Edit backing uses of the view model: the song's working text, its saving and leaving ([songBacking]), the song's
 * title ([libraryState]), and what it shares with the groovebox, the grooves it picks from and the click's engine.
 */
@Immutable
data class EditBackingHolders(
    val backingGrooves: BackingGrooves,
    val dialogHost: DialogHost,
    val libraryState: LibraryState,
    val metronomeController: MetronomeController,
    val songBacking: SongBacking,
    val userPreferences: StateFlow<UserPreferences?>,
)
