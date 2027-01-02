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

import com.pandulapeter.campfire.presentation.ui.screens.settings.midi.MidiSections
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.BackingSection
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomePlaybackSection
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import com.pandulapeter.campfire.presentation.ui.preferences.AudiencePreferencesPage
import com.pandulapeter.campfire.presentation.ui.preferences.ChordsPreferencesPage
import com.pandulapeter.campfire.presentation.ui.preferences.GeneralPreferencesPage
import com.pandulapeter.campfire.presentation.ui.preferences.SongPreferencesPage

/** One [SettingsCategoryPage] with the sections of its [category], each handed the parts of the view model it uses. */
@Composable
internal fun SettingsCategoryContent(
    holders: SettingsHolders,
    category: SettingsCategory,
    scrollState: ScrollState,
    contentPadding: PaddingValues,
    userPreferences: UserPreferences?,
    urlOpener: (String) -> Unit,
) = SettingsCategoryPage(
    scrollState = scrollState,
    contentPadding = contentPadding,
    section = {
        val isImporting by holders.importController.isImporting.collectAsStateWithLifecycle()
        val isPerformanceModeEnabled by holders.preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
        when (category) {
            SettingsCategory.GENERAL -> GeneralPreferencesPage(
                userPreferences = userPreferences,
                preferencesController = holders.preferencesController,
                isPerformanceModeEnabled = isPerformanceModeEnabled,
                showDialog = holders.dialogHost::showDialog,
            )
            SettingsCategory.SONG -> SongPreferencesPage(userPreferences = userPreferences, preferencesController = holders.preferencesController)
            SettingsCategory.CHORDS -> ChordsPreferencesPage(
                userPreferences = userPreferences,
                preferencesController = holders.preferencesController,
                showDialog = holders.dialogHost::showDialog,
            )
            SettingsCategory.METRONOME -> MetronomePlaybackSection(metronomeController = holders.metronomeController)
            SettingsCategory.BACKING -> BackingSection(
                metronomeController = holders.metronomeController,
                tunerController = holders.tunerController,
                userPreferences = userPreferences,
                // Settings sets up every screen's backing, the songs' tabs and tunes included.
                areSongPartsShown = true,
            )
            SettingsCategory.AUDIENCE -> AudiencePreferencesPage(userPreferences = userPreferences, preferencesController = holders.preferencesController)
            SettingsCategory.SYNC -> {
                SyncSection(
                    syncController = holders.syncController,
                    preferencesController = holders.preferencesController,
                    showDialog = holders.dialogHost::showDialog,
                    onConnectSyncProvider = holders.connectSyncProvider,
                )
                SharingSections(
                    controller = holders.shareLinkController,
                    syncController = holders.syncController,
                    libraryState = holders.libraryState,
                    showDialog = holders.dialogHost::showDialog,
                    sendMessage = holders.messageSink::sendMessage,
                    onConnectSyncProvider = holders.connectSyncProvider,
                )
            }
            SettingsCategory.MIDI -> MidiSections(midiController = holders.midiController, userPreferences = userPreferences, showDialog = holders.dialogHost::showDialog)
            SettingsCategory.LIBRARY -> LibrarySections(
                firstRunController = holders.firstRunController,
                showDialog = holders.dialogHost::showDialog,
                onImportFiles = holders.importController::importFiles,
                onExportLibrary = holders.exportLibrary,
                librarySummary = holders.libraryState.librarySummary,
                libraryPersistence = holders.preferencesController.libraryPersistence,
                coverArtCacheSize = holders.coverArtSearchController.coverArtCacheSize,
                recentlyDeleted = holders.recentlyDeletedController.items,
                areSongsEnabled = userPreferences?.areSongsEnabled != false,
                isImporting = isImporting,
                isPerformanceModeEnabled = isPerformanceModeEnabled,
            )
            SettingsCategory.FEATURES -> FeaturesSections(
                preferencesController = holders.preferencesController,
                userPreferences = userPreferences,
                isAudienceScreenSupported = holders.audienceController.targets.collectAsStateWithLifecycle().value != null,
                isPageLoadingSupported = holders.pastedSongController.isPageLoadingSupported,
            )
            SettingsCategory.ABOUT -> AboutSections(
                showDialog = holders.dialogHost::showDialog,
                onOnboardingClicked = holders.openOnboarding,
                onShareLink = holders.shareLink,
                urlOpener = urlOpener,
            )
        }
    },
)
