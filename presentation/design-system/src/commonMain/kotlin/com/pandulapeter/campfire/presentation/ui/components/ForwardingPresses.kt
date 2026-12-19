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

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CancellationException

/**
 * Takes the touches of an area larger than the control it belongs to and forwards each press into that control's
 * [interactionSource], which draws it, calling [onTap] on a tap. The area takes no part in the semantics: screen readers
 * and the keyboard find the control itself.
 *
 * @param pressOrigin Where the area's top left is in the control that draws the press, read as a press starts.
 */
@Composable
fun Modifier.forwardingPresses(
    interactionSource: MutableInteractionSource,
    pressOrigin: () -> Offset = { Offset.Zero },
    onTap: () -> Unit,
): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    val currentPressOrigin by rememberUpdatedState(pressOrigin)
    return pointerInput(interactionSource) {
        detectTapGestures(
            onPress = { offset -> forwardPress(interactionSource, PressInteraction.Press(offset + currentPressOrigin())) { tryAwaitRelease() } },
            onTap = { currentOnTap() },
        )
    }
}

/**
 * Emits [press] into [interactionSource] and ends it as [awaitRelease] answers, released or cancelled. The area leaving
 * the screen while held (its item removed, the list recomposed away) cancels the wait itself, and the press is cancelled
 * then too: the source outlives the area, and a press never ended stays drawn until the next one. Sent with `tryEmit`,
 * which needs no coroutine, the cancelled one being unable to suspend.
 */
internal suspend fun forwardPress(interactionSource: MutableInteractionSource, press: PressInteraction.Press, awaitRelease: suspend () -> Boolean) {
    interactionSource.emit(press)
    val isReleased = try {
        awaitRelease()
    } catch (exception: CancellationException) {
        interactionSource.tryEmit(PressInteraction.Cancel(press))
        throw exception
    }
    interactionSource.emit(if (isReleased) PressInteraction.Release(press) else PressInteraction.Cancel(press))
}
