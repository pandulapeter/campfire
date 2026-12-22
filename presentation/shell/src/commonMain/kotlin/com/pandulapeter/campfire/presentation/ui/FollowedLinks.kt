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
import com.pandulapeter.campfire.presentation.ui.state.following.FollowedLinksController
import com.pandulapeter.campfire.presentation.ui.state.following.FollowedLinksUseCases
import com.pandulapeter.campfire.presentation.ui.state.following.SharedLinkFollowing
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportUseCases

/** The view model's [FollowedLinksController], over the holders built before it. */
internal fun CampfireViewModel.followedLinksController(useCases: FollowedLinksUseCases) = FollowedLinksController(
    scope = viewModelScope,
    useCases = useCases,
    links = libraryState.followedLinks,
    setlists = libraryState.knownSetlists,
    backStack = navigator.backStack,
    openSetlistFileName = { setlistsController.openSetlistFileName },
    messageSink = messageSink,
    enqueueImport = { importController.enqueueImport(it) },
)

/** The view model's [SharedLinkFollowing], over the holders built before it. */
internal fun CampfireViewModel.sharedLinkFollowing(useCases: FollowedLinksUseCases, downloads: ImportUseCases) = SharedLinkFollowing(
    scope = viewModelScope,
    useCases = useCases,
    downloads = downloads,
    userPreferences = preferencesController.userPreferencesState,
    shares = shareLinkController.shares,
    setlists = libraryState.knownSetlists,
    songsByFileName = libraryState.songsByFileName,
    importController = importController,
    awaitNothingInTheWay = importReportState::awaitNothingInTheWay,
    openLibraryItem = { openLibraryItem(it) },
    showDialog = { dialogHost.showDialog(it) },
    messageSink = messageSink,
)
