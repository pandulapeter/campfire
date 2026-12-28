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

import com.pandulapeter.campfire.presentation.ui.dialogs.ConfirmationDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.DeleteLibraryDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.DeleteSetlistConfirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.DeleteSongConfirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.DisconnectSyncConfirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.audience.AudienceScreenSheet
import com.pandulapeter.campfire.presentation.ui.screens.export.ExportLibrarySheet
import com.pandulapeter.campfire.presentation.ui.state.importing.importOffer
import com.pandulapeter.campfire.presentation.ui.sync.PreferenceSyncSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.LocalIsDialogCloseRequested
import com.pandulapeter.campfire.presentation.ui.dialogs.SendProcessLogDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.about.OpenSourceLicenseSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.about.OpenSourceLicensesSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.deletion.ForgetDeletedConfirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.deletion.RecentlyDeletedSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.shortcuts.KeyboardShortcutsSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.about.WhatsNewDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.instrument.ChordReferenceSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.scales.ScaleSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.instrument.ChordShapeSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.playing.PlayingSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.playing.TempoSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.instrument.InstrumentSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.instrument.NotationSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.slotKey
import com.pandulapeter.campfire.presentation.ui.dialogs.songDisplay.PreferencesSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.songDisplay.ChordNamesSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.songDisplay.SongLayoutSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.instrument.TuningSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.pickers.AppLanguageSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.pickers.SelectionSetlistsSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.pickers.SetlistPicker
import com.pandulapeter.campfire.presentation.ui.dialogs.pickers.SongPicker
import com.pandulapeter.campfire.presentation.ui.dialogs.labels.SelectionLanguagesSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.labels.ImportTagsSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.labels.SelectionTagsSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.forms.NewSongDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.forms.SetlistDatePickerSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.forms.SetlistDetailsDialog
import com.pandulapeter.campfire.presentation.ui.dialogs.forms.EditSetlistDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.import_conflicts_replace
import com.pandulapeter.campfire.presentation.resources.import_replace_message
import com.pandulapeter.campfire.presentation.resources.import_replace_title
import com.pandulapeter.campfire.presentation.resources.setlists_remove_song
import com.pandulapeter.campfire.presentation.resources.setlists_remove_song_confirmation
import com.pandulapeter.campfire.presentation.resources.duplicate
import com.pandulapeter.campfire.presentation.resources.setlists_duplicate_setlist
import com.pandulapeter.campfire.presentation.resources.setlists_duplicate_title
import com.pandulapeter.campfire.presentation.resources.setlists_new_setlist
import com.pandulapeter.campfire.presentation.resources.settings_library_cover_art_cache_clear
import com.pandulapeter.campfire.presentation.resources.settings_library_cover_art_cache_clear_action
import com.pandulapeter.campfire.presentation.resources.settings_library_cover_art_cache_clear_confirmation
import com.pandulapeter.campfire.presentation.resources.songs_duplicate_song
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import com.pandulapeter.campfire.presentation.ui.screens.SongFiltersSheet
import com.pandulapeter.campfire.presentation.ui.screens.rememberSongFilterActions
import com.pandulapeter.campfire.presentation.ui.screens.rememberSongFilterUiState
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

/**
 * Hosts whichever dialog or bottom sheet the view model asks for.
 */
@Composable
internal fun CampfireDialogs(
    viewModel: CampfireViewModel,
    urlOpener: (String) -> Unit,
) {
    val openDialogs by viewModel.dialogHost.openDialogs.collectAsStateWithLifecycle()
    val closeRequest by viewModel.dialogHost.closeRequest.collectAsStateWithLifecycle()
    // A slot of its own for every open dialog, keyed by its place, so that one a dialog was put over stays composed
    // under it - its sheet up, its draft and scroll position kept - and is only uncovered when that one goes.
    openDialogs.forEach { dialog ->
        key(dialog.slotKey) {
            CompositionLocalProvider(LocalIsDialogCloseRequested provides (dialog == closeRequest)) {
                CampfireDialog(viewModel = viewModel, dialog = dialog, urlOpener = urlOpener)
            }
        }
    }
}

