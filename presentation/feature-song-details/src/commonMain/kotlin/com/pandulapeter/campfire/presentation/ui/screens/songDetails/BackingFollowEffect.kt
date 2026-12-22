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

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing.LocalSongDrawingMode
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.RowSnapFlingBehavior
import com.pandulapeter.campfire.presentation.ui.songView.BackingHeardLine
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking
import com.pandulapeter.campfire.presentation.ui.songView.heardLine
import com.pandulapeter.campfire.presentation.ui.songView.pedalStepMillisOf
import com.pandulapeter.campfire.presentation.ui.songView.pieceOf
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Keeps the line the song's [backing] plays in view while it plays (a grid line, a lyric line sung over a grid, a tab's
 * system, or the staff system of an ABC tune's bar heard, [heardTune]), as [BackingFollow] and [backingFollowTargetOf]
 * decide: the page turned to it in pages, the column moved calmly in one column ([isContinuous]), each move animated as a
 * pedal's step is, and again where the song is laid out anew under the line heard (another text size, a tune's staff
 * replacing its text).
 * The reader moving the song themselves (a drag, a fling, a wheel, a pedal or a key's step: any scroll
 * of [scrollState] but this one's own and a new layout being followed) suspends it until another section is heard; the
 * scroll's gestures are never taken or swallowed, only noticed, so a reader can always look ahead. Nothing is followed while
 * the song is drawn on, or the page would move under the pen.
 */
@Composable
internal fun BackingFollowEffect(
    backing: GridBacking?,
    heardTune: (() -> BackingHeardLine.Tune?)?,
    scrollState: ScrollState,
    flingBehavior: RowSnapFlingBehavior,
    isContinuous: Boolean,
) {
    if (backing == null || LocalSongDrawingMode.current?.active != null) return
    LaunchedEffect(backing, heardTune, scrollState, flingBehavior, isContinuous) {
        var follow = BackingFollow()
        var isMoving by mutableStateOf(false)
        // A pause holds the page's light, not the page: nothing is followed until the backing plays again.
        fun heardLine() = if (backing.isHeld()) null else backing.heardLine() ?: heardTune?.invoke()
        fun heardSection() = heardLine()?.let(flingBehavior.rows::pieceOf)?.section
        launch {
            snapshotFlow { scrollState.isScrollInProgress && !isMoving && !flingBehavior.isFollowingLayout }
                .distinctUntilChanged()
                .filter { it }
                .collect {
                    val suspended = follow.movedByReader(heardSection())
                    if (suspended != follow && !follow.isSuspended) println("Backing follow: suspended by the reader")
                    follow = suspended
                }
        }
        // The rows too, so that a new layout of the line still heard (another text size, a fold, a turned device) is
        // followed like a new line: the place the layout kept is the reader's, which may no longer hold what plays.
        snapshotFlow { heardLine() to flingBehavior.rows }.collect { (line, _) ->
            line ?: return@collect
            snapshotFlow { flingBehavior.isFollowingLayout }.first { !it }
            val played = flingBehavior.rows.pieceOf(line) ?: return@collect
            val heard = follow.heard(played.section)
            if (heard != follow) println("Backing follow: resumed in another section")
            follow = heard
            if (follow.isSuspended || scrollState.isScrollInProgress) return@collect
            val target = backingFollowTargetOf(
                played = played,
                scroll = scrollState.value,
                viewport = scrollState.viewportSize,
                maxValue = scrollState.maxValue,
                rows = flingBehavior.rows,
                window = flingBehavior.readingWindow,
                isContinuous = isContinuous,
            ) ?: return@collect
            isMoving = true
            try {
                val millis = pedalStepMillisOf(target - scrollState.value, scrollState.viewportSize)
                scrollState.animateScrollTo(target, tween(durationMillis = millis, easing = FastOutSlowInEasing))
            } catch (exception: CancellationException) {
                // A reader's own scroll takes the scroll from this move, which is then theirs to suspend following by;
                // only the effect itself ending ends the following.
                currentCoroutineContext().ensureActive()
            } finally {
                isMoving = false
            }
        }
    }
}
