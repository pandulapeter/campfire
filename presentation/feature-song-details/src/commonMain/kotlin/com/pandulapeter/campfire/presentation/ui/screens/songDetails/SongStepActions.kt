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

import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.SongAutoScrolling
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.PageStepper
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What a step does, whichever presses it (the step buttons, their keys, a tap on either half of the song): through the
 * song being read ([stepper], or a nudge where it scrolls by itself, [continuousScrolling]), and at either end of it on
 * to the song beside it. Built afresh as the screen recomposes, since it is read at the time of the press.
 *
 * @param steppers The stepper of every page that is composed, for the song a step goes on to.
 * @param continuousScrolling Null where the song is read in pages.
 * @param lastPage The index of the last song the pager has.
 * @param isHeldToSong Whether a step stays in the song, as while it is drawn on.
 */
internal class SongStepActions(
    private val coroutineScope: CoroutineScope,
    private val pagerState: PagerState,
    private val pageStepper: PageStepper,
    private val steppers: Map<Int, SongStepper>,
    private val stepper: SongStepper?,
    private val continuousScrolling: SongAutoScrolling?,
    private val lastPage: Int,
    private val isHeldToSong: Boolean,
    private val nextSongConfirmation: NextSongConfirmation,
) {
    /** Whether the song is a strip read from the right, null where it is no strip, see [SongStepper.readsLeftwards]. */
    val stripReadsLeftwards get() = stepper?.takeIf { it.isAcross }?.readsLeftwards

    /** A step back, from where a gesture the step stands in for began ([from]) or from where the song is. */
    fun stepBack(from: Int?) {
        nextSongConfirmation.dismiss()
        if (continuousScrolling?.nudge(-1) == true) return
        if (continuousScrolling == null && stepper?.canStep(-1, from) == true) {
            coroutineScope.launch { stepper.step(-1, from) }
        } else if (!isHeldToSong && pagerState.targetPage > 0) {
            // Going back from the top of a song is going back to the last lines of the one before it, and landing on its
            // top instead would have the next press skip that song whole.
            stepInto(-1)
        }
    }

    /** A step forward, the way [stepBack] is, leaving the end of the song only once [NextSongConfirmation] lets it. */
    fun stepForward(from: Int?) {
        if (continuousScrolling?.nudge(1) == true) return
        if (continuousScrolling == null && stepper?.canStep(1, from) == true) {
            coroutineScope.launch { stepper.step(1, from) }
        } else if (if (continuousScrolling != null) continuousScrolling.isNudging else stepper?.isStepping == true) {
            // A press during the step, or the nudge, that brings the end on screen is counted from that step's target, where there is
            // nothing left to step to; the reader has not seen the end yet, so it is not the press that asks for the
            // next song, and the confirmation waits for one made once the step has come to rest.
            return
        } else if (!isHeldToSong && pagerState.targetPage < lastPage && nextSongConfirmation.confirm(pagerState.targetPage)) {
            stepInto(1)
        }
    }

    /** On to the song beside this one, read from its start, or back to the end of the one before, whichever place it was left at. */
    private fun stepInto(direction: Int) {
        steppers[pagerState.targetPage + direction]?.let { coroutineScope.launch { it.enter(isAtEnd = direction < 0) } }
        pageStepper.step(direction)
    }
}

/**
 * One of [actions]' steps as a callback that stays the same object while the screen recomposes, so that the pager and the
 * step buttons it is handed to can skip; the actions are built afresh on every composition and read only at the press.
 */
@Composable
internal fun rememberLatestStep(actions: SongStepActions, step: SongStepActions.(from: Int?) -> Unit): (from: Int?) -> Unit {
    val latestActions = rememberUpdatedState(actions)
    return remember(latestActions) { { from -> latestActions.value.step(from) } }
}
