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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
 * is held here too, until the swipe is over ([WheelSwipes]). A swipe begun with the content already at its end moves the
 * container from its first step.
 *
 * Goes before the content's scroll containers in the modifiers: it has to see each wheel event before they do, on the
 * initial pass, and after them on the main one, and be their nested scroll parent.
 *
 * @param isHeldByContainer Whether the swipe being made is the container's, whose remaining steps the content is not to
 * scroll by either.
 */
@Composable
fun Modifier.keepingWheelScrollsInside(
    swipes: WheelSwipes = remember { WheelSwipes() },
    isHeldByContainer: () -> Boolean = { false },
): Modifier {
    val connection = remember(swipes) { WheelScrollConnection(swipes) }
    val currentIsHeldByContainer by rememberUpdatedState(isHeldByContainer)
    return pointerInput(connection) {
        awaitPointerEventScope {
            var contentSwipe = -1
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                swipes.onPointerEvent(event)
                // One taken before it came here is moving the container already.
                if (event.type != PointerEventType.Scroll || event.changes.any { it.isConsumed }) continue
                if (currentIsHeldByContainer()) {
                    event.changes.forEach { it.consume() }
                    continue
                }
                val offered = awaitPointerEvent(PointerEventPass.Main)
                if (offered.changes.any { it.isConsumed }) {
                    contentSwipe = swipes.current
                } else if (contentSwipe == swipes.current) {
                    offered.changes.forEach { it.consume() }
                }
            }
        }
    }.nestedScroll(connection)
}

private class WheelScrollConnection(private val swipes: WheelSwipes) : NestedScrollConnection {

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
        if (swipes.isScrolling && source == NestedScrollSource.UserInput) available else Offset.Zero

    override suspend fun onPostFling(consumed: Velocity, available: Velocity) =
        if (swipes.isScrolling) available else Velocity.Zero
}
