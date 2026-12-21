/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.songView.SongBackingOfferActions

/**
 * Whether song details may open a song with the card offering a backing made from its chords: with the Backing tracks and
 * the chords on, until the card is closed on this device, which is for good and for every song, and only where the song
 * can be edited, so never in read only mode ([isReadOnly]) or an import preview ([isImportPreview]). Which songs get the
 * card is their own text's to say (`prepareSongLyrics`' `offersBacking`).
 */
internal fun isBackingOffered(userPreferences: UserPreferences?, isReadOnly: Boolean, isImportPreview: Boolean) =
    userPreferences != null && userPreferences.areBackingTracksEnabled && userPreferences.areChordsEnabled &&
        !userPreferences.isBackingOfferDismissed && !isReadOnly && !isImportPreview

/**
 * What the presses of [song]'s backing offer card do, null where none is offered ([isBackingOffered]): Add backing opens
 * the editor on Visual adding backing to every section that has none ([onAdd]), whose Save is the only write, and its
 * close button puts the card away for every song, for good ([onClose]). It stays until closed, since taking the offer for
 * one song says nothing about the next.
 */
@Composable
internal fun rememberSongBackingOffer(
    song: Song,
    userPreferences: UserPreferences?,
    isReadOnly: Boolean,
    isImportPreview: Boolean,
    onAdd: (Song) -> Unit,
    onClose: () -> Unit,
): SongBackingOfferActions? {
    val latestSong by rememberUpdatedState(song)
    // Read when pressed: presses made anew by each composition would compose the song they are handed to again.
    val latestOnAdd by rememberUpdatedState(onAdd)
    val latestOnClose by rememberUpdatedState(onClose)
    val actions = remember {
        SongBackingOfferActions(
            onAdd = {
                println("Backing offer: taken")
                latestOnAdd(latestSong)
            },
            onClose = {
                println("Backing offer: closed")
                latestOnClose()
            },
        )
    }
    return actions.takeIf { isBackingOffered(userPreferences, isReadOnly = isReadOnly, isImportPreview = isImportPreview) }
}
