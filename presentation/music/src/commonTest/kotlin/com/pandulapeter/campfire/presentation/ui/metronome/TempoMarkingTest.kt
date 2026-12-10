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

import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlin.test.Test
import kotlin.test.assertEquals

class TempoMarkingTest {

    @Test
    fun `a compound meter is marked by its felt beat a third of its clicks`() {
        assertEquals("Andante", tempoMarking(236, TimeSignature(6, 8)))
        assertEquals("Largo", tempoMarking(120, TimeSignature(12, 8)))
    }

    @Test
    fun `a simple meter or none is marked by its clicks`() {
        assertEquals("Prestissimo", tempoMarking(236, TimeSignature(4, 4)))
        assertEquals("Moderato", tempoMarking(90, TimeSignature(3, 8)))
        assertEquals("Prestissimo", tempoMarking(236, null))
    }
}
