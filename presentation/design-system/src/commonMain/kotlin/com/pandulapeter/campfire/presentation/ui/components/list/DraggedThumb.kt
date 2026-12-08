/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The thumb of a [FastScroller] while a pointer holds it: where the pointer has put it, and the end of the track it is
 * held against, decided by where the pointer asked it to be rather than where it could go.
 *
 * It keeps the [height] it was taken at for as long as it is held. A free thumb's height follows the estimated size of
 * the list, which changes with the rows on screen, and the list is scrolled to the share of the track beside the thumb
 * that lies above it: were the height to follow the list during a drag, every scroll would change the share it was
 * scrolled to, and a short list of rows of very different heights (a few songs and the tall hint on importing) would
 * flip between two positions on every move of a finger resting near its end.
 */
internal class DraggedThumb(
    val height: Float,
    top: Float,
    trackHeight: Int,
) {
    var top by mutableFloatStateOf(top)
        private set
    var end by mutableStateOf(trackEnd(top, range(trackHeight)))
        private set

    /** The share of the track above the thumb, or null if it fills the track. */
    fun fraction(trackHeight: Int): Float? = range(trackHeight).takeIf { it > 0f }?.let { top / it }

    /** Moves the thumb by [delta] pixels, within the track, and returns the share of the track above it. */
    fun dragBy(delta: Float, trackHeight: Int): Float {
        val range = range(trackHeight)
        if (range <= 0f) return 0f
        val requestedTop = top + delta
        end = trackEnd(requestedTop, range)
        top = requestedTop.coerceIn(0f, range)
        return top / range
    }

    private fun range(trackHeight: Int) = trackHeight - height

    private fun trackEnd(top: Float, range: Float) = when {
        range <= 0f -> null
        top <= 0f -> TrackEnd.TOP
        top >= range -> TrackEnd.BOTTOM
        else -> null
    }
}
