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

import androidx.lifecycle.viewModelScope
import com.pandulapeter.campfire.presentation.ui.backing.SongBacking
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.closeScreensShowing
import com.pandulapeter.campfire.presentation.ui.state.LibraryUseCases
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * Edit backing's holder, built once the holders it reaches are, and set to reopen a working text a previous run left
 * unsaved as the launch's editor draft recovery has had its say ([SongBacking.startRecovery]).
 */
internal fun CampfireViewModel.songBackingOf(useCases: LibraryUseCases, pendingWrites: PendingWrites) = SongBacking(
    scope = viewModelScope,
    navigator = navigator,
    metronomeController = metronomeController,
    songTextStore = songTextStore,
    overrides = overrides,
    dialogHost = dialogHost,
    messageSink = messageSink,
    useCases = useCases,
    builtIns = { backingGrooves.builtIns.filterNotNull().first() },
    pendingWrites = pendingWrites,
).also { it.startRecovery(editorSession.editorDraftRecovery) }

/**
 * What a way back from [top] asks first: the editor's unsaved changes question over an editor holding unsaved text,
 * Edit backing's over one holding an unsaved edit (`Navigator.navigateBack`).
 */
internal fun CampfireViewModel.unsavedChangesQuestionOver(top: CampfireDestination?): DialogType? = when {
    top is CampfireDestination.SongEditor && editorSession.hasUnsavedEditorChanges.value -> DialogType.UnsavedChanges
    else -> songBacking.unsavedChangesQuestion(top)
}

/**
 * Closes the screens showing the song file [fileName] that has just been deleted, Edit backing open on it letting go of
 * its working text first, which would otherwise wait for a launch with no song to reopen it over.
 */
internal fun CampfireViewModel.closeScreensShowingDeletedSong(fileName: String) {
    songBacking.forgetDeletedSong(fileName)
    navigator.closeScreensShowing(fileName)
}

/** The players a song's rename reaches: the click playing for it, and Edit backing open on it. */
internal fun CampfireViewModel.followPlayersRename(from: String, to: String) {
    metronomeController.followSongRename(from, to)
    songBacking.followSongRename(from, to)
}
