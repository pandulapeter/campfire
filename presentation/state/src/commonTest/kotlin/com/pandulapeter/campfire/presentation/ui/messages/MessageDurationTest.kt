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

import androidx.compose.material3.SnackbarDuration
import kotlin.test.Test
import kotlin.test.assertEquals

class MessageDurationTest {

    @Test
    fun `a sentence stays for the short time`() =
        assertEquals(SnackbarDuration.Short, messageDurationOf("x".repeat(100), isActedOn = false))

    @Test
    fun `a paragraph and several lines and what asks for something to be done stay longer`() {
        assertEquals(SnackbarDuration.Long, messageDurationOf("x".repeat(101), isActedOn = false))
        assertEquals(SnackbarDuration.Long, messageDurationOf("One\nTwo", isActedOn = false))
        assertEquals(SnackbarDuration.Long, messageDurationOf("Deleted", isActedOn = true))
    }
}
