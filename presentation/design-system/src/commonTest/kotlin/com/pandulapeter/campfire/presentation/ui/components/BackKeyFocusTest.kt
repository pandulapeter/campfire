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

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class BackKeyFocusTest {

    @Test
    fun `the focus is refused right after a Back press`() {
        val backKey = BackKey(TestTimeSource())
        backKey.onKey(isBackDown = true)
        assertTrue(backKey.refusesFocus)
    }

    @Test
    fun `the focus is taken again once the Back key is released`() {
        val backKey = BackKey(TestTimeSource())
        backKey.onKey(isBackDown = true)
        backKey.onKey(isBackDown = false)
        assertFalse(backKey.refusesFocus)
    }

    @Test
    fun `the focus is taken again when the release of a Back press never arrives`() {
        val timeSource = TestTimeSource()
        val backKey = BackKey(timeSource)
        backKey.onKey(isBackDown = true)
        timeSource += 2.seconds
        assertFalse(backKey.refusesFocus)
    }
}
