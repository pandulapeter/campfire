/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.navigation.LocalScreenPlayback
import kotlinx.coroutines.flow.collectLatest

/**
 * The play and stop mark of every play button, or play and pause where [isPausing] (a backing that resumes where it was
 * paused): the triangle, cut along its axis, is two halves whose corners travel to the square's or to the two bars', while
 * the whole turns a quarter clockwise whichever way it is going ([PlayStopTurn]), so the change reads as one shape becoming
 * another rather than as two icons swapping. The bars lie on their side in the mark's own frame, the quarter turn standing
 * them up. A back gesture that would stop what plays drags the mark along ([PlayStopMotion]). One first shown while
 * something plays stands at rest, unless [isTurningIn]: it then turns from the triangle as it comes in.
 */
@Composable
fun PlayStopMark(
    modifier: Modifier = Modifier,
    isPlaying: Boolean,
    size: Dp = 24.dp,
    color: Color = LocalContentColor.current,
    isPausing: Boolean = false,
    isTurningIn: Boolean = false,
) {
    val motion = remember { PlayStopMotion(isPlaying = isPlaying && !isTurningIn) }
    val playback = LocalScreenPlayback.current
    val currentIsPlaying by rememberUpdatedState(isPlaying)
    LaunchedEffect(motion, playback) {
        snapshotFlow { currentIsPlaying to playback.stopProgress }.collectLatest { (isPlaying, stopProgress) -> motion.show(isPlaying, stopProgress) }
    }
    // Followed only while playing: a mark on its way back to the triangle leaves from the shape it had, whatever a press
    // would do next.
    var hasBars by remember { mutableStateOf(isPausing) }
    if (isPlaying) hasBars = isPausing
    Canvas(modifier = modifier.size(size).graphicsLayer { rotationZ = motion.pose.turn }) {
        val unit = this.size.minDimension / 24f
        val morph = motion.pose.morph
        // One path, so that the halves meet with no seam between them.
        val path = Path()
        PLAY_HALVES.zip(if (hasBars) PAUSE_BARS else STOP_HALVES).forEach { (play, playing) ->
            play.indices.forEach { index ->
                val point = lerp(play[index], playing[index], morph) * unit
                if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            path.close()
        }
        drawPath(path, color)
    }
}

private fun lerp(start: Offset, stop: Offset, fraction: Float) = Offset(
    x = start.x + (stop.x - start.x) * fraction,
    y = start.y + (stop.y - start.y) * fraction,
)

/** Material's play triangle on its 24-unit grid, cut along its axis, the tip doubled so that each half has four corners. */
private val PLAY_HALVES = listOf(
    listOf(Offset(8f, 5f), Offset(19f, 12f), Offset(19f, 12f), Offset(8f, 12f)),
    listOf(Offset(8f, 12f), Offset(19f, 12f), Offset(19f, 12f), Offset(8f, 19f)),
)

private val STOP_HALVES = listOf(
    listOf(Offset(6f, 6f), Offset(18f, 6f), Offset(18f, 12f), Offset(6f, 12f)),
    listOf(Offset(6f, 12f), Offset(18f, 12f), Offset(18f, 18f), Offset(6f, 18f)),
)

/** Material's pause bars on the same grid, a quarter turn back from upright. */
private val PAUSE_BARS = listOf(
    listOf(Offset(5f, 6f), Offset(19f, 6f), Offset(19f, 10f), Offset(5f, 10f)),
    listOf(Offset(5f, 14f), Offset(19f, 14f), Offset(19f, 18f), Offset(5f, 18f)),
)
