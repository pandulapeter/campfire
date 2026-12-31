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
import com.pandulapeter.campfire.domain.api.preferences.GetUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.presentation.ui.dialogs.closeWithSetlist
import com.pandulapeter.campfire.presentation.ui.dialogs.followSetlistRename
import com.pandulapeter.campfire.presentation.ui.playing.OverrideStores
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.state.deletion.DeletionUseCases
import com.pandulapeter.campfire.presentation.ui.state.setlists.OpenSetlists
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistUseCases

/** The view model's [PlayingOverrides], over the holders built before it, with a song open from a setlist followed as [OpenSetlists] says. */
internal fun CampfireViewModel.playingOverrides(
    getUserPreferences: GetUserPreferencesUseCase,
    updateUserPreferences: UpdateUserPreferencesUseCase,
    setlistUseCases: SetlistUseCases,
    deletionUseCases: DeletionUseCases,
): PlayingOverrides {
    OpenSetlists(known = libraryState.knownSetlists, backStack = navigator.backStack, dialogs = dialogHost.openDialogs).start(
        scope = viewModelScope,
        onRenamed = { from, to ->
            navigator.followSetlistRename(from, to)
            dialogHost.followSetlistRename(from, to)
        },
        onGone = dialogHost::closeWithSetlist,
    )
    return PlayingOverrides(
        scope = viewModelScope,
        userPreferences = userPreferences,
        setlists = libraryState.knownSetlists,
        songsByFileName = libraryState.songsByFileName,
        songFiles = songTextStore,
        stores = OverrideStores(
            setlists = libraryState.knownSetlists,
            songsByFileName = libraryState.songsByFileName,
            storedPreferences = getUserPreferences(),
            storedSetlists = setlistUseCases.get(),
            updateUserPreferences = updateUserPreferences,
            updateSetlist = { fileName, transform -> setlistUseCases.update(fileName, transform) },
        ),
        updateDeletedSetlists = deletionUseCases.updateDeletedSetlists,
        getRecentlyDeleted = deletionUseCases.recentlyDeleted.getRecentlyDeleted,
        messageSink = messageSink,
        pendingWrites = pendingWrites,
    )
}