/** One open dialog of [CampfireDialogs], whichever place in the stack it has. */
@Composable
private fun CampfireDialog(
    viewModel: CampfireViewModel,
    dialog: DialogType,
    urlOpener: (String) -> Unit,
) {
    val dialogHost = viewModel.dialogHost
    val preferencesController = viewModel.preferencesController
    val dismissSheet = { dialogHost.dismissSheet(dialog) }
    when (dialog) {
        // Drawn by ExportHost, which deals it over the screens rather than in a window of its own.
        is DialogType.Export -> Unit
        is DialogType.ExportLibrary -> ExportLibrarySheet(exportController = viewModel.exportController, dialog = dialog, onDismiss = dismissSheet)
        DialogType.NewSetlist -> SetlistDetailsDialog(
            title = stringResource(Res.string.setlists_new_setlist),
            confirmLabel = stringResource(Res.string.create),
            onDismiss = { viewModel.dialogHost.dismissSheet(dialog) },
            // Dismissed before the setlist is created rather than after, since creating it is what opens the song
            // picker for it, and a dismissal arriving after that would close the picker instead.
            onConfirm = { setlistTitle, description, date, isCountdownShown ->
                viewModel.dialogHost.dismissDialog()
                viewModel.setlistsController.createSetlist(
                    title = setlistTitle,
                    description = description,
                    date = date,
                    isCountdownShown = isCountdownShown,
                )
            },
        )

        is DialogType.EditSetlist -> EditSetlistDialog(
            editSetlist = viewModel.setlistsController::editSetlist,
            onDismiss = dismissSheet,
            dialog = dialog,
        )

        is DialogType.SetlistDate -> SetlistDatePickerSheet(
            date = dialog.setlist.date,
            // The other details are the ones offered, so the edit writes the day and nothing else.
            onDateChange = { date ->
                viewModel.setlistsController.editSetlist(
                    offered = dialog.setlist,
                    title = dialog.setlist.title,
                    description = dialog.setlist.description,
                    date = date,
                    isCountdownShown = dialog.setlist.isCountdownShown,
                )
            },
            onDismiss = { viewModel.dialogHost.dismissSheet(dialog) },
        )

        // Named before it is made rather than after: two setlists can carry the same title (a setlist is identified
        // by its file name), so a copy nobody named would sit under the original's title until somebody noticed.
        is DialogType.DuplicateSetlist -> SetlistDetailsDialog(
            title = stringResource(Res.string.setlists_duplicate_setlist),
            subtitle = dialog.setlist.title,
            initialTitle = plainTextResource(Res.string.setlists_duplicate_title, dialog.setlist.title),
            initialDescription = dialog.setlist.description,
            initialIsCountdownShown = dialog.setlist.isCountdownShown,
            confirmLabel = stringResource(Res.string.duplicate),
            onDismiss = { viewModel.dialogHost.dismissSheet(dialog) },
            onConfirm = { setlistTitle, description, date, isCountdownShown ->
                viewModel.setlistsController.duplicateSetlist(
                    setlist = dialog.setlist,
                    title = setlistTitle,
                    description = description,
                    date = date,
                    isCountdownShown = isCountdownShown,
                )
            },
        )

        DialogType.NewSong -> NewSongDialog(
            onDismiss = { viewModel.dialogHost.dismissSheet(dialog) },
            onCreate = { values, _ -> viewModel.songFilesController.createSong(values = values) },
        )

        is DialogType.DuplicateSong -> NewSongDialog(
            title = stringResource(Res.string.songs_duplicate_song),
            subtitle = songLabel(dialog.song),
            songFileName = dialog.song.fileName,
            offeredValues = dialog.values,
            confirmLabel = stringResource(Res.string.duplicate),
            onDismiss = { viewModel.dialogHost.dismissSheet(dialog) },
            onCreate = { values, offeredValues ->
                viewModel.songFilesController.duplicateSong(song = dialog.song, values = values, offeredValues = offeredValues)
            },
        )

        DialogType.SongFilters -> SongFiltersDialog(viewModel = viewModel)

        is DialogType.SongInfo -> SongInfoDialog(viewModel = viewModel, dialog = dialog, onDismiss = dismissSheet, urlOpener = urlOpener)

        is DialogType.ChordShape, is DialogType.Playing, is DialogType.Tempo -> SongPlayingSheets(viewModel = viewModel, dialog = dialog)

        is DialogType.ChordReference -> ChordReferenceSheet(preferencesController, viewModel.metronomeController.phrasePlayer, dialogHost, dialog)

        is DialogType.Scale -> ScaleSheet(
            preferencesController = preferencesController,
            phrasePlayer = viewModel.metronomeController.phrasePlayer,
            dialogHost = dialogHost,
            dialog = dialog,
        )

        DialogType.Instrument, DialogType.Tuning, DialogType.Notation, is DialogType.Preferences, DialogType.SongLayout, is DialogType.ChordNames, DialogType.PreferenceSync,
        -> PreferenceDialog(viewModel = viewModel, dialog = dialog, dismissSheet = dismissSheet)

        DialogType.Tuner -> SongTunerSheet(viewModel = viewModel, onDismiss = dismissSheet)
        DialogType.AudienceScreen -> AudienceScreenSheet(controller = viewModel.audienceController, onDismiss = dismissSheet)
        DialogType.AppLanguage -> AppLanguageSheet(preferencesController = preferencesController, onDismiss = dismissSheet)
        DialogType.KeyboardShortcuts -> KeyboardShortcutsSheet(preferencesController, viewModel.audienceController, viewModel.metronomeController.songSpaceBackings, dismissSheet)
        DialogType.OpenSourceLicenses -> OpenSourceLicensesSheet(dialogHost = dialogHost)
        is DialogType.OpenSourceLicense -> OpenSourceLicenseSheet(onDismiss = dismissSheet, dialog = dialog, urlOpener = urlOpener)

        is DialogType.SetlistPicker -> SetlistPicker(
            setlistsFlow = viewModel.libraryState.setlists,
            userPreferencesFlow = viewModel.userPreferences,
            songRenderer = viewModel.songRenderer,
            setlistsController = viewModel.setlistsController,
            onDismiss = dismissSheet,
            dialog = dialog,
        )

        is DialogType.SelectionSetlists -> SelectionSetlistsSheet(
            setlistsFlow = viewModel.libraryState.setlists,
            userPreferencesFlow = viewModel.userPreferences,
            songRenderer = viewModel.songRenderer,
            setlistsController = viewModel.setlistsController,
            onDismiss = dismissSheet,
            dialog = dialog,
        )

        is DialogType.SelectionTags -> SelectionTagsSheet(
            libraryState = viewModel.libraryState,
            preferencesController = preferencesController,
            songRenderer = viewModel.songRenderer,
            setSelectionTags = viewModel.selectionEditing::setSelectionTags,
            onDismiss = dismissSheet,
            dialog = dialog,
        )

        is DialogType.SelectionLanguages -> SelectionLanguagesSheet(
            libraryState = viewModel.libraryState,
            preferencesController = preferencesController,
            songRenderer = viewModel.songRenderer,
            setSelectionLanguages = viewModel.selectionEditing::setSelectionLanguages,
            onDismiss = dismissSheet,
            dialog = dialog,
        )

        is DialogType.SongPicker -> SongPicker(
            libraryState = viewModel.libraryState,
            songPickerState = viewModel.songPickerState,
            preferencesController = preferencesController,
            songRenderer = viewModel.songRenderer,
            setSetlistSong = viewModel.setlistsController::setSetlistSong,
            onDismiss = dismissSheet,
            dialog = dialog,
        )

        is DialogType.DeleteSong -> DeleteSongConfirmation(
            sharesFlow = viewModel.shareLinkController.shares,
            deleteSong = viewModel.songDeletionController::deleteSong,
            onDismiss = dialogHost::dismissDialog,
            dialog = dialog,
        )

        is DialogType.SongEdit -> SongEditDialog(viewModel = viewModel, dialog = dialog)

        is DialogType.RemoveSongFromSetlist -> RemoveSongFromSetlistConfirmation(viewModel = viewModel, dialog = dialog)

        is DialogType.DeleteSetlist -> DeleteSetlistConfirmation(
            sharesFlow = viewModel.shareLinkController.shares,
            deleteSetlist = viewModel.setlistDeletionController::deleteSetlist,
            onDismiss = dialogHost::dismissDialog,
            dialog = dialog,
        )

        is DialogType.FollowedLinkQuestion -> FollowedLinkConfirmation(viewModel = viewModel, dialog = dialog)

        is DialogType.DisconnectSync -> DisconnectSyncConfirmation(
            shareLinkController = viewModel.shareLinkController,
            syncController = viewModel.syncController,
            onDismiss = dialogHost::dismissDialog,
            dialog = dialog,
        )

        DialogType.ClearCoverArtCache, DialogType.RecentlyDeleted, is DialogType.ForgetDeleted -> OnThisDeviceDialog(viewModel, dialog, dismissSheet)

        is DialogType.SendProcessLog -> SendProcessLogDialog(
            isAfterCrash = dialog.isAfterCrash,
            onSend = { filePicker ->
                viewModel.exportController.sendProcessLog(filePicker)
                viewModel.dialogHost.dismissDialog()
            },
            onDismiss = viewModel.dialogHost::dismissDialog,
        )

        DialogType.DeleteLibrary -> DeleteLibraryDialog(
            syncStateFlow = viewModel.syncController.syncState,
            sharesFlow = viewModel.shareLinkController.shares,
            importController = viewModel.importController,
            importReportFlow = viewModel.importReportState.importReport,
            onDismiss = dismissSheet,
        )

        DialogType.RevertChanges, is DialogType.PictureLink -> EditorDialog(viewModel = viewModel, dialog = dialog)

        is DialogType.ConfirmImportReplace -> ConfirmationDialog(
            title = pluralTextResource(Res.plurals.import_replace_title, dialog.count, dialog.count.grouped()),
            text = pluralTextResource(Res.plurals.import_replace_message, dialog.count),
            confirmLabel = stringResource(Res.string.import_conflicts_replace),
            onDismiss = viewModel.dialogHost::dismissDialog,
            onConfirm = {
                // Resolved first: a batch waiting for this dialog to close can resume inside dismissDialog, and would
                // join the review it confirms unless the import has already taken it.
                viewModel.importController.resolveImport()
                viewModel.dialogHost.dismissDialog()
            },
        )

        is DialogType.ImportTags -> ImportTagsSheet(
            libraryTags = viewModel.libraryState.libraryTags,
            preferencesController = preferencesController,
            songRenderer = viewModel.songRenderer,
            importReportState = viewModel.importReportState,
            onDismiss = dismissSheet,
            dialog = dialog,
        )

        DialogType.ConfirmExit, DialogType.StopImportBeforeExit -> ExitQuestionDialog(dialog = dialog, appExitController = viewModel.appExitController, dialogHost = viewModel.dialogHost)

        DialogType.UnsavedChanges, DialogType.SetAsideDraft, is DialogType.UnsavedDrawing, is DialogType.LeaveForLink -> UnsavedWorkDialog(dialog = dialog, viewModel = viewModel)

        DialogType.WhatsNew -> RecordedWhatsNewDialog(viewModel = viewModel, urlOpener = urlOpener)

        DialogType.SpreadTheWord -> SpreadTheWordHost(viewModel = viewModel, urlOpener = urlOpener)
        is DialogType.PageLink -> PageLinkHost(viewModel = viewModel, dialog = dialog, urlOpener = urlOpener)
    }
}

