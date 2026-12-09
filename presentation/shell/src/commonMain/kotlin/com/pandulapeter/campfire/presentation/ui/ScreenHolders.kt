/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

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
import com.pandulapeter.campfire.presentation.ui.screens.backing.EditBackingHolders
import com.pandulapeter.campfire.presentation.ui.screens.tuner.TunerHolders

/** The holders the Songs screen takes. */
internal fun CampfireViewModel.songsHolders() = SongsHolders(
    dialogHost = dialogHost,
    editorSession = editorSession,
    firstRunController = firstRunController,
    importController = importController,
    libraryState = libraryState,
    navigator = navigator,
    overrides = overrides,
    pastedSongController = pastedSongController,
    preferencesController = preferencesController,
    randomPicksDraw = randomPicksDraw,
    selectionEditing = selectionEditing,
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
internal fun CampfireViewModel.setlistsHolders() = SetlistsHolders(
    dialogHost = dialogHost,
    editorSession = editorSession,
    importController = importController,
    libraryState = libraryState,
    navigator = navigator,
    overrides = overrides,
    preferencesController = preferencesController,
    setlistsController = setlistsController,
    songFilesController = songFilesController,
    songRenderer = songRenderer,
    userPreferences = userPreferences,
)

/** The holders the Metronome screen takes. */
internal fun CampfireViewModel.metronomeHolders() = MetronomeHolders(
    libraryState = libraryState,
    metronomeController = metronomeController,
    navigator = navigator,
    songTextStore = songTextStore,
    selectTopLevelDestination = this::selectTopLevelDestination,
)

/** The holders the Backing screen takes. */
internal fun CampfireViewModel.backingHolders() = BackingHolders(
    backingGrooves = backingGrooves,
    dialogHost = dialogHost,
    metronomeController = metronomeController,
    navigator = navigator,
    userPreferences = userPreferences,
    selectTopLevelDestination = this::selectTopLevelDestination,
)

/** The holders Edit backing takes. */
internal fun CampfireViewModel.editBackingHolders() = EditBackingHolders(
    backingGrooves = backingGrooves,
    dialogHost = dialogHost,
    libraryState = libraryState,
    metronomeController = metronomeController,
    songBacking = songBacking,
    userPreferences = userPreferences,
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
    coverArtSearchController = coverArtSearchController,
    dialogHost = dialogHost,
    firstRunController = firstRunController,
    importController = importController,
    libraryState = libraryState,
    messageSink = messageSink,
    metronomeController = metronomeController,
    navigator = navigator,
    pastedSongController = pastedSongController,
    preferencesController = preferencesController,
    shareLinkController = shareLinkController,
    syncController = syncController,
    tunerController = tunerController,
    userPreferences = userPreferences,
    connectSyncProvider = ::connectSyncProvider,
    exportLibrary = exportController::exportLibrary,
    openOnboarding = this::openOnboarding,
    shareLink = exportController::shareLink,
)

/** The holders the song editor takes. */
internal fun CampfireViewModel.songEditorHolders() = SongEditorHolders(
    backingGrooves = backingGrooves,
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
internal fun CampfireViewModel.songDetailsHolders() = SongDetailsHolders(
    dialogHost = dialogHost,
    editorSession = editorSession,
    fontScaleController = fontScaleController,
    importController = importController,
    importReportState = importReportState,
    libraryState = libraryState,
    metronomeController = metronomeController,
    navigator = navigator,
    overrides = overrides,
    preferencesController = preferencesController,
    songAttachmentEditing = songAttachmentEditing,
    songFilesController = songFilesController,
    songImages = songImages,
    songLyricsModels = songLyricsModels,
    songMetadataEditing = songMetadataEditing,
    songRenderer = songRenderer,
    songTextStore = songTextStore,
    userPreferences = userPreferences,
    openTunerSheet = this::openTunerSheet,
    editBacking = songBacking::edit,
    backingGrooves = backingGrooves,
    songSectionGrooves = songBacking.sectionGrooves,
)

/** The holders the export screen takes. */
internal fun CampfireViewModel.exportHolders() = ExportHolders(
    dialogHost = dialogHost,
    exportController = exportController,
    fontScaleController = fontScaleController,
    messageSink = messageSink,
    shareLinkController = shareLinkController,
    syncController = syncController,
    userPreferences = userPreferences,
    connectSyncProvider = ::connectSyncProvider,
)
