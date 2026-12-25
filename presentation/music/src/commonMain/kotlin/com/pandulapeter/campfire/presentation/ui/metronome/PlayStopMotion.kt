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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlin.math.roundToInt

/**
 * What moves a [PlayStopMark]: each change between playing and stopped is one [PlayStopTurn], played through once, or
 * dragged through by a back gesture that would stop what plays. Let go of, the gesture's turn plays on from where the
 * finger left it; called off, the mark goes back the way it came, the one time it turns counterclockwise, since nothing
 * was changed for it to show.
 */
@Stable
internal class PlayStopMotion(private var isPlaying: Boolean) {

    private var turn by mutableStateOf(PlayStopPose.atRest(isPlaying).let { PlayStopTurn(from = it, to = it) })
    private val fraction = Animatable(1f)

    /** Where the mark goes back to if the gesture dragging it is called off; null while none does. */
    private var draggedFrom: PlayStopPose? = null

    /** The mark's pose, to be read only while drawing. */
    val pose get() = turn.at(fraction.value)

    /**
     * Shows whether something plays ([isPlaying], already false while a gesture that would stop it is dragged) and how far
     * that gesture has come ([stopProgress], `ScreenPlayback.stopProgress`, 1 once it is let go of), returning once the
     * mark is at rest. Called again with every change of either, the call before it cancelled.
     */
    suspend fun show(isPlaying: Boolean, stopProgress: Float?) {
        val origin = draggedFrom
        val isDragged = stopProgress != null && stopProgress < 1f
        when {
            isPlaying && origin != null -> {
                draggedFrom = null
                this.isPlaying = true
                start(PlayStopTurn(from = pose, to = origin))
            }

            isPlaying != this.isPlaying -> {
                this.isPlaying = isPlaying
                val next = PlayStopTurn.of(pose, isPlaying)
                if (isDragged) {
                    // Caught mid-turn, it goes back to where that turn was going rather than to halfway through it.
                    draggedFrom = if (next.from.turn == pose.turn) turn.to else next.from
                }
                start(next)
            }

            // Called off, which is heard a frame before the button plays again: playing on meanwhile would twitch the mark
            // the wrong way first.
            origin != null && stopProgress == null -> repeat(CANCEL_FRAMES) { withFrameNanos { } }

            origin != null && !isDragged -> draggedFrom = null
        }
        if (isDragged && draggedFrom != null) return fraction.snapTo(stopProgress)
        // The timeline is linear, the easings being the turn's own, and only as long as what is left of it.
        fraction.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = ((1f - fraction.value) * DURATION_MILLIS).roundToInt(), easing = LinearEasing))
        draggedFrom = null
    }

    private suspend fun start(turn: PlayStopTurn) {
        this.turn = turn
        fraction.snapTo(0f)
    }

    private companion object {
        const val DURATION_MILLIS = 250
        const val CANCEL_FRAMES = 2
    }
}
