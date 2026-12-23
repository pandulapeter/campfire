/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.svg

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SvgPathDataTest {

    @Test
    fun `the shorthand of minified paths is written out`() {
        assertEquals("M 1.0 2.0 L 3.0 4.0", SvgPathData.normalized("M1 2 3 4"))
        assertEquals("m 1.0 -2.5 l 0.5 1.0 z m 1.0 1.0", SvgPathData.normalized("m1-2.5.5 1zm1 1"))
        assertEquals("M 0.0 0.0 a 1.0 1.0 0.0 0 1 5.0 6.0", SvgPathData.normalized("M0 0a1 1 0 015 6"))
        assertEquals("M 0.0 0.0 C 1.0 1.0 2.0 2.0 3.0 3.0 C 4.0 4.0 5.0 5.0 60.0 6.0", SvgPathData.normalized("M0,0C1,1,2,2,3,3,4,4,5,5,6e1,6"))
        assertEquals("", SvgPathData.normalized("  "))
    }

    @Test
    fun `what is not path data to its end is none`() {
        listOf("h1", "M1", "M1 2 3", "M1 2 x", "M0 0a1 1 0 2 1 5 6", "M0 0z1", "M0 0 L NaN 1", "M0 0,,1 1", "1 2").forEach { assertNull(SvgPathData.normalized(it), it) }
    }
}
