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

import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType

/**
 * Tells the swipes of a trackpad (or the turns of a wheel) apart. They arrive as steps with nothing to say where one ends,
 * its momentum included, so a swipe is over once no step has come for [SWIPE_PAUSE_MILLIS], by the time of the events.
 * Shared by everything that hears the same steps: an event told twice counts once.
 */
class WheelSwipes {

    /** The swipe the last step belongs to, a number of its own for each. */
    var current = 0
        private set

    /** Whether the last thing heard was a wheel's step rather than a press, so that what scrolls now is no finger's drag. */
    var isScrolling = false
        private set

    private var lastStepMillis = 0L

    fun onPointerEvent(event: PointerEvent) {
        when (event.type) {
            PointerEventType.Press -> isScrolling = false
            PointerEventType.Scroll -> onStep(event.changes.first().uptimeMillis)
        }
    }

    internal fun onStep(uptimeMillis: Long) {
        if (uptimeMillis - lastStepMillis > SWIPE_PAUSE_MILLIS) current++
        lastStepMillis = uptimeMillis
        isScrolling = true
    }
}

/** The pause after which Foundation, too, takes a wheel's next step for a new scroll; any longer would hold back a quick second swipe. */
private const val SWIPE_PAUSE_MILLIS = 50L
