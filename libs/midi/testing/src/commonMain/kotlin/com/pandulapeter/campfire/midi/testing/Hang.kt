/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.testing

import kotlinx.coroutines.CompletableDeferred

/**
 * A driver that stops answering. A call that meets it waits until [release], cancelled or not, as one into native code
 * does, so a test releases every hang it started, or its own scope never ends.
 */
class Hang internal constructor() {

    private var gate: CompletableDeferred<Unit>? = null

    /** Makes every call from now on wait. */
    fun start() {
        if (gate == null) gate = CompletableDeferred()
    }

    /** Lets the calls that wait go on, and those after them through. */
    fun release() {
        gate?.complete(Unit)
        gate = null
    }

    internal suspend fun pass() {
        gate?.await()
    }
}
