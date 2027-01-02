/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.data.model.library.NewerVersionFiles
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession
import com.pandulapeter.campfire.presentation.ui.state.following.FollowedLinksController
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistsController
import com.pandulapeter.campfire.presentation.ui.state.songs.SongFilesController
import kotlinx.coroutines.flow.StateFlow

/**
 * What the Setlists screen uses of the view model, which the shell hands it so that no file of the screen takes the view
 * model itself.
 */
@Immutable
data class SetlistsHolders(
    val dialogHost: DialogHost,
    val editorSession: EditorSession,
    val followedLinksController: FollowedLinksController,
    val importController: ImportController,
    val libraryState: LibraryState,
    val navigator: Navigator,
    val overrides: PlayingOverrides,
    val newerVersionFiles: StateFlow<NewerVersionFiles>,
    val openUrl: (String) -> Unit,
    val preferencesController: PreferencesController,
    val setlistsController: SetlistsController,
    val sharedSetlistKeys: StateFlow<Set<String>>,
    val songFilesController: SongFilesController,
    val songRenderer: SongRenderer,
    val userPreferences: StateFlow<UserPreferences?>,
)
