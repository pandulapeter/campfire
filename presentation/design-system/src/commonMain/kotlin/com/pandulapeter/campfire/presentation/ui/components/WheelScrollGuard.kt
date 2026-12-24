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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity

/**
 * Keeps a mouse wheel or a trackpad scrolling the content from moving the container around it: a sheet, or the pager a
 * page scrolls sideways in. Foundation dispatches their steps as user input, as it does a finger's drag, so once the
 * content reaches its end what is left of each step moves the container. A sheet would stay wherever the last step left
 * it, part of the way down, since a wheel never lets go for it to settle; a pager would turn the page by the momentum of
 * the swipe that scrolled to the end. What the content leaves over of a wheel's steps and of the fling Foundation ends
 * them with is taken here, between the content and the container. A finger still drags the container by its content.
 *
 * Foundation can end the content's scroll between two steps of one swipe, and the steps after that, which content at its
 * end does not take, would go to the container as events of their own. So the rest of a swipe the content took a step of
 * is held here too, until a pause of [SWIPE_PAUSE_MILLIS]. A swipe begun with the content already at its end moves the
 * container from its first step.
 *
 * Goes before the content's scroll containers in the modifiers: it has to see each wheel event before they do, on the
 * initial pass, and after them on the main one, and be their nested scroll parent.
 */
@Composable
fun Modifier.keepingWheelScrollsInside(): Modifier {
    val connection = remember { WheelScrollConnection() }
    return pointerInput(connection) {
        awaitPointerEventScope {
            var isContentSwipe = false
            var lastStepMillis = 0L
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press) connection.isWheelScrolling = false
                if (event.type != PointerEventType.Scroll) continue
                connection.isWheelScrolling = true
                val stepMillis = event.changes.first().uptimeMillis
                if (stepMillis - lastStepMillis > SWIPE_PAUSE_MILLIS) isContentSwipe = false
                lastStepMillis = stepMillis
                // Taken before it came here: the container is already moving, and the swipe is its own.
                if (event.changes.any { it.isConsumed }) {
                    isContentSwipe = false
                    continue
                }
                val offered = awaitPointerEvent(PointerEventPass.Main)
                if (offered.changes.any { it.isConsumed }) {
                    isContentSwipe = true
                } else if (isContentSwipe) {
                    offered.changes.forEach { it.consume() }
                }
            }
        }
    }.nestedScroll(connection)
}

private class WheelScrollConnection : NestedScrollConnection {
    var isWheelScrolling = false

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
        if (isWheelScrolling && source == NestedScrollSource.UserInput) available else Offset.Zero

    override suspend fun onPostFling(consumed: Velocity, available: Velocity) =
        if (isWheelScrolling) available else Velocity.Zero
}

/** The pause after which Foundation, too, takes a wheel's next step for a new scroll; any longer would hold back a quick second swipe. */
private const val SWIPE_PAUSE_MILLIS = 50L
