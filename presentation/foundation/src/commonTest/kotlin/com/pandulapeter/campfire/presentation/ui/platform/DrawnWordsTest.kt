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

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class DrawnWordsTest {

    @Test
    fun `words copied with the chords drawn among them are told by their letters`() {
        assertTrue(isDrawnOf(words = "boat on the river", copied = "boat Am7on the riGver"))
    }

    @Test
    fun `the words themselves are left on the clipboard`() {
        assertFalse(isDrawnOf(words = "boat on the river", copied = "boat on the river"))
    }

    @Test
    fun `something else copied meanwhile is left on the clipboard`() {
        assertFalse(isDrawnOf(words = "boat on the river", copied = "https://example.com/a-long-address"))
    }
}
