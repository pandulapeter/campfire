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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Keeps the Back key from handing the focus to the focus target right after this, one that only hears keys and has text
 * fields inside. Android before 13 sends Back as a key, which Compose answers by moving the focus out of the focused
 * field to the nearest target around it and counts as handled, so the press would change nothing on screen instead of
 * going back. The refusal ends with the next key, or a moment after the press where its release never arrives (the
 * press closed what held the focus, or the keyboard took it), so the target is not left unreachable.
 */
@Composable
fun Modifier.skippedByBackKey(): Modifier {
    // Only the key handler and the focus search read it, one right after the other, so it is no state.
    val backKey = remember { BackKey(TimeSource.Monotonic) }
    return onPreviewKeyEvent {
        backKey.onKey(isBackDown = it.key == Key.Back && it.type == KeyEventType.KeyDown)
        false
    }.focusProperties { canFocus = !backKey.refusesFocus }
}

/** Whether the focus is refused: from a Back press until the next key, or for [BACK_PRESS_REFUSAL] at most. */
internal class BackKey(private val timeSource: TimeSource) {
    private var pressedAt: TimeMark? = null

    fun onKey(isBackDown: Boolean) {
        pressedAt = if (isBackDown) timeSource.markNow() else null
    }

    val refusesFocus get() = pressedAt?.let { it.elapsedNow() < BACK_PRESS_REFUSAL } == true
}

/** Far longer than the focus search a Back press starts within its own dispatch takes, even on a slow device. */
private val BACK_PRESS_REFUSAL = 1.seconds