/** [SongFiltersSheet] over the song list's filters as the view model holds them. */
@Composable
private fun SongFiltersDialog(viewModel: CampfireViewModel) = SongFiltersSheet(
    state = rememberSongFilterUiState(
        userPreferencesFlow = viewModel.userPreferences,
        songListState = viewModel.songListState,
        libraryState = viewModel.libraryState,
    ),
    actions = rememberSongFilterActions(songListState = viewModel.songListState, preferencesController = viewModel.preferencesController),
    normalizeForSearch = viewModel.songRenderer::normalizeForSearch,
    onDismiss = { viewModel.dialogHost.dismissSheet(DialogType.SongFilters) },
)

/** The sheets about how a song is played where it is read: one of its chords, its Playing sheet, and its Tempo sheet. */
@Composable
private fun SongPlayingSheets(
    viewModel: CampfireViewModel,
    dialog: DialogType,
) {
    when (dialog) {
        is DialogType.ChordShape -> ChordShapeSheet(
            allSongs = viewModel.libraryState.allSongs,
            songTextStore = viewModel.songTextStore,
            preferencesController = viewModel.preferencesController,
            overrides = viewModel.overrides,
            songRenderer = viewModel.songRenderer,
            phrasePlayer = viewModel.metronomeController.phrasePlayer,
            dialogHost = viewModel.dialogHost,
            dialog = dialog,
        )
        is DialogType.Playing -> PlayingSheet(
            songsByFileName = viewModel.libraryState.songsByFileName,
            songTextStore = viewModel.songTextStore,
            preferencesController = viewModel.preferencesController,
            overrides = viewModel.overrides,
            songRenderer = viewModel.songRenderer,
            dialogHost = viewModel.dialogHost,
            onTunerClicked = viewModel::openTunerSheet,
            dialog = dialog,
        )
        is DialogType.Tempo -> TempoSheet(
            libraryState = viewModel.libraryState,
            songTextStore = viewModel.songTextStore,
            preferencesController = viewModel.preferencesController,
            overrides = viewModel.overrides,
            songRenderer = viewModel.songRenderer,
            metronomeController = viewModel.metronomeController,
            dialogHost = viewModel.dialogHost,
            onTunerClicked = viewModel::openTunerSheet,
            dialog = dialog,
        )
        else -> Unit
    }
}

