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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add
import com.pandulapeter.campfire.presentation.resources.song_details_backing_offer
import com.pandulapeter.campfire.presentation.ui.chart.SuggestionCard

/**
 * Whether [song] can be offered a backing made from its chords: with the Backing tracks and the chords on, for a song that
 * has chords and no chart ([Song.backingChart] null where the file names no grid), which the editor's Add backing makes
 * into one.
 */
internal fun isBackingOfferedFor(song: Song, userPreferences: UserPreferences?) =
    userPreferences != null && userPreferences.areBackingTracksEnabled && userPreferences.areChordsEnabled && song.hasChords && song.backingChart == null

/**
 * Whether song details heads [song] with the card offering that backing ([isBackingOfferedFor]): until the card is closed
 * on this device, which is for good and for every song, and only where the song can be edited, so never in read only mode
 * ([isReadOnly]) or an import preview ([isImportPreview]). Never over a song turned by the column ([turnsByColumn]), a
 * strip as tall as the screen that scrolls sideways, with no room over it.
 */
internal fun isBackingOfferShownFor(
    song: Song,
    userPreferences: UserPreferences?,
    isReadOnly: Boolean,
    isImportPreview: Boolean,
    turnsByColumn: Boolean,
) = isBackingOfferedFor(song, userPreferences) && userPreferences?.isBackingOfferDismissed == false && !isReadOnly && !isImportPreview && !turnsByColumn

/**
 * The card over a song's first line offering a backing made from its chords, scrolled away with the song's first screen
 * (`SongLyrics`' header): Add backing opens the editor on Visual adding backing to every section ([onAdd]), whose Save is
 * the only write, and its close button puts it away for every song, for good ([onClose]). It stays until closed, since
 * taking the offer for one song says nothing about the next. Where it is not shown ([isBackingOfferShownFor]) it takes no
 * room, coming and going by its height, never there on a first frame it does not belong to.
 */
@Composable
internal fun rememberSongBackingOfferHeader(
    song: Song,
    userPreferences: UserPreferences?,
    isReadOnly: Boolean,
    isImportPreview: Boolean,
    onAdd: (Song) -> Unit,
    onClose: () -> Unit,
): @Composable () -> Unit {
    val turnsByColumn = userPreferences?.songLayout != SongLayout.CONTINUOUS && userPreferences?.pageTurn == PageTurn.COLUMN
    val isShown = isBackingOfferShownFor(song, userPreferences, isReadOnly = isReadOnly, isImportPreview = isImportPreview, turnsByColumn = turnsByColumn)
    val latestSong by rememberUpdatedState(song)
    // Read when pressed: a callback made anew by each composition would make the header a new one too, and compose the
    // song under it again.
    val latestOnAdd by rememberUpdatedState(onAdd)
    val latestOnClose by rememberUpdatedState(onClose)
    return remember(isShown) {
        {
            AnimatedVisibility(visible = isShown, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                SuggestionCard(
                    // Clear of the step buttons, the first of which stands in the page's top end corner. A press on the card
                    // beside its buttons is the card's, never a step through the song under it.
                    modifier = Modifier
                        .padding(end = STEP_BUTTON_SIZE + STEP_BUTTON_GAP)
                        .pointerInput(Unit) { detectTapGestures { } },
                    text = stringResource(Res.string.song_details_backing_offer),
                    action = stringResource(Res.string.backing_add),
                    onAction = {
                        println("Backing offer: taken")
                        latestOnAdd(latestSong)
                    },
                    onClose = {
                        println("Backing offer: closed")
                        latestOnClose()
                    },
                )
            }
        }
    }
}
