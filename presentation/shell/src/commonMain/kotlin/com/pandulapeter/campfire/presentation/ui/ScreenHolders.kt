/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import com.pandulapeter.campfire.presentation.ui.sync.openSettingsOn
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import com.pandulapeter.campfire.presentation.ui.screens.chords.ChordsHolders
import com.pandulapeter.campfire.presentation.ui.screens.export.ExportHolders
import com.pandulapeter.campfire.presentation.ui.screens.importReport.ImportReportHolders
import com.pandulapeter.campfire.presentation.ui.screens.metronome.MetronomeHolders
import com.pandulapeter.campfire.presentation.ui.screens.onboarding.OnboardingHolders
import com.pandulapeter.campfire.presentation.ui.screens.scales.ScalesHolders
import com.pandulapeter.campfire.presentation.ui.screens.setlists.SetlistsHolders
import com.pandulapeter.campfire.presentation.ui.screens.settings.SettingsHolders
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SongDetailsHolders
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.SongEditorHolders
import com.pandulapeter.campfire.presentation.ui.screens.songs.SongsHolders
import com.pandulapeter.campfire.presentation.ui.screens.backing.BackingHolders
import com.pandulapeter.campfire.presentation.ui.screens.tuner.TunerHolders

/** The holders the Songs screen takes. */
internal fun CampfireViewModel.songsHolders() = SongsHolders(
    dialogHost = dialogHost,
    editorSession = editorSession,
    firstRunController = firstRunController,
    followedLinksController = followedLinksController,
    importController = importController,
    libraryState = libraryState,
    navigator = navigator,
    overrides = overrides,
    pastedSongController = pastedSongController,
    preferencesController = preferencesController,
    randomPicksDraw = randomPicksDraw,
    selectionEditing = selectionEditing,
    sharedSongKeys = shareLinkController.sharedSongKeys,
    songFilesController = songFilesController,
    songListState = songListState,
    songRenderer = songRenderer,
    songSelection = songSelection,
    userPreferences = userPreferences,
    exportSelection = this::exportSelection,
    showSelectionLanguages = this::showSelectionLanguages,
    showSelectionSetlists = this::showSelectionSetlists,
    showSelectionTags = this::showSelectionTags,
)

/** The holders the Setlists screen takes. */
internal fun CampfireViewModel.setlistsHolders(openUrl: (String) -> Unit) = SetlistsHolders(
    dialogHost = dialogHost,
    editorSession = editorSession,
    followedLinksController = followedLinksController,
    importController = importController,
    libraryState = libraryState,
    navigator = navigator,
    overrides = overrides,
    preferencesController = preferencesController,
    newerVersionFiles = newerVersionNotice.files,
    openUrl = openUrl,
    setlistsController = setlistsController,
    sharedSetlistKeys = shareLinkController.sharedSetlistKeys,
    songFilesController = songFilesController,
    songRenderer = songRenderer,
    userPreferences = userPreferences,
)

/** The holders the Metronome screen takes. */
internal fun CampfireViewModel.metronomeHolders() = MetronomeHolders(
    libraryState = libraryState,
    metronomeController = metronomeController,
    navigator = navigator,
    preferencesController = preferencesController,
    songTextStore = songTextStore,
    selectTopLevelDestination = this::selectTopLevelDestination,
    userPreferences = userPreferences,
)

/** The holders the Backing screen takes. */
internal fun CampfireViewModel.backingHolders() = BackingHolders(
    backingStyles = backingStyles,
    dialogHost = dialogHost,
    metronomeController = metronomeController,
    navigator = navigator,
    preferencesController = preferencesController,
    userPreferences = userPreferences,
    selectTopLevelDestination = this::selectTopLevelDestination,
)

/** The holders the Tuner screen takes. */
internal fun CampfireViewModel.tunerHolders() = TunerHolders(
    dialogHost = dialogHost,
    navigator = navigator,
    tunerController = tunerController,
    userPreferences = userPreferences,
    selectTopLevelDestination = this::selectTopLevelDestination,
)

/** The holders the Chords screen takes. */
internal fun CampfireViewModel.chordsHolders() = ChordsHolders(
    chordTools = chordTools,
    dialogHost = dialogHost,
    navigator = navigator,
    preferencesController = preferencesController,
    userPreferences = userPreferences,
    selectTopLevelDestination = this::selectTopLevelDestination,
)

