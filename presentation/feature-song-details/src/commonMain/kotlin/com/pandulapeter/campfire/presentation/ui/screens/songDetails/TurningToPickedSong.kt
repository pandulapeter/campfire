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

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.SetlistJump
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive

/**
 * Turns [pagerState] to the song [jump] asks for, the pages fading out, changing, and fading back in: gliding there would
 * lay out every song on the way, each named by the pager bar, and none of them is one the player asked for. A song that
 * has gone from the setlist since is not turned to. It is read from its first line, as one a step goes on to is
 * ([SongStepper.enter]), wherever it was left before.
 */
@Composable
internal fun Modifier.turningToPickedSong(
    jump: SetlistJump,
    destination: CampfireDestination.SongDetails,
    songs: List<Song>,
    pagerState: PagerState,
    steppers: Map<Int, SongStepper>,
): Modifier {
    val request = jump.request?.takeIf { it.songDetailsId == destination.id }
    val latestSongs by rememberUpdatedState(songs)
    val opacity = remember { Animatable(1f) }
    val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    LaunchedEffect(request) {
        // Faded back in once the request is answered, however that went.
        if (request == null) {
            opacity.animateTo(1f, fadeSpec)
        } else {
            try {
                opacity.animateTo(0f, fadeSpec)
                val page = latestSongs.indexOfFirst { it.fileName == request.songFileName }
                if (page >= 0) {
                    pagerState.scrollToPage(page)
                    // The page is composed only once it is scrolled to. Of the one on screen, which songs leaving meanwhile can make another.
                    val (shown, stepper) = snapshotFlow { pagerState.currentPage.let { it to steppers[it] } }.first { it.second != null }
                    if (shown == page) stepper?.enter(isAtEnd = false)
                } else {
                    println("Setlist songs: the picked song is gone")
                }
            } finally {
                // A finger on the pages ends the turn alone. A screen that leaves (an activity created again) ends this
                // coroutine with it, and the screen taking its place has the turn to make.
                if (currentCoroutineContext().isActive) jump.onAnswered(request)
            }
        }
    }
    return graphicsLayer { alpha = opacity.value }
}