/** [WhatsNewDialog], recorded as seen once it has stayed up for [WHATS_NEW_SEEN_DELAY]. */
@Composable
private fun RecordedWhatsNewDialog(viewModel: CampfireViewModel, urlOpener: (String) -> Unit) {
    // Only once it has stayed up for a moment: Play's answer can arrive after the app is on screen and cover the dialog
    // with the update required screen, which takes it out of the composition and cancels this, and whose flow ends the
    // process (see FirstRunController.showWhatsNewOnVersionChange).
    LaunchedEffect(Unit) {
        delay(WHATS_NEW_SEEN_DELAY)
        viewModel.firstRunController.onWhatsNewShown()
    }
    WhatsNewDialog(
        onOpenCard = { url ->
            val offer = ShareLinks.parse(url) as? SharedLink.WebsiteFile
            if (offer == null) {
                urlOpener(url)
            } else {
                // Queued before the dialog closes, so that nothing waiting for a quiet moment comes up between the two;
                // the import screen itself waits for the dialog to be gone.
                viewModel.importController.importOffer(offer)
                viewModel.dialogHost.dismissDialog()
            }
        },
        onDismiss = viewModel.dialogHost::dismissDialog,
    )
}

/** How long What's new has to stay uncovered before it counts as seen. */
private val WHATS_NEW_SEEN_DELAY = 3.seconds

