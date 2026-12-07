/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.platform.BeatTap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BeatTapsTest {

    private fun beat(level: BeatLevel, isSubdivision: Boolean = false, isClickSounding: Boolean = true) = MetronomeBeat(
        beatIndex = 0,
        barIndex = 0,
        level = level,
        isSubdivision = isSubdivision,
        isClickSounding = isClickSounding,
    )

    @Test
    fun `a sounding click is felt by its level`() {
        assertEquals(BeatTap.ACCENT, beatTapOf(beat(BeatLevel.ACCENT)))
        assertEquals(BeatTap.BEAT, beatTapOf(beat(BeatLevel.NORMAL)))
        assertEquals(BeatTap.SUBDIVISION, beatTapOf(beat(BeatLevel.ACCENT, isSubdivision = true)))
    }

    @Test
    fun `a muted beat and its subdivisions are not felt`() {
        assertNull(beatTapOf(beat(BeatLevel.MUTED)))
        assertNull(beatTapOf(beat(BeatLevel.MUTED, isSubdivision = true)))
    }

    @Test
    fun `a click switched off under a backing is not felt`() {
        assertNull(beatTapOf(beat(BeatLevel.ACCENT, isClickSounding = false)))
        assertNull(beatTapOf(beat(BeatLevel.NORMAL, isSubdivision = true, isClickSounding = false)))
    }
}
