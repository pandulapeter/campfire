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

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** Keeps every gesture that starts while [isMoving] from what this holds, for a card being dealt, taken away, or uncovered. */
@Composable
fun Modifier.ignoringTouchesWhile(isMoving: () -> Boolean): Modifier {
    val currentIsMoving by rememberUpdatedState(isMoving)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // Asked when the finger comes down rather than for every event: a gesture that started on a screen
            // that had landed is the user's to finish, and one that started on a moving screen is not, even if
            // the screen lands before the finger is lifted. The down is consumed as well, or a child that does
            // not require an unconsumed down would still start its press ripple.
            if (currentIsMoving()) {
                down.consume()
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
    }
}
