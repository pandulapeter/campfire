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

import com.pandulapeter.campfire.presentation.ui.state.songs.SongSelection

/** See [SongSelection.showSetlists]. */
internal fun CampfireViewModel.showSelectionSetlists() = songSelection.showSetlists(sortedSongs(), dialogHost::showDialog)

internal fun CampfireViewModel.showSelectionTags() = songSelection.showTags(sortedSongs(), dialogHost::showDialog)

internal fun CampfireViewModel.showSelectionLanguages() = songSelection.showLanguages(sortedSongs(), dialogHost::showDialog)

/** See [SongSelection.export]. */
internal fun CampfireViewModel.exportSelection() = songSelection.export(sortedSongs(), libraryState.songsByFileName.value, dialogHost::showDialog)

private fun CampfireViewModel.sortedSongs() = libraryState.screenData.value.data?.sortedSongs.orEmpty()
