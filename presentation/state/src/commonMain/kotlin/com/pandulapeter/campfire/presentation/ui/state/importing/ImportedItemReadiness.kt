/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.importing

import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.SongLookup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Waits until [item], a song or setlist an import just wrote, can be opened: until [songLookup] holds the song, and the
 * onboarding is off the back stack.
 *
 * The details screen closes itself over a song the lookup does not hold once the library has been read, and the lookup
 * is indexed again off the main thread after the write, so a screen pushed at once could find the library read and its
 * song not in it yet. One pushed before the library is read waits for it by itself. False should the song never arrive
 * (synced away meanwhile): it is not opened at all rather than out of nowhere much later.
 */
internal suspend fun awaitReadyToOpen(
    item: LibraryItemToOpen,
    songLookup: Flow<SongLookup>,
    reportState: ImportReportState,
    backStack: List<CampfireDestination>,
): Boolean {
    if (item is LibraryItemToOpen.Song) {
        withTimeoutOrNull(SONG_LOOKUP_TIMEOUT) {
            songLookup.first { !it.isLibraryRead || item.fileName in it.songsByFileName }
        } ?: return false
    }
    // Follows the onboarding a first run opens, as an import screen would. Finishing it puts the song in its
    // place itself (see `ImportReportState.screenAfterOnboarding`); any other way out leaves it to the caller.
    reportState.songAfterOnboarding = (item as? LibraryItemToOpen.Song)?.fileName
    try {
        snapshotFlow { backStack.none { it is CampfireDestination.Onboarding } }.first { it }
    } finally {
        reportState.songAfterOnboarding = null
    }
    return true
}
