/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.messages

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MessageSqueezeTest {

    @Test
    fun `a message with half the bar to itself keeps its action beside it`() {
        assertFalse(isMessageSqueezed(width = 336f, longestWordWidth = 90f, minMessageWidth = 140f, actionWidth = 168f))
    }

    @Test
    fun `an action that leaves the message under a third of the bar goes under it`() {
        assertTrue(isMessageSqueezed(width = 336f, longestWordWidth = 60f, minMessageWidth = 140f, actionWidth = 240f))
    }

    @Test
    fun `an action that leaves less than the longest word goes under the message`() {
        assertTrue(isMessageSqueezed(width = 336f, longestWordWidth = 180f, minMessageWidth = 140f, actionWidth = 168f))
    }

    @Test
    fun `an action that leaves less than the least width of a message goes under it`() {
        assertTrue(isMessageSqueezed(width = 336f, longestWordWidth = 90f, minMessageWidth = 280f, actionWidth = 168f))
    }
}
