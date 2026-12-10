/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import kotlin.test.Test
import kotlin.test.assertEquals

class ChangedStretchTest {

    @Test
    fun `the stretch is what lies between the shared ends`() {
        assertEquals(ChangedStretch(start = 5, beforeEnd = 5, afterEnd = 7), ChangedStretch.of("abc x def", "abc xyz def"))
        assertEquals(ChangedStretch(start = 3, beforeEnd = 3, afterEnd = 3), ChangedStretch.of("abc", "abc"))
    }

    @Test
    fun `a repeated letter is never counted at both ends`() =
        assertEquals(ChangedStretch(start = 2, beforeEnd = 2, afterEnd = 3), ChangedStretch.of("aa", "aaa"))

    @Test
    fun `an offset after the stretch moves with it — one before stays — one inside goes to its start`() {
        val stretch = ChangedStretch.of("abc x def", "abc yz def")
        assertEquals(2, stretch.moved(2))
        assertEquals(9, stretch.moved(8))
        assertEquals(6, stretch.moved(5))
        assertEquals(4, ChangedStretch.of("abc xx def", "abc y def").moved(5))
    }
}
