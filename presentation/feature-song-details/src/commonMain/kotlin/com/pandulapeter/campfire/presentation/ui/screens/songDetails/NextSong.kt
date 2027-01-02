/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.ui.state.setlists.setlistBreakText

/** The song the next press goes on to, by its [title], and the setlist's [breaks] on the way to it, null for none. */
internal data class NextSong(val title: String, val breaks: String?)

/** The [NextSong] while a step past the end of the song read waits for the press that confirms it, else null. */
@Composable
internal fun nextSongOf(songs: List<Song>, pagerState: PagerState, steps: SongDetailsSteps, setlistSlots: SetlistSlots?): NextSong? {
    val nextPage = pagerState.targetPage + 1
    val title = songs.getOrNull(nextPage)?.title?.takeIf { steps.nextSongConfirmation.armedPage == pagerState.targetPage } ?: return null
    val breaks = setlistSlots?.breaksByPage?.getOrNull(nextPage).orEmpty().map { setlistBreakText(it) }
    return NextSong(title = title, breaks = breaks.ifEmpty { null }?.joinIsolated(" · "))
}
