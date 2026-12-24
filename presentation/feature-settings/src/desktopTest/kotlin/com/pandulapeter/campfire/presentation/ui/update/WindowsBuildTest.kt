/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WindowsBuildTest {

    @Test
    fun `the build is read from what the registry query prints`() {
        val output = "\r\nHKEY_LOCAL_MACHINE\\SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion\r\n    CurrentBuildNumber    REG_SZ    22631\r\n\r\n"
        assertEquals("22631", windowsBuildOf(output))
    }

    @Test
    fun `an error printed instead names no build`() {
        assertNull(windowsBuildOf("ERROR: The system was unable to find the specified registry key or value."))
    }
}
