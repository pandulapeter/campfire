/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.pageSong

import kotlin.test.Test
import kotlin.test.assertEquals

class TextLinesTest {

    @Test
    fun `a text is parted at every line break a display shows - soft ones included`() {
        assertEquals(listOf("a", "b", "c", "d", "e", "f", "g", ""), textLinesOf("a\r\nb\rc\nd\u000Be\u2028f\u2029g\u0085"))
        assertEquals(listOf(""), textLinesOf(""))
        assertEquals(listOf("", ""), textLinesOf("\r\n"))
    }
}
