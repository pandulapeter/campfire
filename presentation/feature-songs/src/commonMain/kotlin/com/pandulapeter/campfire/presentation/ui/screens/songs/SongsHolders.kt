/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.firstRun.FirstRunController
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession
import com.pandulapeter.campfire.presentation.ui.state.following.FollowedLinksController
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController
import com.pandulapeter.campfire.presentation.ui.state.importing.PastedSongController
import com.pandulapeter.campfire.presentation.ui.state.songs.RandomPicksDraw
import com.pandulapeter.campfire.presentation.ui.state.songs.SongFilesController
import com.pandulapeter.campfire.presentation.ui.state.songs.SongListState
import com.pandulapeter.campfire.presentation.ui.state.songs.SongSelection
import kotlinx.coroutines.flow.StateFlow

/**
 * What the Songs screen uses of the view model, which the shell hands it so that no file of the screen takes the view
 * model itself.
 */
@Immutable
data class SongsHolders(
    val dialogHost: DialogHost,
    val editorSession: EditorSession,
    val firstRunController: FirstRunController,
    val followedLinksController: FollowedLinksController,
    val importController: ImportController,
    val libraryState: LibraryState,
    val navigator: Navigator,
    val overrides: PlayingOverrides,
    val pastedSongController: PastedSongController,
    val preferencesController: PreferencesController,
    val randomPicksDraw: RandomPicksDraw,
    val selectionEditing: SelectionEditing,
    val sharedSongKeys: StateFlow<Set<String>>,
    val songFilesController: SongFilesController,
    val songListState: SongListState,
    val songRenderer: SongRenderer,
    val songSelection: SongSelection,
    val userPreferences: StateFlow<UserPreferences?>,
    val exportSelection: () -> Unit,
    val showSelectionLanguages: () -> Unit,
    val showSelectionSetlists: () -> Unit,
    val showSelectionTags: () -> Unit,
)
