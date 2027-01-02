/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.fontScale.FontScaleController
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.pictures.LibrarySongImages
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModelCache
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession
import com.pandulapeter.campfire.presentation.ui.state.following.FollowedLinksController
import com.pandulapeter.campfire.presentation.ui.state.following.SharedLinkFollowing
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReportState
import com.pandulapeter.campfire.presentation.ui.state.songText.SongAttachmentEditing
import com.pandulapeter.campfire.presentation.ui.state.songText.SongMetadataEditing
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import com.pandulapeter.campfire.presentation.ui.state.songs.SongFilesController
import kotlinx.coroutines.flow.StateFlow

/**
 * What the song details screen uses of the view model, which the shell hands it so that no file of the screen takes the view
 * model itself.
 */
@Immutable
data class SongDetailsHolders(
    val audienceController: AudienceController,
    val dialogHost: DialogHost,
    val editorSession: EditorSession,
    val followedLinksController: FollowedLinksController,
    val fontScaleController: FontScaleController,
    val importController: ImportController,
    val importReportState: ImportReportState,
    val libraryState: LibraryState,
    val messageSink: MessageSink,
    val metronomeController: MetronomeController,
    val navigator: Navigator,
    val overrides: PlayingOverrides,
    val pendingWrites: PendingWrites,
    val preferencesController: PreferencesController,
    val sharedLinkFollowing: SharedLinkFollowing,
    val sharedSetlistKeys: StateFlow<Set<String>>,
    val sharedSongKeys: StateFlow<Set<String>>,
    val songAttachmentEditing: SongAttachmentEditing,
    val songFilesController: SongFilesController,
    val songImages: LibrarySongImages,
    val songLyricsModels: SongLyricsModelCache,
    val songMetadataEditing: SongMetadataEditing,
    val songRenderer: SongRenderer,
    val songTextStore: SongTextStore,
    val userPreferences: StateFlow<UserPreferences?>,
    val openTunerSheet: () -> Unit,
    val openUrl: (String) -> Unit,
    val backingStyles: BackingStyles,
    val isMidiSupported: Boolean,
)
