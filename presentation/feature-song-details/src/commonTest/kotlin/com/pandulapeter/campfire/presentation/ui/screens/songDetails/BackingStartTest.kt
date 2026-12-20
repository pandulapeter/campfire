/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackingStartTest {

    @Test
    fun `a backing has just started through its count-in and its first bars`() {
        val start = BackingStart(scrollState = null, firstBar = 8)
        assertTrue(start.isJustStarted)
        start.heard(8)
        start.heard(8 + JUST_STARTED_BARS - 1)
        assertTrue(start.isJustStarted)
        start.heard(8 + JUST_STARTED_BARS)
        assertFalse(start.isJustStarted)
    }

    @Test
    fun `a backing moved to another section was meant and stays so back at its first bar`() {
        val start = BackingStart(scrollState = null, firstBar = 8)
        start.heard(2)
        start.heard(8)
        assertFalse(start.isJustStarted)
    }

    @Test
    fun `a start whose section is not known counts from the first bar heard`() {
        val start = BackingStart(scrollState = null, firstBar = null)
        start.heard(5)
        assertTrue(start.isJustStarted)
        start.heard(5 + JUST_STARTED_BARS)
        assertFalse(start.isJustStarted)
    }
}
