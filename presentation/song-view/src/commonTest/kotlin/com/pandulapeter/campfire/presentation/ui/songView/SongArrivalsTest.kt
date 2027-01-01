/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class SongArrivalsTest {

    @Test
    fun `a song just opened has no arrival whether its chord rows are kept or not`() = listOf(true, false).forEach { keepsChordRows ->
        assertNull(SongArrivals(keepsChordRows).after(notationArrival = null, keepsChordRows = keepsChordRows))
    }

    @Test
    fun `a tune already rendered as the song opens has arrived`() {
        assertNotNull(SongArrivals(keepsChordRows = false).after(notationArrival = "tune", keepsChordRows = false))
    }

    @Test
    fun `the chord rows coming and going are an arrival each`() {
        val arrivals = SongArrivals(keepsChordRows = false)
        val opened = arrivals.after(notationArrival = null, keepsChordRows = false)
        val apart = arrivals.after(notationArrival = null, keepsChordRows = true)
        val together = arrivals.after(notationArrival = null, keepsChordRows = false)
        assertNotEquals(opened, apart)
        assertNotNull(together)
        assertNotEquals(apart, together)
    }

    @Test
    fun `a tune rendered again is no arrival`() {
        val arrivals = SongArrivals(keepsChordRows = false)
        val rendered = arrivals.after(notationArrival = "tune", keepsChordRows = false)
        assertSame(rendered, arrivals.after(notationArrival = null, keepsChordRows = false))
    }
}
