/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class SectionArrangementTest {

    private val arrangements = SectionArrangements<String>()
    private val arrangement = arrangements.of(listOf("Verse", "Chorus"))

    @Test
    fun `a section changed keeps the places and stands in its own`() {
        assertSame(arrangement, arrangements.of(listOf("Verse", "Refrain")))
        assertEquals(listOf("Verse", "Refrain"), arrangement.sections)
    }

    @Test
    fun `a section added or removed lays the places out anew`() {
        assertNotSame(arrangement, arrangements.of(listOf("Verse", "Chorus", "Bridge")))
        assertNotSame(arrangement, arrangements.of(listOf("Verse")))
    }

    @Test
    fun `a drag holds its places until the sections change by it and the places after it are kept again`() {
        arrangement.isDragged = true
        assertSame(arrangement, arrangements.of(listOf("Verse", "Chorus")))
        val moved = arrangements.of(listOf("Chorus", "Verse"))
        assertNotSame(arrangement, moved)
        assertSame(moved, arrangements.of(listOf("Chorus", "Intro")))
    }
}