/**
 * The sheets that set a preference of this device: the Preferences themselves, the choices their chips open over them,
 * which of them are synced, and the two questions asked once over a song, which are answered there too.
 */
@Composable
private fun PreferenceDialog(
    viewModel: CampfireViewModel,
    dialog: DialogType,
    dismissSheet: () -> Unit,
) {
    val preferencesController = viewModel.preferencesController
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    when (dialog) {
        DialogType.Instrument -> userPreferences?.let { InstrumentSheet(selected = it.instrument, onSelected = preferencesController::setInstrument, onDismiss = dismissSheet) }
        DialogType.Tuning -> userPreferences?.let { TuningSheet(preferences = it, onSelected = preferencesController::setTuning, onDismiss = dismissSheet) }
        DialogType.Notation -> userPreferences?.let { NotationSheet(selected = it.chordSpelling.notation, onSelected = preferencesController::setNotation, onDismiss = dismissSheet) }
        is DialogType.Preferences -> PreferencesSheet(
            preferencesController = preferencesController,
            metronomeController = viewModel.metronomeController,
            tunerController = viewModel.tunerController,
            audienceController = viewModel.audienceController,
            dialogHost = viewModel.dialogHost,
            dialog = dialog,
        )
        DialogType.PreferenceSync -> PreferenceSyncSheet(preferencesController = preferencesController, onDismiss = dismissSheet)
        DialogType.SongLayout -> SongLayoutSheet(preferencesController = preferencesController, onDismiss = dismissSheet)
        is DialogType.ChordNames -> ChordNamesSheet(preferencesController = preferencesController, onDismiss = dismissSheet, dialog = dialog)
        else -> Unit
    }
}

