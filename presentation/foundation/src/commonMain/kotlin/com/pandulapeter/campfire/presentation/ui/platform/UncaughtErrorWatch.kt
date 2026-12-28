/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import kotlin.concurrent.Volatile

/**
 * Remembers, past the end of the process, that an error nothing caught was seen while the watch was [isOn]. Told by the error
 * itself rather than by how the app ended: on the desktop and the web the app may go on after one, and most endings without a
 * way out (a reload, a forced quit, the system) follow none. Nothing in the run that saw the error takes the note back.
 */
interface UncaughtErrorWatch {

    var isOn: Boolean

    /** Whether such an error was seen, by this process or by one before it, since the last [forget]. */
    val hasSeenError: Boolean

    fun forget()
}

/**
 * The watch the handlers `installProcessLog` sets up report to. What they never see leaves no note: a process the system ends,
 * one that hangs, an error in native code.
 */
object ProcessErrorWatch : UncaughtErrorWatch {

    @Volatile
    override var isOn = false

    override val hasSeenError get() = hasErrorNote()

    override fun forget() = forgetErrorNote()

    /** Called on the thread the error is ending, before anything that may itself fail. */
    internal fun onUncaughtError() {
        if (isOn) writeErrorNote()
    }
}

/** Written before it returns, since the process may end right after; one that cannot be written is only lost. */
internal expect fun writeErrorNote()

internal expect fun hasErrorNote(): Boolean

internal expect fun forgetErrorNote()
