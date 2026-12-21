/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.pandulapeter.campfire.presentation.ui.songView.LyricLinePlacement
import kotlin.math.abs

/**
 * A lyric line's gestures on the Visual pane, in one detector so that a tap and a drag never both take a press: a press
 * released where it went down is [onTap] at that point, unless it stopped the page's fling ([isPageScrolling]); one on a chord ([chordAt]) moved sideways past the touch slop
 * drags it, [onDrag] following it by the distance from where it went down and [onDrop] at its release (null where the
 * drag was cancelled). A press moved up or down more than sideways is the page's scroll, left to it.
 *
 * Heard before what the line holds, so that on a line typed into a tap or a drag on its chord row is this detector's
 * alone, taken from the field under it; a press the field answers itself ([isLeftToField], its words) is left to it.
 * Every other press is told to [onPressed] as it goes down, before the app's root would end the typing of another line
 * for it: what the press makes of this line (typing, a chord opened) is decided at its release.
 */
internal fun Modifier.lyricLineGestures(
    placement: LyricLinePlacement,
    isPageScrolling: () -> Boolean,
    chordAt: (Offset) -> Int?,
    isLeftToField: (Offset) -> Boolean,
    onPressed: () -> Unit,
    onTap: (Offset) -> Unit,
    onDragStarted: (chord: Int) -> Unit,
    onDrag: (distance: Float) -> Unit,
    onDrop: (distance: Float?) -> Unit,
) = pointerInput(placement) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (isLeftToField(down.position)) return@awaitEachGesture
        onPressed()
        // Read before the page hears the press, which stops its fling: a press that stops one is no tap.
        val stopsFling = isPageScrolling()
        val chord = chordAt(down.position)
        var distance: Float? = null
        while (true) {
            val pointer = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            val moved = pointer.position - down.position
            if (!pointer.pressed) {
                if (distance != null) {
                    pointer.consume()
                    onDrop(distance)
                    distance = null
                } else if (abs(moved.x) <= viewConfiguration.touchSlop && abs(moved.y) <= viewConfiguration.touchSlop) {
                    pointer.consume()
                    if (!stopsFling) onTap(down.position)
                }
                break
            }
            if (distance == null) {
                if (pointer.isConsumed || abs(moved.y) > viewConfiguration.touchSlop && abs(moved.y) >= abs(moved.x)) break
                if (chord != null && abs(moved.x) > viewConfiguration.touchSlop) {
                    distance = moved.x
                    onDragStarted(chord)
                }
            }
            if (distance != null) {
                pointer.consume()
                distance = moved.x
                onDrag(moved.x)
            }
        }
        if (distance != null) onDrop(null)
    }
}
