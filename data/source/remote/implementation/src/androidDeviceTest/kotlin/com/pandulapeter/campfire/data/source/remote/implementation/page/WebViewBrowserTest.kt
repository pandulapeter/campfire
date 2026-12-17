/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.page

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

internal class WebViewBrowserTest {

    /** `chrome://crash` is the address a `WebView` ends its page's process for. A failure here ends the tests' own process. */
    @Test
    fun `a page whose process ends has failed to load and takes nothing down with it`() = runBlocking {
        val browser = WebViewBrowser.create(InstrumentationRegistry.getInstrumentation().targetContext)
        browser.open("chrome://crash")

        val look = withTimeout(30.seconds) {
            var look = browser.look()
            while (!look.hasFailed) {
                delay(100.milliseconds)
                look = browser.look()
            }
            look
        }

        assertNull(look.snapshot)
        assertFalse(look.isUnreachable)
        browser.close()
    }
}