@Composable
private fun RemoveSongFromSetlistConfirmation(
    viewModel: CampfireViewModel,
    dialog: DialogType.RemoveSongFromSetlist,
) = ConfirmationDialog(
    title = stringResource(Res.string.setlists_remove_song),
    text = textResource(Res.string.setlists_remove_song_confirmation, dialog.songTitle),
    confirmLabel = stringResource(Res.string.setlists_remove_song),
    onDismiss = viewModel.dialogHost::dismissDialog,
    onConfirm = {
        viewModel.setlistsController.removeSongFromSetlist(songFileName = dialog.songFileName, setlistFileName = dialog.setlistFileName)
        viewModel.dialogHost.dismissDialog()
    },
)

/** What the rows of the Library settings' On this device section open, Delete library's own dialog aside. */
@Composable
private fun OnThisDeviceDialog(viewModel: CampfireViewModel, dialog: DialogType, dismissSheet: () -> Unit) = when (dialog) {
    DialogType.RecentlyDeleted -> RecentlyDeletedSheet(viewModel.recentlyDeletedController, viewModel.dialogHost::showDialog, dismissSheet)
    is DialogType.ForgetDeleted -> ForgetDeletedConfirmation(dialog, viewModel.recentlyDeletedController::forget, viewModel.dialogHost::dismissDialog)
    DialogType.ClearCoverArtCache -> ClearCoverArtCacheConfirmation(viewModel = viewModel)
    else -> Unit
}

@Composable
private fun ClearCoverArtCacheConfirmation(viewModel: CampfireViewModel) = ConfirmationDialog(
    title = stringResource(Res.string.settings_library_cover_art_cache_clear),
    text = stringResource(Res.string.settings_library_cover_art_cache_clear_confirmation),
    confirmLabel = stringResource(Res.string.settings_library_cover_art_cache_clear_action),
    onDismiss = viewModel.dialogHost::dismissDialog,
    onConfirm = {
        viewModel.coverArtSearchController.clearCoverArtCache()
        viewModel.dialogHost.dismissDialog()
    },
)
