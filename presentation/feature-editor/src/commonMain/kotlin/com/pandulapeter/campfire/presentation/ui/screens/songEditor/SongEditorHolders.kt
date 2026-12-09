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

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession
import com.pandulapeter.campfire.presentation.ui.state.songText.SongMetadataEditing
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import kotlinx.coroutines.flow.StateFlow

/**
 * What the song editor uses of the view model, which the shell hands it so that no file of the screen takes the view
 * model itself; its Backing page shares the grooves and the backing player ([metronomeController]) with the Backing
 * screen.
 */
@Immutable
data class SongEditorHolders(
    val backingGrooves: BackingGrooves,
    val dialogHost: DialogHost,
    val editorSession: EditorSession,
    val metronomeController: MetronomeController,
    val preferencesController: PreferencesController,
    val songMetadataEditing: SongMetadataEditing,
    val songRenderer: SongRenderer,
    val songTextStore: SongTextStore,
    val userPreferences: StateFlow<UserPreferences?>,
)
