/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import kotlin.test.Test
import kotlin.test.assertEquals

class ChangedRangeTest {

    @Test
    fun `a chord changed in a bar is the only stretch replaced`() =
        assertEquals(ChangedRange(start = 2, oldEnd = 3, newEnd = 4), changedRangeOf("| G . |", "| Am . |"))

    @Test
    fun `a repeated letter is never counted at both ends`() =
        assertEquals(ChangedRange(start = 2, oldEnd = 2, newEnd = 3), changedRangeOf("aa", "aaa"))

    @Test
    fun `equal texts change nothing`() =
        assertEquals(ChangedRange(start = 4, oldEnd = 4, newEnd = 4), changedRangeOf("text", "text"))
}
