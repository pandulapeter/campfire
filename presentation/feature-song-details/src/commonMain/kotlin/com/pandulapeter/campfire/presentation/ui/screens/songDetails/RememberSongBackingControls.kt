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

import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls
import com.pandulapeter.campfire.presentation.ui.songBacking.LocalSongBackingControls

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.backing.SongSpaceBackings
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination

/**
 * The screen's [SongBackingControls], or null where it plays no backing ([isEnabled]). Whether the page the screen
 * [destination] reads ([readFileName]) has a backing Space would play ([SongBackingControls.starts]) is told to the
 * shortcuts lists ([SongSpaceBackings]), so that they name Space by the song rather than by the feature alone.
 */
@Composable
internal fun rememberSongBackingControls(
    holders: SongDetailsHolders,
    isEnabled: Boolean,
    destination: CampfireDestination.SongDetails,
    readFileName: String?,
): SongBackingControls? {
    val metronome = holders.metronomeController
    val controls = remember(metronome, holders.backingStyles, isEnabled) {
        if (isEnabled) {
            SongBackingControls(
                playback = metronome.songBackingPlayback,
                player = metronome.backingPlayer,
                builtIns = holders.backingStyles.builtIns,
                holdsPause = true,
                stopSound = metronome::stopSound,
            )
        } else {
            null
        }
    }
    val hasBacking = readFileName != null && controls?.starts?.containsKey(readFileName) == true
    LaunchedEffect(metronome.songSpaceBackings, destination, hasBacking) { metronome.songSpaceBackings.report(destination, hasBacking) }
    return controls
}

/**
 * Stops a song's backing, and forgets its pause, once the pager rests on another song: one song plays at a time, the one
 * being read. The screen left forgets the pause too, which is the screen's alone; while it holds one, the media session's
 * Play resumes it.
 */
@Composable
internal fun SongBackingPageEffect(songs: List<Song>, pagerState: PagerState) {
    val controls = LocalSongBackingControls.current ?: return
    val currentSongs = rememberUpdatedState(songs)
    LaunchedEffect(controls, pagerState) { stopOnPageChange(controls, pagerState, currentSongs) }
    LaunchedEffect(controls) { controls.answerSessionRequests() }
    DisposableEffect(controls) { onDispose { controls.playback.forgetPause() } }
}

private suspend fun stopOnPageChange(controls: SongBackingControls, pagerState: PagerState, songs: State<List<Song>>) =
    snapshotFlow { songs.value.getOrNull(pagerState.settledPage)?.fileName }.collect { controls.playback.stopUnless(it) }
