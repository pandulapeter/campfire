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

import kotlin.system.exitProcess

/**
 * Ends the process from the main thread on macOS, and with [otherwise] anywhere else.
 *
 * As it ends, the virtual machine waits up to 300 ms for the threads that are in native code, and on macOS the main thread
 * always is, unless it is the one ending the process. Until that wait is over macOS hands the files and links the user opens
 * to this process, which can no longer open them. Without it the process is gone at once and macOS starts the app again for
 * them, so no other thread may be left in native code either (the listener of [claimSingleInstance] is closed for this).
 *
 * The thread is reached through reflection, like the packages of `TouchpadMagnification.kt` and for the same reasons.
 */
internal fun endProcess(otherwise: () -> Unit) {
    if (!isMacOs) return otherwise()
    try {
        Class.forName("sun.lwawt.macosx.CThreading").getMethod("executeOnAppKit", Runnable::class.java).invoke(null, Runnable { exitProcess(0) })
    } catch (exception: Exception) {
        println("The main thread is not available to end on: $exception")
        otherwise()
    }
}