/** The holders the Scales screen takes. */
internal fun CampfireViewModel.scalesHolders() = ScalesHolders(
    chordTools = chordTools,
    dialogHost = dialogHost,
    navigator = navigator,
    preferencesController = preferencesController,
    userPreferences = userPreferences,
    selectTopLevelDestination = this::selectTopLevelDestination,
)

/** The holders the Settings screen takes. */
internal fun CampfireViewModel.settingsHolders() = SettingsHolders(
    audienceController = audienceController,
    coverArtSearchController = coverArtSearchController,
    dialogHost = dialogHost,
    firstRunController = firstRunController,
    importController = importController,
    libraryState = libraryState,
    messageSink = messageSink,
    metronomeController = metronomeController,
    midiController = midiController,
    navigator = navigator,
    pastedSongController = pastedSongController,
    preferencesController = preferencesController,
    recentlyDeletedController = recentlyDeletedController,
    shareLinkController = shareLinkController,
    syncController = syncController,
    tunerController = tunerController,
    userPreferences = userPreferences,
    connectSyncProvider = ::connectSyncProvider,
    exportLibrary = exportController::exportLibrary,
    openOnboarding = { navigator.openOnboarding(isOpenedFromSettings = true) },
    shareLink = exportController::shareLink,
)

/** The holders the song editor takes. */
internal fun CampfireViewModel.songEditorHolders() = SongEditorHolders(
    backingStyles = backingStyles,
    dialogHost = dialogHost,
    editorSession = editorSession,
    metronomeController = metronomeController,
    preferencesController = preferencesController,
    songMetadataEditing = songMetadataEditing,
    songRenderer = songRenderer,
    songTextStore = songTextStore,
    userPreferences = userPreferences,
)

/** The holders the import screen takes. */
internal fun CampfireViewModel.importReportHolders() = ImportReportHolders(
    dialogHost = dialogHost,
    editorSession = editorSession,
    importController = importController,
    importReportState = importReportState,
    libraryState = libraryState,
    navigator = navigator,
    preferencesController = preferencesController,
    sharedLinkFollowing = sharedLinkFollowing,
    songRenderer = songRenderer,
    userPreferences = userPreferences,
)

/** The holders the onboarding takes. */
internal fun CampfireViewModel.onboardingHolders() = OnboardingHolders(
    dialogHost = dialogHost,
    firstRunController = firstRunController,
    importReportState = importReportState,
    navigator = navigator,
    preferencesController = preferencesController,
    syncController = syncController,
    userPreferences = userPreferences,
    connectSyncProvider = ::connectSyncProvider,
    onboardingSteps = this::onboardingSteps,
)

/** The holders the song details screen takes. */
internal fun CampfireViewModel.songDetailsHolders(openUrl: (String) -> Unit) = SongDetailsHolders(
    audienceController = audienceController,
    dialogHost = dialogHost,
    editorSession = editorSession,
    followedLinksController = followedLinksController,
    fontScaleController = fontScaleController,
    importController = importController,
    importReportState = importReportState,
    libraryState = libraryState,
    messageSink = messageSink,
    metronomeController = metronomeController,
    navigator = navigator,
    overrides = overrides,
    pendingWrites = pendingWrites,
    preferencesController = preferencesController,
    sharedLinkFollowing = sharedLinkFollowing,
    sharedSetlistKeys = shareLinkController.sharedSetlistKeys,
    sharedSongKeys = shareLinkController.sharedSongKeys,
    songAttachmentEditing = songAttachmentEditing,
    songFilesController = songFilesController,
    songImages = songImages,
    songLyricsModels = songLyricsModels,
    songMetadataEditing = songMetadataEditing,
    songRenderer = songRenderer,
    songTextStore = songTextStore,
    userPreferences = userPreferences,
    openTunerSheet = this::openTunerSheet,
    openUrl = openUrl,
    backingStyles = backingStyles,
    isMidiSupported = midiController.isSupported,
)

/** The holders the export screen takes. */
internal fun CampfireViewModel.exportHolders() = ExportHolders(
    dialogHost = dialogHost,
    exportController = exportController,
    fontScaleController = fontScaleController,
    libraryState = libraryState,
    messageSink = messageSink,
    overrides = overrides,
    preferencesController = preferencesController,
    shareLinkController = shareLinkController,
    syncController = syncController,
    userPreferences = userPreferences,
    connectSyncProvider = ::connectSyncProvider,
    openSyncSettings = { navigator.openSettingsOn(SettingsCategory.SYNC) },
)
