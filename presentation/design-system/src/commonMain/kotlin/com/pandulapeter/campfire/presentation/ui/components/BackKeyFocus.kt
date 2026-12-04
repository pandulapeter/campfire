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

/**
 * Keeps the Back key from handing the focus to the focus target right after this, one that only hears keys and has text
 * fields inside. Android before 13 sends Back as a key, which Compose answers by moving the focus out of the focused
 * field to the nearest target around it and counts as handled, so the press would change nothing on screen instead of
 * going back.
 */
@Composable
fun Modifier.skippedByBackKey(): Modifier {
    // Only the key handler and the focus search read it, one right after the other, so it is no state.
    val backKey = remember { BackKey() }
    return onPreviewKeyEvent {
        backKey.isDown = it.key == Key.Back && it.type == KeyEventType.KeyDown
        false
    }.focusProperties { canFocus = !backKey.isDown }
}

private class BackKey {
    var isDown = false
}
