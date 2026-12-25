/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.instrument.model

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.tuner.api.model.InstrumentTuning
import kotlin.test.Test
import kotlin.test.assertEquals

class InstrumentLabelsTest {

    @Test
    fun `a tuning’s strings are set apart from the left whatever they are written in`() =
        assertEquals("\u2066D A D G B E\u2069", tuningStringsLabel(InstrumentTuning.GUITAR_DROP_D, ChordNotation.STANDARD))
}
