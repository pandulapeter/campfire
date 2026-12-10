/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.backingPlayStateOf
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace

/**
 * The play buttons of the song editor's Visual pane, one a part's head as song details has one a heading: the song's
 * backing played from the part pressed, on the pane's own transport ([BackingSession.playFrom]), which keeps playing
 * through the song, or moved there from the next bar line where it plays already. The part pressed shows the stop mark
 * while the backing plays ([playedFrom], forgotten once it stops however it stops); its head is lit while its bars are
 * heard, as every part's is. The transport stops with the pane, so no click outlives it.
 */
@Stable
internal class VisualSectionPlay(
    private val session: BackingSession,
    private val isPlaying: State<Boolean>,
) {
    var playedFrom by mutableStateOf<BackingPlace?>(null)

    /** What the play button of [place] shows, the [beat] heard last naming the count-in. */
    fun stateOf(place: BackingPlace, beat: MetronomeBeat?): BackingPlayState =
        if (place == playedFrom) backingPlayStateOf(isPlaying.value, beat) else BackingPlayState.Stopped

    /** Plays the song from [place], from the loop's bar [firstBar] (nothing where it plays nothing), or stops it there. */
    fun toggle(place: BackingPlace, firstBar: Int?) {
        if (isPlaying.value && place == playedFrom) {
            println("Visual part's backing stopped")
            session.player.stop()
            return
        }
        if (firstBar == null) return
        println("Visual part's backing played")
        playedFrom = place
        session.playFrom(firstBar)
    }
}

/** The [VisualSectionPlay] of [session], its part forgotten as the backing stops. */
@Composable
internal fun rememberVisualSectionPlay(session: BackingSession): VisualSectionPlay {
    val isPlaying = session.player.isPlaying.collectAsStateWithLifecycle()
    val play = remember(session) { VisualSectionPlay(session, isPlaying) }
    LaunchedEffect(play) {
        snapshotFlow { isPlaying.value }.collect { if (!it) play.playedFrom = null }
    }
    return play
}
