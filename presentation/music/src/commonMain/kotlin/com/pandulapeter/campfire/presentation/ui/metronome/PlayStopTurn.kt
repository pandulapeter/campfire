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

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import kotlin.math.floor

/** How [PlayStopMark] is drawn at a moment: turned by [turn] degrees, [morph] of the way from the triangle (0) to the square or the bars (1). */
internal data class PlayStopPose(val turn: Float, val morph: Float) {

    companion object {

        /** The pose a mark first shown stands in: the shapes shown while something plays rest a quarter turn on from the triangle. */
        fun atRest(isPlaying: Boolean) = if (isPlaying) PlayStopPose(turn = QUARTER_TURN, morph = 1f) else PlayStopPose(turn = 0f, morph = 0f)
    }
}

/**
 * One change of [PlayStopMark] between playing and stopped, from one pose [to] another, wherever a press or a back gesture
 * dragged has it ([at]). [from] may look the same as the pose the mark stands in rather than be it: see [of].
 */
internal data class PlayStopTurn(val from: PlayStopPose, val to: PlayStopPose) {

    /**
     * The pose [fraction] of the way through. The turn eases in and does not lean back or overshoot: a press that starts or
     * stops a sound is answered at once and ends on the beat, where a bounce would blur when it took effect. The morph runs
     * on an ordinary easing, since easing in as well would leave the shape unchanged until the turn is nearly over.
     */
    fun at(fraction: Float) = when {
        fraction <= 0f -> from
        fraction >= 1f -> to
        else -> PlayStopPose(
            turn = from.turn + (to.turn - from.turn) * FastOutLinearInEasing.transform(fraction),
            morph = from.morph + (to.morph - from.morph) * FastOutSlowInEasing.transform(fraction),
        )
    }

    companion object {

        /**
         * The turn from [pose] to playing or stopped, clockwise whichever way it goes, to the next angle the shape stands
         * upright at. The square and the pause bars look the same half a turn back, which is what lets stopping from rest
         * take a quarter turn clockwise too rather than three. A change made mid-turn goes on from wherever the mark is.
         */
        fun of(pose: PlayStopPose, isPlaying: Boolean): PlayStopTurn {
            if (isPlaying) {
                val halfTurns = floor((pose.turn - QUARTER_TURN) / HALF_TURN) + 1
                return PlayStopTurn(from = pose, to = PlayStopPose(turn = halfTurns * HALF_TURN + QUARTER_TURN, morph = 1f))
            }
            val from = if (pose.morph == 1f && pose.turn.mod(FULL_TURN) < HALF_TURN) pose.copy(turn = pose.turn - HALF_TURN) else pose
            return PlayStopTurn(from = from, to = PlayStopPose(turn = (floor(from.turn / FULL_TURN) + 1) * FULL_TURN, morph = 0f))
        }
    }
}

private const val QUARTER_TURN = 90f
private const val HALF_TURN = 180f
private const val FULL_TURN = 360f
