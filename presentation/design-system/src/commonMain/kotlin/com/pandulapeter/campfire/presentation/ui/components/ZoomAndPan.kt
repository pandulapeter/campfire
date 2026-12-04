/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import com.pandulapeter.campfire.presentation.ui.platform.wheelNotchDistance
import com.pandulapeter.campfire.presentation.ui.platform.wheelNotches
import kotlin.math.abs
import kotlin.math.pow

/**
 * The gestures of something looked at closely, the print preview's page and an opened picture: a pinch or Ctrl / Cmd and
 * a scroll zooms it, a drag or a plain scroll moves it once it is zoomed. `transformable` hears the fingers, the drags,
 * a trackpad's own gestures on Android and iOS, and Ctrl with a scroll, which it takes whether or not it was consumed, so
 * only what it leaves is added here: a scroll without Ctrl. The pinches a window hears never get here
 * (`FontScaleController.magnifyByTouchpad`).
 *
 * @param canPan Whether there is anything to move; a scroll is left to what is around it otherwise.
 * @param onTransform Called with the point to zoom around, the zoom's factor, and the movement.
 * @param onScroll Moves by a scroll, and answers whether anything moved: one that met the edge scrolls what is around it.
 */
@Composable
fun Modifier.zoomAndPan(
    canPan: () -> Boolean,
    onTransform: (centroid: Offset, zoom: Float, pan: Offset) -> Unit,
    onScroll: (pan: Offset) -> Boolean,
): Modifier {
    val currentCanPan by rememberUpdatedState(canPan)
    val currentOnTransform by rememberUpdatedState(onTransform)
    val currentOnScroll by rememberUpdatedState(onScroll)
    val notchDistance = with(LocalDensity.current) { wheelNotchDistance.toPx() }
    val trackpad = remember { TrackpadPan() }
    val transformableState = rememberTransformableState { centroid, zoom, pan, _ ->
        if (trackpad.isZooming && pan != Offset.Zero) {
            currentOnTransform(centroid, scrollZoom(-pan.y / notchDistance), Offset.Zero)
        } else {
            currentOnTransform(centroid, zoom, pan)
        }
    }
    return transformable(transformableState, canPan = { currentCanPan() }).pointerInput(notchDistance) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                trackpad.isZooming = event.isTrackpadPan && (event.keyboardModifiers.isMetaPressed || event.keyboardModifiers.isCtrlPressed)
                if (event.type != PointerEventType.Scroll || event.keyboardModifiers.isCtrlPressed) continue
                val notches = event.wheelNotches()
                val isTaken = if (event.keyboardModifiers.isMetaPressed) {
                    currentOnTransform(event.changes.first().position, scrollZoom(notches.y), Offset.Zero)
                    true
                } else {
                    // A sideways scroll stays here even at the edge, where a browser would go back a page with it.
                    currentCanPan() && (currentOnScroll(-notches * notchDistance) || abs(notches.x) > abs(notches.y))
                }
                if (isTaken) event.changes.forEach { it.consume() }
            }
        }
    }
}

/** Reports where the pointer is over the element while it hovers or presses, and null once it has left. */
fun Modifier.trackPointer(onPosition: (Offset?) -> Unit) = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            onPosition(if (event.type == PointerEventType.Exit) null else event.changes.first().position)
        }
    }
}

/**
 * Whether a trackpad's scroll on Android and iOS is a zoom, Ctrl or Cmd being held: `transformable` takes it for a movement
 * with Cmd, and on iOS with Ctrl too.
 */
private class TrackpadPan {
    var isZooming = false
}

private val PointerEvent.isTrackpadPan
    get() = type == PointerEventType.PanStart || type == PointerEventType.PanMove || type == PointerEventType.PanEnd

/** The zoom of a scroll by [notches], towards the user zooming out. */
private fun scrollZoom(notches: Float) = WHEEL_ZOOM_BASE.pow(-notches)

private const val WHEEL_ZOOM_BASE = 1.15f
