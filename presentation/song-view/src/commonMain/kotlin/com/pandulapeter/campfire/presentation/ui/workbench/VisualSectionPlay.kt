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
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingSection
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.backing.backingPlayStateOf
import com.pandulapeter.campfire.presentation.ui.backing.songSectionPlayStateOf
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace

/**
 * The play buttons of the song editor's Visual pane, one a part's head as song details has one a heading: the song's
 * backing played from the part pressed, on the pane's own session ([BackingSession.playFrom]), which keeps playing
 * through the song, or moved there from the next bar line where it plays already. As on song details
 * ([songSectionPlayStateOf]), the part heard shows the stop mark, however the backing was started (the editor's play and
 * stop too), and the part pressed shows the wait for its first bar ([pending]) until that bar is heard. The backing
 * stops with the editor, so no click outlives it.
 */
@Stable
internal class VisualSectionPlay(
    private val session: BackingSession,
    private val isPlaying: State<Boolean>,
) {
    /** The part pressed last, until the loop's bar it plays from is heard, or the backing stops. */
    var pending by mutableStateOf<SongBackingSection?>(null)

    /**
     * What the play button of [place] shows, the [beat] heard last naming the count-in, and [heard] the bar it is in; a
     * tab looping alone ([tabAlone]) counts in and plays with no part pending, its button showing the wait, then stop. A
     * tune's place is named by its text, so the caller names its environment ([tune]).
     */
    fun stateOf(place: BackingPlace, beat: MetronomeBeat?, heard: SongHeardBar?, tabAlone: Int?, tune: Int?): BackingPlayState {
        if (place is BackingPlace.Tabs && tabAlone in place.environments) return backingPlayStateOf(isPlaying = isPlaying.value, heardBeat = beat)
        return songSectionPlayStateOf(
            environments = (place as? BackingPlace.Grids)?.environments.orEmpty(),
            isThisSong = true,
            isPlaying = isPlaying.value,
            heardBeat = beat,
            heard = heard,
            pending = pending,
            sung = (place as? BackingPlace.Sung)?.ordinal,
            tabs = (place as? BackingPlace.Tabs)?.environments.orEmpty(),
            tune = tune,
        )
    }

    /**
     * Plays the song from [place], from the loop's bar [firstBar], or stops it where the button shows stop ([state]); a
     * tab the song does not play at its place (no [firstBar]) loops alone ([BackingSession.playTab]), the first of several
     * that sounds ([loneTab]), anything else with none plays nothing. A tune's environment is [tune], as for [stateOf].
     */
    fun toggle(place: BackingPlace, firstBar: Int?, state: BackingPlayState, tune: Int?, loneTab: Int?) {
        if (state.isStoppable) {
            println("Visual part's backing stopped")
            session.player.stop()
            return
        }
        if (firstBar == null) {
            if (loneTab != null) {
                println("Visual tab's backing played alone")
                pending = null
                session.playTab(loneTab)
            }
            return
        }
        // A part plays the song from its place: the loop of one style ends, which its switch and its pill show by leaving.
        if (session.isEditedLooped.value) {
            session.loopEdited(false)
            if (isPlaying.value) session.player.stop()
        }
        println("Visual part's backing played")
        pending = SongBackingSection(
            environments = (place as? BackingPlace.Grids)?.environments.orEmpty(),
            firstBar = firstBar,
            sung = (place as? BackingPlace.Sung)?.ordinal,
            tabs = (place as? BackingPlace.Tabs)?.environments.orEmpty(),
            tune = tune,
        )
        session.playFrom(firstBar)
    }
}

/** The [VisualSectionPlay] of [session], its pending part forgotten as its first bar is heard or the backing stops. */
@Composable
internal fun rememberVisualSectionPlay(session: BackingSession): VisualSectionPlay {
    val isPlaying = session.player.isPlaying.collectAsStateWithLifecycle()
    val play = remember(session) { VisualSectionPlay(session, isPlaying) }
    LaunchedEffect(play) {
        session.player.heardBeat.collect { beat ->
            val pending = play.pending ?: return@collect
            if (beat?.accompanimentBar == pending.firstBar) play.pending = null
        }
    }
    LaunchedEffect(play) {
        snapshotFlow { isPlaying.value }.collect { if (!it) play.pending = null }
    }
    return play
}
