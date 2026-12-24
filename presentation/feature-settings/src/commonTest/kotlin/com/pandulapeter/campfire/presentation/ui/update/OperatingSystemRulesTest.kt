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

import com.pandulapeter.campfire.presentation.ui.platform.AppBuild
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OperatingSystemRulesTest {

    @Test
    fun `an operating system older than the minimum is not supported`() {
        assertFalse(isOperatingSystemSupported(minimum = "16.0", running = "15.8.3"))
        assertFalse(isOperatingSystemSupported(minimum = "30", running = "29"))
        assertFalse(isOperatingSystemSupported(minimum = "10.0.22000.0", running = "10.0.19045"))
    }

    @Test
    fun `the minimum itself and anything newer is supported`() {
        assertTrue(isOperatingSystemSupported(minimum = "16.0", running = "16"))
        assertTrue(isOperatingSystemSupported(minimum = "9.0", running = "10.1"))
        assertTrue(isOperatingSystemSupported(minimum = "10.0.22000.0", running = "10.0.22000"))
    }

    @Test
    fun `what is not known or not readable counts as supported`() {
        assertTrue(isOperatingSystemSupported(minimum = null, running = "15.8"))
        assertTrue(isOperatingSystemSupported(minimum = "16.0", running = null))
        assertTrue(isOperatingSystemSupported(minimum = "newest", running = "15.8"))
    }

    @Test
    fun `an operating system is named the way its users know it`() {
        assertEquals("iOS 16", operatingSystemName(AppBuild.IOS, "16.0"))
        assertEquals("iOS 16.4", operatingSystemName(AppBuild.IOS, "16.4"))
        assertEquals("macOS 13", operatingSystemName(AppBuild.MACOS, "13.0"))
        assertEquals("Android 9", operatingSystemName(AppBuild.ANDROID, "28"))
        assertEquals("Android 11", operatingSystemName(AppBuild.ANDROID, "30"))
        assertEquals("Android 12L", operatingSystemName(AppBuild.ANDROID, "32"))
        assertEquals("Android 16", operatingSystemName(AppBuild.ANDROID, "36"))
        assertEquals("Windows 11", operatingSystemName(AppBuild.WINDOWS, "10.0.22000.0"))
        assertEquals("Windows 11 (26100)", operatingSystemName(AppBuild.WINDOWS, "10.0.26100.0"))
        assertEquals("Windows 10 (19045)", operatingSystemName(AppBuild.WINDOWS, "10.0.19045.0"))
    }
}
