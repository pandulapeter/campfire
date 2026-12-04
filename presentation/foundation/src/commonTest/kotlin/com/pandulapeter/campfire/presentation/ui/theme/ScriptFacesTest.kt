/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.theme

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScriptFacesTest {

    private val hebrew = scriptFaces.single { it.script == "Hebrew" }

    @Test
    fun `the runs of a script are its words alone and keep an emoji’s surrogate pair out whole`() {
        assertEquals(listOf(11..16), hebrew.runsIn("Hallelujah הללויה"))
        assertEquals(listOf(0..2, 4..6, 10..11), hebrew.runsIn("הבה נגי 🎸שׁ!"))
        assertEquals(emptyList(), hebrew.runsIn("Kalinka 🎸"))
        assertEquals(emptyList(), hebrew.runsIn(""))
    }

    @Test
    fun `no two faces cover the same character since the text engine would draw whichever was registered first`() {
        scriptFaces.forEach { face ->
            (scriptFaces - face).forEach { other ->
                assertTrue(face.ranges.none { range -> other.ranges.any { it.first <= range.last && range.first <= it.last } }, "$face and $other")
            }
        }
    }
}
