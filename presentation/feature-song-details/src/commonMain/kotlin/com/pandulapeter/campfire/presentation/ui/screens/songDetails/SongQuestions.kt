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

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.coroutines.flow.first

/**
 * The questions a song asks its reader by itself ([AskForSongLayoutOnce], [AskForChordNamesOnce]), put up over that song
 * alone: one waits until the screen is quiet, and the song is looked for in front at the very moment it is, since a song
 * just left is still composed, and still quiet, for the frames its leaving takes to start.
 */
@Stable
internal class SongQuestions(
    private val dialogHost: DialogHost,
    private val isQuiet: () -> Boolean,
    private val isInFront: () -> Boolean,
) {

    /** Puts [question] up once the screen is quiet with its song in front, and answers whether nothing was in its way. */
    suspend fun ask(question: DialogType): Boolean {
        snapshotFlow { isQuiet() && isInFront() }.first { it }
        return dialogHost.showIfNoneIsShown(question)
    }
}

/**
 * The [SongQuestions] of the song screen [destination]. A question that came up as its song was being left (a back
 * gesture already under way, which the sheet is too late to hear) is put away with it, to be asked over the next song.
 */
@Composable
internal fun rememberSongQuestions(
    dialogHost: DialogHost,
    backStack: List<CampfireDestination>,
    destination: CampfireDestination.SongDetails,
    pagerState: PagerState,
): SongQuestions {
    val isQuiet = rememberIsSongScreenQuiet(pagerState)
    val isInFront = backStack.lastOrNull() == destination
    LaunchedEffect(isInFront) {
        val question = dialogHost.visibleDialog.value
        if (!isInFront && (question is DialogType.SongLayout || question is DialogType.ChordNames)) {
            println("Song question put away: its song was left")
            dialogHost.closeAll()
        }
    }
    return remember(dialogHost, backStack, destination, isQuiet) {
        SongQuestions(dialogHost = dialogHost, isQuiet = isQuiet, isInFront = { backStack.lastOrNull() == destination })
    }
}
