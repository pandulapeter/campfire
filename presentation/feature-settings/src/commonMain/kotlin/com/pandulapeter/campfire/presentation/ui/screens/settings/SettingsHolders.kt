/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import com.pandulapeter.campfire.presentation.ui.midi.MidiController
import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.firstRun.FirstRunController
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.platform.FilePicker
import com.pandulapeter.campfire.presentation.ui.share.ShareLinkController
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.deletion.RecentlyDeletedController
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController
import com.pandulapeter.campfire.presentation.ui.state.importing.PastedSongController
import com.pandulapeter.campfire.presentation.ui.state.online.CoverArtSearchController
import com.pandulapeter.campfire.presentation.ui.sync.SyncController
import com.pandulapeter.campfire.presentation.ui.tuner.TunerController
import kotlinx.coroutines.flow.StateFlow

/**
 * What the Settings screen uses of the view model, which the shell hands it so that no file of the screen takes the view
 * model itself.
 */
@Immutable
data class SettingsHolders(
    val audienceController: AudienceController,
    val coverArtSearchController: CoverArtSearchController,
    val dialogHost: DialogHost,
    val firstRunController: FirstRunController,
    val importController: ImportController,
    val libraryState: LibraryState,
    val messageSink: MessageSink,
    val metronomeController: MetronomeController,
    val midiController: MidiController,
    val navigator: Navigator,
    val pastedSongController: PastedSongController,
    val preferencesController: PreferencesController,
    val recentlyDeletedController: RecentlyDeletedController,
    val shareLinkController: ShareLinkController,
    val syncController: SyncController,
    val tunerController: TunerController,
    val userPreferences: StateFlow<UserPreferences?>,
    val connectSyncProvider: (SyncProviderId, AuthorizationCompletionPage) -> Unit,
    val exportLibrary: (FilePicker) -> Unit,
    val openOnboarding: () -> Unit,
    val shareLink: (FilePicker, String, String) -> Unit,
)
