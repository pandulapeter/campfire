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

import java.nio.file.Files
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

/** An error really let through a thread, over the handler the desktop and Android install. */
class ProcessErrorWatchTest {

    @Test
    fun `an uncaught error is noted only while the watch is on and until it is forgotten`() {
        val out = System.out
        val err = System.err
        val handler = Thread.getDefaultUncaughtExceptionHandler()
        try {
            // In place of the handler the test runner may have, which would report the error as its own.
            Thread.setDefaultUncaughtExceptionHandler { _, _ -> }
            installProcessLog(Files.createTempDirectory("campfire-log").toFile(), processId = 1)
            val seen = listOf(false, true).map { isOn ->
                ProcessErrorWatch.isOn = isOn
                thread { error("Nothing catches this.") }.join()
                ProcessErrorWatch.hasSeenError
            }
            ProcessErrorWatch.isOn = false
            assertEquals(listOf(false, true), seen)
            assertEquals(true, ProcessErrorWatch.hasSeenError)
            ProcessErrorWatch.forget()
            assertEquals(false, ProcessErrorWatch.hasSeenError)
        } finally {
            ProcessErrorWatch.isOn = false
            System.setOut(out)
            System.setErr(err)
            Thread.setDefaultUncaughtExceptionHandler(handler)
        }
    }
}
