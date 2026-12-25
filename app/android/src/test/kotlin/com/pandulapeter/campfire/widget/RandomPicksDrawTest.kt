/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.widget

import androidx.datastore.preferences.core.preferencesOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

class RandomPicksDrawTest {

    private val minute = 60 * 1000L
    private val now = 1_000 * 60 * minute

    private fun drawnAt(time: Long) = preferencesOf(
        WidgetState.RANDOM_PICKS_SEED to 7L,
        WidgetState.RANDOM_PICKS_DRAWN_AT to time,
        WidgetState.RANDOM_PICKS_COUNT to 3,
    )

    @Test
    fun `a widget never drawn draws its picks`() {
        assertNotNull(preferencesOf().withFreshRandomPicks(now)[WidgetState.RANDOM_PICKS_SEED])
    }

    @Test
    fun `a second drawing at the same time keeps the picks of the first`() {
        val first = preferencesOf().withFreshRandomPicks(now)
        assertEquals(first, first.withFreshRandomPicks(now + 5))
    }

    @Test
    fun `the hourly update draws new picks and leaves the widget’s settings`() {
        val updated = drawnAt(now - 60 * minute + 1).withFreshRandomPicks(now)
        assertNotEquals(7L, updated[WidgetState.RANDOM_PICKS_SEED])
        assertEquals(now, updated[WidgetState.RANDOM_PICKS_DRAWN_AT])
        assertEquals(3, updated[WidgetState.RANDOM_PICKS_COUNT])
    }

    @Test
    fun `picks from after the present are drawn again once the clock was set back`() =
        assertEquals(now, drawnAt(now + 60 * minute).withFreshRandomPicks(now)[WidgetState.RANDOM_PICKS_DRAWN_AT])
}
