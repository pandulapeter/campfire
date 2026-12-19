/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The play and pause mark of a backing that resumes where it was paused (song details' backing button), morphing from one
 * into the other: the triangle, cut down its middle, is two shapes whose corners travel to the two bars', so the change
 * reads as the play mark splitting rather than as two icons swapping. Unlike the play and stop mark it does not turn: the
 * two bars upright are the only way a pause mark reads.
 */
@Composable
internal fun PlayPauseMark(
    modifier: Modifier = Modifier,
    isPlaying: Boolean,
    size: Dp = 24.dp,
    color: Color = LocalContentColor.current,
) {
    val progress by animateFloatAsState(if (isPlaying) 1f else 0f, tween(durationMillis = PLAY_PAUSE_DURATION))
    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / 24f
        listOf(PLAY_LEFT to PAUSE_LEFT, PLAY_RIGHT to PAUSE_RIGHT).forEach { (play, pause) ->
            val path = Path()
            play.indices.forEach { index ->
                val point = lerp(play[index], pause[index], progress) * unit
                if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            path.close()
            drawPath(path, color)
        }
    }
}

private const val PLAY_PAUSE_DURATION = 250

private fun lerp(start: Offset, stop: Offset, fraction: Float) = Offset(
    x = start.x + (stop.x - start.x) * fraction,
    y = start.y + (stop.y - start.y) * fraction,
)

/** Material's play triangle on its 24-unit grid, cut at its middle into a quadrilateral and a triangle (its tip doubled). */
private val PLAY_LEFT = listOf(Offset(8f, 5f), Offset(13.5f, 8.5f), Offset(13.5f, 15.5f), Offset(8f, 19f))
private val PLAY_RIGHT = listOf(Offset(13.5f, 8.5f), Offset(19f, 12f), Offset(19f, 12f), Offset(13.5f, 15.5f))

/** Material's pause bars on the same grid. */
private val PAUSE_LEFT = listOf(Offset(6f, 5f), Offset(10f, 5f), Offset(10f, 19f), Offset(6f, 19f))
private val PAUSE_RIGHT = listOf(Offset(14f, 5f), Offset(18f, 5f), Offset(18f, 19f), Offset(14f, 19f))
