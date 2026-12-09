/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds

/**
 * Tells the app it is back in front ([onReturned]) when the window regains the focus after the machine slept, or after
 * a long while unfocused. Compose reports a return (ON_START) only when a minimized window is restored, and a machine
 * put to sleep with the window open reports nothing at all, while the change feed's held poll died with the network:
 * Dropbox's would go unnoticed for the six minutes of its socket bound. The return's run clears the watch point, which
 * ends that poll, and its end starts a new one. A sleep is the wall clock moving on further than the monotonic one, which
 * stops while the machine sleeps on macOS and Linux; Windows' does not, where the lock screen's taking of the focus makes
 * it the long while unfocused instead.
 */
internal class WakeReturn(private val onReturned: () -> Unit) : WindowFocusListener {

    private var lostAtWallClock = 0L
    private var lostAtMonotonic = 0L

    override fun windowLostFocus(event: WindowEvent) {
        lostAtWallClock = System.currentTimeMillis()
        lostAtMonotonic = System.nanoTime()
    }

    override fun windowGainedFocus(event: WindowEvent) {
        if (lostAtWallClock == 0L) return
        val away = (System.currentTimeMillis() - lostAtWallClock).milliseconds
        val slept = away - (System.nanoTime() - lostAtMonotonic).nanoseconds
        if (slept < SLEEP_GAP && away < LONG_AWAY) return
        println("Sync: the window is back after ${if (slept >= SLEEP_GAP) "a sleep" else "a long while unfocused"}")
        onReturned()
    }

    private companion object {
        val SLEEP_GAP = 1.minutes
        val LONG_AWAY = 5.minutes
    }
}
