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

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Lets no press or drag reach what it is applied to, and no gesture of what is around it start on it; a wheel still scrolls it.
 *
 * @param isIgnoring Whether a press beginning now is ignored, asked at the press rather than composed, so that the one right
 *   after what changed it is too. A press under way ends as it began.
 */
fun Modifier.ignoresPresses(isIgnoring: () -> Boolean = { true }) = pointerInput(isIgnoring) {
    awaitPointerEventScope {
        var isIgnored = isIgnoring()
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.none { it.previousPressed }) isIgnored = isIgnoring()
            if (isIgnored && event.type != PointerEventType.Scroll) event.changes.forEach { it.consume() }
        }
    }
}
