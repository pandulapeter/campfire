/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.importReport

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession
import com.pandulapeter.campfire.presentation.ui.state.following.SharedLinkFollowing
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReportState
import kotlinx.coroutines.flow.StateFlow

/**
 * What the import screen uses of the view model, which the shell hands it so that no file of the screen takes the view
 * model itself.
 */
@Immutable
data class ImportReportHolders(
    val dialogHost: DialogHost,
    val editorSession: EditorSession,
    val importController: ImportController,
    val importReportState: ImportReportState,
    val libraryState: LibraryState,
    val navigator: Navigator,
    val preferencesController: PreferencesController,
    val sharedLinkFollowing: SharedLinkFollowing,
    val songRenderer: SongRenderer,
    val userPreferences: StateFlow<UserPreferences?>,
)
